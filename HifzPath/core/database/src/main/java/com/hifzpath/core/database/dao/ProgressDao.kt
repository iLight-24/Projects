package com.hifzpath.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hifzpath.core.database.entity.AyahProgressEntity
import com.hifzpath.core.database.entity.SurahProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {

    // ── Ayah Progress ──

    @Query("SELECT * FROM ayah_progress WHERE surahNumber = :surahNumber AND ayahNumber = :ayahNumber")
    suspend fun getAyahProgress(surahNumber: Int, ayahNumber: Int): AyahProgressEntity?

    @Query("SELECT * FROM ayah_progress WHERE surahNumber = :surahNumber ORDER BY ayahNumber")
    fun getAyahProgressBySurah(surahNumber: Int): Flow<List<AyahProgressEntity>>

    @Query("SELECT * FROM ayah_progress WHERE surahNumber = :surahNumber ORDER BY ayahNumber")
    suspend fun getAyahProgressBySurahSync(surahNumber: Int): List<AyahProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAyahProgress(progress: AyahProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAyahProgressBatch(progressList: List<AyahProgressEntity>)

    @Query("SELECT COUNT(*) FROM ayah_progress WHERE completionCount > 0")
    suspend fun getTotalCompletedAyahs(): Int

    // ── Surah Progress ──

    @Query("SELECT * FROM surah_progress WHERE surahNumber = :surahNumber")
    suspend fun getSurahProgress(surahNumber: Int): SurahProgressEntity?

    @Query("SELECT * FROM surah_progress WHERE surahNumber = :surahNumber")
    fun observeSurahProgress(surahNumber: Int): Flow<SurahProgressEntity?>

    @Query("SELECT * FROM surah_progress ORDER BY surahNumber")
    fun getAllSurahProgress(): Flow<List<SurahProgressEntity>>

    @Query("SELECT * FROM surah_progress ORDER BY surahNumber")
    suspend fun getAllSurahProgressSync(): List<SurahProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSurahProgress(progress: SurahProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSurahProgressBatch(progressList: List<SurahProgressEntity>)

    @Query("SELECT COUNT(*) FROM surah_progress WHERE completedAyahs = totalAyahs")
    suspend fun getCompletedSurahCount(): Int

    @Query("SELECT SUM(khatmCount) FROM surah_progress")
    suspend fun getTotalKhatmCount(): Int?

    /**
     * Mark a specific ayah as complete in the binary versesCompleted string.
     * This is done in Kotlin code rather than SQL for clarity.
     */
    @Update
    suspend fun updateSurahProgress(progress: SurahProgressEntity)

    // ── Clear all user data ──

    @Query("DELETE FROM ayah_progress")
    suspend fun deleteAllAyahProgress()

    @Query("DELETE FROM surah_progress")
    suspend fun deleteAllSurahProgress()
}
