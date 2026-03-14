package com.hifzpath.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity for a Quran ayah.
 * Pre-populated from quran.json asset at first launch.
 */
@Entity(tableName = "ayahs")
data class AyahEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val surahNumber: Int,
    val ayahNumber: Int,
    val text: String
)

/**
 * Room entity for surah metadata.
 * Pre-populated with all 114 surah details.
 */
@Entity(tableName = "surahs")
data class SurahEntity(
    @PrimaryKey
    val number: Int,
    val nameArabic: String,
    val nameEnglish: String,
    val englishTranslation: String,
    val totalAyahs: Int,
    val revelationType: String, // "Meccan" or "Medinan"
    val difficultyMultiplier: Float = 1.0f
)

/**
 * Room entity for tracking ayah completion progress.
 */
@Entity(
    tableName = "ayah_progress",
    primaryKeys = ["surahNumber", "ayahNumber"]
)
data class AyahProgressEntity(
    val surahNumber: Int,
    val ayahNumber: Int,
    val completionCount: Int = 0,
    val bestAccuracy: Float = 0f,
    val lastCompletedAt: Long = 0L,
    val totalMistakes: Int = 0,
    val averageTimeMs: Long = 0L,
    val hintsUsed: Boolean = false,
    val memorized: Boolean = false       // Completed in HIDDEN mode
)

/**
 * Room entity for surah progress tracking.
 * Uses binary string for verse completion (matches web app).
 */
@Entity(tableName = "surah_progress")
data class SurahProgressEntity(
    @PrimaryKey
    val surahNumber: Int,
    val versesCompleted: String, // Binary: "1100110..."
    val totalAyahs: Int,
    val completedAyahs: Int,
    val lastActivityAt: Long = 0L,
    val khatmCount: Int = 0,
    val memorizedVerses: String = "",    // Binary: "1100110..." for memorization
    val memorizedAyahs: Int = 0,
    val memorizedKhatmCount: Int = 0,
    val totalRecitations: Int = 0,       // Cumulative, never resets on khatm
    val lastVerseRecited: Int = 0
)

/**
 * Room entity for quiz history.
 */
@Entity(tableName = "quiz_history")
data class QuizHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long,
    val score: Int,
    val totalQuestions: Int,
    val correctAnswers: Int,
    val difficulty: String,
    val timeSpentMs: Long
)

/**
 * Room entity for daily activity tracking.
 */
@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    @PrimaryKey
    val date: String, // "YYYY-MM-DD"
    val ayahsCompleted: Int = 0,
    val wordsRecited: Int = 0,
    val correctWords: Int = 0,
    val wrongWords: Int = 0,
    val timeSpentMs: Long = 0L,
    val pointsEarned: Int = 0,
    val quizzesTaken: Int = 0,
    val azkarCompleted: Int = 0,
    val challengesCompleted: Int = 0,
    val sessionsCount: Int = 0,
    val syncedToFirebase: Boolean = false
)

/**
 * Room entity for activity log events.
 */
@Entity(tableName = "activity_log")
data class ActivityLogEntity(
    @PrimaryKey
    val id: String,
    val eventType: String, // ActivityEventType.code
    val timestamp: Long,
    val dataJson: String = "{}", // Serialized Map<String, Any?>
    val sessionId: String? = null,
    val syncedToFirebase: Boolean = false
)
