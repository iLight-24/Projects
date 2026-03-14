package com.hifzpath.feature.mushaf

import com.hifzpath.core.model.MushafPage
import com.hifzpath.core.model.WordState

/**
 * UI state for the Mushaf page view.
 */
data class MushafUiState(
    /** Current page data (null while loading). */
    val page: MushafPage? = null,
    val pageNumber: Int = 1,
    val totalPages: Int = 604,

    // Header metadata
    val surahName: String = "",
    val surahNameArabic: String = "",
    val juzNumber: Int = 1,
    val hizbNumber: Int = 1,

    // Speech recognition state
    val isListening: Boolean = false,
    val recognizedText: String = "",

    // Word matching state — flat list of all words on the page in reading order
    val wordStates: List<WordUiModel> = emptyList(),
    val nextWordIndex: Int = 0,
    val progress: Float = 0f,
    val isComplete: Boolean = false,

    // Hide mode for memorization
    val isHideMode: Boolean = false,

    // Adaptive threshold
    val consecutiveNoMatch: Int = 0,
    val currentThreshold: Double = 0.78,

    // Display
    val fontSizeSp: Float = 28f,
    val isLoading: Boolean = true,
    val error: String? = null
) {
    /** Surah number of the ayah currently being recited (derived from word at nextWordIndex). */
    val currentSurahNumber: Int
        get() = wordStates.getOrNull(nextWordIndex)?.surahNumber ?: 1

    /** Ayah number of the ayah currently being recited (derived from word at nextWordIndex). */
    val currentAyahNumber: Int
        get() = wordStates.getOrNull(nextWordIndex)?.ayahNumber ?: 1
}

/**
 * A single word's UI representation for the mushaf page.
 * Tracks both the display content and matching state.
 */
data class WordUiModel(
    val text: String,
    val location: String,       // "2:17:1"
    val surahNumber: Int,
    val ayahNumber: Int,
    val wordIndex: Int,
    val isEndOfAyah: Boolean,
    val state: WordState = WordState.PENDING,
    val pointsAwarded: Int = 0,
    val qcfText: String = ""    // QPC V2 glyph(s) for page-specific font
)

/**
 * Cached display data for a mushaf page (used for adjacent page preview in pager).
 */
data class PageDisplayData(
    val page: MushafPage,
    val wordStates: List<WordUiModel>
)
