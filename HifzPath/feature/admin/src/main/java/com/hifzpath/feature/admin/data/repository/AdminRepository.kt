package com.hifzpath.feature.admin.data.repository

import com.hifzpath.feature.admin.data.model.*
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for admin dashboard data operations.
 * All read operations are restricted server-side to the admin UID.
 */
interface AdminRepository {

    /** Observe global stats (counter + total points distributed). */
    fun observeGlobalStats(): Flow<AdminGlobalStats>

    /** Get a paginated list of users sorted by the given field. */
    suspend fun getUsers(
        orderBy: String = "stats/totalPoints",
        limit: Int = 50,
        startAfterValue: Any? = null
    ): Result<List<AdminUserSummary>>

    /** Get the full profile of a specific user. */
    suspend fun getUserProfile(uid: String): Result<AdminUserProfile>

    /** Observe the live activity feed with a limit. */
    fun observeRecentActivity(limit: Int = 200): Flow<List<AdminLiveEvent>>

    /** Get security alerts from diagnostics/suspicious-points. */
    suspend fun getSecurityAlerts(limit: Int = 100): Result<List<AdminSecurityAlert>>

    /** Get high-priority alerts from diagnostics/high-priority-alerts. */
    suspend fun getHighPriorityAlerts(limit: Int = 50): Result<List<AdminSecurityAlert>>

    /** Get bug reports from diagnostics/bug-reports. */
    suspend fun getBugReports(limit: Int = 50): Result<List<AdminBugReport>>

    /** Mark a security alert as reviewed. */
    suspend fun markAlertReviewed(alertId: String): Result<Unit>

    /** Reset a user's points across all paths (users, leaderboard, publicLeaderboard). */
    suspend fun resetUserPoints(uid: String): Result<Unit>

    /** Get the top users this week from publicLeaderboard. */
    suspend fun getTopUsersThisWeek(limit: Int = 10): Result<List<AdminUserSummary>>
}
