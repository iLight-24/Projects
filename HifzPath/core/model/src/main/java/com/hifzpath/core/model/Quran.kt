package com.hifzpath.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Represents a single Quran surah (chapter).
 */
@Serializable
data class Surah(
    val number: Int,
    val name: String,
    val englishName: String,
    val englishTranslation: String,
    val numberOfAyahs: Int,
    val revelationType: String // "Meccan" or "Medinan"
) {
    /** Arabic name (same as [name]) — convenience alias */
    val arabicName: String get() = name
    /** Total ayahs (same as [numberOfAyahs]) — convenience alias */
    val totalAyahs: Int get() = numberOfAyahs
}

/**
 * Represents a single ayah (verse) from quran.json.
 * The JSON structure uses "chapter", "verse", "text" fields.
 */
@Serializable
data class Ayah(
    @SerialName("chapter") val surahNumber: Int,
    @SerialName("verse") val ayahNumber: Int,
    val text: String
)

/**
 * Represents a single word within an ayah.
 */
data class Word(
    val index: Int,
    val text: String,
    val normalizedText: String = "",
    val state: WordState = WordState.PENDING
)

/**
 * Target word used in the matching engine to track what the user should recite.
 */
data class TargetWord(
    val index: Int,
    val original: String,
    val normalized: String,
    val variations: List<String> = emptyList(),
    val state: WordState = WordState.PENDING,
    val matchedBy: String? = null,
    val confidence: Float = 0f
)

/**
 * A range of verses to recite.
 */
data class VerseRange(
    val surahNumber: Int,
    val startAyah: Int,
    val endAyah: Int
) {
    val size: Int get() = endAyah - startAyah + 1
}
