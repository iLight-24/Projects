package com.hifzpath.core.model

/**
 * States a word can be in during recitation matching.
 * Maps directly to the web app's word state system.
 */
enum class WordState {
    /** Not yet reached in recitation */
    PENDING,
    /** Currently being matched (partial result) */
    ACTIVE,
    /** Correctly recited */
    CORRECT,
    /** Incorrectly recited */
    WRONG,
    /** Skipped/missed during recitation */
    MISSING,
    /** Word was inserted (not in the original text) */
    INSERTED,
    /** Revealed by user (hint used) */
    REVEALED,
    /** Hidden mode - word is hidden for testing */
    HIDDEN
}

/**
 * The current state of the speech recognizer.
 */
enum class RecognizerState {
    /** Not initialized or stopped */
    IDLE,
    /** Recognizer is starting up (waiting for onReadyForSpeech) */
    STARTING,
    /** Ready and actively listening for speech */
    LISTENING,
    /** Processing speech input (between end of speech and results) */
    PROCESSING,
    /** An error occurred */
    ERROR,
    /** Recognizer is being restarted (auto-restart pattern) */
    RESTARTING
}

/**
 * Types of speech recognition errors.
 */
enum class SpeechError {
    NO_SPEECH,
    NO_MATCH,
    NETWORK,
    AUDIO_ERROR,
    SERVICE_ERROR,
    PERMISSION_DENIED,
    NOT_AVAILABLE,
    LANGUAGE_NOT_SUPPORTED,
    RATE_LIMITED,
    START_FAILED,
    TIMEOUT,
    UNKNOWN
}

/**
 * Recitation mode the user can select.
 */
enum class RecitationMode {
    /** Follow along with ayah text displayed */
    FOLLOW,
    /** Full surah recitation */
    SURAH,
    /** Hidden mode - some words are hidden for memorization testing */
    HIDDEN,
    /** Mushaf page view mode */
    MUSHAF
}

/**
 * Difficulty level for hidden mode.
 */
enum class HiddenDifficulty {
    EASY,    // 25% of words hidden
    MEDIUM,  // 50% of words hidden
    HARD,    // 75% of words hidden
    EXTREME  // 100% of words hidden
}

/**
 * User rank tiers based on total points.
 * MUST match the web app's points-service.js userRanks exactly
 * to ensure cross-platform consistency in the shared database.
 */
enum class UserRank(val displayName: String, val icon: String, val minPoints: Int, val maxPoints: Long) {
    SEEDLING("Seedling", "\uD83C\uDF31", 0, 24_999),
    SPROUT("Sprout", "\uD83C\uDF3F", 25_000, 124_999),
    BRONZE("Bronze", "\uD83E\uDD49", 125_000, 249_999),
    SILVER("Silver", "\uD83E\uDD48", 250_000, 624_999),
    GOLD("Gold", "\uD83E\uDD47", 625_000, 1_249_999),
    DIAMOND("Diamond", "\uD83D\uDC8E", 1_250_000, Long.MAX_VALUE)
}

/**
 * Level tiers for the leaderboard system.
 */
enum class LevelTier(val displayName: String, val minLevel: Int) {
    BRONZE("Bronze", 1),
    SILVER("Silver", 10),
    GOLD("Gold", 25),
    PLATINUM("Platinum", 50),
    DIAMOND("Diamond", 75),
    LEGEND("Legend", 100)
}

/**
 * Types of challenges available.
 */
enum class ChallengeType {
    PERFECT_AYAH,
    SPEED_RECITE,
    NO_HINTS,
    CONSECUTIVE_CORRECT,
    LONG_SURAH,
    HIDDEN_MODE,
    FIRST_ATTEMPT,
    TIME_TRIAL,
    ACCURACY_STREAK,
    MULTI_SURAH,
    ENDURANCE
}

/**
 * Types of activity log events.
 * Maps to the web app's EVENT_TYPES in the activity logger.
 */
enum class ActivityEventType(val code: String) {
    AYAH_COMPLETED("AC"),
    WORD_CORRECT("WC"),
    WORD_WRONG("WW"),
    WORD_MISSED("WM"),
    WORD_REVEALED("WR"),
    HINT_USED("HU"),
    SURAH_STARTED("SS"),
    SURAH_COMPLETED("SC"),
    SESSION_START("SN"),
    SESSION_END("SE"),
    QUIZ_COMPLETED("QC"),
    ZIKR_COMPLETED("ZC"),
    CHALLENGE_COMPLETED("CC"),
    OBJECTIVE_COMPLETED("OC"),
    ACHIEVEMENT_UNLOCKED("AU"),
    STREAK_MILESTONE("SM"),
    POINTS_EARNED("PE"),
    LEVEL_UP("LU"),
    KHATM_COMPLETED("KC"),
    MODE_CHANGED("MC"),
    ERROR_OCCURRED("ER")
}

/**
 * Quiz question types.
 */
enum class QuizQuestionType {
    /** Given first words, identify the surah */
    IDENTIFY_SURAH,
    /** Given surah name, select the correct first ayah */
    COMPLETE_AYAH,
    /** Given an ayah, select the next ayah */
    NEXT_AYAH,
    /** Given a partial ayah, fill in the missing word */
    MISSING_WORD
}
