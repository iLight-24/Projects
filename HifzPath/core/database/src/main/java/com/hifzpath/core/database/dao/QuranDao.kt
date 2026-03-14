package com.hifzpath.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hifzpath.core.database.entity.AyahEntity
import com.hifzpath.core.database.entity.SurahEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuranDao {

    // ── Ayah queries ──

    @Query("SELECT * FROM ayahs WHERE surahNumber = :surahNumber ORDER BY ayahNumber")
    fun getAyahsBySurah(surahNumber: Int): Flow<List<AyahEntity>>

    @Query("SELECT * FROM ayahs WHERE surahNumber = :surahNumber ORDER BY ayahNumber")
    suspend fun getAyahsBySurahSync(surahNumber: Int): List<AyahEntity>

    @Query("SELECT * FROM ayahs WHERE surahNumber = :surahNumber AND ayahNumber = :ayahNumber")
    suspend fun getAyah(surahNumber: Int, ayahNumber: Int): AyahEntity?

    @Query("SELECT * FROM ayahs WHERE surahNumber = :surahNumber AND ayahNumber BETWEEN :startAyah AND :endAyah ORDER BY ayahNumber")
    suspend fun getAyahRange(surahNumber: Int, startAyah: Int, endAyah: Int): List<AyahEntity>

    @Query("SELECT COUNT(*) FROM ayahs")
    suspend fun getAyahCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAyahs(ayahs: List<AyahEntity>)

    // ── Surah queries ──

    @Query("SELECT * FROM surahs ORDER BY number")
    fun getAllSurahs(): Flow<List<SurahEntity>>

    @Query("SELECT * FROM surahs ORDER BY number")
    suspend fun getAllSurahsSync(): List<SurahEntity>

    @Query("SELECT * FROM surahs WHERE number = :surahNumber")
    suspend fun getSurah(surahNumber: Int): SurahEntity?

    @Query("SELECT totalAyahs FROM surahs WHERE number = :surahNumber")
    suspend fun getSurahAyahCount(surahNumber: Int): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSurahs(surahs: List<SurahEntity>)

    // ── Search ──

    @Query("SELECT * FROM ayahs WHERE text LIKE '%' || :query || '%' LIMIT :limit")
    suspend fun searchAyahs(query: String, limit: Int = 50): List<AyahEntity>
}
