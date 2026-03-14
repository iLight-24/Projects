package com.hifzpath.feature.recitation

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.model.WordState
import com.hifzpath.core.ui.components.*
import com.hifzpath.core.ui.theme.*

/**
 * Recitation screen — focused recitation UI.
 *
 * Layout (top to bottom):
 * 1. Top bar: hamburger + surah/ayah title + points + profile
 * 2. Ayah Display card: Arabic text with action icons
 * 3. Bottom action bar: prev / record / reset / next / mushaf
 */
@Composable
fun RecitationScreen(
    surahNumber: Int? = null,
    ayahNumber: Int? = null,
    hideMode: Boolean = false,
    onMenuClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    viewModel: RecitationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val view = LocalView.current

    // ── Haptic feedback: tick on each correct word match ──
    val correctCount = remember { mutableIntStateOf(0) }
    val currentCorrectCount = uiState.words.count { it.state == WordState.CORRECT }
    LaunchedEffect(currentCorrectCount) {
        if (currentCorrectCount > correctCount.intValue && correctCount.intValue > 0) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        correctCount.intValue = currentCorrectCount
    }

    // ── Haptic feedback: strong buzz on ayah completion ──
    LaunchedEffect(uiState.isComplete) {
        if (uiState.isComplete) {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    // Request microphone permission
    var hasPermission by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // Load ayah on first composition — use saved position if no explicit args
    LaunchedEffect(surahNumber, ayahNumber) {
        if (surahNumber != null && ayahNumber != null) {
            viewModel.loadAyah(surahNumber, ayahNumber)
        } else {
            viewModel.loadFromSavedPosition()
        }
    }

    // Auto-enable hide mode when launched from memorize review
    LaunchedEffect(hideMode) {
        if (hideMode && !viewModel.uiState.value.isTextHidden) {
            viewModel.toggleTextHidden()
        }
    }

    // Page background + content
    PageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Top bar ──
            val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()
            val pointsEarned by viewModel.topBarStateProvider.pointsEarnedEvent.collectAsStateWithLifecycle()

            val isArabic = LocalConfiguration.current.locales[0].language == "ar"
            Box {
                HifzPathTopBar(
                    topBarState = topBarState,
                    title = if (uiState.surahName.isNotEmpty()) {
                        if (isArabic) uiState.surahNameArabic else uiState.surahName
                    } else "HifzPath",
                    subtitle = if (uiState.surahName.isNotEmpty()) stringResource(com.hifzpath.core.ui.R.string.ayah_number, uiState.ayahNumber) else null,
                    onMenuClick = onMenuClick,
                    onPointsClick = { /* TODO: show points details */ },
                    onProfileClick = { onNavigate("profile") }
                )
                FloatingPointsEarned(
                    pointsEarned = pointsEarned,
                    onConsumed = { viewModel.topBarStateProvider.consumePointsEarnedEvent() },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 48.dp, end = 80.dp)
                )
            }

            // ── Scrollable main content ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 0.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(8.dp))

                // ── Ayah Display card ──
                AyahDisplayCard(
                    onPlayAudio = { viewModel.playAudio() },
                    onToggleHide = { viewModel.toggleTextHidden() },
                    onToggleTranslation = { /* TODO: toggle translation */ },
                    onMushafView = { onNavigate("mushaf/surah/${uiState.surahNumber}/ayah/${uiState.ayahNumber}") },
                    onIncreaseFontSize = { viewModel.increaseFontSize() },
                    onDecreaseFontSize = { viewModel.decreaseFontSize() },
                    isHidden = uiState.isTextHidden,
                    isComplete = uiState.isComplete,
                    isListening = uiState.isListening,
                    progress = uiState.progress,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    // Word cloud content inside the ayah display area
                    // Force RTL for Arabic text
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        WordCloud(
                            words = uiState.words,
                            fontSizeSp = uiState.fontSizeSp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // ── Debug Card ──
                if (uiState.isListening || uiState.recognizedText.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.debug_info),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.debug_recognized, uiState.recognizedText.ifEmpty { "..." }),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.debug_threshold, uiState.currentThreshold, uiState.consecutiveNoMatch),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                // ── Error message ──
                uiState.errorMessage?.let { msg ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = msg,
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // ── Footer ──
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.footer_copyright),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.footer_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.footer_links),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                )
            }

            // ── Bottom action bar ──
            RecitationBottomBar(
                isListening = uiState.isListening,
                isComplete = uiState.isComplete,
                surahList = uiState.surahList,
                selectedSurahNumber = uiState.surahNumber,
                selectedAyahNumber = uiState.ayahNumber,
                ayahCount = uiState.ayahCount,
                onSurahSelected = { surah ->
                    viewModel.loadAyah(surah, 1)
                },
                onAyahSelected = { ayah ->
                    viewModel.loadAyah(uiState.surahNumber, ayah)
                },
                onPrevious = { viewModel.previousAyah() },
                onRecord = {
                    if (uiState.isListening) viewModel.stopListening()
                    else viewModel.startListening()
                },
                onReset = {
                    viewModel.loadAyah(uiState.surahNumber, uiState.ayahNumber)
                },
                onNext = { viewModel.nextAyah() },
                onMushaf = { onNavigate("mushaf/surah/${uiState.surahNumber}/ayah/${uiState.ayahNumber}") }
            )
        }
    }

    // ── Completion dialog removed for seamless flow ──
}

/**
 * Word cloud — Arabic text with animated word chips.
 * Each word is a styled chip reflecting its match state using the shared theme.
 */
@Composable
private fun WordCloud(
    words: List<WordUiState>,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 0f
) {
    if (words.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            words.forEach { word ->
                StaggeredAnimatedItem(index = word.index) {
                    AnimatedWordChip(
                        text = word.displayText,
                        state = word.state.toChipState(),
                        fontSizeSp = fontSizeSp,
                        modifier = Modifier.padding(horizontal = 3.dp)
                    )
                }
            }
        }
    }
}

/** Map core model WordState to UI WordChipState */
private fun WordState.toChipState(): WordChipState = when (this) {
    WordState.CORRECT -> WordChipState.CORRECT
    WordState.WRONG -> WordChipState.WRONG
    WordState.MISSING -> WordChipState.MISSING
    WordState.REVEALED -> WordChipState.REVEALED
    WordState.PENDING -> WordChipState.PENDING
    WordState.ACTIVE -> WordChipState.ACTIVE
    WordState.HIDDEN -> WordChipState.HIDDEN
    WordState.INSERTED -> WordChipState.WRONG
}
