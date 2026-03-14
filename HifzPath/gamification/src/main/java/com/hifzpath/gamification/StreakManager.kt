package com.hifzpath.gamification

import android.util.Log
import com.google.firebase.database.Transaction
import com.hifzpath.core.network.FirebaseAuthService
import com.hifzpath.core.network.FirebaseDbService
import com.hifzpath.core.network.FirebasePaths
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages streak tracking — port of web's streak-counter.js.
 *
 * Logic:
 * - If lastActiveDate == today → already active, no change
 * - If lastActiveDate == yesterday → streak continues, increment
 * - Else → streak broken, reset to 1
 *
 * Streak data is stored in Firebase at users/{uid}/stats/ alongside other stats.
 * Uses a transaction to avoid race conditions.
 */
@Singleton
class StreakManager @Inject constructor(
    private val firebaseDb: FirebaseDbService,
    private val authService: FirebaseAuthService
) {
    companion object {
        private const val TAG = "StreakManager"
    }

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    data class StreakResult(
        val currentStreak: Int,
        val longestStreak: Int,
        val wasAlreadyActiveToday: Boolean,
        val didStreakBreak: Boolean
    )

    /**
     * Record today's activity and update streak atomically via Firebase transaction.
     * Returns the updated streak data.
     */
    suspend fun recordActivity(): StreakResult? {
        val uid = authService.uid ?: return null
        val today = todayStr()
        val yesterday = yesterdayStr()

        val result = firebaseDb.runTransaction(
            FirebasePaths.userStatsPath(uid)
        ) { mutableData ->
            val currentStreak = mutableData.child("currentStreak").getValue(Int::class.java) ?: 0
            val longestStreak = mutableData.child("longestStreak").getValue(Int::class.java) ?: 0
            val lastActiveDate = mutableData.child("lastActiveDate").getValue(String::class.java)

            val (newStreak, _) = when (lastActiveDate) {
                today -> currentStreak to false         // Already active today
                yesterday -> (currentStreak + 1) to false // Consecutive day
                else -> 1 to (currentStreak > 0)         // Streak broken or first activity
            }

            val newLongest = maxOf(longestStreak, newStreak)

            mutableData.child("currentStreak").value = newStreak
            mutableData.child("longestStreak").value = newLongest
            mutableData.child("lastActiveDate").value = today

            Transaction.success(mutableData)
        }

        return result.getOrNull()?.let { snapshot ->
            val currentStreak = snapshot.child("currentStreak").getValue(Int::class.java) ?: 0
            val longestStreak = snapshot.child("longestStreak").getValue(Int::class.java) ?: 0

            StreakResult(
                currentStreak = currentStreak,
                longestStreak = longestStreak,
                wasAlreadyActiveToday = false,
                didStreakBreak = false
            ).also {
                Log.d(TAG, "Streak updated: $currentStreak days (longest: $longestStreak)")
            }
        }
    }

    /**
     * Read current streak without modifying (for UI display / multiplier calc).
     */
    suspend fun getCurrentStreak(): Int {
        val uid = authService.uid ?: return 0
        val result = firebaseDb.getValue(FirebasePaths.userStatsPath(uid))
        return result.getOrNull()?.child("currentStreak")?.getValue(Int::class.java) ?: 0
    }

    private fun todayStr(): String = dateFormat.format(Calendar.getInstance().time)

    private fun yesterdayStr(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return dateFormat.format(cal.time)
    }
}
