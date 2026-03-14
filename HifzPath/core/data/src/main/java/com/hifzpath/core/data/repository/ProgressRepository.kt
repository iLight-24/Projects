package com.hifzpath.core.data.repository

import com.hifzpath.core.model.AyahProgress
import com.hifzpath.core.model.CompactSurahEntry
import com.hifzpath.core.model.DailyActivity
import com.hifzpath.core.model.SessionStats
import com.hifzpath.core.model.StreakData
import com.hifzpath.core.model.SurahProgress
import kotlinx.coroutines.flow.Flow

/**
 * Repository for recitation progress tracking.
 * Sources: Room (local) + Firebase RTDB (remote sync).
 */
interface ProgressRepository {

    /** Observe progress for a specific surah. */
    fun observeSurahProgress(surahNumber: Int): Flow<SurahProgress?>

    /** Get progress for all surahs. */
    fun getAllSurahProgress(): Flow<List<SurahProgress>>

    /** Get all surah progress synchronously. */
    suspend fun getAllSurahProgressSync(): List<SurahProgress>

    /** Get compact surah entries for the progress overview. */
    suspend fun getCompactSurahEntries(): List<CompactSurahEntry>

    /** Mark an ayah as completed. Updates both Room and Firebase. */
    suspend fun markAyahCompleted(
        surahNumber: Int,
        ayahNumber: Int,
        accuracy: Float,
        timeMs: Long,
        mistakes: Int,
        hintsUsed: Boolean,
        hiddenWordRatio: Float = 0f
    )

    /** Get ayah-level progress for a surah. */
    suspend fun getAyahProgress(surahNumber: Int, ayahNumber: Int): AyahProgress?

    /** Observe all ayah progress for a specific surah (for detail screen). */
    fun observeAyahProgressBySurah(surahNumber: Int): Flow<List<AyahProgress>>

    /** Get total number of completed ayahs. */
    suspend fun getTotalCompletedAyahs(): Int

    /** Get number of completed surahs. */
    suspend fun getCompletedSurahCount(): Int

    /** Get streak data. */
    suspend fun getStreakData(): StreakData

    /** Update streak (called on daily activity). */
    suspend fun updateStreak()

    /** Record daily activity. */
    suspend fun recordDailyActivity(activity: DailyActivity)

    /** Get recent daily activity. */
    suspend fun getRecentActivity(days: Int = 30): List<DailyActivity>

    /** Sync local progress to Firebase. */
    suspend fun syncToFirebase()

    /** Pull progress from Firebase (e.g., after sign-in). */
    suspend fun syncFromFirebase()

    /** Save session stats. */
    suspend fun saveSessionStats(stats: SessionStats)

    /**
     * Reset progress data for a single surah.
     * Updates both local Room DB and Firebase RTDB.
     * Does NOT affect leaderboard stats (points, streaks, badges).
     *
     * @param surahNumber The surah to reset
     * @param resetRecitation Clear recitation progress (versesCompleted, completedAyahs, totalRecitations)
     * @param resetMemorization Clear memorization progress (memorizedVerses, memorizedAyahs)
     */
    suspend fun resetSurahProgress(
        surahNumber: Int,
        resetRecitation: Boolean,
        resetMemorization: Boolean
    )
}
