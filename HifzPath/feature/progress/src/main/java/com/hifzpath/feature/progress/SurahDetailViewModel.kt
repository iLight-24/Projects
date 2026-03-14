package com.hifzpath.feature.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.ProgressRepository
import com.hifzpath.core.data.repository.QuranRepository
import com.hifzpath.core.model.SurahInfo
import com.hifzpath.core.model.SurahProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AyahChipState { UNVISITED, RECITED, MEMORIZED }

data class AyahChipData(
    val ayahNumber: Int,
    val state: AyahChipState
)

data class SurahDetailUiState(
    val surahInfo: SurahInfo? = null,
    val surahProgress: SurahProgress? = null,
    val ayahChips: List<AyahChipData> = emptyList(),
    val continueAyah: Int = 1,
    val isFullyRecited: Boolean = false,
    val isFullyMemorized: Boolean = false,
    val missingAyahRanges: List<IntRange> = emptyList(),
    val firstMissingAyah: Int? = null,
    val nextAyah: Int = 1,
    val isLoading: Boolean = true
)

@HiltViewModel
class SurahDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val quranRepository: QuranRepository,
    private val progressRepository: ProgressRepository
) : ViewModel() {

    private val surahNumber: Int = savedStateHandle.get<Int>("surahNumber") ?: 1

    private val _uiState = MutableStateFlow(SurahDetailUiState())
    val uiState: StateFlow<SurahDetailUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            val surah = quranRepository.getSurah(surahNumber) ?: return@launch

            combine(
                progressRepository.observeSurahProgress(surahNumber),
                progressRepository.observeAyahProgressBySurah(surahNumber)
            ) { surahProg, ayahList ->
                val totalAyahs = surah.totalAyahs
                val progress = surahProg ?: SurahProgress.empty(surahNumber, totalAyahs)
                val ayahMap = ayahList.associateBy { it.ayahNumber }

                val chips = (1..totalAyahs).map { ayahNum ->
                    val ayah = ayahMap[ayahNum]
                    val state = when {
                        ayah?.memorized == true -> AyahChipState.MEMORIZED
                        ayah != null && ayah.completionCount > 0 -> AyahChipState.RECITED
                        else -> AyahChipState.UNVISITED
                    }
                    AyahChipData(ayahNum, state)
                }

                // Find first uncompleted ayah for "Continue" button
                val versesStr = progress.versesCompleted
                val firstIncomplete = versesStr.indexOfFirst { it == '0' }
                val continueAyah = if (firstIncomplete >= 0) firstIncomplete + 1 else 1

                // Calculate next ayah (after last recited)
                val nextAyah = if (progress.lastVerseRecited in 1 until totalAyahs) {
                    progress.lastVerseRecited + 1
                } else {
                    continueAyah
                }

                // Calculate missing (skipped) ayah ranges — gaps of '0' that appear
                // before the last '1' in the binary versesCompleted string
                val missingRanges = computeMissingAyahRanges(versesStr)
                val firstMissing = missingRanges.firstOrNull()?.first

                SurahDetailUiState(
                    surahInfo = surah,
                    surahProgress = progress,
                    ayahChips = chips,
                    continueAyah = continueAyah,
                    isFullyRecited = progress.isComplete,
                    isFullyMemorized = progress.memorizedPercentage >= 1f,
                    missingAyahRanges = missingRanges,
                    firstMissingAyah = firstMissing,
                    nextAyah = nextAyah,
                    isLoading = false
                )
            }.collect { _uiState.value = it }
        }
    }

    /**
     * Compute contiguous ranges of '0's (missing/skipped ayahs) that appear
     * before the last '1' in the binary versesCompleted string.
     *
     * For example: "11000110" → gaps before the last '1' (index 6):
     *   indices 2-4 are '0' → ayahs 3-5
     * The trailing '0' at index 7 is NOT a gap (it's "not yet reached").
     *
     * Returns 1-indexed IntRange list (ayah numbers).
     */
    private fun computeMissingAyahRanges(versesCompleted: String): List<IntRange> {
        if (versesCompleted.isEmpty()) return emptyList()

        val lastCompletedIndex = versesCompleted.lastIndexOf('1')
        if (lastCompletedIndex <= 0) return emptyList()

        val ranges = mutableListOf<IntRange>()
        var gapStart = -1

        for (i in 0 until lastCompletedIndex) {
            if (versesCompleted[i] == '0') {
                if (gapStart == -1) gapStart = i
            } else {
                if (gapStart != -1) {
                    ranges.add((gapStart + 1)..(i)) // 1-indexed
                    gapStart = -1
                }
            }
        }
        // Close any open gap ending at lastCompletedIndex
        if (gapStart != -1) {
            ranges.add((gapStart + 1)..lastCompletedIndex) // 1-indexed
        }

        return ranges
    }

    fun onResetSurahProgress(
        resetRecitation: Boolean,
        resetMemorization: Boolean
    ) {
        viewModelScope.launch {
            try {
                progressRepository.resetSurahProgress(
                    surahNumber = surahNumber,
                    resetRecitation = resetRecitation,
                    resetMemorization = resetMemorization
                )
            } catch (_: Exception) {
                // Silent failure — user can retry
            }
        }
    }
}
