package com.hifzpath.feature.mushaf

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.model.MushafLine
import com.hifzpath.core.model.SurahInfo
import com.hifzpath.core.model.WordState
import com.hifzpath.core.ui.components.GradientProgressBar
import com.hifzpath.core.ui.font.rememberQcfFontFamily
import com.hifzpath.core.ui.theme.arabicTypography
import com.hifzpath.core.ui.theme.hifzPathColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafScreen(
    onMenuClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    viewModel: MushafViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val surahList by viewModel.surahList.collectAsStateWithLifecycle()
    val pageDisplayCache by viewModel.pageDisplayCache.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // ── Debug adjustment controls ──
    var showDebug by remember { mutableStateOf(false) }
    var dFontSize by remember { mutableFloatStateOf(20f) }
    var dHPadding by remember { mutableFloatStateOf(10f) }
    var dLineHeight by remember { mutableFloatStateOf(1.6f) }
    var dSpaceBetween by remember { mutableStateOf(true) }
    var dVerticalDist by remember { mutableStateOf(true) }

    // ── Jump dialog ──
    var showJumpDialog by remember { mutableStateOf(false) }

    // Show errors as snackbar
    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissError()
        }
    }

    // ── RTL Pager (pages go right→left like a real Mushaf) ──
    val pagerState = rememberPagerState(
        initialPage = uiState.pageNumber - 1,
        pageCount = { uiState.totalPages }
    )

    // Sync pager → ViewModel (use settledPage to avoid intermediate triggers during fling)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val targetPage = page + 1
            if (targetPage != uiState.pageNumber) {
                viewModel.goToPage(targetPage)
            }
        }
    }

    // Sync ViewModel → pager (instant scroll avoids intermediate page triggers)
    LaunchedEffect(uiState.pageNumber) {
        val targetIndex = uiState.pageNumber - 1
        if (pagerState.currentPage != targetIndex) {
            pagerState.scrollToPage(targetIndex)
        }
    }

    val primary = MaterialTheme.colorScheme.primary

    val mushafColors = MaterialTheme.hifzPathColors

    Scaffold(
        containerColor = mushafColors.mushafBackground,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = mushafColors.mushafSurface,
                    contentColor = mushafColors.mushafOnSurface
                )
            }
        },
        topBar = {
            Column {
                MushafTopBar(
                    surahNameArabic = uiState.surahNameArabic,
                    juzNumber = uiState.juzNumber,
                    pageNumber = uiState.pageNumber,
                    onMenuClick = onMenuClick,
                    onSettingsClick = { showDebug = !showDebug },
                    onJumpToPageClick = { showJumpDialog = true }
                )
                GradientProgressBar(
                    progress = uiState.progress,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    height = 4.dp
                )
            }
        },
        bottomBar = {
            MushafBottomBar(
                isListening = uiState.isListening,
                isComplete = uiState.isComplete,
                isHideMode = uiState.isHideMode,
                onToggleListening = viewModel::toggleListening,
                onReset = viewModel::resetPage,
                onToggleHideMode = viewModel::toggleHideMode,
                onSkipWord = viewModel::skipWord,
                onSkipVerse = viewModel::skipVerse,
                onSwitchToSingleAyah = {
                    onNavigate("recitation/${uiState.currentSurahNumber}/${uiState.currentAyahNumber}")
                }
            )
        }
    ) { padding ->
        // Always keep the pager in composition to prevent swipe-stuck issues
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) { pageIndex ->
                val pageNum = pageIndex + 1
                if (uiState.isLoading && pageNum == uiState.pageNumber) {
                    // Only show spinner on the very first load
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = primary)
                    }
                } else if (pageNum == uiState.pageNumber) {
                    // Current interactive page — use live uiState
                    MushafPageContent(
                        page = uiState.page,
                        wordStates = uiState.wordStates,
                        isHideMode = uiState.isHideMode,
                        dFontSize = dFontSize,
                        dHPadding = dHPadding,
                        dLineHeight = dLineHeight,
                        dSpaceBetween = dSpaceBetween,
                        dVerticalDist = dVerticalDist
                    )
                } else {
                    // Adjacent page — render from display cache if available
                    val cached = pageDisplayCache[pageNum]
                    if (cached != null) {
                        MushafPageContent(
                            page = cached.page,
                            wordStates = cached.wordStates,
                            isHideMode = uiState.isHideMode,
                            dFontSize = dFontSize,
                            dHPadding = dHPadding,
                            dLineHeight = dLineHeight,
                            dSpaceBetween = dSpaceBetween,
                            dVerticalDist = dVerticalDist
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = primary)
                        }
                    }
                }
            }
        }

        // ── Floating debug panel ──
        if (showDebug) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopEnd
            ) {
                androidx.compose.material3.Surface(
                    modifier = Modifier
                        .width(260.dp)
                        .padding(8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = mushafColors.mushafSurface.copy(alpha = 0.95f),
                    shadowElevation = 8.dp,
                    tonalElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Layout Controls", color = primary, style = MaterialTheme.typography.titleSmall)

                        // Font Size
                        Text("Font Size: ${"%.1f".format(dFontSize)}sp", color = mushafColors.mushafOnSurface, style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = dFontSize,
                            onValueChange = { dFontSize = it },
                            valueRange = 10f..40f,
                            modifier = Modifier.height(24.dp)
                        )

                        // Horizontal Padding
                        Text("H Padding: ${"%.0f".format(dHPadding)}dp", color = mushafColors.mushafOnSurface, style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = dHPadding,
                            onValueChange = { dHPadding = it },
                            valueRange = 0f..30f,
                            modifier = Modifier.height(24.dp)
                        )

                        // Line Height multiplier
                        Text("Line Height: ${"%.2f".format(dLineHeight)}x", color = mushafColors.mushafOnSurface, style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = dLineHeight,
                            onValueChange = { dLineHeight = it },
                            valueRange = 1.0f..3.0f,
                            modifier = Modifier.height(24.dp)
                        )

                        // SpaceBetween toggle (horizontal)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("H SpaceBetween", color = mushafColors.mushafOnSurface, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = dSpaceBetween, onCheckedChange = { dSpaceBetween = it })
                        }

                        // Vertical distribution toggle
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("V SpaceBetween", color = mushafColors.mushafOnSurface, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = dVerticalDist, onCheckedChange = { dVerticalDist = it })
                        }
                    }
                }
            }
        }
    }

    // ── Jump to Page / Surah / Ayah Dialog ──
    if (showJumpDialog) {
        JumpToPageDialog(
            currentPage = uiState.pageNumber,
            totalPages = uiState.totalPages,
            surahList = surahList,
            onJumpToPage = { page ->
                coroutineScope.launch { pagerState.animateScrollToPage(page - 1) }
                showJumpDialog = false
            },
            onJumpToSurah = { surahNumber ->
                viewModel.jumpToSurah(surahNumber)
                showJumpDialog = false
            },
            onJumpToAyah = { surahNumber, ayahNumber ->
                viewModel.jumpToAyah(surahNumber, ayahNumber)
                showJumpDialog = false
            },
            onDismiss = { showJumpDialog = false }
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// TOP BAR
// ═══════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MushafTopBar(
    surahNameArabic: String,
    juzNumber: Int,
    pageNumber: Int,
    onMenuClick: () -> Unit,
    onSettingsClick: () -> Unit = {},
    onJumpToPageClick: () -> Unit = {}
) {
    val primary = MaterialTheme.colorScheme.primary
    val mushafColors = MaterialTheme.hifzPathColors
    val textColor = mushafColors.mushafOnSurface

    TopAppBar(
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = mushafColors.mushafHeaderBg,
            titleContentColor = textColor
        ),
        navigationIcon = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                IconButton(onClick = onMenuClick) {
                    Icon(Icons.Default.Menu, contentDescription = "Menu", tint = primary)
                }
            }
        },
        title = {
            // Force RTL so Mushaf layout is always: Surah right, Page center, Juz left
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onJumpToPageClick() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Start (right in RTL): Surah name with decorative lines
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(1.dp)
                                .background(textColor.copy(alpha = 0.3f))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = surahNameArabic,
                            style = MaterialTheme.arabicTypography.ayahTextCompact.copy(
                                fontSize = 17.sp
                            ),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(1.dp)
                                .background(textColor.copy(alpha = 0.3f))
                        )
                    }

                    // Center: Page number in ornamental circle — fixed size, always centered
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .border(
                                width = 1.5.dp,
                                color = primary.copy(alpha = 0.5f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$pageNumber",
                            style = MaterialTheme.typography.labelLarge,
                            color = primary
                        )
                    }

                    // End (left in RTL): Juz label
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "الجزء $juzNumber",
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        },
        actions = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                IconButton(onClick = onSettingsClick) {
                    Icon(Icons.Default.Settings, contentDescription = "Adjust layout", tint = primary)
                }
            }
        }
    )
}

// ═══════════════════════════════════════════════════════════════
// PAGE CONTENT — Edge-to-edge vertical distribution
// ═══════════════════════════════════════════════════════════════

@Composable
private fun MushafPageContent(
    page: com.hifzpath.core.model.MushafPage?,
    wordStates: List<WordUiModel>,
    isHideMode: Boolean = false,
    dFontSize: Float = 20f,
    dHPadding: Float = 10f,
    dLineHeight: Float = 1.6f,
    dSpaceBetween: Boolean = true,
    dVerticalDist: Boolean = true
) {
    if (page == null) return

    // Load the QCF page-specific font (one font per Mushaf page)
    val qcfFontFamily = rememberQcfFontFamily(page.pageNumber)

    val isCenteredPage = page.pageNumber <= 2

    // Use BoxWithConstraints to obtain available width for responsive font scaling
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        // Pages 1-2: scale font proportionally to screen width so text never overflows.
        // Reference width 360dp is the threshold where 31sp fits comfortably.
        val effectiveFontSize = if (isCenteredPage) {
            val scaleFactor = (maxWidth.value / 360f).coerceAtMost(1f)
            (31f * scaleFactor).coerceAtLeast(18f)
        } else {
            dFontSize
        }

        var wordOffset = 0

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (dVerticalDist || isCenteredPage) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.Center
            }
        ) {
            for ((lineIndex, line) in page.lines.withIndex()) {
                key(lineIndex) {
                    when (line) {
                        is MushafLine.SurahHeader -> {
                            SurahHeaderLine(
                                surahName = line.surahName,
                                fontSizeSp = effectiveFontSize
                            )
                        }

                        is MushafLine.Bismillah -> {
                            BismillahLine(
                                text = line.text,
                                qcfText = line.qcfText,
                                qcfFontFamily = qcfFontFamily,
                                fontSizeSp = effectiveFontSize * 0.75f
                            )
                        }

                        is MushafLine.AyahLine -> {
                            val wordsInLine = line.words.size
                            val lineWordStates = if (wordOffset + wordsInLine <= wordStates.size) {
                                wordStates.subList(wordOffset, wordOffset + wordsInLine)
                            } else {
                                emptyList()
                            }
                            wordOffset += wordsInLine

                            MushafTextLine(
                                wordModels = lineWordStates,
                                qcfFontFamily = qcfFontFamily,
                                isHideMode = isHideMode,
                                fontSizeSp = effectiveFontSize,
                                dHPadding = dHPadding,
                                dLineHeight = dLineHeight,
                                dSpaceBetween = dSpaceBetween
                            )
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// LINE COMPONENTS
// ═══════════════════════════════════════════════════════════════

@Composable
private fun SurahHeaderLine(surahName: String, fontSizeSp: Float) {
    val mushafColors = MaterialTheme.hifzPathColors
    val headerFontSp = (fontSizeSp * 0.85f).coerceIn(12f, 20f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(mushafColors.mushafHeaderBg)
            .border(1.dp, mushafColors.mushafOnSurface.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
            .padding(vertical = 3.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "سورة $surahName",
            style = MaterialTheme.arabicTypography.ayahTextCompact.copy(
                fontSize = headerFontSp.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = mushafColors.mushafOnSurface,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BismillahLine(
    text: String,
    qcfText: String?,
    qcfFontFamily: FontFamily?,
    fontSizeSp: Float
) {
    val mushafColors = MaterialTheme.hifzPathColors

    // Always use standard Arabic text for bismillah, as QCF page fonts may
    // not include the basmala glyphs for pages where basmala doesn't normally appear.
    val displayText = text.ifEmpty { "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ" }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = displayText,
            style = MaterialTheme.arabicTypography.wordChip.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.35f).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = mushafColors.mushafOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MushafTextLine(
    wordModels: List<WordUiModel>,
    qcfFontFamily: FontFamily?,
    isHideMode: Boolean = false,
    fontSizeSp: Float,
    dHPadding: Float = 10f,
    dLineHeight: Float = 1.6f,
    dSpaceBetween: Boolean = true
) {
    if (wordModels.isEmpty()) return

    val colors = MaterialTheme.hifzPathColors
    val primary = MaterialTheme.colorScheme.primary

    val useQcf = qcfFontFamily != null && wordModels.all { it.qcfText.isNotEmpty() }

    // Consistent line height across QCF and standard modes to prevent layout shifts
    val lineHeightSp = (fontSizeSp * dLineHeight).sp

    if (useQcf) {
        // ── QCF mode: render with page-specific font for perfect justification ──
        // Each word's qcfText is a glyph mapped to the page font, producing
        // the exact Madinah Mushaf layout with Kashida baked in.
        val isShortLine = wordModels.size <= 3
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = dHPadding.dp),
            horizontalArrangement = if (isShortLine) Arrangement.Center else if (dSpaceBetween) Arrangement.SpaceBetween else Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            wordModels.forEach { word ->
                key(word.location) {
                    val isHidden = word.state == WordState.HIDDEN ||
                            (word.state == WordState.ACTIVE && isHideMode)

                    val textColor = when {
                        isHidden -> Color.Transparent
                        else -> when (word.state) {
                            WordState.PENDING -> colors.mushafOnSurface
                            WordState.CORRECT -> colors.wordCorrect
                            WordState.ACTIVE -> colors.mushafOnSurface
                            WordState.WRONG -> colors.wordWrong
                            WordState.MISSING -> colors.wordMissing
                            WordState.REVEALED -> colors.wordRevealed
                            WordState.HIDDEN -> Color.Transparent
                            WordState.INSERTED -> colors.wordWrong
                        }
                    }

                    val decoration = if (word.state == WordState.ACTIVE && !word.isEndOfAyah && !isHideMode)
                        TextDecoration.Underline else TextDecoration.None

                    val activeModifier = if (word.state == WordState.ACTIVE && word.isEndOfAyah && !isHideMode) {
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(primary.copy(alpha = 0.15f))
                    } else {
                        Modifier
                    }

                    // Hidden end-of-ayah: split "wordGlyph SPACE verseGlyph",
                    // hide the word part, show verse marker (white=unrecited, green=recited).
                    if (isHidden && word.isEndOfAyah && " " in word.qcfText) {
                        val spaceIdx = word.qcfText.indexOf(' ')
                        val wordPart = word.qcfText.substring(0, spaceIdx + 1)
                        val versePart = word.qcfText.substring(spaceIdx + 1)
                        val verseColor = if (word.state == WordState.CORRECT || word.state == WordState.REVEALED)
                            colors.wordCorrect else colors.mushafOnSurface
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color.Transparent)) { append(wordPart) }
                                withStyle(SpanStyle(color = verseColor)) { append(versePart) }
                            },
                            style = TextStyle(
                                fontFamily = qcfFontFamily,
                                fontSize = fontSizeSp.sp,
                                lineHeight = lineHeightSp,
                                textDirection = TextDirection.Rtl,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    } else {
                        Text(
                            text = word.qcfText,
                            style = TextStyle(
                                fontFamily = qcfFontFamily,
                                fontSize = fontSizeSp.sp,
                                lineHeight = lineHeightSp,
                                textDirection = TextDirection.Rtl,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = textColor,
                            textDecoration = decoration,
                            maxLines = 1,
                            softWrap = false,
                            modifier = activeModifier
                        )
                    }
                }
            }
        }
    } else {
        // ── Fallback: standard Uthmani text rendering ──
        val isShortLine = wordModels.size <= 3

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = dHPadding.dp),
            horizontalArrangement = if (isShortLine) Arrangement.Center else if (dSpaceBetween) Arrangement.SpaceBetween else Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            wordModels.forEach { word ->
                key(word.location) {
                    val isHidden = word.state == WordState.HIDDEN ||
                            (word.state == WordState.ACTIVE && isHideMode)

                    val textColor = when (word.state) {
                        WordState.PENDING -> colors.mushafOnSurface
                        WordState.CORRECT -> colors.wordCorrect
                        WordState.ACTIVE -> if (isHideMode) Color.Transparent else colors.mushafOnSurface
                        WordState.WRONG -> colors.wordWrong
                        WordState.MISSING -> colors.wordMissing
                        WordState.REVEALED -> colors.wordRevealed
                        WordState.HIDDEN -> Color.Transparent
                        WordState.INSERTED -> colors.wordWrong
                    }

                    val annotatedText = buildAnnotatedString {
                        if (word.state == WordState.ACTIVE && !isHideMode) {
                            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                                append(word.text)
                            }
                        } else if (isHidden) {
                            withStyle(SpanStyle(color = Color.Transparent)) {
                                append(word.text)
                            }
                        } else {
                            append(word.text)
                        }
                        if (word.isEndOfAyah) {
                            // Verse numbers stay visible even in hide mode
                            withStyle(SpanStyle(color = primary, fontSize = (fontSizeSp * 0.65f).sp, textDecoration = TextDecoration.None)) {
                                append(" ﴿${toArabicNumber(word.ayahNumber)}﴾")
                            }
                        }
                    }

                    Text(
                        text = annotatedText,
                        style = MaterialTheme.arabicTypography.wordChip.copy(
                            fontSize = fontSizeSp.sp,
                            lineHeight = lineHeightSp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = if (isShortLine) Modifier.padding(horizontal = 8.dp) else Modifier
                    )
                }
            }
        }
    }
}

/** Convert an integer to Arabic-Indic numeral string. */
@Suppress("unused")
private fun toArabicNumber(number: Int): String {
    val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return number.toString().map { arabicDigits[it - '0'] }.joinToString("")
}

// ═══════════════════════════════════════════════════════════════
// BOTTOM BAR
// ═══════════════════════════════════════════════════════════════

@Composable
private fun MushafBottomBar(
    isListening: Boolean,
    isComplete: Boolean,
    isHideMode: Boolean,
    onToggleListening: () -> Unit,
    onReset: () -> Unit,
    onToggleHideMode: () -> Unit,
    onSkipWord: () -> Unit,
    onSkipVerse: () -> Unit,
    onSwitchToSingleAyah: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary

    val mushafColors = MaterialTheme.hifzPathColors

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(mushafColors.mushafHeaderBg)
        ) {
            // Glowing gradient line at top (matching main bottom bar style)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                primary.copy(alpha = 0.4f),
                                primary.copy(alpha = 0.6f),
                                primary.copy(alpha = 0.4f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Controls: left (hide) | center (mic) | right (skip/reset)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left zone — weight(1f) guarantees equal width with right zone
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row {
                        IconButton(onClick = onToggleHideMode) {
                            Icon(
                                imageVector = if (isHideMode) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (isHideMode) "Show words" else "Hide mode",
                                tint = primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = onSwitchToSingleAyah) {
                            Icon(
                                imageVector = Icons.Default.FilterNone,
                                contentDescription = "Single ayah view",
                                tint = primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Center: Record button (measured first, then remaining space split equally)
                MushafRecordButton(
                    isListening = isListening,
                    isComplete = isComplete,
                    onClick = onToggleListening
                )

                // Right zone — weight(1f) matches left zone width exactly
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Row {
                        IconButton(onClick = onSkipWord) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Skip word",
                                tint = primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = onSkipVerse) {
                            Icon(
                                Icons.Default.FastForward,
                                contentDescription = "Skip verse",
                                tint = primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = onReset) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Reset",
                                tint = primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MushafRecordButton(
    isListening: Boolean,
    isComplete: Boolean,
    onClick: () -> Unit
) {
    // Pulse animation when listening
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            isComplete -> MaterialTheme.hifzPathColors.wordCorrect
            isListening -> Color(0xFFDC3545)
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(300),
        label = "record_bg"
    )

    IconButton(
        onClick = onClick,
        enabled = !isComplete,
        modifier = Modifier
            .size(56.dp)
            .scale(if (isListening) pulseScale else 1f)
            .clip(CircleShape)
            .background(bgColor)
    ) {
        Icon(
            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
            contentDescription = if (isListening) "Stop recording" else "Start recording",
            tint = Color.White,
            modifier = Modifier.size(28.dp)
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// JUMP TO PAGE / SURAH / AYAH DIALOG
// ═══════════════════════════════════════════════════════════════

@Composable
private fun JumpToPageDialog(
    currentPage: Int,
    totalPages: Int,
    surahList: List<SurahInfo>,
    onJumpToPage: (Int) -> Unit,
    onJumpToSurah: (Int) -> Unit,
    onJumpToAyah: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var pageInput by remember { mutableStateOf(currentPage.toString()) }
    // 0 = page, 1 = surah, 2 = ayah
    var selectedTab by remember { mutableIntStateOf(0) }
    var surahSearchQuery by remember { mutableStateOf("") }
    // Ayah tab state
    var selectedSurahForAyah by remember { mutableStateOf<SurahInfo?>(null) }
    var ayahInput by remember { mutableStateOf("1") }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val primary = MaterialTheme.colorScheme.primary

    val mushafColors = MaterialTheme.hifzPathColors

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = mushafColors.mushafSurface,
        titleContentColor = primary,
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isRtl) "الانتقال" else "Jump to",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        Triple(0, "صفحة", "Page"),
                        Triple(1, "سورة", "Surah"),
                        Triple(2, "آية", "Ayah"),
                        Triple(3, "جزء", "Juz")
                    ).forEach { (index, ar, en) ->
                        TextButton(
                            onClick = {
                                selectedTab = index
                                surahSearchQuery = ""
                                if (index != 2) selectedSurahForAyah = null
                            }
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = ar,
                                    color = if (selectedTab == index) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = en,
                                    color = if (selectedTab == index) primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        },
        text = {
            when (selectedTab) {
                0 -> {
                    // ── Page tab ──
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TextField(
                            value = pageInput,
                            onValueChange = { newVal ->
                                if (newVal.all { it.isDigit() } && newVal.length <= 3) {
                                    pageInput = newVal
                                }
                            },
                            label = {
                                Text(if (isRtl) "رقم الصفحة (1-$totalPages)" else "Page number (1-$totalPages)")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    val page = pageInput.toIntOrNull()
                                    if (page != null && page in 1..totalPages) {
                                        onJumpToPage(page)
                                    }
                                }
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                1 -> {
                    // ── Surah tab ──
                    Column {
                        TextField(
                            value = surahSearchQuery,
                            onValueChange = { surahSearchQuery = it },
                            label = { Text(if (isRtl) "بحث عن سورة" else "Search surah") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        val filteredSurahs = filterSurahs(surahList, surahSearchQuery)
                        LazyColumn(modifier = Modifier.heightIn(max = 350.dp)) {
                            items(filteredSurahs) { surah ->
                                SurahListItem(surah = surah) {
                                    onJumpToSurah(surah.number)
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // ── Juz tab ──
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        modifier = Modifier.heightIn(max = 350.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(30) { index ->
                            val juzNumber = index + 1
                            TextButton(
                                onClick = { onJumpToPage(JUZ_START_PAGES[index]) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(primary.copy(alpha = 0.08f))
                            ) {
                                Text(
                                    text = "$juzNumber",
                                    color = primary,
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // ── Ayah tab ──
                    if (selectedSurahForAyah == null) {
                        Column {
                            Text(
                                text = if (isRtl) "اختر سورة أولاً" else "Select a surah first",
                                color = primary.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            TextField(
                                value = surahSearchQuery,
                                onValueChange = { surahSearchQuery = it },
                                label = { Text(if (isRtl) "بحث عن سورة" else "Search surah") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            val filteredSurahs = filterSurahs(surahList, surahSearchQuery)
                            LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                                items(filteredSurahs) { surah ->
                                    SurahListItem(surah = surah, showAyahCount = true) {
                                        selectedSurahForAyah = surah
                                        ayahInput = "1"
                                        surahSearchQuery = ""
                                    }
                                }
                            }
                        }
                    } else {
                        val surah = selectedSurahForAyah!!
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            // Selected surah header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(primary.copy(alpha = 0.1f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = surah.name,
                                        color = primary,
                                        style = MaterialTheme.arabicTypography.ayahTextCompact.copy(fontSize = 16.sp)
                                    )
                                    Text(
                                        text = surah.englishName,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                TextButton(onClick = { selectedSurahForAyah = null }) {
                                    Text(if (isRtl) "تغيير" else "Change")
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            TextField(
                                value = ayahInput,
                                onValueChange = { newVal ->
                                    if (newVal.all { it.isDigit() } && newVal.length <= 3) {
                                        ayahInput = newVal
                                    }
                                },
                                label = {
                                    Text(
                                        if (isRtl) "رقم الآية (1-${surah.totalAyahs})"
                                        else "Ayah number (1-${surah.totalAyahs})"
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val ayah = ayahInput.toIntOrNull()
                                        if (ayah != null && ayah in 1..surah.totalAyahs) {
                                            onJumpToAyah(surah.number, ayah)
                                        }
                                    }
                                ),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (selectedTab) {
                0 -> {
                    TextButton(onClick = {
                        val page = pageInput.toIntOrNull()
                        if (page != null && page in 1..totalPages) {
                            onJumpToPage(page)
                        }
                    }) {
                        Text(if (isRtl) "انتقال" else "Go")
                    }
                }
                2 -> {
                    if (selectedSurahForAyah != null) {
                        val surah = selectedSurahForAyah!!
                        TextButton(onClick = {
                            val ayah = ayahInput.toIntOrNull()
                            if (ayah != null && ayah in 1..surah.totalAyahs) {
                                onJumpToAyah(surah.number, ayah)
                            }
                        }) {
                            Text(if (isRtl) "انتقال وابدأ" else "Go & Start")
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isRtl) "إلغاء" else "Cancel")
            }
        }
    )
}

// ═══════════════════════════════════════════════════════════════
// DIALOG HELPER COMPONENTS
// ═══════════════════════════════════════════════════════════════

// Standard Madani Mushaf: first page number for each of the 30 Juz
private val JUZ_START_PAGES = intArrayOf(
    1, 22, 42, 62, 82, 102, 121, 142, 162, 182,
    201, 222, 242, 262, 282, 302, 322, 342, 362, 382,
    402, 422, 442, 462, 482, 502, 522, 542, 562, 582
)

/** Filter surahs by search query (number, Arabic name, or English name). */
private fun filterSurahs(surahList: List<SurahInfo>, query: String): List<SurahInfo> {
    if (query.isBlank()) return surahList
    return surahList.filter {
        it.name.contains(query) ||
                it.englishName.contains(query, ignoreCase = true) ||
                it.number.toString() == query
    }
}

/** A surah item row with clean bilingual display: number badge, Arabic name, English name. */
@Composable
private fun SurahListItem(
    surah: SurahInfo,
    showAyahCount: Boolean = false,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Number badge
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${surah.number}",
                color = primary,
                style = MaterialTheme.typography.labelMedium
            )
        }
        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = surah.name,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.arabicTypography.ayahTextCompact.copy(fontSize = 16.sp)
            )
            Text(
                text = surah.englishName,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (showAyahCount) {
            Text(
                text = "${surah.totalAyahs}",
                color = primary.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
