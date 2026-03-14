package com.hifzpath.feature.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.ui.components.GradientProgressBar
import com.hifzpath.core.ui.components.HifzPathCard
import com.hifzpath.core.ui.components.PageBackground
import com.hifzpath.core.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SurahDetailScreen(
    onBackClick: () -> Unit,
    onStartRecitation: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onNavigateToMushaf: (surahNumber: Int, ayahNumber: Int) -> Unit = onStartRecitation,
    onStartMemorizeReview: (surahNumber: Int, ayahNumber: Int) -> Unit = { _, _ -> },
    viewModel: SurahDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Reset dialog state
    var showResetDialog by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var resetRecitation by remember { mutableStateOf(false) }
    var resetMemorization by remember { mutableStateOf(false) }

    PageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            SurahDetailTopBar(
                onBackClick = onBackClick,
                onResetClick = { showResetDialog = true }
            )

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
            } else {
                val surah = uiState.surahInfo ?: return@Column
                val progress = uiState.surahProgress

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    // Surah header card
                    item {
                        SurahHeaderCard(
                            surahNumber = surah.number,
                            arabicName = surah.name,
                            englishName = surah.englishName,
                            totalAyahs = surah.totalAyahs,
                            revelationType = surah.revelationType,
                            khatmCount = progress?.khatmCount ?: 0,
                            memorizedKhatms = progress?.memorizedKhatmCount ?: 0,
                            lastActivityAt = progress?.lastActivityAt ?: 0L
                        )
                    }

                    // Quick action buttons
                    item {
                        QuickActionRow(
                            isFullyRecited = uiState.isFullyRecited,
                            continueAyah = uiState.continueAyah,
                            surahNumber = surah.number,
                            onNavigateToMushaf = onNavigateToMushaf,
                            onStartMemorizeReview = onStartMemorizeReview
                        )
                    }

                    // Smart resume: continue from latest + missing ayahs
                    if (uiState.missingAyahRanges.isNotEmpty() || uiState.nextAyah > 1) {
                        item {
                            SmartResumeSection(
                                nextAyah = uiState.nextAyah,
                                missingAyahRanges = uiState.missingAyahRanges,
                                firstMissingAyah = uiState.firstMissingAyah,
                                surahNumber = surah.number,
                                onStartRecitation = onStartRecitation
                            )
                        }
                    }

                    // Recitation & Memorization progress side by side
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProgressSection(
                                title = stringResource(R.string.recitation_progress),
                                completed = progress?.completedAyahs ?: 0,
                                total = surah.totalAyahs,
                                progress = progress?.completionPercentage ?: 0f,
                                gradient = ProgressGradient,
                                modifier = Modifier.weight(1f)
                            )
                            ProgressSection(
                                title = stringResource(R.string.memorization_progress),
                                completed = progress?.memorizedAyahs ?: 0,
                                total = surah.totalAyahs,
                                progress = progress?.memorizedPercentage ?: 0f,
                                gradient = GoldGradient,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Ayah chips grid
                    item {
                        AyahChipsSection(
                            chips = uiState.ayahChips,
                            surahNumber = surah.number,
                            onAyahClick = { ayahNumber ->
                                onStartRecitation(surah.number, ayahNumber)
                            }
                        )
                    }
                }
            }
        }

        // Reset Stats Dialog (per-surah)
        if (showResetDialog) {
            ResetSurahDialog(
                surahName = uiState.surahInfo?.let { surah ->
                    val isArabic = LocalConfiguration.current.locales[0].language == "ar"
                    if (isArabic) surah.name else surah.englishName
                } ?: "",
                resetRecitation = resetRecitation,
                onResetRecitationChange = { resetRecitation = it },
                resetMemorization = resetMemorization,
                onResetMemorizationChange = { resetMemorization = it },
                onDismiss = {
                    showResetDialog = false
                    resetRecitation = false
                    resetMemorization = false
                },
                onConfirm = {
                    showResetDialog = false
                    showConfirmDialog = true
                }
            )
        }

        // Confirm Reset Dialog with permanent-deletion checkbox
        if (showConfirmDialog) {
            ConfirmResetDialog(
                onDismiss = {
                    showConfirmDialog = false
                    resetRecitation = false
                    resetMemorization = false
                },
                onConfirm = {
                    showConfirmDialog = false
                    viewModel.onResetSurahProgress(
                        resetRecitation = resetRecitation,
                        resetMemorization = resetMemorization
                    )
                    resetRecitation = false
                    resetMemorization = false
                }
            )
        }
    }
}

// ── Top Bar ──

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SurahDetailTopBar(
    onBackClick: () -> Unit,
    onResetClick: () -> Unit
) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = stringResource(R.string.surah_progress),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back)
                )
            }
        },
        actions = {
            IconButton(onClick = onResetClick) {
                Icon(
                    imageVector = Icons.Default.RestartAlt,
                    contentDescription = stringResource(R.string.reset_progress),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = Color.Transparent
        )
    )
}

// ── Surah Header ──

@Composable
private fun SurahHeaderCard(
    surahNumber: Int,
    arabicName: String,
    englishName: String,
    totalAyahs: Int,
    revelationType: String,
    khatmCount: Int,
    memorizedKhatms: Int,
    lastActivityAt: Long
) {
    HifzPathCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left column: Completions + Memorized
            Column(
                modifier = Modifier.weight(0.25f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeaderStatItem(
                    value = "$khatmCount",
                    label = stringResource(R.string.stat_khatms)
                )
                HeaderStatItem(
                    value = "$memorizedKhatms",
                    label = stringResource(R.string.stat_mem_khatms)
                )
            }

            // Center column: Surah info
            Column(
                modifier = Modifier.weight(0.5f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$surahNumber",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = arabicName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = englishName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.surah_info, totalAyahs, revelationType),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Right column: Last Active
            Column(
                modifier = Modifier.weight(0.25f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                HeaderStatItem(
                    value = if (lastActivityAt > 0) formatDateTime(lastActivityAt) else "—",
                    label = stringResource(R.string.stat_last_activity)
                )
            }
        }
    }
}

@Composable
private fun HeaderStatItem(value: String, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ── Quick Actions ──

@Composable
private fun QuickActionRow(
    isFullyRecited: Boolean,
    continueAyah: Int,
    surahNumber: Int,
    onNavigateToMushaf: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onStartMemorizeReview: (surahNumber: Int, ayahNumber: Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = { onNavigateToMushaf(surahNumber, continueAyah) },
            modifier = Modifier.weight(1f).fillMaxHeight(),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = if (isFullyRecited) Icons.Default.Refresh else Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isFullyRecited) stringResource(R.string.review)
                else stringResource(R.string.continue_from_ayah, continueAyah),
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        OutlinedButton(
            onClick = { onStartMemorizeReview(surahNumber, 1) },
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Secondary
            ),
            border = ButtonDefaults.outlinedButtonBorder.copy(
                brush = androidx.compose.ui.graphics.SolidColor(Secondary)
            )
        ) {
            Icon(
                imageVector = Icons.Default.VisibilityOff,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.memorize_review),
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ── Smart Resume ──

@Composable
private fun SmartResumeSection(
    nextAyah: Int,
    missingAyahRanges: List<IntRange>,
    firstMissingAyah: Int?,
    surahNumber: Int,
    onStartRecitation: (surahNumber: Int, ayahNumber: Int) -> Unit
) {
    HifzPathCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Continue from latest ayah
            if (nextAyah > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onStartRecitation(surahNumber, nextAyah) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.continue_next_ayah, nextAyah),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary
                    )
                }
            }

            // Missing ayahs indicator
            if (missingAyahRanges.isNotEmpty() && firstMissingAyah != null) {
                if (nextAyah > 1) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
                val rangesText = missingAyahRanges.joinToString(", ") { range ->
                    if (range.first == range.last) "${range.first}"
                    else "${range.first}–${range.last}"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onStartRecitation(surahNumber, firstMissingAyah) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.missing_ayahs),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Secondary
                        )
                        Text(
                            text = rangesText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// ── Progress Section ──

@Composable
private fun ProgressSection(
    title: String,
    completed: Int,
    total: Int,
    progress: Float,
    gradient: androidx.compose.ui.graphics.Brush,
    modifier: Modifier = Modifier
) {
    val percentInt = (progress * 100).toInt()
    val percentColor = androidx.compose.ui.graphics.lerp(
        MaterialTheme.colorScheme.onSurfaceVariant,
        Primary,
        progress.coerceIn(0f, 1f)
    )

    HifzPathCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            GradientProgressBar(
                progress = progress,
                modifier = Modifier.fillMaxWidth(),
                gradient = gradient,
                height = 10.dp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "\u200E$completed / $total - $percentInt%",
                style = MaterialTheme.typography.bodySmall,
                color = percentColor,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

// ── Ayah Chips Grid ──

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AyahChipsSection(
    chips: List<AyahChipData>,
    surahNumber: Int,
    onAyahClick: (ayahNumber: Int) -> Unit
) {
    HifzPathCard(modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.ayah_progress_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            // Legend
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendItem(color = Primary, label = stringResource(R.string.legend_recited))
                LegendItem(color = Secondary, label = stringResource(R.string.legend_memorized))
                LegendItem(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    label = stringResource(R.string.legend_unvisited)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                chips.forEach { chip ->
                    AyahChip(chip = chip, onClick = { onAyahClick(chip.ayahNumber) })
                }
            }
        }
    }
}

@Composable
private fun AyahChip(chip: AyahChipData, onClick: () -> Unit) {
    val bgColor = when (chip.state) {
        AyahChipState.MEMORIZED -> Secondary
        AyahChipState.RECITED -> Primary
        AyahChipState.UNVISITED -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = when (chip.state) {
        AyahChipState.MEMORIZED, AyahChipState.RECITED -> Color.White
        AyahChipState.UNVISITED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${chip.ayahNumber}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ── Reset Dialogs ──

@Composable
private fun ResetSurahDialog(
    surahName: String,
    resetRecitation: Boolean,
    onResetRecitationChange: (Boolean) -> Unit,
    resetMemorization: Boolean,
    onResetMemorizationChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val anySelected = resetRecitation || resetMemorization

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.reset_surah_progress, surahName),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.reset_surah_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                ResetCheckboxRow(
                    label = stringResource(R.string.reset_recitation),
                    checked = resetRecitation,
                    onCheckedChange = onResetRecitationChange
                )
                ResetCheckboxRow(
                    label = stringResource(R.string.reset_memorization),
                    checked = resetMemorization,
                    onCheckedChange = onResetMemorizationChange
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = anySelected,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(
                    stringResource(R.string.reset_yes),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun ConfirmResetDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    var confirmed by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.reset_confirm_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.reset_confirm_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ResetCheckboxRow(
                    label = stringResource(R.string.reset_confirm_checkbox),
                    checked = confirmed,
                    onCheckedChange = { confirmed = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = confirmed,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(
                    stringResource(R.string.reset_yes),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun ResetCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.error,
                checkmarkColor = MaterialTheme.colorScheme.onError
            )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// ── Helpers ──

private fun formatDateTime(timestampMs: Long): String {
    return SimpleDateFormat("dd MMM yyyy\nhh:mm a", Locale.getDefault()).format(Date(timestampMs))
}
