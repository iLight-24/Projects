package com.hifzpath.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.ProgressRepository
import com.hifzpath.core.data.repository.QuranRepository
import com.hifzpath.core.data.repository.UserRepository
import com.hifzpath.core.model.PointsResult
import com.hifzpath.core.model.UserFirebaseStats
import com.hifzpath.core.network.FirebaseDbService
import com.hifzpath.gamification.TopBarStateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val displayName: String = "",
    val totalPoints: Int = 0,
    val totalAyahsCompleted: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val level: Int = 1,
    val levelProgress: Float = 0f,
    val globalAyahCount: Long = 0L,
    val completedSurahCount: Int = 0,
    val continueSurahName: String = "",
    val continueSurahNameArabic: String = "",
    val continueSurahNumber: Int = 1,
    val continueAyahNumber: Int = 1,
    val continueAyahText: String = "",
    val dailyAyahsCompleted: Int = 0,
    val dailyAyahsGoal: Int = 10,
    val isLoading: Boolean = true
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val progressRepository: ProgressRepository,
    private val quranRepository: QuranRepository,
    private val firebaseDb: FirebaseDbService,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _stats = MutableStateFlow<UserFirebaseStats?>(null)
    private val _globalCount = MutableStateFlow(0L)
    private val _completedSurahs = MutableStateFlow(0)
    private val _continueSurahName = MutableStateFlow("")
    private val _continueSurahNameArabic = MutableStateFlow("")
    private val _continueAyahText = MutableStateFlow("")
    private val _isLoading = MutableStateFlow(true)

    val uiState: StateFlow<HomeUiState> = combine(
        userRepository.observeCurrentUser(),
        userRepository.observePreferences(),
        _stats,
        _globalCount,
        combine(_completedSurahs, _continueSurahName, _continueSurahNameArabic, _continueAyahText, combine(_isLoading, topBarStateProvider.state) { il, tb -> il to tb }) { cs, csn, csna, cat, (il, tb) ->
            _CombinedLocal(cs, csn, csna, cat, il, tb)
        }
    ) { user, prefs, stats, globalCount, local ->
        val totalPoints = stats?.totalPoints ?: 0
        HomeUiState(
            displayName = user?.displayName ?: "",
            totalPoints = totalPoints,
            totalAyahsCompleted = stats?.totalAyahsCompleted ?: 0,
            currentStreak = stats?.currentStreak ?: 0,
            longestStreak = stats?.longestStreak ?: 0,
            level = PointsResult.levelFromPoints(totalPoints),
            levelProgress = PointsResult.levelProgress(totalPoints),
            globalAyahCount = globalCount,
            completedSurahCount = local.completedSurahs,
            continueSurahName = local.continueSurahName,
            continueSurahNameArabic = local.continueSurahNameArabic,
            continueSurahNumber = prefs.selectedSurah,
            continueAyahNumber = prefs.startAyah,
            continueAyahText = local.continueAyahText,
            dailyAyahsCompleted = local.topBar.dailyAyahsCompleted,
            dailyAyahsGoal = local.topBar.dailyAyahsGoal,
            isLoading = local.isLoading
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    /** Helper to bundle local flows into a single combine (Kotlin combine supports max 5 params). */
    private data class _CombinedLocal(
        val completedSurahs: Int,
        val continueSurahName: String,
        val continueSurahNameArabic: String,
        val continueAyahText: String,
        val isLoading: Boolean,
        val topBar: com.hifzpath.core.model.TopBarState
    )

    init {
        topBarStateProvider.initialize()
        loadData()
        observeGlobalCounter()
        observeContinueFrom()
        observeAuthAndReloadStats()
    }

    /** Reactively update "Continue from" surah name and ayah text when preferences change. */
    private fun observeContinueFrom() {
        viewModelScope.launch {
            userRepository.observePreferences()
                .map { it.selectedSurah to it.startAyah }
                .distinctUntilChanged()
                .collect { (surahNum, ayahNum) ->
                    try {
                        val surah = quranRepository.getSurah(surahNum)
                        _continueSurahName.value = surah?.englishName ?: "Al-Fatiha"
                        _continueSurahNameArabic.value = surah?.name ?: "الفاتحة"
                        val ayah = quranRepository.getAyah(surahNum, ayahNum)
                        _continueAyahText.value = ayah?.text ?: ""
                    } catch (_: Exception) { /* keep previous values */ }
                }
        }
    }

    private fun loadData() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _stats.value = userRepository.getUserStats()
                _completedSurahs.value = progressRepository.getCompletedSurahCount()
            } catch (_: Exception) {
                // Stats will show defaults (0)
            } finally {
                _isLoading.value = false
            }
        }
    }

    /** Reload stats when auth state changes (e.g. user signs in after initial load). */
    private fun observeAuthAndReloadStats() {
        viewModelScope.launch {
            userRepository.observeCurrentUser()
                .distinctUntilChanged { old, new -> old?.uid == new?.uid }
                .collect { user ->
                    if (user != null) {
                        // Pull progress from Firebase first, then reload local data
                        try { progressRepository.syncFromFirebase() } catch (_: Exception) {}
                        loadData()
                    } else {
                        // Clear stats on sign out
                        _stats.value = null
                        _completedSurahs.value = 0
                    }
                }
        }
    }

    private fun observeGlobalCounter() {
        viewModelScope.launch {
            firebaseDb.observeGlobalCounter().collect { snapshot ->
                val count = snapshot.getValue(Long::class.java) ?: 0L
                _globalCount.value = count
            }
        }
    }
}
