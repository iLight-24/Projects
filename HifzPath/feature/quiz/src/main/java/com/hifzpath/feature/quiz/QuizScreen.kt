package com.hifzpath.feature.quiz

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.model.QuizQuestionType
import com.hifzpath.core.ui.components.*
import com.hifzpath.core.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    onNavigate: (String) -> Unit = {},
    viewModel: QuizViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PageBackground {
        Scaffold(
            topBar = {
                val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()
                HifzPathTopBar(
                    topBarState = topBarState,
                    title = stringResource(R.string.quiz_title),
                    subtitle = stringResource(R.string.quiz_start_subtitle),
                    onProfileClick = { onNavigate("profile") }
                )
            },
            containerColor = Color.Transparent
        ) { padding ->
            when {
                uiState.isLoading -> {
                    Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                uiState.isFinished -> {
                    QuizResults(
                        correct = uiState.correctCount,
                        total = uiState.totalQuestions,
                        onRestart = { viewModel.startNewQuiz() },
                        modifier = Modifier.padding(padding)
                    )
                }
                uiState.currentQuestion != null -> {
                    QuizQuestionView(
                        question = uiState.currentQuestion!!,
                        questionNumber = uiState.currentQuestionIndex + 1,
                        totalQuestions = uiState.totalQuestions,
                        selectedAnswer = uiState.selectedAnswer,
                        isAnswered = uiState.isAnswered,
                        onSelectAnswer = { viewModel.selectAnswer(it) },
                        onNext = { viewModel.nextQuestion() },
                        modifier = Modifier.padding(padding)
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("📝", fontSize = 64.sp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            stringResource(R.string.quiz_start_headline),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.quiz_start_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(32.dp))
                        GradientButton(
                            text = stringResource(R.string.quiz_start_button),
                            onClick = { viewModel.startNewQuiz() },
                            modifier = Modifier.fillMaxWidth(0.7f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizQuestionView(
    question: QuizQuestionUi,
    questionNumber: Int,
    totalQuestions: Int,
    selectedAnswer: Int?,
    isAnswered: Boolean,
    onSelectAnswer: (Int) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Question counter + progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.quiz_question_counter, questionNumber, totalQuestions),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "${(questionNumber.toFloat() / totalQuestions * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = Secondary
            )
        }
        GradientProgressBar(
            progress = questionNumber.toFloat() / totalQuestions,
            modifier = Modifier.fillMaxWidth(),
            gradient = ProgressGradient,
            height = 6.dp
        )

        Spacer(Modifier.height(8.dp))

        // Question card
        HifzPathCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = question.questionText,
                style = MaterialTheme.typography.titleLarge.copy(
                    textDirection = TextDirection.Rtl,
                    lineHeight = 38.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(8.dp))

        // Answer options
        question.options.forEachIndexed { idx, option ->
            val isSelected = selectedAnswer == idx
            val isCorrect = isAnswered && idx == question.correctAnswerIndex
            val isWrong = isAnswered && isSelected && idx != question.correctAnswerIndex

            val containerColor = when {
                isCorrect -> Primary.copy(alpha = 0.15f)
                isWrong -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                isSelected -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            }
            val borderColor = when {
                isCorrect -> Primary
                isWrong -> MaterialTheme.colorScheme.error
                isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }

            Surface(
                onClick = { if (!isAnswered) onSelectAnswer(idx) },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isCorrect || isWrong || isSelected) 2.dp else 1.dp,
                        color = borderColor,
                        shape = MaterialTheme.shapes.medium
                    ),
                shape = MaterialTheme.shapes.medium,
                color = containerColor
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            textDirection = TextDirection.Rtl
                        )
                    )
                    if (isCorrect) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(24.dp)
                        )
                    } else if (isWrong) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        if (isAnswered) {
            Spacer(Modifier.height(8.dp))
            GradientButton(
                text = stringResource(R.string.quiz_next),
                onClick = onNext,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun QuizResults(
    correct: Int,
    total: Int,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val percentage = if (total > 0) (correct.toFloat() / total * 100).toInt() else 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (percentage >= 80) "🏆" else if (percentage >= 50) "⭐" else "📖",
            fontSize = 72.sp
        )
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.quiz_result_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))

        HifzPathCard {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "$correct / $total",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "$percentage%",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = Secondary
                )
                Spacer(Modifier.height(12.dp))
                GradientProgressBar(
                    progress = correct.toFloat() / total.coerceAtLeast(1),
                    modifier = Modifier.fillMaxWidth(),
                    gradient = if (percentage >= 80) GoldGradient else ProgressGradient,
                    height = 10.dp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when {
                        percentage >= 90 -> stringResource(R.string.quiz_result_excellent)
                        percentage >= 70 -> stringResource(R.string.quiz_result_good)
                        percentage >= 50 -> stringResource(R.string.quiz_result_ok)
                        else -> stringResource(R.string.quiz_result_retry)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        GradientButton(
            text = stringResource(R.string.quiz_new),
            onClick = onRestart,
            modifier = Modifier.fillMaxWidth(0.7f)
        )
    }
}
