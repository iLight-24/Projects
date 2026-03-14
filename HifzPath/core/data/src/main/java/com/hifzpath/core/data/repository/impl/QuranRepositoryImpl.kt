package com.hifzpath.core.data.repository.impl

import com.hifzpath.core.data.repository.QuranRepository
import com.hifzpath.core.database.QuranDataPopulator
import com.hifzpath.core.database.dao.QuranDao
import com.hifzpath.core.database.entity.AyahEntity
import com.hifzpath.core.database.entity.SurahEntity
import com.hifzpath.core.model.Ayah
import com.hifzpath.core.model.Surah
import com.hifzpath.core.model.SurahInfo
import com.hifzpath.core.model.VerseRange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuranRepositoryImpl @Inject constructor(
    private val quranDao: QuranDao,
    private val populator: QuranDataPopulator
) : QuranRepository {

    override fun getAllSurahs(): Flow<List<SurahInfo>> {
        return quranDao.getAllSurahs().map { entities ->
            entities.map { it.toSurahInfo() }
        }
    }

    override suspend fun getAllSurahsSync(): List<SurahInfo> {
        return quranDao.getAllSurahsSync().map { it.toSurahInfo() }
    }

    override suspend fun getSurah(surahNumber: Int): SurahInfo? {
        return quranDao.getSurah(surahNumber)?.toSurahInfo()
    }

    override fun getAyahsBySurah(surahNumber: Int): Flow<List<Ayah>> {
        return quranDao.getAyahsBySurah(surahNumber).map { entities ->
            entities.map { it.toAyah() }
        }
    }

    override suspend fun getAyahsBySurahSync(surahNumber: Int): List<Ayah> {
        return quranDao.getAyahsBySurahSync(surahNumber).map { it.toAyah() }
    }

    override suspend fun getAyah(surahNumber: Int, ayahNumber: Int): Ayah? {
        return quranDao.getAyah(surahNumber, ayahNumber)?.toAyah()
    }

    override suspend fun getAyahRange(verseRange: VerseRange): List<Ayah> {
        return quranDao.getAyahRange(
            verseRange.surahNumber,
            verseRange.startAyah,
            verseRange.endAyah
        ).map { it.toAyah() }
    }

    override suspend fun getSurahAyahCount(surahNumber: Int): Int {
        return quranDao.getSurahAyahCount(surahNumber) ?: 0
    }

    override suspend fun searchAyahs(query: String, limit: Int): List<Ayah> {
        return quranDao.searchAyahs(query, limit).map { it.toAyah() }
    }

    override suspend fun ensureDataPopulated() {
        populator.populateIfNeeded()
    }

    // ── Mappers ──

    private fun AyahEntity.toAyah() = Ayah(
        surahNumber = surahNumber,
        ayahNumber = ayahNumber,
        text = text
    )

    private fun SurahEntity.toSurahInfo() = SurahInfo(
        number = number,
        name = nameArabic,
        englishName = nameEnglish,
        totalAyahs = totalAyahs,
        revelationType = revelationType,
        difficultyMultiplier = difficultyMultiplier
    )
}
