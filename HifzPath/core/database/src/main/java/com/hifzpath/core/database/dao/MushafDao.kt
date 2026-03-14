package com.hifzpath.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hifzpath.core.database.entity.MushafLineEntity
import com.hifzpath.core.database.entity.MushafPageEntity
import com.hifzpath.core.database.entity.MushafWordEntity

@Dao
interface MushafDao {

    // ── Page queries ──

    @Query("SELECT * FROM mushaf_pages WHERE pageNumber = :pageNumber")
    suspend fun getPage(pageNumber: Int): MushafPageEntity?

    @Query("SELECT COUNT(*) FROM mushaf_pages")
    suspend fun getPageCount(): Int

    @Query("""
        SELECT pageNumber FROM mushaf_pages
        WHERE surahNumber = :surahNumber
        ORDER BY pageNumber
    """)
    suspend fun getSurahPages(surahNumber: Int): List<Int>

    /**
     * Find the page containing a specific ayah.
     * We look for a text line whose verseRange encompasses the target surah:ayah.
     */
    @Query("""
        SELECT DISTINCT ml.pageNumber 
        FROM mushaf_words mw
        INNER JOIN mushaf_lines ml ON mw.lineId = ml.id
        WHERE mw.surahNumber = :surahNumber AND mw.ayahNumber = :ayahNumber
        LIMIT 1
    """)
    suspend fun getPageForSurahAyah(surahNumber: Int, ayahNumber: Int): Int?

    // ── Line queries ──

    @Query("SELECT * FROM mushaf_lines WHERE pageNumber = :pageNumber ORDER BY lineIndex")
    suspend fun getLinesForPage(pageNumber: Int): List<MushafLineEntity>

    // ── Word queries ──

    @Query("SELECT * FROM mushaf_words WHERE lineId = :lineId ORDER BY wordIndex")
    suspend fun getWordsForLine(lineId: Long): List<MushafWordEntity>

    /**
     * Get all words on a page in reading order (by line, then by word index).
     * Used for speech recognition matching.
     */
    @Query("""
        SELECT mw.* FROM mushaf_words mw
        INNER JOIN mushaf_lines ml ON mw.lineId = ml.id
        WHERE ml.pageNumber = :pageNumber
        ORDER BY ml.lineIndex, mw.wordIndex
    """)
    suspend fun getAllWordsForPage(pageNumber: Int): List<MushafWordEntity>

    // ── Bulk inserts ──

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPages(pages: List<MushafPageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(lines: List<MushafLineEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWords(words: List<MushafWordEntity>)
}
