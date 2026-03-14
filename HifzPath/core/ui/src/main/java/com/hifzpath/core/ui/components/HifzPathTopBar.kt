package com.hifzpath.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hifzpath.core.model.TopBarState
import com.hifzpath.core.ui.R
import com.hifzpath.core.ui.theme.*
import kotlinx.coroutines.delay

// ═══════════════════════════════════════════════════════════════
// Unified HifzPath Top Bar — Material 3
//
// Layout:
// [ ≡/← ]  [ Title / subtitle ]   [ 🔥 7 ] [ 🌿 251K ] [ ◐ P ]
//  nav       screen title          streak    rank+pts    avatar
// ────────────── XP progress bar (2dp) ──────────────────────────
// ═══════════════════════════════════════════════════════════════

@Composable
fun HifzPathTopBar(
    topBarState: TopBarState,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onMenuClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    onStreakClick: () -> Unit = {},
    onPointsClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // ── Navigation icon ──
                when {
                    onBackClick != null -> {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.menu),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    onMenuClick != null -> {
                        IconButton(onClick = onMenuClick) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = stringResource(R.string.menu),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // ── Title + Subtitle ──
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // ── Streak badge ──
                StreakBadge(
                    streakDays = topBarState.currentStreak,
                    onClick = onStreakClick
                )

                Spacer(Modifier.width(8.dp))

                // ── Points pill ──
                PointsPill(
                    totalPoints = topBarState.totalPoints,
                    rankIcon = topBarState.userRank.icon,
                    onClick = onPointsClick
                )

                Spacer(Modifier.width(8.dp))

                // ── Optional screen-specific actions ──
                actions()

                // ── Profile avatar with daily ring ──
                ProfileAvatarWithProgress(
                    initial = topBarState.profileInitial,
                    dailyProgress = topBarState.dailyProgress,
                    isDailyGoalMet = topBarState.isDailyGoalMet,
                    onClick = onProfileClick
                )
            }

            // ── XP progress bar ──
            XpProgressBar(
                progress = topBarState.levelProgress,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// StreakBadge — 🔥 + day count pill with pulse animation
// ═══════════════════════════════════════════════════════════════

@Composable
private fun StreakBadge(
    streakDays: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasStreak = streakDays > 0
    val isLongStreak = streakDays >= 7

    // Pulse the fire emoji when streak is active
    val fireScale = pulseScale(enabled = hasStreak)

    val bgBrush = if (isLongStreak) {
        Brush.horizontalGradient(listOf(MultiplierOrange2.copy(alpha = 0.2f), MultiplierOrange1.copy(alpha = 0.15f)))
    } else if (hasStreak) {
        Brush.horizontalGradient(listOf(Primary.copy(alpha = 0.12f), Primary.copy(alpha = 0.06f)))
    } else {
        Brush.horizontalGradient(listOf(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.surfaceContainerHigh
        ))
    }

    val borderColor = if (isLongStreak) MultiplierOrange2.copy(alpha = 0.3f)
    else if (hasStreak) Primary.copy(alpha = 0.2f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .background(bgBrush)
                .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "\uD83D\uDD25",
                fontSize = 14.sp,
                modifier = Modifier.scale(fireScale)
            )
            Text(
                text = if (hasStreak) "$streakDays" else stringResource(R.string.new_badge),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (hasStreak) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                maxLines = 1
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// PointsPill — rank emoji + formatted points with glow animation
// ═══════════════════════════════════════════════════════════════

@Composable
private fun PointsPill(
    totalPoints: Long,
    rankIcon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Animate scale on points change
    var previousPoints by remember { mutableLongStateOf(totalPoints) }
    var triggerBounce by remember { mutableStateOf(false) }

    LaunchedEffect(totalPoints) {
        if (totalPoints > previousPoints && previousPoints > 0) {
            triggerBounce = true
            delay(400)
            triggerBounce = false
        }
        previousPoints = totalPoints
    }

    val scale by animateFloatAsState(
        targetValue = if (triggerBounce) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "points_scale"
    )

    val glowBorder by animateColorAsState(
        targetValue = if (triggerBounce) Secondary else Color.Transparent,
        animationSpec = tween(300),
        label = "points_glow"
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(Primary.copy(alpha = 0.12f), Primary.copy(alpha = 0.05f))
                    )
                )
                .then(
                    if (glowBorder != Color.Transparent) Modifier.border(1.5.dp, glowBorder, RoundedCornerShape(20.dp))
                    else Modifier.border(1.dp, Primary.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = rankIcon, fontSize = 14.sp)
            Text(
                text = formatPoints(totalPoints),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = PrimaryDark
                ),
                maxLines = 1
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// ProfileAvatarWithProgress — avatar + daily progress ring
// ═══════════════════════════════════════════════════════════════

@Composable
private fun ProfileAvatarWithProgress(
    initial: String,
    dailyProgress: Float,
    isDailyGoalMet: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = dailyProgress,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "daily_progress"
    )

    val ringColor = if (isDailyGoalMet) Secondary else Primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    // Celebration pulse when goal is met
    val goalScale = if (isDailyGoalMet) pulseScale(enabled = true) else 1f

    Box(
        modifier = modifier
            .size(40.dp)
            .scale(goalScale)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .drawBehind {
                val strokeWidth = 3.dp.toPx()
                val radius = (size.minDimension - strokeWidth) / 2f
                val topLeft = Offset(
                    (size.width - radius * 2) / 2f,
                    (size.height - radius * 2) / 2f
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
                // Progress arc
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(PrimaryLight, Primary))
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// XpProgressBar — thin gradient strip showing level progress
// ═══════════════════════════════════════════════════════════════

@Composable
private fun XpProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label = "xp_progress"
    )

    Box(
        modifier = modifier
            .height(2.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction = animatedProgress)
                .background(
                    Brush.horizontalGradient(listOf(Primary, PrimaryDark))
                )
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// Floating points earned text — overlay composable
// ═══════════════════════════════════════════════════════════════

@Composable
fun FloatingPointsEarned(
    pointsEarned: Int,
    onConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (pointsEarned <= 0) return

    var visible by remember { mutableStateOf(true) }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(1200),
        label = "float_alpha",
        finishedListener = { onConsumed() }
    )

    val offsetY by animateFloatAsState(
        targetValue = if (visible) -50f else 0f,
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "float_y"
    )

    LaunchedEffect(pointsEarned) {
        visible = true
        delay(100)
        visible = false
    }

    Text(
        text = "+$pointsEarned \u2B50",
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.ExtraBold,
            color = Secondary.copy(alpha = alpha),
            fontSize = 14.sp
        ),
        modifier = modifier.offset(y = offsetY.dp)
    )
}

// ═══════════════════════════════════════════════════════════════
// Utility
// ═══════════════════════════════════════════════════════════════

fun formatPoints(points: Long): String {
    return when {
        points >= 1_000_000 -> "${points / 1_000_000}.${(points % 1_000_000) / 100_000}M"
        points >= 1_000 -> "${points / 1_000},${String.format("%03d", points % 1_000)}"
        else -> points.toString()
    }
}
