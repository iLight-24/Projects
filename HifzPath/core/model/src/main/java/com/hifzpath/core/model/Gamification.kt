package com.hifzpath.core.model

/**
 * Result of points calculation for a completed ayah.
 * Maps to the gamification engine's points system.
 */
data class PointsResult(
    val basePoints: Int,
    val accuracyBonus: Int,
    val streakBonus: Int,
    val difficultyMultiplier: Float,
    val modeBonus: Int,
    val totalPoints: Int,
    val newTotalPoints: Int,
    val levelBefore: Int,
    val levelAfter: Int,
    val didLevelUp: Boolean
) {
    companion object {
        /**
         * Calculate level from total points.
         * Formula matches web: floor(sqrt(xp / 100)) + 1
         */
        fun levelFromPoints(points: Int): Int {
            if (points <= 0) return 1
            return kotlin.math.floor(kotlin.math.sqrt(points.toDouble() / 100.0)).toInt() + 1
        }

        /**
         * XP needed to reach a specific level.
         * Inverse of levelFromPoints: xp = (level - 1)^2 * 100
         */
        fun pointsForLevel(level: Int): Int = (level - 1) * (level - 1) * 100

        /**
         * Calculate progress within current level (0.0 to 1.0).
         */
        fun levelProgress(points: Int): Float {
            val level = levelFromPoints(points)
            val xpForCurrent = pointsForLevel(level)
            val xpForNext = pointsForLevel(level + 1)
            val range = xpForNext - xpForCurrent
            if (range <= 0) return 1f
            return ((points - xpForCurrent).toFloat() / range).coerceIn(0f, 1f)
        }
    }
}

/**
 * Configuration for anti-cheat validation.
 */
data class AntiCheatConfig(
    /** Minimum milliseconds between ayah completions */
    val minTimeBetweenAyahs: Long = 3000L,
    /** Minimum words per minute that would be suspicious */
    val suspiciousWpm: Int = 300,
    /** Maximum allowed perfect accuracy streak before flagging */
    val maxPerfectStreak: Int = 50,
    /** Whether to enable anti-cheat checks */
    val enabled: Boolean = true
)

/**
 * Risk assessment result from anti-cheat.
 */
data class RiskAssessment(
    val riskLevel: RiskLevel,
    val flags: List<String>,
    val shouldAwardPoints: Boolean
)

enum class RiskLevel {
    LOW, MEDIUM, HIGH, CRITICAL
}

/**
 * Represents a gamification challenge.
 */
data class Challenge(
    val id: String,
    val type: ChallengeType,
    val title: String,
    val description: String,
    val targetValue: Int,
    val currentValue: Int = 0,
    val pointsReward: Int,
    val isCompleted: Boolean = false,
    val expiresAt: Long? = null
)

/**
 * Weekly objective tracking.
 */
data class WeeklyObjective(
    val id: String,
    val title: String,
    val description: String,
    val targetValue: Int,
    val currentValue: Int = 0,
    val isCompleted: Boolean = false,
    val weekStart: String, // "YYYY-MM-DD"
    val weekEnd: String
)

/**
 * Milestone tier definition.
 */
data class MilestoneTier(
    val id: String,
    val name: String,
    val description: String,
    val requiredValue: Int,
    val category: String, // "ayahs", "surahs", "points", "streak", etc.
    val isUnlocked: Boolean = false,
    val unlockedAt: Long? = null
)

/**
 * Achievement definition.
 */
data class Achievement(
    val id: String,
    val name: String,
    val description: String,
    val icon: String,
    val isUnlocked: Boolean = false,
    val unlockedAt: Long? = null,
    val progress: Float = 0f // 0.0 to 1.0
)

/**
 * Summary of all achievements for a user.
 */
data class AchievementsSummary(
    val total: Int,
    val unlocked: Int,
    val achievements: List<Achievement>
)

/**
 * Unified state for the top bar, shared across all screens.
 * Aggregated by TopBarStateProvider from PointsManager, StreakManager, etc.
 */
data class TopBarState(
    val totalPoints: Long = 0L,
    val currentStreak: Int = 0,
    val streakMultiplier: Double = 1.0,
    val userRank: UserRank = UserRank.SEEDLING,
    val currentLevel: Int = 1,
    val xpInLevel: Int = 0,
    val xpForNextLevel: Int = 100,
    val dailyAyahsCompleted: Int = 0,
    val dailyAyahsGoal: Int = 10,
    val profileInitial: String = "?",
    val lastPointsEarned: Int = 0
) {
    val levelProgress: Float
        get() = if (xpForNextLevel > 0) (xpInLevel.toFloat() / xpForNextLevel).coerceIn(0f, 1f) else 0f
    val dailyProgress: Float
        get() = if (dailyAyahsGoal > 0) (dailyAyahsCompleted.toFloat() / dailyAyahsGoal).coerceIn(0f, 1f) else 0f
    val isDailyGoalMet: Boolean
        get() = dailyAyahsCompleted >= dailyAyahsGoal
}
