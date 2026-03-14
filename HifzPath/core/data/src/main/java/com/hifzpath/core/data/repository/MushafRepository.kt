package com.hifzpath.core.data.repository

import com.hifzpath.core.model.MushafPage

/**
 * Repository for accessing mushaf page layout data.
 * Data is read-only, loaded from a pre-packaged database.
 */
interface MushafRepository {

    /** Load a full page with all lines and words. */
    suspend fun getPage(pageNumber: Int): MushafPage?

    /** Total number of pages in the mushaf (604). */
    suspend fun getPageCount(): Int

    /** Find which page contains a specific ayah. */
    suspend fun getPageForAyah(surahNumber: Int, ayahNumber: Int): Int?

    /** Get all page numbers for a surah. */
    suspend fun getSurahPages(surahNumber: Int): List<Int>
}
