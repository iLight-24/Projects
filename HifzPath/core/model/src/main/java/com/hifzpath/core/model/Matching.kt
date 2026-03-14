package com.hifzpath.core.model

/**
 * Result of matching spoken words against target ayah words.
 */
data class MatchResult(
    /** Index of the word in the target ayah */
    val wordIndex: Int,
    /** The original target word */
    val targetWord: String,
    /** The recognized spoken word that matched */
    val spokenWord: String,
    /** Whether the match was correct */
    val isCorrect: Boolean,
    /** Confidence score from the recognizer (0.0 to 1.0) */
    val confidence: Float = 0f,
    /** Edit distance between normalized spoken and target */
    val editDistance: Int = 0,
    /** The state assigned to this word after matching */
    val state: WordState = WordState.PENDING,
    /** Whether this was matched via a known variation */
    val matchedViaVariation: Boolean = false
)

/**
 * Result from alignAndReveal — DP alignment of recognized tokens
 * to a window of expected forms.
 */
data class AlignmentResult(
    /** Indices into expected forms that were successfully matched (contiguous from 0) */
    val revealIndices: List<Int>,
    /** How many recognized tokens were consumed */
    val consumed: Int
)

/**
 * Result from phraseSnap — substring matching of recognized tokens
 * against expected canonical (joined) text.
 */
data class PhraseSnapResult(
    /** Indices into expected tokens that were matched (contiguous from 0) */
    val revealIndices: List<Int>,
    /** How many recognized tokens were consumed */
    val consumed: Int
)

/**
 * Configuration for the matching engine — mirrors matching-core.js DEFAULTS.
 */
data class MatchingConfig(
    /** Levenshtein similarity threshold for fuzzy matching (0.0–1.0) */
    val similarityThreshold: Double = 0.78,
    /** Max token length to apply short-token rules */
    val shortTokenLen: Int = 6,
    /** Max Levenshtein distance for short-token fuzzy match */
    val maxLevForShortToken: Int = 1,
    /** Max expected window for DP alignment */
    val maxAlignmentExpectedWindow: Int = 5,
    /** When true, disables short-token fuzzy matching (for Muqattaat) */
    val strictMatch: Boolean = false
)

/**
 * Represents a mistake made during recitation.
 */
data class Mistake(
    val wordIndex: Int,
    val expectedWord: String,
    val spokenWord: String?,
    val type: MistakeType,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Types of mistakes during recitation.
 */
enum class MistakeType {
    WRONG_WORD,
    SKIPPED_WORD,
    INSERTED_WORD,
    PRONUNCIATION_ERROR
}
