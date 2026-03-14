package com.hifzpath.feature.admin.data.model

/**
 * Global statistics for the admin overview tab.
 */
data class AdminGlobalStats(
    val globalCounter: Long = 0L,
    val totalUsers: Int = 0,
    val totalPointsDistributed: Long = 0L
)

/**
 * Summary of a user for the admin Users list (lightweight).
 */
data class AdminUserSummary(
    val uid: String = "",
    val displayName: String = "",
    val totalPoints: Long = 0L,
    val totalAyahsCompleted: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastUpdated: Long = 0L
)

/**
 * Detailed user profile for the admin user detail view.
 */
data class AdminUserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val stats: AdminUserStats = AdminUserStats(),
    val quranProgress: AdminQuranProgress = AdminQuranProgress(),
    val recentSurahActivity: List<AdminSurahActivity> = emptyList(),
    val dailyActivity: List<AdminDailyActivity> = emptyList()
)

data class AdminUserStats(
    val totalPoints: Long = 0L,
    val lifetimePointsEarned: Long = 0L,
    val lifetimePointsSpent: Long = 0L,
    val totalAyahsCompleted: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val streakFreezes: Int = 0,
    val lastUpdated: Long = 0L
)

data class AdminQuranProgress(
    val totalVersesRecited: Int = 0,
    val totalSurahsStarted: Int = 0,
    val totalSurahsCompleted: Int = 0,
    val totalKhatms: Int = 0,
    val surahs: List<AdminSurahProgress> = emptyList()
)

data class AdminSurahProgress(
    val surahNumber: Int = 0,
    val status: String = "N", // N = Not started, P = In progress, C = Completed
    val progressPercent: Int = 0,
    val completionCount: Int = 0,
    val totalRecitations: Int = 0,
    val khatmCount: Int = 0
)

/**
 * A user's recent activity on a specific surah (from users/{uid}/progress/{surahNumber}).
 */
data class AdminSurahActivity(
    val surahNumber: Int = 0,
    val versesCompleted: String = "",
    val lastActivityAt: Long = 0L,
    val lastVerseRecited: Int = 0,
    val totalRecitations: Int = 0,
    val khatmCount: Int = 0
)

data class AdminDailyActivity(
    val date: String = "",
    val pointsEarned: Long = 0L,
    val wordsRecited: Int = 0
)

/**
 * A live activity event from the recentActivity path.
 */
data class AdminLiveEvent(
    val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val timestamp: Long = 0L,
    val eventType: String = "",
    val description: String = "",
    val points: Int = 0,
    val surahNumber: Int = 0,
    val ayahNumber: Int = 0
)

/**
 * A security alert from diagnostics/suspicious-points or high-priority-alerts.
 */
data class AdminSecurityAlert(
    val id: String = "",
    val userId: String = "",
    val timestamp: String = "",
    val timestampMs: Long = 0L,
    val severity: String = "",
    val riskScore: Int = 0,
    val attemptedPoints: Long = 0L,
    val maxAllowed: Long = 0L,
    val violation: String = "",
    val source: String = "",
    val reviewed: Boolean = false,
    val flags: List<String> = emptyList(),
    val deviceInfo: String = "",
    val browserInfo: String = "",
    val isHighPriority: Boolean = false
)

/**
 * A bug report from diagnostics/bug-reports.
 */
data class AdminBugReport(
    val id: String = "",
    val timestamp: Long = 0L,
    val type: String = "",
    val details: Map<String, Any?> = emptyMap()
)
