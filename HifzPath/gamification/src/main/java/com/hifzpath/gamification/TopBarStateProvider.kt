package com.hifzpath.gamification

import android.util.Log
import com.hifzpath.core.data.repository.UserRepository
import com.hifzpath.core.model.PointsResult
import com.hifzpath.core.model.TopBarState
import com.hifzpath.core.network.FirebaseAuthService
import com.hifzpath.core.network.FirebaseDbService
import com.hifzpath.core.network.FirebasePaths
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central state aggregator for the unified top bar.
 *
 * Combines lifetime points, streak, level, rank, daily activity,
 * and profile info into a single [StateFlow] shared across all screens.
 */
@Singleton
class TopBarStateProvider @Inject constructor(
    private val pointsManager: PointsManager,
    private val pointsEngine: PointsEngine,
    private val userRepository: UserRepository,
    private val firebaseDb: FirebaseDbService,
    private val authService: FirebaseAuthService
) {
    companion object {
        private const val TAG = "TopBarStateProvider"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _state = MutableStateFlow(TopBarState())
    val state: StateFlow<TopBarState> = _state.asStateFlow()

    /** Transient "+N" point earn events for the floating animation. */
    private val _pointsEarnedEvent = MutableStateFlow(0)
    val pointsEarnedEvent: StateFlow<Int> = _pointsEarnedEvent.asStateFlow()

    private var initialized = false

    fun initialize() {
        if (initialized) return
        initialized = true

        // Load lifetime points from Firebase so the top bar shows them immediately
        scope.launch { pointsManager.initialize() }
        observeLifetimePoints()
        observeCurrentUser()
        loadDailyActivity()
    }

    private fun observeLifetimePoints() {
        scope.launch {
            var previousPoints = 0L
            pointsManager.lifetimePoints.collect { pts ->
                val earned = if (previousPoints > 0 && pts > previousPoints) {
                    (pts - previousPoints).toInt()
                } else 0
                previousPoints = pts

                val totalInt = pts.toInt()
                val level = PointsResult.levelFromPoints(totalInt)
                val xpForCurrent = PointsResult.pointsForLevel(level)
                val xpForNext = PointsResult.pointsForLevel(level + 1)
                val rank = pointsEngine.getRank(totalInt)

                _state.update {
                    it.copy(
                        totalPoints = pts,
                        currentLevel = level,
                        xpInLevel = totalInt - xpForCurrent,
                        xpForNextLevel = xpForNext - xpForCurrent,
                        userRank = rank,
                        currentStreak = pointsManager.currentStreakDays,
                        streakMultiplier = pointsManager.currentStreakMultiplier,
                        lastPointsEarned = earned
                    )
                }

                if (earned > 0) {
                    _pointsEarnedEvent.value = earned
                }
            }
        }
    }

    private fun observeCurrentUser() {
        scope.launch {
            userRepository.observeCurrentUser().collect { user ->
                if (user == null) {
                    // Reset completely when signed out
                    _state.value = TopBarState()
                } else {
                    val initial = user.displayName?.firstOrNull()?.toString() ?: "G"
                    _state.update { it.copy(profileInitial = initial) }
                }
                
                // Reload points and daily activity when auth state changes
                pointsManager.refreshLifetimePoints()
                loadDailyActivity()
            }
        }
    }

    private fun loadDailyActivity() {
        scope.launch {
            val uid = authService.uid
            if (uid == null) {
                // Clear daily activity if signed out
                _state.update { it.copy(dailyAyahsCompleted = 0) }
                return@launch
            }
            try {
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val path = "${FirebasePaths.activityStatsPath(uid)}/$today"
                val result = firebaseDb.getValue(path)
                result.getOrNull()?.let { snapshot ->
                    val ayahs = snapshot.child("ayahsCompleted").getValue(Int::class.java) ?: 0
                    _state.update { it.copy(dailyAyahsCompleted = ayahs) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load daily activity", e)
            }
        }
    }

    /** Call after an ayah is completed to refresh daily progress. */
    fun onAyahCompleted() {
        _state.update { it.copy(dailyAyahsCompleted = it.dailyAyahsCompleted + 1) }
    }

    /** Reset the transient points-earned event after the animation plays. */
    fun consumePointsEarnedEvent() {
        _pointsEarnedEvent.value = 0
    }
}
