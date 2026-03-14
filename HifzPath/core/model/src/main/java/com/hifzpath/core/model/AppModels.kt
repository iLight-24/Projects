package com.hifzpath.core.model

/**
 * Configuration for hidden recitation mode.
 */
data class HiddenModeConfig(
    val difficulty: HiddenDifficulty = HiddenDifficulty.MEDIUM,
    /** Percentage of words to hide (0.0 to 1.0) */
    val hidePercentage: Float = 0.5f,
    /** Indices of words that are hidden */
    val hiddenIndices: Set<Int> = emptySet(),
    /** Whether to hide random words or specific patterns */
    val hidePattern: HidePattern = HidePattern.RANDOM
)

/**
 * Pattern for hiding words in hidden mode.
 */
enum class HidePattern {
    RANDOM,
    EVERY_OTHER,
    LAST_WORD,
    KEY_WORDS
}

/**
 * Mushaf page data for page-view mode.
 */
data class MushafPage(
    val pageNumber: Int,
    val surahNumber: Int,
    val surahName: String = "",
    val surahNameArabic: String = "",
    val startAyah: Int,
    val endAyah: Int,
    val juzNumber: Int = 1,
    val hizbNumber: Int = 1,
    val lines: List<MushafLine>
)

/**
 * A single line on a mushaf page.
 */
sealed class MushafLine {
    data class AyahLine(
        val words: List<MushafWord>,
        val verseRange: String? = null   // e.g. "2:17-2:18" — a line can span multiple ayahs
    ) : MushafLine()

    data class SurahHeader(
        val surahNumber: Int,
        val surahName: String
    ) : MushafLine()

    data class Bismillah(
        val text: String = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ",
        val qcfText: String? = null  // QPC V2 glyph text for basmala
    ) : MushafLine()
}

/**
 * A single word in the mushaf view.
 */
data class MushafWord(
    val text: String,
    val wordIndex: Int,
    val ayahNumber: Int,
    val surahNumber: Int,
    val location: String = "",           // "2:17:1" for precise identification
    val state: WordState = WordState.PENDING,
    val isEndOfAyah: Boolean = false,
    val qcfText: String = ""              // QPC V2 glyph(s) for page-specific font
)

/**
 * Speech recognition configuration.
 */
data class SpeechConfig(
    /** Language for recognition */
    val language: String = "ar-SA",
    /** Whether to return partial results */
    val partialResults: Boolean = true,
    /** Maximum speech duration before auto-restart (ms) */
    val maxDurationMs: Long = 60000L,
    /** Delay before auto-restart (ms) */
    val restartDelayMs: Long = 50L,
    /** Maximum recognizer starts per minute (rate limiter) */
    val maxStartsPerMinute: Int = 8,
    /** Idle timeout before auto-stop (ms) */
    val idleTimeoutMs: Long = 8000L
)

/**
 * Activity log entry.
 */
data class LogEntry(
    val id: String,
    val eventType: ActivityEventType,
    val timestamp: Long,
    val data: Map<String, Any?> = emptyMap(),
    val sessionId: String? = null
)

/**
 * Stuck report for debugging when recognition fails.
 */
data class StuckReport(
    val timestamp: Long,
    val surahNumber: Int,
    val ayahNumber: Int,
    val wordIndex: Int,
    val targetWord: String,
    val lastRecognizedWords: List<String>,
    val recognizerState: RecognizerState,
    val sessionDurationMs: Long,
    val deviceInfo: DeviceInfo
)

/**
 * Device info for stuck reports.
 */
data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val appVersion: String,
    val language: String
)

/**
 * Surah metadata containing all 114 surahs' info.
 */
data class SurahInfo(
    val number: Int,
    val name: String,
    val englishName: String,
    val totalAyahs: Int,
    val revelationType: String,
    /** Difficulty multiplier for points calculation */
    val difficultyMultiplier: Float = 1.0f
)

/**
 * Onboarding step data.
 */
data class OnboardingStep(
    val index: Int,
    val title: String,
    val description: String,
    val imageRes: Int? = null,
    val isLastStep: Boolean = false
)
