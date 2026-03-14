package com.hifzpath.core.data.repository.impl

import com.hifzpath.core.data.repository.LeaderboardRepository
import com.hifzpath.core.model.LeaderboardCategory
import com.hifzpath.core.model.LeaderboardEntry
import com.hifzpath.core.model.LeaderboardMetric
import com.hifzpath.core.model.LevelTier
import com.hifzpath.core.model.PointsResult
import com.hifzpath.core.model.RankingResult
import com.hifzpath.core.network.FirebaseAuthService
import com.hifzpath.core.network.FirebaseDbService
import com.google.firebase.database.DataSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Leaderboard repository using composite sort keys for server-side filtering.
 *
 * For period queries (DAY/WEEK/MONTH):
 *   - Uses `getLeaderboardRange()` with composite keys like "sort_day_points"
 *   - Range: "{datePrefix}_00000000" to "{datePrefix}_99999999"
 *   - Firebase returns only entries matching the current period, already sorted
 *
 * For ALL_TIME:
 *   - Uses `getLeaderboardPage()` with a simple numeric field (totalPoints, etc.)
 */
@Singleton
class LeaderboardRepositoryImpl @Inject constructor(
    private val firebaseDb: FirebaseDbService,
    private val authService: FirebaseAuthService
) : LeaderboardRepository {

    companion object {
        private const val PAGE_SIZE = 100
    }

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    override suspend fun fetchRankings(
        category: LeaderboardCategory,
        metric: LeaderboardMetric
    ): RankingResult {
        val currentUid = authService.uid
        val now = System.currentTimeMillis()

        val snapshot = if (category == LeaderboardCategory.ALL_TIME) {
            // ALL_TIME: simple numeric orderByChild with limitToLast
            val orderBy = allTimeField(metric)
            firebaseDb.getLeaderboardPage(orderBy, PAGE_SIZE).getOrNull()
        } else {
            // Period queries: composite key range query
            val sortField = compositeField(category, metric)
            val datePrefix = datePrefix(category)
            val startAt = "${datePrefix}_00000000"
            val endAt = "${datePrefix}_99999999"
            firebaseDb.getLeaderboardRange(sortField, startAt, endAt, PAGE_SIZE).getOrNull()
        }

        if (snapshot == null) {
            return RankingResult(emptyList(), null, 0, now)
        }

        val entries = parseEntries(snapshot, currentUid, category, metric)

        // Sort descending by metricValue (Firebase limitToLast returns ascending order)
        val sorted = entries.sortedByDescending { it.metricValue }

        // Assign ranks
        val ranked = sorted.mapIndexed { index, entry ->
            entry.copy(rank = index + 1)
        }

        // If current user is not in the ranked list, fetch their entry separately
        var currentUserEntry = ranked.firstOrNull { it.isCurrentUser }
        if (currentUserEntry == null && currentUid != null) {
            currentUserEntry = fetchCurrentUserEntry(currentUid, category, metric)
        }

        return RankingResult(
            entries = ranked,
            currentUserEntry = currentUserEntry,
            totalUsers = ranked.size,
            lastUpdated = now
        )
    }

    /**
     * Map ALL_TIME metric to its numeric field name in publicLeaderboard.
     */
    private fun allTimeField(metric: LeaderboardMetric): String = when (metric) {
        LeaderboardMetric.WORDS -> "totalWords"
        LeaderboardMetric.AYAHS -> "totalAyahs"
        LeaderboardMetric.POINTS -> "totalPoints"
        LeaderboardMetric.LETTERS -> "totalLetters"
    }

    /**
     * Map (category, metric) to the composite sort key field name.
     */
    private fun compositeField(
        category: LeaderboardCategory,
        metric: LeaderboardMetric
    ): String {
        val period = when (category) {
            LeaderboardCategory.DAY -> "day"
            LeaderboardCategory.WEEK -> "week"
            LeaderboardCategory.MONTH -> "month"
            LeaderboardCategory.ALL_TIME -> error("ALL_TIME does not use composite keys")
        }
        val metricName = when (metric) {
            LeaderboardMetric.WORDS -> "words"
            LeaderboardMetric.AYAHS -> "ayahs"
            LeaderboardMetric.POINTS -> "points"
            LeaderboardMetric.LETTERS -> "letters"
        }
        return "sort_${period}_${metricName}"
    }

    /**
     * Get the date prefix for the current period.
     */
    private fun datePrefix(category: LeaderboardCategory): String = when (category) {
        LeaderboardCategory.DAY -> getTodayDate()
        LeaderboardCategory.WEEK -> getWeekStartDate()
        LeaderboardCategory.MONTH -> getMonthStartDate()
        LeaderboardCategory.ALL_TIME -> error("ALL_TIME does not use date prefix")
    }

    /**
     * Parse Firebase snapshot entries into LeaderboardEntry list.
     * Extracts metricValue from composite keys (period) or numeric fields (ALL_TIME).
     */
    private fun parseEntries(
        snapshot: DataSnapshot,
        currentUid: String?,
        category: LeaderboardCategory,
        metric: LeaderboardMetric
    ): List<LeaderboardEntry> {
        return snapshot.children.mapNotNull { child ->
            val uid = child.key ?: return@mapNotNull null
            val displayName = child.child("displayName").getValue(String::class.java)
                ?: return@mapNotNull null

            val totalPoints = child.child("totalPoints").getValue(Int::class.java) ?: 0
            val totalAyahs = child.child("totalAyahs").getValue(Int::class.java)
                ?: child.child("totalAyahsCompleted").getValue(Int::class.java) ?: 0
            val totalWords = child.child("totalWords").getValue(Int::class.java) ?: 0
            val totalLetters = child.child("totalLetters").getValue(Int::class.java) ?: 0
            val currentStreak = child.child("currentStreak").getValue(Int::class.java) ?: 0
            val level = child.child("level").getValue(Int::class.java)
                ?: PointsResult.levelFromPoints(totalPoints)
            val countryCode = child.child("countryCode").getValue(String::class.java)
            val lastUpdated = child.child("lastUpdated").getValue(Long::class.java) ?: 0L

            // Extract the metric value for sorting/display
            val metricValue = if (category == LeaderboardCategory.ALL_TIME) {
                when (metric) {
                    LeaderboardMetric.WORDS -> totalWords
                    LeaderboardMetric.AYAHS -> totalAyahs
                    LeaderboardMetric.POINTS -> totalPoints
                    LeaderboardMetric.LETTERS -> totalLetters
                }
            } else {
                // Extract from composite key: "2026-03-12_00001500" -> 1500
                val sortKey = child.child(compositeField(category, metric))
                    .getValue(String::class.java)
                extractValueFromCompositeKey(sortKey)
            }

            // Skip entries with zero metric value
            if (metricValue <= 0) return@mapNotNull null

            LeaderboardEntry(
                uid = uid,
                displayName = displayName,
                totalPoints = totalPoints,
                totalAyahs = totalAyahs,
                totalWords = totalWords,
                totalLetters = totalLetters,
                level = level,
                tier = tierForLevel(level),
                currentStreak = currentStreak,
                countryCode = countryCode,
                lastUpdated = lastUpdated,
                isCurrentUser = uid == currentUid,
                metricValue = metricValue
            )
        }
    }

    /**
     * Extract the numeric value from a composite sort key.
     * "2026-03-12_00001500" -> 1500
     */
    private fun extractValueFromCompositeKey(key: String?): Int {
        if (key == null) return 0
        val underscoreIndex = key.lastIndexOf('_')
        if (underscoreIndex < 0 || underscoreIndex >= key.length - 1) return 0
        return key.substring(underscoreIndex + 1).toIntOrNull() ?: 0
    }

    /**
     * Fetch the current user's leaderboard entry if they're not in the top results.
     * Returns with rank = 0 (displayed as "#100+" in UI).
     */
    private suspend fun fetchCurrentUserEntry(
        uid: String,
        category: LeaderboardCategory,
        metric: LeaderboardMetric
    ): LeaderboardEntry? {
        val result = firebaseDb.getLeaderboardEntry(uid)
        val snapshot = result.getOrNull() ?: return null
        if (!snapshot.exists()) return null

        val displayName = snapshot.child("displayName").getValue(String::class.java) ?: return null
        val totalPoints = snapshot.child("totalPoints").getValue(Int::class.java) ?: 0
        val totalAyahs = snapshot.child("totalAyahs").getValue(Int::class.java)
            ?: snapshot.child("totalAyahsCompleted").getValue(Int::class.java) ?: 0
        val totalWords = snapshot.child("totalWords").getValue(Int::class.java) ?: 0
        val totalLetters = snapshot.child("totalLetters").getValue(Int::class.java) ?: 0
        val level = snapshot.child("level").getValue(Int::class.java)
            ?: PointsResult.levelFromPoints(totalPoints)

        val metricValue = if (category == LeaderboardCategory.ALL_TIME) {
            when (metric) {
                LeaderboardMetric.WORDS -> totalWords
                LeaderboardMetric.AYAHS -> totalAyahs
                LeaderboardMetric.POINTS -> totalPoints
                LeaderboardMetric.LETTERS -> totalLetters
            }
        } else {
            val sortKey = snapshot.child(compositeField(category, metric))
                .getValue(String::class.java)
            extractValueFromCompositeKey(sortKey)
        }

        return LeaderboardEntry(
            uid = uid,
            displayName = displayName,
            totalPoints = totalPoints,
            totalAyahs = totalAyahs,
            totalWords = totalWords,
            totalLetters = totalLetters,
            level = level,
            tier = tierForLevel(level),
            currentStreak = snapshot.child("currentStreak").getValue(Int::class.java) ?: 0,
            countryCode = snapshot.child("countryCode").getValue(String::class.java),
            lastUpdated = snapshot.child("lastUpdated").getValue(Long::class.java) ?: 0L,
            isCurrentUser = true,
            metricValue = metricValue,
            rank = 0  // Unknown rank — UI displays as "#100+"
        )
    }

    private fun tierForLevel(level: Int): LevelTier {
        return LevelTier.entries
            .sortedByDescending { it.minLevel }
            .first { level >= it.minLevel }
    }

    private fun getTodayDate(): String {
        return dateFormat.format(java.util.Date())
    }

    private fun getWeekStartDate(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
        }
        return dateFormat.format(cal.time)
    }

    private fun getMonthStartDate(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return dateFormat.format(cal.time)
    }
}
