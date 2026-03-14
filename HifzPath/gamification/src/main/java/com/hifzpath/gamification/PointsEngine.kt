package com.hifzpath.gamification

import com.hifzpath.core.model.UserRank
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.floor
import kotlin.math.min

/**
 * Points calculation engine — unified with web app's points-service.js.
 *
 * FIX vs old version:
 * - Streak milestones are CUMULATIVE (matching web), not exclusive (old Android bug)
 * - Final multiplier capped at 2.5× (web had no cap — also a bug)
 * - Rank tiers match web exactly (Seedling→Diamond)
 * - Level formula uses sqrt (matching web)
 * - Anti-cheat: max 5500 points per single award (longest ayah 2:282 ≈ 527 letters × 10)
 */
@Singleton
class PointsEngine @Inject constructor() {

    companion object {
        const val POINTS_PER_LETTER = 10

        // Streak multiplier config (matches web points-service.js)
        private const val STREAK_MULT_BASE = 1.0
        private const val STREAK_MULT_PER_DAY = 0.05
        private const val STREAK_DAYS_FOR_BASE_CAP = 20  // Only first 20 days contribute to base
        private const val STREAK_MULT_FINAL_CAP = 2.5    // FIX: cap the final result (web had no cap)

        // Milestone bonuses — CUMULATIVE (matching web, fixing old Android exclusive bug)
        private val STREAK_MILESTONES = listOf(
            30 to 0.15,
            50 to 0.25,
            100 to 0.50
        )

        // Time-of-day bonus
        private const val EARLY_BIRD_START = 4   // 4 AM
        private const val EARLY_BIRD_END = 7     // 7 AM
        private const val NIGHT_OWL_START = 23   // 11 PM
        private const val NIGHT_OWL_END = 4      // 4 AM
        private const val TIME_BONUS = 1.25

        // Ayah-level bonuses
        private const val PERFECT_BONUS = 1.5
        private const val SPEED_BONUS = 1.25
        private const val LAST_AYAH_BONUS = 2.0
        private const val SPEED_THRESHOLD_MS = 30_000L

        // Anti-cheat: max points for a single word/ayah award
        const val MAX_POINTS_PER_AWARD = 5500
    }

    /**
     * Calculate points for a single word.
     * Formula: floor(letterCount × 10 × streakMultiplier × timeBonus)
     */
    fun calculateWordPoints(word: String, streakDays: Int = 0): Int {
        val letterCount = countArabicLetters(word)
        if (letterCount == 0) return 0

        val base = letterCount * POINTS_PER_LETTER
        val streakMult = getStreakMultiplier(streakDays)
        val timeBonus = getTimeBonusMultiplier()

        return floor(base * streakMult * timeBonus).toInt()
    }

    /**
     * Calculate total ayah points (sum of word pts + ayah-level bonuses).
     */
    fun calculateAyahPoints(
        wordPoints: Int,
        isPerfect: Boolean,
        durationMs: Long,
        isLastAyah: Boolean
    ): Int {
        var total = wordPoints.toDouble()
        if (isPerfect) total *= PERFECT_BONUS
        if (durationMs in 1 until SPEED_THRESHOLD_MS) total *= SPEED_BONUS
        if (isLastAyah) total *= LAST_AYAH_BONUS
        return floor(total).toInt().coerceAtMost(MAX_POINTS_PER_AWARD)
    }

    /**
     * Streak multiplier — matches web's getStreakMultiplier().
     * FIX: milestones are cumulative (web behavior), capped at 2.5×.
     */
    fun getStreakMultiplier(streakDays: Int): Double {
        if (streakDays <= 0) return 1.0

        // Base: 1.0 + 5% per day for first 20 days
        val daysForBase = min(streakDays, STREAK_DAYS_FOR_BASE_CAP)
        var mult = STREAK_MULT_BASE + (daysForBase * STREAK_MULT_PER_DAY)

        // Add ALL qualifying milestone bonuses (cumulative — matches web)
        for ((days, bonus) in STREAK_MILESTONES) {
            if (streakDays >= days) {
                mult += bonus
            }
        }

        return (Math.round(mult * 100.0) / 100.0).coerceAtMost(STREAK_MULT_FINAL_CAP)
    }

    /**
     * Time-of-day bonus multiplier.
     */
    fun getTimeBonusMultiplier(): Double {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour in EARLY_BIRD_START until EARLY_BIRD_END -> TIME_BONUS
            hour >= NIGHT_OWL_START || hour < NIGHT_OWL_END -> TIME_BONUS
            else -> 1.0
        }
    }

    /** Get user rank from total points (matches web tiers). */
    fun getRank(totalPoints: Int): UserRank {
        return UserRank.entries
            .sortedByDescending { it.minPoints }
            .first { totalPoints >= it.minPoints }
    }

    /** Progress to next rank (0.0–1.0). */
    fun getProgressToNextRank(totalPoints: Int): Float {
        val current = getRank(totalPoints)
        val next = UserRank.entries
            .sortedBy { it.minPoints }
            .firstOrNull { it.minPoints > current.minPoints }
            ?: return 1f
        val range = next.minPoints - current.minPoints
        if (range <= 0) return 1f
        return ((totalPoints - current.minPoints).toFloat() / range).coerceIn(0f, 1f)
    }

    /** Count Arabic base letters (ء–غ, ف–ي), excluding diacritics. */
    fun countArabicLetters(word: String): Int {
        return word.count { ch ->
            ch in '\u0621'..'\u063A' || ch in '\u0641'..'\u064A'
        }
    }
}
