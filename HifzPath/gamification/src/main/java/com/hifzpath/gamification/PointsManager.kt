package com.hifzpath.gamification

import android.util.Log
import com.google.firebase.database.ServerValue
import com.hifzpath.core.model.PointsResult
import com.hifzpath.core.network.FirebaseAuthService
import com.hifzpath.core.network.FirebaseDbService
import com.hifzpath.core.network.FirebasePaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orchestrator for the points system.
 *
 * Responsibilities:
 * - Calculate per-word and per-ayah points via PointsEngine
 * - Track accumulated points in the current session
 * - Sync to Firebase via multi-path writes with ServerValue.increment()
 * - Update leaderboard using updateChildren (not setValue — preserves web-only fields)
 * - Anti-cheat validation on each award
 * - Expose lifetime points as a StateFlow for the top bar
 */
@Singleton
class PointsManager @Inject constructor(
    private val pointsEngine: PointsEngine,
    private val streakManager: StreakManager,
    private val firebaseDb: FirebaseDbService,
    private val authService: FirebaseAuthService
) {
    companion object {
        private const val TAG = "PointsManager"
        /** Sync leaderboard at most every N ayahs. */
        private const val LEADERBOARD_DEBOUNCE_AYAHS = 5
        /** Max age (ms) before forcing a leaderboard sync. */
        private const val LEADERBOARD_DEBOUNCE_MS = 60_000L
    }

    // Mutex to protect all mutable state from concurrent access
    private val mutex = Mutex()

    // Session accumulator — synced to Firebase on each ayah completion
    private var pendingPoints: Int = 0
    private var pendingAyahs: Int = 0
    private var pendingWords: Int = 0
    private var pendingLetters: Int = 0
    private var pendingCorrectWords: Int = 0
    private var pendingTimeMs: Long = 0L
    private var pendingDailyPoints: Int = 0
    private var cachedStreakDays: Int = 0
    private var cachedTotalPoints: Long = 0L
    private var cachedTotalAyahs: Long = 0L
    private var cachedTotalLetters: Long = 0L

    // Leaderboard debounce state
    private var ayahsSinceLastLeaderboardSync: Int = 0
    private var lastLeaderboardSyncMs: Long = 0L
    private var leaderboardDirty: Boolean = false

    // Cached period stats — initialized once, incremented locally per ayah
    private var cachedWeeklyAyahs: Int = 0
    private var cachedMonthlyAyahs: Int = 0
    private var cachedWeeklyWords: Int = 0
    private var cachedMonthlyWords: Int = 0
    private var cachedWeeklyLetters: Int = 0
    private var cachedMonthlyLetters: Int = 0
    private var cachedWeeklyPoints: Int = 0
    private var cachedMonthlyPoints: Int = 0
    private var cachedDailyAyahs: Int = 0
    private var cachedDailyWords: Int = 0
    private var cachedDailyLetters: Int = 0
    private var cachedDailyPoints: Int = 0
    private var cachedTotalWords: Long = 0L

    // Initialization guard — prevents redundant Firebase reads across multiple callers
    private var isInitialized: Boolean = false
    private var lastInitDate: String = ""

    // Lifetime points — read from Firebase, updated after each sync
    private val _lifetimePoints = MutableStateFlow(0L)
    val lifetimePoints: StateFlow<Long> = _lifetimePoints.asStateFlow()

    /**
     * Initialize: load current streak, lifetime points, and period stats from Firebase.
     * Idempotent — safe to call from multiple ViewModels. Uses mutex to prevent races.
     *
     * On first call: loads all stats from Firebase and syncs the leaderboard entry
     * so the user appears immediately with fresh composite sort keys.
     *
     * On subsequent calls within the same UTC day: no-op (uses cached values).
     * If the UTC day has changed since last init: reloads period stats and re-syncs
     * the leaderboard entry to refresh composite sort keys for the new day.
     */
    suspend fun initialize() = mutex.withLock {
        val today = getTodayDate()

        if (isInitialized && lastInitDate == today) return@withLock

        val isFirstInit = !isInitialized

        cachedStreakDays = streakManager.getCurrentStreak()
        loadLifetimePoints()
        loadPeriodStats()
        if (isFirstInit) {
            ensureJoinDateSet()
        }

        isInitialized = true
        lastInitDate = today

        // Sync leaderboard entry with fresh composite sort keys so the user
        // appears on the leaderboard immediately, even without a new recitation.
        val uid = authService.uid
        if (uid != null && (cachedTotalPoints > 0 || cachedTotalAyahs > 0 || cachedTotalWords > 0)) {
            try {
                syncLeaderboardEntry(uid)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync leaderboard during init", e)
            }
        }

        Log.d(TAG, "Initialized with streak: $cachedStreakDays days, lifetime: ${_lifetimePoints.value} pts, weekly: a=$cachedWeeklyAyahs w=$cachedWeeklyWords p=$cachedWeeklyPoints")
    }

    /**
     * Load lifetime points from Firebase for the current user.
     */
    private suspend fun loadLifetimePoints() {
        val uid = authService.uid
        if (uid == null) {
            _lifetimePoints.value = 0L
            cachedTotalPoints = 0L
            cachedTotalAyahs = 0L
            cachedTotalWords = 0L
            cachedTotalLetters = 0L
            cachedStreakDays = 0
            return
        }
        val result = firebaseDb.getValue(FirebasePaths.userStatsPath(uid))
        result.getOrNull()?.let { snapshot ->
            val pts = snapshot.child("totalPoints").getValue(Long::class.java)
                ?: snapshot.child("totalPoints").getValue(Int::class.java)?.toLong()
                ?: 0L
            _lifetimePoints.value = pts
            cachedTotalPoints = pts
            cachedTotalAyahs = snapshot.child("totalAyahsCompleted").getValue(Long::class.java)
                ?: snapshot.child("totalAyahsCompleted").getValue(Int::class.java)?.toLong()
                ?: 0L
            cachedTotalWords = snapshot.child("totalWordsRecited").getValue(Long::class.java)
                ?: snapshot.child("totalWordsRecited").getValue(Int::class.java)?.toLong()
                ?: 0L
            cachedTotalLetters = snapshot.child("totalLettersRecited").getValue(Long::class.java)
                ?: snapshot.child("totalLettersRecited").getValue(Int::class.java)?.toLong()
                ?: 0L
        }
    }

    /**
     * Re-load lifetime points (e.g. after sign-in change).
     */
    suspend fun refreshLifetimePoints() {
        loadLifetimePoints()
    }

    /** Current cached streak for display. */
    val currentStreakDays: Int get() = cachedStreakDays

    /** Current streak multiplier for display. */
    val currentStreakMultiplier: Double get() = pointsEngine.getStreakMultiplier(cachedStreakDays)

    /**
     * Calculate points for a single word (immediate, no Firebase write).
     * Used during recitation as each word is matched.
     */
    fun awardWordPoints(word: String): Int {
        val points = pointsEngine.calculateWordPoints(word, cachedStreakDays)
        val letterCount = pointsEngine.countArabicLetters(word)
        if (points > 0) {
            pendingPoints += points
            pendingWords++
            pendingCorrectWords++
        }
        if (letterCount > 0) {
            pendingLetters += letterCount
        }
        return points
    }

    // Note: awardWordPoints is called synchronously from a single coroutine
    // during recitation, so Mutex is not needed there. The Mutex protects
    // onAyahComplete and flushLeaderboard which are suspend functions.

    /**
     * Called when an ayah is fully completed.
     * Records the ayah, updates streak, syncs all stats to Firebase in a single
     * multi-path write using ServerValue.increment() for atomic server-side increments.
     *
     * Scaling improvement: replaces 4 separate Firebase operations (stats transaction,
     * daily activity transaction, global counter transaction) with 1 atomic multi-path write.
     *
     * @param wordPointsSum total word-level points already awarded for this ayah
     * @param isPerfect no mistakes, no skips
     * @param durationMs time to complete
     * @param isLastAyah whether this is the last ayah in the surah
     * @param totalWordsInAyah total words in the ayah
     * @param timeMs session time to add
     * @return PointsResult with level-up info, or null on failure
     */
    suspend fun onAyahComplete(
        wordPointsSum: Int,
        isPerfect: Boolean,
        durationMs: Long,
        isLastAyah: Boolean,
        totalWordsInAyah: Int,
        timeMs: Long
    ): PointsResult? = mutex.withLock {
        val uid = authService.uid ?: return@withLock null

        // The ayah bonus is the DIFFERENCE between ayah total and sum of word points
        val ayahTotal = pointsEngine.calculateAyahPoints(wordPointsSum, isPerfect, durationMs, isLastAyah)
        val ayahBonus = (ayahTotal - wordPointsSum).coerceAtLeast(0)

        pendingPoints += ayahBonus
        pendingAyahs++
        pendingTimeMs += timeMs

        // Accumulate clamped daily points across retries (prevents loss on sync failure)
        val clampedPoints = ayahTotal.coerceAtMost(PointsEngine.MAX_POINTS_PER_AWARD)
        pendingDailyPoints += clampedPoints

        // Update streak (transaction-based, safe — runs once per day)
        val streakResult = streakManager.recordActivity()
        if (streakResult != null) {
            cachedStreakDays = streakResult.currentStreak
        }

        // Snapshot pending values for this sync
        val pointsToSync = pendingPoints
        val ayahsToSync = pendingAyahs
        val wordsToSync = pendingWords
        val lettersToSync = pendingLetters
        val correctWordsToSync = pendingCorrectWords
        val timeToSync = pendingTimeMs
        val dailyPointsToSync = pendingDailyPoints

        if (pointsToSync <= 0 && ayahsToSync <= 0) return@withLock null

        // Compute level locally (ServerValue.increment doesn't return the new value)
        val oldCachedPoints = cachedTotalPoints
        val oldCachedLetters = cachedTotalLetters
        cachedTotalPoints += pointsToSync
        cachedTotalAyahs += ayahsToSync
        cachedTotalLetters += lettersToSync
        val levelBefore = PointsResult.levelFromPoints(oldCachedPoints.toInt())
        val levelAfter = PointsResult.levelFromPoints(cachedTotalPoints.toInt())

        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())

        val statsPath = FirebasePaths.userStatsPath(uid)
        val dailyPath = "${FirebasePaths.activityStatsPath(uid)}/$today"

        // Single multi-path write replaces 3 separate transactions:
        // 1. User stats (was: syncStatsToFirebase transaction)
        // 2. Daily activity (was: syncDailyActivity transaction)
        // 3. Global counter (was: incrementGlobalCounter transaction)
        val updates = mutableMapOf<String, Any>(
            // User stats — atomic server-side increments (no read-before-write needed)
            "$statsPath/totalPoints" to ServerValue.increment(pointsToSync.toLong()),
            "$statsPath/totalAyahsCompleted" to ServerValue.increment(ayahsToSync.toLong()),
            "$statsPath/totalWordsRecited" to ServerValue.increment(wordsToSync.toLong()),
            "$statsPath/totalLettersRecited" to ServerValue.increment(lettersToSync.toLong()),
            "$statsPath/totalCorrectWords" to ServerValue.increment(correctWordsToSync.toLong()),
            "$statsPath/totalSessionTime" to ServerValue.increment(timeToSync),
            "$statsPath/level" to levelAfter,
            "$statsPath/lastUpdated" to ServerValue.TIMESTAMP,
            // Daily activity — atomic server-side increments
            "$dailyPath/ayahsCompleted" to ServerValue.increment(ayahsToSync.toLong()),
            "$dailyPath/wordsRecited" to ServerValue.increment(wordsToSync.toLong()),
            "$dailyPath/lettersRecited" to ServerValue.increment(lettersToSync.toLong()),
            "$dailyPath/pointsEarned" to ServerValue.increment(dailyPointsToSync.toLong()),
            "$dailyPath/lastUpdated" to ServerValue.TIMESTAMP,
            // Global counter — replaces the old transaction-based increment
            FirebasePaths.GLOBAL_COUNTER to ServerValue.increment(1L)
        )

        val result = firebaseDb.multiPathUpdate(updates)

        if (result.isSuccess) {
            // Clear pending after successful write
            pendingPoints = 0
            pendingAyahs = 0
            pendingWords = 0
            pendingLetters = 0
            pendingCorrectWords = 0
            pendingTimeMs = 0L
            pendingDailyPoints = 0

            // Update lifetime points from local cache
            _lifetimePoints.value = cachedTotalPoints

            Log.d(TAG, "Synced +$pointsToSync pts via multi-path (total: $cachedTotalPoints, level: $levelAfter)")
        } else {
            // Revert local cache on failure — pending values retained for retry
            cachedTotalPoints = oldCachedPoints
            cachedTotalAyahs -= ayahsToSync
            cachedTotalLetters = oldCachedLetters
            Log.e(TAG, "Multi-path sync failed — pending values retained for retry")
            return@withLock null
        }

        // Increment cached period stats locally (avoids re-reading dailyActivity from Firebase)
        cachedWeeklyAyahs += ayahsToSync
        cachedMonthlyAyahs += ayahsToSync
        cachedDailyAyahs += ayahsToSync
        cachedWeeklyWords += wordsToSync
        cachedMonthlyWords += wordsToSync
        cachedDailyWords += wordsToSync
        cachedWeeklyLetters += lettersToSync
        cachedMonthlyLetters += lettersToSync
        cachedDailyLetters += lettersToSync
        cachedWeeklyPoints += clampedPoints
        cachedMonthlyPoints += clampedPoints
        cachedDailyPoints += clampedPoints
        cachedTotalWords += wordsToSync

        // Debounced leaderboard update — every N ayahs or after a time threshold
        ayahsSinceLastLeaderboardSync += ayahsToSync
        leaderboardDirty = true
        val timeSinceLastSync = System.currentTimeMillis() - lastLeaderboardSyncMs
        if (ayahsSinceLastLeaderboardSync >= LEADERBOARD_DEBOUNCE_AYAHS ||
            timeSinceLastSync >= LEADERBOARD_DEBOUNCE_MS
        ) {
            try {
                syncLeaderboardEntry(uid)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update leaderboard entry", e)
            }
        }

        PointsResult(
            basePoints = pointsToSync,
            accuracyBonus = 0,
            streakBonus = 0,
            difficultyMultiplier = 1f,
            modeBonus = 0,
            totalPoints = pointsToSync,
            newTotalPoints = cachedTotalPoints.toInt(),
            levelBefore = levelBefore,
            levelAfter = levelAfter,
            didLevelUp = levelAfter > levelBefore
        )
    }

    /**
     * Set joinDate once for new users during initialization.
     * Cannot be done conditionally inside a multi-path update.
     */
    private suspend fun ensureJoinDateSet() {
        val uid = authService.uid ?: return
        val result = firebaseDb.getValue("${FirebasePaths.userStatsPath(uid)}/joinDate")
        val joinDate = result.getOrNull()?.getValue(Long::class.java)
        if (joinDate == null || joinDate == 0L) {
            firebaseDb.setValue("${FirebasePaths.userStatsPath(uid)}/joinDate", ServerValue.TIMESTAMP)
                .onFailure { Log.e(TAG, "Failed to set joinDate", it) }
        }
    }

    /**
     * Flush pending leaderboard data to Firebase.
     * Call when user backgrounds the app or leaves recitation.
     */
    suspend fun flushLeaderboard() = mutex.withLock {
        if (!leaderboardDirty) return@withLock
        val uid = authService.uid ?: return@withLock
        try {
            syncLeaderboardEntry(uid)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to flush leaderboard", e)
        }
    }

    /**
     * Sync leaderboard entry using locally cached values.
     * Uses updateChildren (merge) instead of a transaction to reduce contention.
     * All values are absolute (not increments) since the user is the only writer
     * to their own publicLeaderboard/{uid} entry.
     *
     * Writes composite sort keys for server-side range queries:
     * Format: "{datePrefix}_{paddedValue}" enables Firebase RTDB
     * startAt/endAt queries that act as combined date+value filtering.
     */
    private suspend fun syncLeaderboardEntry(uid: String) {
        val user = authService.currentUser
        val today = getTodayDate()
        val weekStart = getWeekStartDate()
        val monthStart = getMonthStartDate()

        val entry = mutableMapOf<String, Any?>(
            "displayName" to (user?.displayName ?: "HifzPath User"),
            "totalPoints" to cachedTotalPoints.toInt(),
            "totalAyahs" to cachedTotalAyahs.toInt(),
            "totalWords" to cachedTotalWords.toInt(),
            "totalLetters" to cachedTotalLetters.toInt(),
            "currentStreak" to cachedStreakDays,
            "level" to PointsResult.levelFromPoints(cachedTotalPoints.toInt()),
            // Legacy fields kept for web app backward compatibility
            "weeklyAyahs" to cachedWeeklyAyahs,
            "weekStart" to weekStart,
            "monthlyAyahs" to cachedMonthlyAyahs,
            "monthStart" to monthStart,
            "lastUpdated" to ServerValue.TIMESTAMP,
            // Composite sort keys — enable server-side range queries per period×metric
            "sort_day_words" to compositeKey(today, cachedDailyWords),
            "sort_day_ayahs" to compositeKey(today, cachedDailyAyahs),
            "sort_day_points" to compositeKey(today, cachedDailyPoints),
            "sort_day_letters" to compositeKey(today, cachedDailyLetters),
            "sort_week_words" to compositeKey(weekStart, cachedWeeklyWords),
            "sort_week_ayahs" to compositeKey(weekStart, cachedWeeklyAyahs),
            "sort_week_points" to compositeKey(weekStart, cachedWeeklyPoints),
            "sort_week_letters" to compositeKey(weekStart, cachedWeeklyLetters),
            "sort_month_words" to compositeKey(monthStart, cachedMonthlyWords),
            "sort_month_ayahs" to compositeKey(monthStart, cachedMonthlyAyahs),
            "sort_month_points" to compositeKey(monthStart, cachedMonthlyPoints),
            "sort_month_letters" to compositeKey(monthStart, cachedMonthlyLetters)
        )
        user?.photoUrl?.toString()?.let { entry["photoUrl"] = it }

        val result = firebaseDb.updateLeaderboardEntry(uid, entry)
        if (result.isFailure) {
            Log.e(TAG, "Failed to sync leaderboard", result.exceptionOrNull())
            return
        }

        ayahsSinceLastLeaderboardSync = 0
        lastLeaderboardSyncMs = System.currentTimeMillis()
        leaderboardDirty = false
        Log.d(TAG, "Leaderboard synced (daily: w=$cachedDailyWords a=$cachedDailyAyahs p=$cachedDailyPoints, weekly: w=$cachedWeeklyWords a=$cachedWeeklyAyahs p=$cachedWeeklyPoints)")
    }

    /**
     * Build a composite sort key: "{datePrefix}_{paddedValue}".
     * The value is zero-padded to 8 digits so lexicographic sort = numeric sort.
     * Example: compositeKey("2026-03-12", 1500) → "2026-03-12_00001500"
     */
    private fun compositeKey(datePrefix: String, value: Int): String {
        return "${datePrefix}_${value.coerceAtLeast(0).toString().padStart(8, '0')}"
    }

    /**
     * Load all period stats (words, ayahs, points) from dailyActivity once at session start.
     * After this, counts are incremented locally per ayah.
     */
    private suspend fun loadPeriodStats() {
        val uid = authService.uid ?: return
        val today = getTodayDate()
        val weekStart = getWeekStartDate()
        val monthStart = getMonthStartDate()

        val activityResult = firebaseDb.getValue(FirebasePaths.activityStatsPath(uid))
        val activity = activityResult.getOrNull() ?: return

        var wkAyahs = 0; var wkWords = 0; var wkPoints = 0; var wkLetters = 0
        var moAyahs = 0; var moWords = 0; var moPoints = 0; var moLetters = 0
        var dayAyahs = 0; var dayWords = 0; var dayPoints = 0; var dayLetters = 0

        for (child in activity.children) {
            val date = child.key ?: continue
            val ayahs = child.child("ayahsCompleted").getValue(Int::class.java) ?: 0
            val words = child.child("wordsRecited").getValue(Int::class.java) ?: 0
            val letters = child.child("lettersRecited").getValue(Int::class.java) ?: 0
            val points = child.child("pointsEarned").getValue(Int::class.java) ?: 0

            if (date == today) { dayAyahs += ayahs; dayWords += words; dayPoints += points; dayLetters += letters }
            if (date >= weekStart) { wkAyahs += ayahs; wkWords += words; wkPoints += points; wkLetters += letters }
            if (date >= monthStart) { moAyahs += ayahs; moWords += words; moPoints += points; moLetters += letters }
        }

        cachedWeeklyAyahs = wkAyahs; cachedWeeklyWords = wkWords; cachedWeeklyPoints = wkPoints; cachedWeeklyLetters = wkLetters
        cachedMonthlyAyahs = moAyahs; cachedMonthlyWords = moWords; cachedMonthlyPoints = moPoints; cachedMonthlyLetters = moLetters
        cachedDailyAyahs = dayAyahs; cachedDailyWords = dayWords; cachedDailyPoints = dayPoints; cachedDailyLetters = dayLetters
    }

    /**
     * Get today's date as YYYY-MM-DD.
     */
    private fun getTodayDate(): String {
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
    }

    /**
     * Get current week start date (Sunday) as YYYY-MM-DD.
     * Matches the web app's getWeekStartStr() exactly.
     */
    private fun getWeekStartDate(): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.SUNDAY)
        }
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }

    /**
     * Get current month start date as YYYY-MM-01.
     * Matches the web app's getMonthStartStr() exactly.
     */
    private fun getMonthStartDate(): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }
}
