package com.hifzpath.feature.recitation

import com.hifzpath.core.model.SurahInfo
import com.hifzpath.core.model.WordState

/**
 * UI state for a single word in the recitation view.
 */
data class WordUiState(
    val index: Int,
    val displayText: String,
    val normalizedForms: List<String>,
    val state: WordState = WordState.PENDING,
    val isMuqattaat: Boolean = false,
    val pointsAwarded: Int = 0
)

/**
 * Full UI state for the recitation screen.
 */
data class RecitationUiState(
    val surahNumber: Int = 1,
    val ayahNumber: Int = 1,
    val surahName: String = "",
    val surahNameArabic: String = "",
    val surahList: List<SurahInfo> = emptyList(),
    val ayahCount: Int = 7,
    val sessionId: Int = 0,
    val targetAyahText: String = "",
    val words: List<WordUiState> = emptyList(),
    val nextWordIndex: Int = 0,
    val isComplete: Boolean = false,
    val attemptCount: Int = 0,
    val startTime: Long? = null,
    val totalPoints: Int = 0,
    val lifetimePoints: Long = 0L,
    val wordsMatched: Int = 0,
    val wordsMatchedHidden: Int = 0,
    val wordsAttempted: Int = 0,
    val wordsSkipped: Int = 0,
    val progress: Float = 0f,
    val isListening: Boolean = false,
    val isPaused: Boolean = false,
    val isTextHidden: Boolean = false,
    val recognizedText: String = "",
    val errorMessage: String? = null,
    val consecutiveNoMatch: Int = 0,
    val currentThreshold: Double = 0.78,
    val globalAyahCount: Long = 0L,
    val profileInitial: String = "?",
    val fontSizeSp: Float = 36f
) {
    val isReciting: Boolean get() = isListening && !isComplete
}

/**
 * Action after ayah completion.
 */
enum class CompletionAction {
    NONE,
    AUTO_NEXT,
    WAIT_FOR_USER,
    END_OF_SURAH,
    END_OF_QURAN
}
