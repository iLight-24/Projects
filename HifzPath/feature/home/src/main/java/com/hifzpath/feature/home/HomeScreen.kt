package com.hifzpath.feature.home

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.ui.R
import com.hifzpath.core.ui.components.*
import com.hifzpath.core.ui.theme.*
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Calendar

@Composable
fun HomeScreen(
    onMenuClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Top bar ──
            val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()

            HifzPathTopBar(
                topBarState = topBarState,
                title = "HifzPath",
                onMenuClick = onMenuClick,
                onPointsClick = { /* TODO: show points details */ },
                onProfileClick = { onNavigate("profile") }
            )

            // ── Scrollable main content ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 0.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ── Personalized Greeting ──
                HomeGreeting(
                    displayName = uiState.displayName,
                    modifier = Modifier.padding(top = 16.dp, bottom = 12.dp)
                )

                // ── Start Reciting CTA (elevated — right after greeting) ──
                val isArabic = LocalConfiguration.current.locales[0].language == "ar"
                StartRecitingButton(
                    continueSurahName = if (isArabic) uiState.continueSurahNameArabic else uiState.continueSurahName,
                    continueAyahNumber = uiState.continueAyahNumber,
                    continueSurahNumber = uiState.continueSurahNumber,
                    continueAyahText = uiState.continueAyahText,
                    onStartReciting = {
                        onNavigate("mushaf/surah/${uiState.continueSurahNumber}/ayah/${uiState.continueAyahNumber}")
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(Modifier.height(20.dp))

                // ── Daily Goal ──
                DailyGoalCard(
                    completed = uiState.dailyAyahsCompleted,
                    goal = uiState.dailyAyahsGoal,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(Modifier.height(20.dp))

                // ── Stats Cards ──
                StatsGrid(
                    totalPoints = uiState.totalPoints,
                    level = uiState.level,
                    totalAyahs = uiState.totalAyahsCompleted,
                    currentStreak = uiState.currentStreak,
                    longestStreak = uiState.longestStreak,
                    completedSurahs = uiState.completedSurahCount,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(Modifier.height(20.dp))

                // ── Global Counter (contextualized) ──
                GlobalCounterContextualized(
                    globalCount = uiState.globalAyahCount,
                    userAyahs = uiState.totalAyahsCompleted,
                    modifier = Modifier.padding(horizontal = 0.dp, vertical = 0.dp)
                )

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

// ═══════════════════════════════════════════════
// Home Greeting
// ═══════════════════════════════════════════════

@Composable
private fun HomeGreeting(
    displayName: String,
    modifier: Modifier = Modifier
) {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    val greetingRes = remember(displayName) {
        if (displayName.isNotBlank()) {
            when {
                hour in 5..11 -> R.string.greeting_morning_name
                hour in 12..16 -> R.string.greeting_afternoon_name
                hour in 17..20 -> R.string.greeting_evening_name
                else -> R.string.greeting_night_name
            }
        } else {
            when {
                hour in 5..11 -> R.string.greeting_morning_anon
                hour in 12..16 -> R.string.greeting_afternoon_anon
                hour in 17..20 -> R.string.greeting_evening_anon
                else -> R.string.greeting_night_anon
            }
        }
    }

    val greetingText = if (displayName.isNotBlank()) {
        stringResource(greetingRes, displayName)
    } else {
        stringResource(greetingRes)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = greetingText,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                brush = Brush.linearGradient(
                    colors = listOf(
                        PrimaryDark,
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary
                    )
                ),
                letterSpacing = (-0.5).sp
            ),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        // Motivational Quran quote
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Text(
                text = stringResource(R.string.quran_quote),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Stats Grid (2x2)
// ═══════════════════════════════════════════════

@Composable
private fun StatsGrid(
    totalPoints: Int,
    level: Int,
    totalAyahs: Int,
    currentStreak: Int,
    longestStreak: Int,
    completedSurahs: Int,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.height(IntrinsicSize.Max)
        ) {
            StatCard(
                icon = "🔥",
                label = stringResource(R.string.stat_points),
                value = formatNumber(totalPoints),
                subtitle = stringResource(R.string.stat_level, level),
                cardColor = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatCard(
                icon = "📖",
                label = stringResource(R.string.stat_ayahs),
                value = formatNumber(totalAyahs),
                subtitle = null,
                cardColor = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.height(IntrinsicSize.Max)
        ) {
            // ── Streak card with 7-day dots ──
            StreakCard(
                currentStreak = currentStreak,
                longestStreak = longestStreak,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            // ── Progress card with ring ──
            ProgressRingCard(
                completedSurahs = completedSurahs,
                totalAyahs = totalAyahs,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun StatCard(
    icon: String,
    label: String,
    value: String,
    subtitle: String?,
    cardColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = icon, fontSize = 28.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════
// Start Reciting Button
// ═══════════════════════════════════════════════

@Composable
private fun StartRecitingButton(
    continueSurahName: String,
    continueAyahNumber: Int,
    continueSurahNumber: Int,
    continueAyahText: String,
    onStartReciting: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onStartReciting,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(Primary, PrimaryDark, Primary)
                    )
                )
                .padding(vertical = 20.dp, horizontal = 24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.start_reciting),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
                if (continueSurahName.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.continue_from,
                            continueSurahName,
                            continueAyahNumber
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color.White.copy(alpha = 0.85f)
                        ),
                        textAlign = TextAlign.Center
                    )
                }
                // ── "Up Next" Ayah text preview ──
                if (continueAyahText.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.up_next),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White.copy(alpha = 0.6f),
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp
                        )
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = continueAyahText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = Color.White.copy(alpha = 0.95f),
                            lineHeight = 28.sp,
                            fontSize = 18.sp
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════
// Daily Goal Card
// ═══════════════════════════════════════════════

@Composable
private fun DailyGoalCard(
    completed: Int,
    goal: Int,
    modifier: Modifier = Modifier
) {
    val progress = if (goal > 0) (completed.toFloat() / goal).coerceIn(0f, 1f) else 0f
    val isComplete = completed >= goal

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isComplete)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
            else
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isComplete) Icons.Default.CheckCircle else Icons.Default.Flag,
                    contentDescription = null,
                    tint = if (isComplete) Primary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.daily_goal),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.daily_goal_count, completed, goal),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isComplete) Primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (isComplete) Primary else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                strokeCap = StrokeCap.Round
            )
            if (isComplete) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.daily_goal_complete),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        color = Primary
                    )
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════
// Streak Card with 7-day dot indicator
// ═══════════════════════════════════════════════

@Composable
private fun StreakCard(
    currentStreak: Int,
    longestStreak: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "⚡", fontSize = 28.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.stat_days, currentStreak),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.stat_streak),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.stat_best, longestStreak),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            // 7-day dot indicator (shows last 7 days, filled up to currentStreak capped at 7)
            WeekStreakDots(activeDays = currentStreak.coerceAtMost(7))
        }
    }
}

@Composable
private fun WeekStreakDots(activeDays: Int) {
    val days = listOf("S", "M", "T", "W", "T", "F", "S")
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        days.forEachIndexed { index, day ->
            val isActive = index < activeDays
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) Primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        color = if (isActive)
                            MaterialTheme.colorScheme.onSurface
                        else
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════
// Progress Ring Card
// ═══════════════════════════════════════════════

@Composable
private fun ProgressRingCard(
    completedSurahs: Int,
    totalAyahs: Int,
    modifier: Modifier = Modifier
) {
    val progress = completedSurahs / 114f
    val ayahPercent = if (totalAyahs > 0) ((totalAyahs / 6236f) * 100).coerceAtMost(100f) else 0f

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "📊", fontSize = 28.sp)
            Spacer(Modifier.height(4.dp))

            // Circular progress ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(64.dp)
            ) {
                val primaryColor = MaterialTheme.colorScheme.primary
                val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                Canvas(modifier = Modifier.size(64.dp)) {
                    val strokeWidth = 6.dp.toPx()
                    val radius = (size.minDimension - strokeWidth) / 2
                    val topLeft = Offset(
                        (size.width - radius * 2) / 2,
                        (size.height - radius * 2) / 2
                    )
                    val arcSize = Size(radius * 2, radius * 2)

                    // Track
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    // Progress
                    drawArc(
                        color = primaryColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = stringResource(R.string.stat_surahs, completedSurahs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.stat_progress),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.stat_ayah_percent, ayahPercent),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Global Counter — contextualized with user contribution
// ═══════════════════════════════════════════════

@Composable
private fun GlobalCounterContextualized(
    globalCount: Long,
    userAyahs: Int,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        // Existing global counter component
        GlobalCounter(
            count = globalCount,
            modifier = Modifier.padding(bottom = 0.dp)
        )

        // "Your Contribution" subtitle
        if (userAyahs > 0) {
            Text(
                text = stringResource(R.string.your_contribution, formatNumber(userAyahs)),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Utilities
// ═══════════════════════════════════════════════

private fun formatNumber(n: Int): String {
    return when {
        n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0)
        n >= 1_000 -> String.format("%.1fK", n / 1_000.0)
        else -> n.toString()
    }
}
