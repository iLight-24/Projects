package com.hifzpath.feature.progress

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook

import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.ui.components.*
import com.hifzpath.core.ui.theme.*

@Composable
fun ProgressScreen(
    onMenuClick: () -> Unit = {},
    onSurahClick: (surahNumber: Int) -> Unit = {},
    onNavigate: (String) -> Unit = {},
    viewModel: ProgressViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()
            HifzPathTopBar(
                topBarState = topBarState,
                title = stringResource(R.string.progress_title),
                subtitle = stringResource(R.string.surahs_section),
                onMenuClick = onMenuClick,
                onProfileClick = { onNavigate("profile") }
            )

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                item {
                    ProgressTabSelector(
                        selectedTab = uiState.selectedTab,
                        onTabSelected = { viewModel.selectTab(it) }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                item {
                    if (uiState.selectedTab == ProgressTab.RECITATION) {
                        RecitationProgressCard(uiState)
                    } else {
                        MemorizationProgressCard(uiState)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionHeader(title = stringResource(R.string.surahs_section))
                }

                itemsIndexed(
                    uiState.surahProgressList,
                    key = { _, it -> it.surah.number }
                ) { _, item ->
                    SurahProgressCard(
                        item = item,
                        isMemorizationTab = uiState.selectedTab == ProgressTab.MEMORIZATION,
                        onClick = { onSurahClick(item.surah.number) }
                    )
                }
                }
            }
        }


    }
}

// ── Tab Selector ──

@Composable
private fun ProgressTabSelector(
    selectedTab: ProgressTab,
    onTabSelected: (ProgressTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ProgressTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) {
                    if (tab == ProgressTab.RECITATION) Primary else Secondary
                } else Color.Transparent,
                animationSpec = tween(250),
                label = "tabBg"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White
                else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(250),
                label = "tabText"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
                    .clickable { onTabSelected(tab) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (tab == ProgressTab.RECITATION)
                            Icons.Default.MenuBook else Icons.Default.AutoStories,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(
                            if (tab == ProgressTab.RECITATION)
                                R.string.tab_recitation else R.string.tab_memorization
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor
                    )
                }
            }
        }
    }
}

// ── Progress Cards ──

@Composable
private fun RecitationProgressCard(state: ProgressUiState) {
    HifzPathCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.recitation_progress),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${(state.overallProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            GradientProgressBar(
                progress = state.overallProgress,
                modifier = Modifier.fillMaxWidth(),
                gradient = ProgressGradient,
                height = 12.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                stringResource(R.string.ayah_count, state.totalCompleted, state.totalAyahs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem(
                    label = stringResource(R.string.stat_started),
                    value = "${state.surahsStarted}",
                    icon = Icons.Default.MenuBook,
                    modifier = Modifier.weight(1f),
                    description = stringResource(R.string.stat_started_desc)
                )
                StatItem(
                    label = stringResource(R.string.stat_completed),
                    value = "${state.surahsCompleted}",
                    icon = Icons.Default.CheckCircle,
                    modifier = Modifier.weight(1f),
                    description = stringResource(R.string.stat_completed_desc)
                )
                StatItem(
                    label = stringResource(R.string.stat_khatms),
                    value = "${state.totalKhatms}",
                    icon = Icons.Default.Star,
                    modifier = Modifier.weight(1f),
                    description = stringResource(R.string.stat_khatms_desc)
                )
            }
        }
    }
}

@Composable
private fun MemorizationProgressCard(state: ProgressUiState) {
    HifzPathCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.memorization_progress),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${(state.memorizedProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Secondary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            GradientProgressBar(
                progress = state.memorizedProgress,
                modifier = Modifier.fillMaxWidth(),
                gradient = GoldGradient,
                height = 12.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                stringResource(R.string.ayah_memorized_count, state.totalMemorized, state.totalAyahs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem(
                    label = stringResource(R.string.stat_memorized),
                    value = "${state.surahsMemorized}",
                    icon = Icons.Default.AutoStories,
                    modifier = Modifier.weight(1f),
                    description = stringResource(R.string.stat_memorized_desc)
                )
                StatItem(
                    label = stringResource(R.string.stat_mem_khatms),
                    value = "${state.totalMemorizationKhatms}",
                    icon = Icons.Default.Star,
                    modifier = Modifier.weight(1f),
                    description = stringResource(R.string.stat_khatms_desc)
                )
            }
        }
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ── Surah Card ──

@Composable
private fun SurahProgressCard(
    item: SurahProgressItem,
    isMemorizationTab: Boolean,
    onClick: () -> Unit
) {
    val percent = if (isMemorizationTab) item.memorizedPercent else item.completionPercent
    val isComplete = percent >= 1f
    val isArabic = LocalConfiguration.current.locales[0].language == "ar"
    val primaryName = if (isArabic) item.surah.name else item.surah.englishName
    val secondaryName = if (isArabic) item.surah.englishName else item.surah.name
    val accentColor = if (isMemorizationTab) Secondary else Primary

    HifzPathCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = if (isComplete) accentColor else MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isComplete) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text(
                        text = "${item.surah.number}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDirection = if (isArabic) TextDirection.Rtl else TextDirection.Ltr
                    ),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = secondaryName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.width(72.dp)
            ) {
                Text(
                    text = "${(percent * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isComplete) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                GradientProgressBar(
                    progress = percent,
                    modifier = Modifier.fillMaxWidth(),
                    gradient = if (isComplete) GoldGradient
                        else if (isMemorizationTab) GoldGradient else ProgressGradient,
                    height = 6.dp
                )
            }
        }
    }
}


