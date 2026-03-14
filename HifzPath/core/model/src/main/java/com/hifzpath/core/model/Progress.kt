package com.hifzpath.core.model

/**
 * Progress tracking for a single ayah.
 */
data class AyahProgress(
    val surahNumber: Int,
    val ayahNumber: Int,
    /** Number of times this ayah has been completed */
    val completionCount: Int = 0,
    /** Best accuracy achieved (0.0 to 1.0) */
    val bestAccuracy: Float = 0f,
    /** Last completion timestamp */
    val lastCompletedAt: Long = 0L,
    /** Total number of mistakes across all attempts */
    val totalMistakes: Int = 0,
    /** Average time to complete in milliseconds */
    val averageTimeMs: Long = 0L,
    /** Whether any hints were used */
    val hintsUsed: Boolean = false,
    /** Whether this ayah has been completed in HIDDEN mode (memorized) */
    val memorized: Boolean = false
)

/**
 * Progress tracking for a full surah.
 * Maps to the web app's surah progress system with binary verse completion string.
 */
data class SurahProgress(
    val surahNumber: Int,
    /** Binary string where each char represents an ayah: '1'=complete, '0'=incomplete */
    val versesCompleted: String,
    /** Total number of ayahs in this surah */
    val totalAyahs: Int,
    /** Number of completed ayahs */
    val completedAyahs: Int,
    /** Completion percentage (0.0 to 1.0) */
    val completionPercentage: Float,
    /** Whether the entire surah is complete */
    val isComplete: Boolean,
    /** Last activity timestamp */
    val lastActivityAt: Long = 0L,
    /** Number of khatm (full completions) */
    val khatmCount: Int = 0,
    /** Binary string for memorization: '1'=memorized, '0'=not */
    val memorizedVerses: String = "",
    /** Number of memorized ayahs */
    val memorizedAyahs: Int = 0,
    /** Memorization completion percentage (0.0 to 1.0) */
    val memorizedPercentage: Float = 0f,
    /** Number of memorization khatm (full memorization completions) */
    val memorizedKhatmCount: Int = 0,
    /** Cumulative total recitations across all khatms */
    val totalRecitations: Int = 0,
    /** Last verse number the user recited */
    val lastVerseRecited: Int = 0
) {
    companion object {
        fun empty(surahNumber: Int, totalAyahs: Int) = SurahProgress(
            surahNumber = surahNumber,
            versesCompleted = "0".repeat(totalAyahs),
            totalAyahs = totalAyahs,
            completedAyahs = 0,
            completionPercentage = 0f,
            isComplete = false,
            memorizedVerses = "0".repeat(totalAyahs)
        )
    }
}

/**
 * Compact surah entry used in progress lists/overviews.
 */
data class CompactSurahEntry(
    val surahNumber: Int,
    val surahName: String,
    val totalAyahs: Int,
    val completedAyahs: Int,
    val completionPercentage: Float,
    val isComplete: Boolean
)

/**
 * Session statistics for the current recitation session.
 */
data class SessionStats(
    val sessionId: String,
    val startTime: Long,
    val endTime: Long? = null,
    val totalWords: Int = 0,
    val correctWords: Int = 0,
    val totalLetters: Int = 0,
    val wrongWords: Int = 0,
    val missedWords: Int = 0,
    val revealedWords: Int = 0,
    val hintsUsed: Int = 0,
    val ayahsCompleted: Int = 0,
    val surahNumber: Int = 0,
    val pointsEarned: Int = 0,
    val mistakes: List<Mistake> = emptyList()
) {
    val accuracy: Float
        get() = if (totalWords > 0) correctWords.toFloat() / totalWords else 0f

    val durationMs: Long
        get() = (endTime ?: System.currentTimeMillis()) - startTime
}

/**
 * Daily activity summary for Firebase sync.
 */
data class DailyActivity(
    val date: String, // "YYYY-MM-DD"
    val ayahsCompleted: Int = 0,
    val wordsRecited: Int = 0,
    val lettersRecited: Int = 0,
    val correctWords: Int = 0,
    val wrongWords: Int = 0,
    val timeSpentMs: Long = 0L,
    val pointsEarned: Int = 0,
    val quizzesTaken: Int = 0,
    val azkarCompleted: Int = 0,
    val challengesCompleted: Int = 0,
    val sessionsCount: Int = 0
)

/**
 * Streak tracking data.
 */
data class StreakData(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveDate: String? = null, // "YYYY-MM-DD"
    val streakFreezes: Int = 0,
    val totalActiveDays: Int = 0
)
