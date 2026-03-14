package com.hifzpath.core.model

/**
 * User authentication data.
 */
data class User(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val photoUrl: String?,
    val isAnonymous: Boolean,
    val isEmailVerified: Boolean,
    val createdAt: Long,
    val lastSignInAt: Long
)

/**
 * User preferences stored in DataStore.
 */
data class UserPreferences(
    /** Selected language for i18n */
    val language: String = "en",
    /** Selected surah number */
    val selectedSurah: Int = 1,
    /** Selected start ayah */
    val startAyah: Int = 1,
    /** Selected end ayah */
    val endAyah: Int = 7,
    /** Current recitation mode */
    val recitationMode: RecitationMode = RecitationMode.FOLLOW,
    /** Hidden mode difficulty */
    val hiddenDifficulty: HiddenDifficulty = HiddenDifficulty.MEDIUM,
    /** Whether to show translation */
    val showTranslation: Boolean = false,
    /** Whether to show transliteration */
    val showTransliteration: Boolean = false,
    /** Translation language */
    val translationLanguage: String = "en",
    /** Whether dark mode is enabled */
    val darkMode: Boolean = true,
    /** Font size multiplier */
    val fontSizeMultiplier: Float = 1.0f,
    /** Whether haptic feedback is enabled */
    val hapticFeedback: Boolean = true,
    /** Whether sound effects are enabled */
    val soundEffects: Boolean = true,
    /** Whether onboarding has been completed */
    val onboardingCompleted: Boolean = false,
    /** Mushaf page number (for mushaf mode) */
    val mushafPage: Int = 1,
    /** Whether auto-scroll is enabled */
    val autoScroll: Boolean = true,
    /** Recognition language (ar-SA) */
    val recognitionLanguage: String = "ar-SA",
    /** Whether to auto-transition to next ayah on completion */
    val autoTransition: Boolean = true,
    /** Whether mic stays on between ayahs */
    val alwaysOnMic: Boolean = true,
    /** Whether to reveal words on interim results */
    val revealOnInterim: Boolean = true
)

/**
 * Firebase user stats as stored in RTDB.
 */
data class UserFirebaseStats(
    val totalPoints: Int = 0,
    val level: Int = 1,
    val totalAyahsCompleted: Int = 0,
    val totalWordsRecited: Int = 0,
    val totalCorrectWords: Int = 0,
    val totalWrongWords: Int = 0,
    val totalSessionTime: Long = 0L,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveDate: String? = null,
    val quizStats: QuizAggregateStats = QuizAggregateStats(),
    val khatmCount: Int = 0,
    val joinDate: Long = 0L
)
