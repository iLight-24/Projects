package com.hifzpath.feature.admin.data.repository

import com.google.firebase.database.DataSnapshot
import com.hifzpath.core.network.FirebaseDbService
import com.hifzpath.core.network.FirebasePaths
import com.hifzpath.feature.admin.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminRepositoryImpl @Inject constructor(
    private val firebaseDb: FirebaseDbService
) : AdminRepository {

    companion object {
        private const val ADMIN_UID = "4O3vxnEhtcOeqQsXbbpzAfrl0W22"
    }

    // ═══════════════════════════════════════
    // Global Stats
    // ═══════════════════════════════════════

    override fun observeGlobalStats(): Flow<AdminGlobalStats> {
        val counterFlow = firebaseDb.observeValue(FirebasePaths.GLOBAL_COUNTER)
        val globalStatsFlow = firebaseDb.observeValue(FirebasePaths.GLOBAL_STATS)
        val usersFlow = firebaseDb.observeValue(FirebasePaths.USERS)

        return combine(counterFlow, globalStatsFlow, usersFlow) { counter, stats, users ->
            AdminGlobalStats(
                globalCounter = counter.getValue(Long::class.java) ?: 0L,
                totalUsers = users.childrenCount.toInt(),
                totalPointsDistributed = stats.child("totalPointsDistributed")
                    .getValue(Long::class.java) ?: 0L
            )
        }
    }

    // ═══════════════════════════════════════
    // Users
    // ═══════════════════════════════════════

    override suspend fun getUsers(
        orderBy: String,
        limit: Int,
        startAfterValue: Any?
    ): Result<List<AdminUserSummary>> {
        return try {
            val snapshot = firebaseDb.getValue(FirebasePaths.USERS).getOrThrow()
            val users = snapshot.children.mapNotNull { userSnap ->
                parseUserSummary(userSnap)
            }

            // Sort locally based on orderBy field
            val sorted = when (orderBy) {
                "stats/totalPoints" -> users.sortedByDescending { it.totalPoints }
                "stats/totalAyahsCompleted" -> users.sortedByDescending { it.totalAyahsCompleted }
                "stats/currentStreak" -> users.sortedByDescending { it.currentStreak }
                "stats/lastUpdated" -> users.sortedByDescending { it.lastUpdated }
                else -> users.sortedByDescending { it.totalPoints }
            }

            // Apply pagination
            val startIndex = if (startAfterValue != null) {
                val afterVal = startAfterValue as? Long ?: 0L
                sorted.indexOfFirst { it.totalPoints < afterVal }.coerceAtLeast(0)
            } else {
                0
            }

            Result.success(sorted.drop(startIndex).take(limit))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getUserProfile(uid: String): Result<AdminUserProfile> {
        return try {
            val userSnap = firebaseDb.getValue("${FirebasePaths.USERS}/$uid").getOrThrow()

            val statsSnap = userSnap.child("stats")
            val profileSnap = userSnap.child("profile")
            val progressSnap = userSnap.child("progress")
            val quranProgressSnap = userSnap.child("quranProgress")
            val dailyActivitySnap = userSnap.child("dailyActivity")

            val stats = AdminUserStats(
                totalPoints = statsSnap.child("totalPoints").getValue(Long::class.java) ?: 0L,
                lifetimePointsEarned = statsSnap.child("lifetimePointsEarned").getValue(Long::class.java) ?: 0L,
                lifetimePointsSpent = statsSnap.child("lifetimePointsSpent").getValue(Long::class.java) ?: 0L,
                totalAyahsCompleted = statsSnap.child("totalAyahsCompleted").getValue(Int::class.java) ?: 0,
                currentStreak = statsSnap.child("currentStreak").getValue(Int::class.java) ?: 0,
                longestStreak = statsSnap.child("longestStreak").getValue(Int::class.java) ?: 0,
                streakFreezes = statsSnap.child("streakFreezes").getValue(Int::class.java) ?: 0,
                lastUpdated = statsSnap.child("lastUpdated").getValue(Long::class.java) ?: 0L
            )

            val summarySnap = quranProgressSnap.child("summary")
            val quranSurahs = quranProgressSnap.child("surahs").children.mapNotNull { s ->
                val num = s.key?.toIntOrNull() ?: return@mapNotNull null
                AdminSurahProgress(
                    surahNumber = num,
                    status = s.child("s").getValue(String::class.java) ?: "N",
                    progressPercent = s.child("p").getValue(Int::class.java) ?: 0,
                    completionCount = s.child("c").getValue(Int::class.java) ?: 0,
                    totalRecitations = s.child("t").getValue(Int::class.java) ?: 0,
                    khatmCount = s.child("k").getValue(Int::class.java) ?: 0
                )
            }.sortedByDescending { it.progressPercent }

            val quranProgress = AdminQuranProgress(
                totalVersesRecited = summarySnap.child("totalVersesRecited").getValue(Int::class.java) ?: 0,
                totalSurahsStarted = summarySnap.child("totalSurahsStarted").getValue(Int::class.java) ?: 0,
                totalSurahsCompleted = summarySnap.child("totalSurahsCompleted").getValue(Int::class.java) ?: 0,
                totalKhatms = summarySnap.child("totalKhatms").getValue(Int::class.java) ?: 0,
                surahs = quranSurahs
            )

            val recentSurahs = progressSnap.children.mapNotNull { s ->
                val num = s.key?.toIntOrNull() ?: return@mapNotNull null
                AdminSurahActivity(
                    surahNumber = num,
                    versesCompleted = s.child("versesCompleted").getValue(String::class.java) ?: "",
                    lastActivityAt = s.child("lastActivityAt").getValue(Long::class.java) ?: 0L,
                    lastVerseRecited = s.child("lastVerseRecited").getValue(Int::class.java) ?: 0,
                    totalRecitations = s.child("totalRecitations").getValue(Int::class.java) ?: 0,
                    khatmCount = s.child("khatmCount").getValue(Int::class.java) ?: 0
                )
            }.sortedByDescending { it.lastActivityAt }

            val dailyActivities = dailyActivitySnap.children.mapNotNull { d ->
                val date = d.key ?: return@mapNotNull null
                AdminDailyActivity(
                    date = date,
                    pointsEarned = d.child("pointsEarned").getValue(Long::class.java) ?: 0L,
                    wordsRecited = d.child("wordsRecited").getValue(Int::class.java) ?: 0
                )
            }.sortedByDescending { it.date }.take(30) // Last 30 days

            Result.success(
                AdminUserProfile(
                    uid = uid,
                    displayName = profileSnap.child("displayName").getValue(String::class.java)
                        ?: statsSnap.child("displayName").getValue(String::class.java)
                        ?: "",
                    email = profileSnap.child("email").getValue(String::class.java) ?: "",
                    stats = stats,
                    quranProgress = quranProgress,
                    recentSurahActivity = recentSurahs,
                    dailyActivity = dailyActivities
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ═══════════════════════════════════════
    // Live Feed
    // ═══════════════════════════════════════

    override fun observeRecentActivity(limit: Int): Flow<List<AdminLiveEvent>> {
        return firebaseDb.observeValue(FirebasePaths.RECENT_ACTIVITY).map { snapshot ->
            snapshot.children.mapNotNull { eventSnap ->
                val id = eventSnap.key ?: return@mapNotNull null
                AdminLiveEvent(
                    id = id,
                    userId = eventSnap.child("userId").getValue(String::class.java) ?: "",
                    displayName = eventSnap.child("displayName").getValue(String::class.java) ?: "",
                    timestamp = eventSnap.child("timestamp").getValue(Long::class.java) ?: 0L,
                    eventType = eventSnap.child("type").getValue(String::class.java)
                        ?: eventSnap.child("event").getValue(String::class.java) ?: "",
                    description = eventSnap.child("description").getValue(String::class.java) ?: "",
                    points = eventSnap.child("points").getValue(Int::class.java) ?: 0,
                    surahNumber = eventSnap.child("surahNumber").getValue(Int::class.java) ?: 0,
                    ayahNumber = eventSnap.child("ayahNumber").getValue(Int::class.java) ?: 0
                )
            }.sortedByDescending { it.timestamp }.take(limit)
        }
    }

    // ═══════════════════════════════════════
    // Security Alerts
    // ═══════════════════════════════════════

    override suspend fun getSecurityAlerts(limit: Int): Result<List<AdminSecurityAlert>> {
        return try {
            val snapshot = firebaseDb.getValue("${FirebasePaths.DIAGNOSTICS}/suspicious-points").getOrThrow()
            val alerts = snapshot.children.mapNotNull { parseSecurityAlert(it, isHighPriority = false) }
                .sortedByDescending { it.timestampMs }
                .take(limit)
            Result.success(alerts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getHighPriorityAlerts(limit: Int): Result<List<AdminSecurityAlert>> {
        return try {
            val snapshot = firebaseDb.getValue("${FirebasePaths.DIAGNOSTICS}/high-priority-alerts").getOrThrow()
            val alerts = snapshot.children.mapNotNull { parseSecurityAlert(it, isHighPriority = true) }
                .sortedByDescending { it.timestampMs }
                .take(limit)
            Result.success(alerts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getBugReports(limit: Int): Result<List<AdminBugReport>> {
        return try {
            val snapshot = firebaseDb.getValue("${FirebasePaths.DIAGNOSTICS}/bug-reports").getOrThrow()
            val reports = snapshot.children.mapNotNull { snap ->
                val id = snap.key ?: return@mapNotNull null
                AdminBugReport(
                    id = id,
                    timestamp = snap.child("timestamp").getValue(Long::class.java) ?: 0L,
                    type = snap.child("type").getValue(String::class.java) ?: "",
                    details = snap.children.associate { it.key!! to it.value }
                )
            }.sortedByDescending { it.timestamp }.take(limit)
            Result.success(reports)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ═══════════════════════════════════════
    // Admin Actions
    // ═══════════════════════════════════════

    override suspend fun markAlertReviewed(alertId: String): Result<Unit> {
        return firebaseDb.updateChildren(
            "${FirebasePaths.DIAGNOSTICS}/suspicious-points/$alertId",
            mapOf(
                "reviewed" to true,
                "reviewedAt" to SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                    .apply { timeZone = TimeZone.getTimeZone("UTC") }
                    .format(Date()),
                "reviewedBy" to ADMIN_UID
            )
        )
    }

    override suspend fun resetUserPoints(uid: String): Result<Unit> {
        return try {
            val updates = mapOf<String, Any?>(
                "${FirebasePaths.USERS}/$uid/stats/totalPoints" to 0,
                "${FirebasePaths.LEADERBOARD}/$uid/totalPoints" to 0,
                "leaderboard/points/$uid/points" to 0
            )
            firebaseDb.multiPathUpdate(updates).getOrThrow()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTopUsersThisWeek(limit: Int): Result<List<AdminUserSummary>> {
        return try {
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
            val weekStart = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
            val startKey = "${weekStart}_00000000"
            val endKey = "${weekStart}_99999999"

            val snapshot = firebaseDb.getLeaderboardRange(
                orderBy = "sort_week_points",
                startAt = startKey,
                endAt = endKey,
                limit = limit
            ).getOrThrow()

            val users = snapshot.children.mapNotNull { snap ->
                val uid = snap.key ?: return@mapNotNull null
                AdminUserSummary(
                    uid = uid,
                    displayName = snap.child("displayName").getValue(String::class.java) ?: "",
                    totalPoints = snap.child("totalPoints").getValue(Long::class.java) ?: 0,
                    totalAyahsCompleted = snap.child("totalAyahs").getValue(Int::class.java) ?: 0,
                    currentStreak = snap.child("currentStreak").getValue(Int::class.java) ?: 0,
                    lastUpdated = snap.child("lastUpdated").getValue(Long::class.java) ?: 0
                )
            }.reversed() // limitToLast returns ascending, we want descending

            Result.success(users)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ═══════════════════════════════════════
    // Private Helpers
    // ═══════════════════════════════════════

    private fun parseUserSummary(snap: DataSnapshot): AdminUserSummary? {
        val uid = snap.key ?: return null
        val statsSnap = snap.child("stats")
        val profileSnap = snap.child("profile")
        return AdminUserSummary(
            uid = uid,
            displayName = profileSnap.child("displayName").getValue(String::class.java)
                ?: statsSnap.child("displayName").getValue(String::class.java)
                ?: "",
            totalPoints = statsSnap.child("totalPoints").getValue(Long::class.java) ?: 0L,
            totalAyahsCompleted = statsSnap.child("totalAyahsCompleted").getValue(Int::class.java) ?: 0,
            currentStreak = statsSnap.child("currentStreak").getValue(Int::class.java) ?: 0,
            longestStreak = statsSnap.child("longestStreak").getValue(Int::class.java) ?: 0,
            lastUpdated = statsSnap.child("lastUpdated").getValue(Long::class.java) ?: 0L
        )
    }

    private fun parseSecurityAlert(snap: DataSnapshot, isHighPriority: Boolean): AdminSecurityAlert? {
        val id = snap.key ?: return null
        val riskSnap = snap.child("risk")
        return AdminSecurityAlert(
            id = id,
            userId = snap.child("userId").getValue(String::class.java) ?: "",
            timestamp = snap.child("timestamp").getValue(String::class.java) ?: "",
            timestampMs = snap.child("timestampMs").getValue(Long::class.java) ?: 0L,
            severity = riskSnap.child("severity").getValue(String::class.java)
                ?: snap.child("severity").getValue(String::class.java) ?: "",
            riskScore = riskSnap.child("score").getValue(Int::class.java) ?: 0,
            attemptedPoints = snap.child("attemptedPoints").getValue(Long::class.java) ?: 0L,
            maxAllowed = snap.child("maxAllowed").getValue(Long::class.java) ?: 0L,
            violation = snap.child("violation").getValue(String::class.java) ?: "",
            source = snap.child("source").getValue(String::class.java) ?: "",
            reviewed = snap.child("reviewed").getValue(Boolean::class.java) ?: false,
            flags = riskSnap.child("flags").children.mapNotNull { it.getValue(String::class.java) },
            deviceInfo = snap.child("device").children.joinToString(", ") { "${it.key}: ${it.value}" },
            browserInfo = snap.child("browser").children.joinToString(", ") { "${it.key}: ${it.value}" },
            isHighPriority = isHighPriority
        )
    }
}
