package com.hifzpath.core.model

import kotlinx.serialization.Serializable

/**
 * Represents a single zikr (remembrance/supplication).
 */
@Serializable
data class Zikr(
    val id: Int,
    val category: String,
    val arabic: String,
    val translation: String? = null,
    val transliteration: String? = null,
    val reference: String? = null,
    val count: Int = 1 // Number of times to repeat
)

/**
 * Azkar session tracking.
 */
data class AzkarSession(
    val sessionId: String,
    val category: String,
    val azkar: List<Zikr>,
    val currentZikrIndex: Int = 0,
    val currentCount: Int = 0,
    val startTime: Long = System.currentTimeMillis(),
    val isCompleted: Boolean = false
) {
    val currentZikr: Zikr?
        get() = azkar.getOrNull(currentZikrIndex)

    val totalZikr: Int
        get() = azkar.size

    val progress: Float
        get() = if (azkar.isEmpty()) 0f
        else (currentZikrIndex.toFloat() + currentCount.toFloat() / (currentZikr?.count ?: 1)) / totalZikr
}

/**
 * Summary of a completed azkar session.
 */
data class AzkarSessionSummary(
    val category: String,
    val totalZikr: Int,
    val totalRepetitions: Int,
    val timeSpentMs: Long,
    val completedAt: Long
)

/**
 * Azkar category for grouping.
 */
data class AzkarCategory(
    val id: String,
    val name: String,
    val nameArabic: String,
    val azkarCount: Int,
    val icon: String? = null
)
