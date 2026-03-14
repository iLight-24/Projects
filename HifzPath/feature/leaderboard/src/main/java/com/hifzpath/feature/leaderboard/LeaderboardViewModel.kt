package com.hifzpath.feature.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.LeaderboardRepository
import com.hifzpath.core.model.LeaderboardCategory
import com.hifzpath.core.model.LeaderboardEntry
import com.hifzpath.core.model.LeaderboardMetric
import com.hifzpath.core.network.FirebaseAuthService
import com.hifzpath.gamification.PointsManager
import com.hifzpath.gamification.TopBarStateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LeaderboardUiState(
    val isSignedIn: Boolean = false,
    val selectedCategory: LeaderboardCategory = LeaderboardCategory.DAY,
    val selectedMetric: LeaderboardMetric = LeaderboardMetric.AYAHS,
    val topThree: List<LeaderboardEntry> = emptyList(),
    val restOfList: List<LeaderboardEntry> = emptyList(),
    val currentUserEntry: LeaderboardEntry? = null,
    val totalUsers: Int = 0,
    val isLoading: Boolean = true,
    val isEmpty: Boolean = false,
    val isRefreshing: Boolean = false,
    val lastUpdated: Long = 0L
) {
    /** Distance (in the metric) the current user needs to rank up. */
    val distanceToNextRank: Int?
        get() {
            val user = currentUserEntry ?: return null
            if (user.rank <= 1) return null
            val allEntries = topThree + restOfList
            val above = allEntries.firstOrNull { it.rank == user.rank - 1 } ?: return null
            return above.metricValue - user.metricValue
        }

    /** Relative "last updated" text. */
    val lastUpdatedText: String
        get() {
            if (lastUpdated == 0L) return ""
            val seconds = (System.currentTimeMillis() - lastUpdated) / 1000
            return when {
                seconds < 5 -> "Updated just now"
                seconds < 60 -> "Updated ${seconds}s ago"
                else -> "Updated ${seconds / 60}m ago"
            }
        }
}

@HiltViewModel
class LeaderboardViewModel @Inject constructor(
    private val leaderboardRepository: LeaderboardRepository,
    private val authService: FirebaseAuthService,
    private val pointsManager: PointsManager,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LeaderboardUiState(isSignedIn = authService.isSignedIn)
    )
    val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

    init {
        topBarStateProvider.initialize()
        if (authService.isSignedIn) {
            viewModelScope.launch {
                // Ensure the user’s leaderboard entry has fresh composite sort keys
                // (idempotent — no-op if already initialized today)
                pointsManager.initialize()
                doFetchLeaderboard()
            }
        }
    }

    fun selectCategory(category: LeaderboardCategory) {
        if (category == _uiState.value.selectedCategory) return
        _uiState.value = _uiState.value.copy(
            selectedCategory = category,
            isLoading = true
        )
        fetchLeaderboard()
    }

    fun selectMetric(metric: LeaderboardMetric) {
        if (metric == _uiState.value.selectedMetric) return
        _uiState.value = _uiState.value.copy(
            selectedMetric = metric,
            isLoading = true
        )
        fetchLeaderboard()
    }

    fun refresh() {
        _uiState.value = _uiState.value.copy(isRefreshing = true)
        fetchLeaderboard()
    }

    private fun fetchLeaderboard() {
        viewModelScope.launch {
            doFetchLeaderboard()
        }
    }

    private suspend fun doFetchLeaderboard() {
        val category = _uiState.value.selectedCategory
        val metric = _uiState.value.selectedMetric
        val result = leaderboardRepository.fetchRankings(category, metric)
        // Guard: discard if selection changed while fetching
        if (category != _uiState.value.selectedCategory ||
            metric != _uiState.value.selectedMetric
        ) return
        _uiState.value = _uiState.value.copy(
            isSignedIn = true,
            selectedCategory = category,
            selectedMetric = metric,
            topThree = result.entries.take(3),
            restOfList = result.entries.drop(3),
            currentUserEntry = result.currentUserEntry,
            totalUsers = result.totalUsers,
            isLoading = false,
            isEmpty = result.entries.isEmpty(),
            isRefreshing = false,
            lastUpdated = result.lastUpdated
        )
    }
}
