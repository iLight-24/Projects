package com.hifzpath.feature.leaderboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.model.LeaderboardCategory
import com.hifzpath.core.model.LeaderboardEntry
import com.hifzpath.core.model.LeaderboardMetric
import com.hifzpath.core.model.LevelTier
import com.hifzpath.core.ui.components.HifzPathTopBar
import com.hifzpath.core.ui.components.PageBackground
import com.hifzpath.core.ui.theme.*
import com.hifzpath.core.ui.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(
    onMenuClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    viewModel: LeaderboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()

    PageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Top bar (unified) ──
            HifzPathTopBar(
                topBarState = topBarState,
                title = stringResource(id = R.string.title_leaderboard),
                subtitle = stringResource(id = R.string.subtitle_leaderboard),
                onMenuClick = onMenuClick,
                onPointsClick = { /* TODO: show points details */ },
                onProfileClick = { onNavigate("profile") }
            )

            // ── Category Tabs ──
            CategoryTabRow(
                selected = uiState.selectedCategory,
                onSelect = viewModel::selectCategory
            )

            // ── Metric Selector ──
            MetricSelector(
                selected = uiState.selectedMetric,
                onSelect = viewModel::selectMetric
            )

            // ── Content ──
            when {
                !uiState.isSignedIn -> SignInPrompt(onNavigate = onNavigate)
                uiState.isLoading -> LoadingState()
                uiState.isEmpty -> EmptyState(uiState.selectedCategory, uiState.selectedMetric)
                else -> PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = viewModel::refresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LeaderboardContent(uiState)
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════
// Category Tab Row
// ═══════════════════════════════════════════════

@Composable
private fun CategoryTabRow(
    selected: LeaderboardCategory,
    onSelect: (LeaderboardCategory) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LeaderboardCategory.entries.forEach { category ->
            val isSelected = category == selected
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) Primary else MaterialTheme.colorScheme.surfaceVariant,
                label = "categoryBg"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "categoryText"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bgColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) { onSelect(category) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = category.getLabel(),
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LeaderboardCategory.getLabel(): String {
    return when (this) {
        LeaderboardCategory.DAY -> stringResource(R.string.leaderboard_category_day)
        LeaderboardCategory.WEEK -> stringResource(R.string.leaderboard_category_week)
        LeaderboardCategory.MONTH -> stringResource(R.string.leaderboard_category_month)
        LeaderboardCategory.ALL_TIME -> stringResource(R.string.leaderboard_category_all_time)
    }
}

@Composable
private fun MetricSelector(
    selected: LeaderboardMetric,
    onSelect: (LeaderboardMetric) -> Unit
) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        LeaderboardMetric.entries.forEachIndexed { index, metric ->
            SegmentedButton(
                selected = metric == selected,
                onClick = { onSelect(metric) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = LeaderboardMetric.entries.size
                ),
                label = {
                    Text(
                        text = "${metric.icon} ${metric.getLabel()}",
                        fontSize = 13.sp,
                        fontWeight = if (metric == selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            )
        }
    }
}

@Composable
private fun LeaderboardMetric.getLabel(): String {
    return when (this) {
        LeaderboardMetric.WORDS -> stringResource(R.string.leaderboard_metric_words)
        LeaderboardMetric.AYAHS -> stringResource(R.string.leaderboard_metric_ayahs)
        LeaderboardMetric.POINTS -> stringResource(R.string.leaderboard_metric_points)
        LeaderboardMetric.LETTERS -> stringResource(R.string.leaderboard_metric_letters)
    }
}

// ═══════════════════════════════════════════════
// Main Content: Podium + List + User Bar
// ═══════════════════════════════════════════════

@Composable
private fun LeaderboardContent(state: LeaderboardUiState) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            // ── Podium (Top 3) ──
            if (state.topThree.isNotEmpty()) {
                item {
                    PodiumSection(
                        entries = state.topThree,
                        metric = state.selectedMetric
                    )
                }
            }

            // ── Divider + count ──
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.leaderboard_rankings),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.leaderboard_reciters_count, state.totalUsers),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── List (rank 4+) ──
            itemsIndexed(
                items = state.restOfList,
                key = { _, entry -> entry.uid }
            ) { _, entry ->
                LeaderboardRow(entry = entry, metric = state.selectedMetric)
            }
        }

        // ── Sticky current user bar ──
        state.currentUserEntry?.let { user ->
            CurrentUserBar(
                entry = user,
                metric = state.selectedMetric,
                distanceToNext = state.distanceToNextRank
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Podium Section (Top 3)
// ═══════════════════════════════════════════════

@Composable
private fun PodiumSection(
    entries: List<LeaderboardEntry>,
    metric: LeaderboardMetric
) {
    val first = entries.getOrNull(0)
    val second = entries.getOrNull(1)
    val third = entries.getOrNull(2)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            // 2nd place (left, shorter bar)
            second?.let {
                PodiumItem(
                    entry = it,
                    barHeight = 80.dp,
                    medal = "🥈",
                    barGradient = Brush.verticalGradient(listOf(SilverFirst, SilverSecond)),
                    metric = metric,
                    modifier = Modifier.weight(1f)
                )
            }
            // 1st place (center, tallest bar)
            first?.let {
                PodiumItem(
                    entry = it,
                    barHeight = 110.dp,
                    medal = "🥇",
                    barGradient = GoldGradient,
                    metric = metric,
                    modifier = Modifier.weight(1f)
                )
            }
            // 3rd place (right, shortest bar)
            third?.let {
                PodiumItem(
                    entry = it,
                    barHeight = 60.dp,
                    medal = "🥉",
                    barGradient = Brush.verticalGradient(listOf(BronzeFirst, BronzeSecond)),
                    metric = metric,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PodiumItem(
    entry: LeaderboardEntry,
    barHeight: androidx.compose.ui.unit.Dp,
    medal: String,
    barGradient: Brush,
    metric: LeaderboardMetric,
    modifier: Modifier = Modifier
) {
    val animatedHeight by animateFloatAsState(
        targetValue = barHeight.value,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "podiumHeight"
    )

    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Medal
        Text(text = medal, fontSize = 28.sp)

        Spacer(Modifier.height(4.dp))

        // Avatar circle with initials
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (entry.isCurrentUser) Primary
                    else MaterialTheme.colorScheme.primaryContainer
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = entry.displayName.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (entry.isCurrentUser) OnPrimary
                    else MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }

        Spacer(Modifier.height(4.dp))

        // Name
        Text(
            text = if (entry.isCurrentUser) stringResource(R.string.leaderboard_you) else entry.displayName,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (entry.isCurrentUser) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Level
        Text(
            text = stringResource(R.string.leaderboard_level, entry.level),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(4.dp))

        // Colored bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeight.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(barGradient),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatMetric(entry.displayValue(), metric),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Leaderboard Row (rank 4+)
// ═══════════════════════════════════════════════

@Composable
private fun LeaderboardRow(
    entry: LeaderboardEntry,
    metric: LeaderboardMetric
) {
    val bgColor by animateColorAsState(
        targetValue = if (entry.isCurrentUser)
            Primary.copy(alpha = 0.1f)
        else
            Color.Transparent,
        label = "rowBg"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (entry.isCurrentUser)
                Primary.copy(alpha = 0.08f)
            else
                MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (entry.isCurrentUser) 2.dp else 0.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rank number
            Text(
                text = "#${entry.rank}",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.width(40.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Avatar
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (entry.isCurrentUser) Primary
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entry.displayName.take(1).uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (entry.isCurrentUser) OnPrimary
                        else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
            }

            Spacer(Modifier.width(10.dp))

            // Name + level
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (entry.isCurrentUser) stringResource(R.string.leaderboard_you) else entry.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (entry.isCurrentUser) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.isCurrentUser) {
                        Spacer(Modifier.width(6.dp))
                        Badge(
                            containerColor = Primary,
                            contentColor = OnPrimary
                        ) {
                            Text(stringResource(R.string.leaderboard_you_badge), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    entry.countryCode?.let { code ->
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = countryCodeToFlag(code),
                            fontSize = 14.sp
                        )
                    }
                }
                Text(
                    text = tierLevelText(entry),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Metric value
            Text(
                text = formatMetric(entry.displayValue(), metric),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Sticky Current User Bar
// ═══════════════════════════════════════════════

@Composable
private fun CurrentUserBar(
    entry: LeaderboardEntry,
    metric: LeaderboardMetric,
    distanceToNext: Int?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Primary.copy(alpha = 0.05f),
                            Primary.copy(alpha = 0.12f)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rank badge
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (entry.rank > 0) "#${entry.rank}" else stringResource(R.string.leaderboard_rank_overflow),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = OnPrimary
                        ),
                        fontSize = if (entry.rank > 0) 14.sp else 10.sp
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.leaderboard_your_rank),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.leaderboard_tier_level, entry.tier.localizedName(), entry.level),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = formatMetric(entry.displayValue(), metric),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                )
            }

            // Distance to next rank
            distanceToNext?.let { dist ->
                if (dist > 0) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.KeyboardArrowUp,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.leaderboard_rank_up, dist, metricLabel(metric)),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Primary,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════
// Empty / Loading / Sign-In States
// ═══════════════════════════════════════════════

@Composable
private fun SignInPrompt(onNavigate: (String) -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.padding(32.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Login,
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.leaderboard_sign_in_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.leaderboard_sign_in_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { onNavigate("settings") },
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text(stringResource(R.string.leaderboard_sign_in))
                }
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = Primary)
    }
}

@Composable
private fun EmptyState(category: LeaderboardCategory, metric: LeaderboardMetric) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Text(text = metric.icon, fontSize = 48.sp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = when (category) {
                    LeaderboardCategory.DAY -> stringResource(R.string.leaderboard_empty_day)
                    LeaderboardCategory.WEEK -> stringResource(R.string.leaderboard_empty_week)
                    LeaderboardCategory.MONTH -> stringResource(R.string.leaderboard_empty_month)
                    LeaderboardCategory.ALL_TIME -> stringResource(R.string.leaderboard_empty_all_time)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.leaderboard_empty_subtitle, metricLabel(metric)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Helpers
// ═══════════════════════════════════════════════

@Composable
private fun formatMetric(value: Int, metric: LeaderboardMetric): String {
    val formatted = formatNumber(value)
    return when (metric) {
        LeaderboardMetric.POINTS -> stringResource(R.string.leaderboard_pts_format, formatted)
        else -> formatted
    }
}

private fun formatNumber(value: Int): String = when {
    value >= 1_000_000 -> String.format("%.1fM", value / 1_000_000.0)
    value >= 1_000 -> String.format("%.1fK", value / 1_000.0)
    else -> value.toString()
}

@Composable
private fun metricLabel(metric: LeaderboardMetric): String = when (metric) {
    LeaderboardMetric.WORDS -> stringResource(R.string.leaderboard_metric_words)
    LeaderboardMetric.AYAHS -> stringResource(R.string.leaderboard_metric_ayahs)
    LeaderboardMetric.POINTS -> stringResource(R.string.leaderboard_metric_points)
    LeaderboardMetric.LETTERS -> stringResource(R.string.leaderboard_metric_letters)
}

@Composable
private fun LevelTier.localizedName(): String = when (this) {
    LevelTier.BRONZE -> stringResource(R.string.tier_bronze)
    LevelTier.SILVER -> stringResource(R.string.tier_silver)
    LevelTier.GOLD -> stringResource(R.string.tier_gold)
    LevelTier.PLATINUM -> stringResource(R.string.tier_platinum)
    LevelTier.DIAMOND -> stringResource(R.string.tier_diamond)
    LevelTier.LEGEND -> stringResource(R.string.tier_legend)
}

@Composable
private fun tierLevelText(entry: LeaderboardEntry): String {
    val tierName = entry.tier.localizedName()
    return if (entry.currentStreak > 0) {
        stringResource(R.string.leaderboard_tier_level_streak, tierName, entry.level, entry.currentStreak)
    } else {
        stringResource(R.string.leaderboard_tier_level, tierName, entry.level)
    }
}

/**
 * Convert a 2-letter country code (e.g. "US") to a flag emoji.
 */
private fun countryCodeToFlag(code: String): String {
    if (code.length != 2) return ""
    val first = Character.codePointAt(code.uppercase(), 0) - 0x41 + 0x1F1E6
    val second = Character.codePointAt(code.uppercase(), 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}
