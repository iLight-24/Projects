package com.hifzpath.core.data.repository.impl

import android.util.LruCache
import com.hifzpath.core.data.repository.MushafRepository
import com.hifzpath.core.database.dao.MushafDao
import com.hifzpath.core.database.dao.QuranDao
import com.hifzpath.core.database.entity.MushafLineEntity
import com.hifzpath.core.database.entity.MushafWordEntity
import com.hifzpath.core.model.MushafLine
import com.hifzpath.core.model.MushafPage
import com.hifzpath.core.model.MushafWord
import com.hifzpath.core.model.WordState
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MushafRepositoryImpl @Inject constructor(
    private val mushafDao: MushafDao,
    private val quranDao: QuranDao
) : MushafRepository {

    private val pageCache = LruCache<Int, MushafPage>(10)

    override suspend fun getPage(pageNumber: Int): MushafPage? {
        pageCache.get(pageNumber)?.let { return it }

        val pageEntity = mushafDao.getPage(pageNumber) ?: return null
        val lineEntities = mushafDao.getLinesForPage(pageNumber)

        // Look up surah name
        val surah = quranDao.getSurah(pageEntity.surahNumber)
        val surahNameArabic = surah?.nameArabic ?: ""
        val surahNameEnglish = surah?.nameEnglish ?: ""

        val lines = lineEntities.map { lineEntity ->
            when (lineEntity.type) {
                "surah-header" -> {
                    val headerSurah = lineEntity.surahNumber?.let { quranDao.getSurah(it) }
                    MushafLine.SurahHeader(
                        surahNumber = lineEntity.surahNumber ?: pageEntity.surahNumber,
                        surahName = headerSurah?.nameArabic ?: lineEntity.text
                    )
                }
                "basmala" -> MushafLine.Bismillah(
                    text = lineEntity.text,
                    qcfText = lineEntity.qcfText
                )
                else -> {
                    val wordEntities = mushafDao.getWordsForLine(lineEntity.id)
                    MushafLine.AyahLine(
                        words = wordEntities.map { it.toDomainWord() },
                        verseRange = lineEntity.verseRange
                    )
                }
            }
        }

        // ── Fix missing Bismillah ──
        // Inject a Bismillah line after a surah-header if one isn't already present.
        // Also inject at the start of a page if it's the start of a surah (ayah 1)
        // and neither header nor bismillah exists (header was on previous page).
        // Excluded: Al-Fatiha (1) — bismillah is its first ayah, and At-Tawbah (9).
        val SURAHS_WITHOUT_BASMALA = setOf(1, 9)
        val fixedLines = mutableListOf<MushafLine>()
        var needsBismillah = false

        for (i in lines.indices) {
            val line = lines[i]
            if (line is MushafLine.SurahHeader) {
                fixedLines.add(line)
                // Check if next line is already a Bismillah
                val nextLine = lines.getOrNull(i + 1)
                if (nextLine !is MushafLine.Bismillah && line.surahNumber !in SURAHS_WITHOUT_BASMALA) {
                    fixedLines.add(MushafLine.Bismillah())
                }
            } else {
                fixedLines.add(line)
            }
        }

        // Handle case where surah header was on previous page: page starts with
        // text and ayah 1 is present but no header/bismillah
        if (fixedLines.isNotEmpty()
            && fixedLines[0] !is MushafLine.SurahHeader
            && fixedLines[0] !is MushafLine.Bismillah
            && pageEntity.startAyah == 1
            && pageEntity.surahNumber !in SURAHS_WITHOUT_BASMALA
        ) {
            // Check if previous page ended with this surah's header
            val prevLines = if (pageNumber > 1) mushafDao.getLinesForPage(pageNumber - 1) else emptyList()
            val prevEndedWithHeader = prevLines.lastOrNull()?.let {
                it.type == "surah-header" && (it.surahNumber == pageEntity.surahNumber)
            } ?: false

            if (prevEndedWithHeader) {
                fixedLines.add(0, MushafLine.Bismillah())
            }
        }

        val page = MushafPage(
            pageNumber = pageEntity.pageNumber,
            surahNumber = pageEntity.surahNumber,
            surahName = surahNameEnglish,
            surahNameArabic = surahNameArabic,
            startAyah = pageEntity.startAyah,
            endAyah = pageEntity.endAyah,
            juzNumber = pageEntity.juzNumber,
            hizbNumber = pageEntity.hizbNumber,
            lines = fixedLines
        )

        pageCache.put(pageNumber, page)
        return page
    }

    override suspend fun getPageCount(): Int = mushafDao.getPageCount()

    override suspend fun getPageForAyah(surahNumber: Int, ayahNumber: Int): Int? {
        return mushafDao.getPageForSurahAyah(surahNumber, ayahNumber)
    }

    override suspend fun getSurahPages(surahNumber: Int): List<Int> {
        return mushafDao.getSurahPages(surahNumber)
    }

    private fun MushafWordEntity.toDomainWord() = MushafWord(
        text = word,
        wordIndex = wordIndex,
        ayahNumber = ayahNumber,
        surahNumber = surahNumber,
        location = location,
        state = WordState.PENDING,
        isEndOfAyah = isEndOfAyah,
        qcfText = qcfText
    )
}
