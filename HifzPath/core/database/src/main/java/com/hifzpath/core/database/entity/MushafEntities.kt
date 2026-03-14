package com.hifzpath.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity for a mushaf page.
 * Each of the 604 pages in the standard Uthmani mushaf.
 */
@Entity(
    tableName = "mushaf_pages",
    indices = [Index("surahNumber")]
)
data class MushafPageEntity(
    @PrimaryKey
    val pageNumber: Int,
    val surahNumber: Int,   // primary surah on this page
    val startAyah: Int,
    val endAyah: Int,
    val juzNumber: Int,
    val hizbNumber: Int
)

/**
 * Room entity for a single line on a mushaf page.
 * Types: "text", "surah-header", "basmala"
 */
@Entity(
    tableName = "mushaf_lines",
    foreignKeys = [
        ForeignKey(
            entity = MushafPageEntity::class,
            parentColumns = ["pageNumber"],
            childColumns = ["pageNumber"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("pageNumber")]
)
data class MushafLineEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val pageNumber: Int,
    val lineIndex: Int,
    val type: String,           // "text", "surah-header", "basmala"
    val text: String,           // full line text (for headers/basmala display)
    val verseRange: String? = null,   // "2:17-2:18" for text lines
    val surahNumber: Int? = null,     // for surah-header lines
    val qcfText: String? = null       // QPC V2 glyph text for basmala lines
)

/**
 * Room entity for a single word in a mushaf text line.
 * Only exists for lines of type "text".
 */
@Entity(
    tableName = "mushaf_words",
    foreignKeys = [
        ForeignKey(
            entity = MushafLineEntity::class,
            parentColumns = ["id"],
            childColumns = ["lineId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("lineId"), Index("surahNumber", "ayahNumber")]
)
data class MushafWordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val lineId: Long,
    val location: String,       // "2:17:1" = surah:ayah:wordIndex
    val word: String,           // Arabic text with diacritics
    val wordIndex: Int,         // position within the line
    val surahNumber: Int,
    val ayahNumber: Int,
    val isEndOfAyah: Boolean = false,
    val qcfText: String = ""    // QPC V2 glyph(s) for page-specific font rendering
)
