package com.hifzpath.feature.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.QuranRepository
import com.hifzpath.core.model.Ayah
import com.hifzpath.core.model.QuizQuestionType
import com.hifzpath.core.model.SurahInfo
import com.hifzpath.gamification.TopBarStateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuizQuestionUi(
    val questionText: String,
    val options: List<String>,
    val correctAnswerIndex: Int,
    val type: QuizQuestionType
)

data class QuizUiState(
    val questions: List<QuizQuestionUi> = emptyList(),
    val currentQuestionIndex: Int = 0,
    val selectedAnswer: Int? = null,
    val isAnswered: Boolean = false,
    val correctCount: Int = 0,
    val isLoading: Boolean = false,
    val isFinished: Boolean = false
) {
    val totalQuestions: Int get() = questions.size
    val currentQuestion: QuizQuestionUi? get() = questions.getOrNull(currentQuestionIndex)
}

@HiltViewModel
class QuizViewModel @Inject constructor(
    private val quranRepository: QuranRepository,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    private val totalQuestions = 10

    init {
        topBarStateProvider.initialize()
    }

    fun startNewQuiz() {
        _uiState.value = QuizUiState(isLoading = true)
        viewModelScope.launch {
            quranRepository.ensureDataPopulated()
            val questions = generateQuestions()
            _uiState.value = QuizUiState(questions = questions, isLoading = false)
        }
    }

    fun selectAnswer(index: Int) {
        val state = _uiState.value
        if (state.isAnswered) return
        val correct = state.currentQuestion?.correctAnswerIndex == index
        _uiState.update {
            it.copy(
                selectedAnswer = index,
                isAnswered = true,
                correctCount = if (correct) it.correctCount + 1 else it.correctCount
            )
        }
    }

    fun nextQuestion() {
        _uiState.update {
            if (it.currentQuestionIndex + 1 >= it.totalQuestions) {
                it.copy(isFinished = true)
            } else {
                it.copy(
                    currentQuestionIndex = it.currentQuestionIndex + 1,
                    selectedAnswer = null,
                    isAnswered = false
                )
            }
        }
    }

    /**
     * Generate quiz questions: "What comes next after this ayah?"
     * Picks random ayahs and shows 4 options (the next ayah + 3 distractors).
     */
    private suspend fun generateQuestions(): List<QuizQuestionUi> {
        val questions = mutableListOf<QuizQuestionUi>()
        val usedAyahs = mutableSetOf<Pair<Int, Int>>()

        // Get all surahs for random selection
        val surahs = quranRepository.getAllSurahs().first()

        repeat(totalQuestions) {
            try {
                val q = generateSingleQuestion(surahs, usedAyahs)
                if (q != null) questions.add(q)
            } catch (_: Exception) {}
        }

        return questions
    }

    private suspend fun generateSingleQuestion(
        surahs: List<SurahInfo>,
        used: MutableSet<Pair<Int, Int>>
    ): QuizQuestionUi? {
        // Pick a random surah (not too short)
        val surah = surahs.filter { it.totalAyahs >= 3 }.random()
        val maxAyah = surah.totalAyahs - 1 // Need at least 1 more ayah after
        if (maxAyah < 1) return null

        val ayahNum = (1..maxAyah).random()
        val key = surah.number to ayahNum
        if (key in used) return null
        used.add(key)

        val ayahs = quranRepository.getAyahsBySurahSync(surah.number)
        val currentAyah = ayahs.find { it.ayahNumber == ayahNum } ?: return null
        val nextAyah = ayahs.find { it.ayahNumber == ayahNum + 1 } ?: return null

        // Get 3 distractors from other ayahs
        val distractors = ayahs
            .filter { it.ayahNumber != ayahNum && it.ayahNumber != ayahNum + 1 }
            .shuffled()
            .take(3)
            .map { truncateText(it.text, 60) }

        if (distractors.size < 3) return null

        val correctText = truncateText(nextAyah.text, 60)
        val allOptions = (distractors + correctText).shuffled()
        val correctIndex = allOptions.indexOf(correctText)

        val questionText = "ما الآية التالية بعد:\n\"${truncateText(currentAyah.text, 80)}\""

        return QuizQuestionUi(
            questionText = questionText,
            options = allOptions,
            correctAnswerIndex = correctIndex,
            type = QuizQuestionType.NEXT_AYAH
        )
    }

    private fun truncateText(text: String, maxLen: Int): String {
        return if (text.length > maxLen) text.take(maxLen) + "..." else text
    }
}
