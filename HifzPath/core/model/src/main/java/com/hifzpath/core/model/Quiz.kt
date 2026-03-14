package com.hifzpath.core.model

/**
 * Quiz game state.
 */
data class QuizGameState(
    val questions: List<QuizQuestion>,
    val currentQuestionIndex: Int = 0,
    val score: Int = 0,
    val correctAnswers: Int = 0,
    val wrongAnswers: Int = 0,
    val isFinished: Boolean = false,
    val startTime: Long = System.currentTimeMillis(),
    val endTime: Long? = null,
    val difficulty: QuizDifficulty = QuizDifficulty.MEDIUM
) {
    val currentQuestion: QuizQuestion?
        get() = questions.getOrNull(currentQuestionIndex)

    val totalQuestions: Int
        get() = questions.size

    val accuracy: Float
        get() = if (correctAnswers + wrongAnswers > 0)
            correctAnswers.toFloat() / (correctAnswers + wrongAnswers)
        else 0f
}

/**
 * A single quiz question.
 */
data class QuizQuestion(
    val id: Int,
    val type: QuizQuestionType,
    val questionText: String,
    val options: List<String>,
    val correctOptionIndex: Int,
    val surahNumber: Int? = null,
    val ayahNumber: Int? = null,
    val userAnswer: Int? = null,
    val isCorrect: Boolean? = null
)

/**
 * Quiz difficulty levels.
 */
enum class QuizDifficulty {
    EASY,
    MEDIUM,
    HARD
}

/**
 * Quiz final statistics shown at the end.
 */
data class QuizFinalStats(
    val totalQuestions: Int,
    val correctAnswers: Int,
    val wrongAnswers: Int,
    val accuracy: Float,
    val timeSpentMs: Long,
    val pointsEarned: Int,
    val bestStreak: Int
)

/**
 * Quiz history entry for Firebase storage.
 */
data class QuizHistoryEntry(
    val timestamp: Long,
    val score: Int,
    val totalQuestions: Int,
    val correctAnswers: Int,
    val difficulty: String,
    val timeSpentMs: Long
)

/**
 * Aggregate quiz statistics.
 */
data class QuizAggregateStats(
    val totalQuizzesTaken: Int = 0,
    val totalQuestionsAnswered: Int = 0,
    val totalCorrectAnswers: Int = 0,
    val bestScore: Int = 0,
    val averageAccuracy: Float = 0f,
    val averageTimeMs: Long = 0L
)
