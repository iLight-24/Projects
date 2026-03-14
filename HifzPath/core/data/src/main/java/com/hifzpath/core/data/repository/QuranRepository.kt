package com.hifzpath.core.data.repository

import com.hifzpath.core.model.Ayah
import com.hifzpath.core.model.Surah
import com.hifzpath.core.model.SurahInfo
import com.hifzpath.core.model.VerseRange
import kotlinx.coroutines.flow.Flow

/**
 * Repository for Quran text data (surahs and ayahs).
 * Sources: Room database (pre-populated from quran.json).
 */
interface QuranRepository {

    /** Get all 114 surahs as metadata. */
    fun getAllSurahs(): Flow<List<SurahInfo>>

    /** Get all surahs synchronously. */
    suspend fun getAllSurahsSync(): List<SurahInfo>

    /** Get a specific surah's metadata. */
    suspend fun getSurah(surahNumber: Int): SurahInfo?

    /** Get all ayahs for a surah. */
    fun getAyahsBySurah(surahNumber: Int): Flow<List<Ayah>>

    /** Get all ayahs for a surah synchronously. */
    suspend fun getAyahsBySurahSync(surahNumber: Int): List<Ayah>

    /** Get a specific ayah. */
    suspend fun getAyah(surahNumber: Int, ayahNumber: Int): Ayah?

    /** Get a range of ayahs. */
    suspend fun getAyahRange(verseRange: VerseRange): List<Ayah>

    /** Get total ayah count for a surah. */
    suspend fun getSurahAyahCount(surahNumber: Int): Int

    /** Search ayahs by text. */
    suspend fun searchAyahs(query: String, limit: Int = 50): List<Ayah>

    /** Ensure database is populated with quran.json data. */
    suspend fun ensureDataPopulated()
}
