package com.hifzpath.core.model

/**
 * Represents a leaderboard entry with all data from Firebase.
 * Supports the 4×3 matrix: Day/Week/Month/AllTime × Words/Ayahs/Points.
 */
data class LeaderboardEntry(
    val uid: String,
    val displayName: String,
    val photoUrl: String? = null,
    val totalPoints: Int = 0,
    val totalAyahs: Int = 0,
    val totalWords: Int = 0,
    val totalLetters: Int = 0,
    val level: Int = 1,
    val tier: LevelTier = LevelTier.BRONZE,
    val rank: Int = 0,
    val currentStreak: Int = 0,
    val countryCode: String? = null,
    val lastUpdated: Long = 0L,
    val isCurrentUser: Boolean = false,
    /**
     * The metric value extracted from the composite sort key during query parsing.
     * For ALL_TIME queries this comes directly from totalWords/totalAyahs/totalPoints.
     * For period queries (DAY/WEEK/MONTH) this is extracted from the sort_* key.
     */
    val metricValue: Int = 0
) {
    /** Value for display — uses the pre-extracted metricValue from query parsing. */
    fun displayValue(): Int = metricValue
}

/**
 * Time-based leaderboard tabs: Day / Week / Month / All Time.
 */
enum class LeaderboardCategory(val label: String, val icon: String) {
    DAY("Today", "📅"),
    WEEK("This Week", "🔥"),
    MONTH("This Month", "📆"),
    ALL_TIME("All Time", "🏆")
}

/**
 * Metric sub-selector: Words / Ayahs / Points / Letters.
 */
enum class LeaderboardMetric(val label: String, val icon: String) {
    WORDS("Words", "📝"),
    AYAHS("Ayahs", "📖"),
    POINTS("Points", "✨"),
    LETTERS("Letters", "🔤")
}

/**
 * Ranking result when querying the leaderboard.
 */
data class RankingResult(
    val entries: List<LeaderboardEntry>,
    val currentUserEntry: LeaderboardEntry?,
    val totalUsers: Int,
    val lastUpdated: Long
)
