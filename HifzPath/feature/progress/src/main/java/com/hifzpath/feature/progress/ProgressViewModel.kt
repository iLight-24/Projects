package com.hifzpath.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.ProgressRepository
import com.hifzpath.core.data.repository.QuranRepository
import com.hifzpath.core.model.SurahInfo
import com.hifzpath.core.model.SurahProgress
import com.hifzpath.gamification.TopBarStateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ProgressTab { RECITATION, MEMORIZATION }

data class ProgressUiState(
    val selectedTab: ProgressTab = ProgressTab.RECITATION,
    val surahProgressList: List<SurahProgressItem> = emptyList(),
    // Recitation aggregates
    val totalCompleted: Int = 0,
    val totalAyahs: Int = 6236,
    val overallProgress: Float = 0f,
    val surahsStarted: Int = 0,
    val surahsCompleted: Int = 0,
    val totalKhatms: Int = 0,
    // Memorization aggregates
    val totalMemorized: Int = 0,
    val memorizedProgress: Float = 0f,
    val surahsMemorized: Int = 0,
    val totalMemorizationKhatms: Int = 0,
    val isLoading: Boolean = true
)

data class SurahProgressItem(
    val surah: SurahInfo,
    val progress: SurahProgress?,
    val completionPercent: Float,
    val memorizedPercent: Float = 0f
)

@HiltViewModel
class ProgressViewModel @Inject constructor(
    private val quranRepository: QuranRepository,
    private val progressRepository: ProgressRepository,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState.asStateFlow()

    init {
        topBarStateProvider.initialize()
        syncThenLoadProgress()
    }

    fun selectTab(tab: ProgressTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    private fun syncThenLoadProgress() {
        viewModelScope.launch {
            try { progressRepository.syncFromFirebase() } catch (_: Exception) {}
            loadProgress()
        }
    }

    private fun loadProgress() {
        viewModelScope.launch {
            quranRepository.ensureDataPopulated()
            combine(
                quranRepository.getAllSurahs(),
                progressRepository.getAllSurahProgress()
            ) { surahs, progressList ->
                val progressMap = progressList.associateBy { it.surahNumber }
                val items = surahs.map { surah ->
                    val prog = progressMap[surah.number]
                    val percent = if (prog != null && surah.totalAyahs > 0) {
                        prog.completedAyahs.toFloat() / surah.totalAyahs
                    } else 0f
                    val memPercent = if (prog != null && surah.totalAyahs > 0) {
                        prog.memorizedAyahs.toFloat() / surah.totalAyahs
                    } else 0f
                    SurahProgressItem(surah, prog, percent, memPercent)
                }

                val completed = items.sumOf { it.progress?.completedAyahs ?: 0 }
                val memorized = items.sumOf { it.progress?.memorizedAyahs ?: 0 }

                _uiState.value.copy(
                    surahProgressList = items,
                    totalCompleted = completed,
                    overallProgress = completed / 6236f,
                    surahsStarted = items.count { (it.progress?.completedAyahs ?: 0) > 0 },
                    surahsCompleted = items.count { it.completionPercent >= 1f },
                    totalKhatms = items.sumOf { it.progress?.khatmCount ?: 0 },
                    totalMemorized = memorized,
                    memorizedProgress = memorized / 6236f,
                    surahsMemorized = items.count { it.memorizedPercent >= 1f },
                    totalMemorizationKhatms = items.sumOf { it.progress?.memorizedKhatmCount ?: 0 },
                    isLoading = false
                )
            }.collect { _uiState.value = it }
        }
    }

}
