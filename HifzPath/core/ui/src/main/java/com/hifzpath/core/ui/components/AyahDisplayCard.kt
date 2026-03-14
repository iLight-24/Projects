package com.hifzpath.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hifzpath.core.ui.theme.*
import com.hifzpath.core.ui.R

/**
 * Ayah display card — "Dynamic & Gamified" design.
 *
 * Layout:
 * - Full-width Arabic text area with animated gradient background
 * - Gamified segmented progress bar
 * - Elegant pill-shaped toolbar at the bottom (Play, Hide, Font+, Font-)
 */
@Composable
fun AyahDisplayCard(
    onPlayAudio: () -> Unit,
    onToggleHide: () -> Unit,
    onToggleTranslation: () -> Unit,
    onMushafView: () -> Unit = {},
    onIncreaseFontSize: () -> Unit = {},
    onDecreaseFontSize: () -> Unit = {},
    isHidden: Boolean,
    isComplete: Boolean = false,
    isListening: Boolean = false,
    progress: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    // ── Animated card border for listening / complete states ──
    val infiniteTransition = rememberInfiniteTransition(label = "card_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val cardBorderBrush = when {
        isComplete -> Brush.linearGradient(
            listOf(SuccessColor, GoldFirst, SuccessColor)
        )
        isListening -> Brush.linearGradient(
            listOf(
                Primary.copy(alpha = pulseAlpha),
                MaterialTheme.colorScheme.secondary.copy(alpha = pulseAlpha * 0.7f),
                Primary.copy(alpha = pulseAlpha)
            )
        )
        else -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
            )
        )
    }

    val cardBorderWidth by animateFloatAsState(
        targetValue = when {
            isComplete -> 2.5f
            isListening -> 2f
            else -> 1f
        },
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "card_border_width"
    )

    val cardShadowColor by animateColorAsState(
        targetValue = when {
            isComplete -> SuccessColor.copy(alpha = 0.5f)
            isListening -> Primary.copy(alpha = 0.5f)
            else -> Primary.copy(alpha = 0.2f)
        },
        animationSpec = tween(400),
        label = "card_shadow"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isListening || isComplete) 28.dp else 16.dp,
                shape = RoundedCornerShape(32.dp),
                spotColor = cardShadowColor,
                ambientColor = cardShadowColor.copy(alpha = 0.3f)
            ),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
        ),
        border = BorderStroke(cardBorderWidth.dp, cardBorderBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)
        ) {
            // ── Pill-shaped action toolbar ──
            ActionPillToolbar(
                onPlayAudio = onPlayAudio,
                onToggleHide = onToggleHide,
                onIncreaseFontSize = onIncreaseFontSize,
                onDecreaseFontSize = onDecreaseFontSize,
                isHidden = isHidden,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(14.dp))

            // ── Completion celebration: animate inner border glow ──
            val completionBorderColor by animateColorAsState(
                targetValue = if (isComplete) SuccessColor else Primary.copy(alpha = 0.2f),
                animationSpec = tween(600, easing = FastOutSlowInEasing),
                label = "completion_border"
            )
            val completionBgAlpha by animateFloatAsState(
                targetValue = when {
                    isComplete -> 0.12f
                    isListening -> 0.08f
                    else -> 0.05f
                },
                animationSpec = tween(600, easing = FastOutSlowInEasing),
                label = "completion_bg"
            )
            val innerBorderWidth by animateFloatAsState(
                targetValue = if (isComplete) 2f else 1f,
                animationSpec = tween(600, easing = FastOutSlowInEasing),
                label = "inner_border_width"
            )

            // ── Arabic text area ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 260.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        brush = Brush.radialGradient(
                            colors = when {
                                isComplete -> listOf(
                                    SuccessColor.copy(alpha = completionBgAlpha),
                                    SuccessColor.copy(alpha = 0.01f)
                                )
                                isListening -> listOf(
                                    Primary.copy(alpha = completionBgAlpha),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.01f)
                                )
                                else -> listOf(
                                    Primary.copy(alpha = completionBgAlpha),
                                    Primary.copy(alpha = 0.01f)
                                )
                            },
                            radius = 700f
                        )
                    )
                    .border(
                        width = innerBorderWidth.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                completionBorderColor,
                                completionBorderColor.copy(alpha = 0.1f)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                content()
            }

            Spacer(Modifier.height(16.dp))

            // ── Gamified segmented progress bar ──
            GamifiedProgressBar(
                progress = progress,
                isComplete = isComplete,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Gamified segmented progress bar with chunky segments and animated fill.
 */
@Composable
private fun GamifiedProgressBar(
    progress: Float,
    isComplete: Boolean,
    modifier: Modifier = Modifier,
    segments: Int = 20
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "gamified_progress"
    )

    val filledSegments = (animatedProgress * segments).toInt()

    Row(
        modifier = modifier
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(segments) { index ->
            val isFilled = index < filledSegments
            val isPartial = index == filledSegments && animatedProgress * segments > filledSegments

            val segmentColor = when {
                isComplete && isFilled -> Brush.horizontalGradient(
                    listOf(SuccessColor, GoldFirst)
                )
                isFilled -> Brush.horizontalGradient(
                    listOf(PrimaryLight, Primary)
                )
                isPartial -> Brush.horizontalGradient(
                    listOf(Primary.copy(alpha = 0.4f), Primary.copy(alpha = 0.2f))
                )
                else -> Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.Transparent)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(segmentColor)
            )
        }
    }
}

/**
 * Elegant pill-shaped toolbar anchored at the bottom of the card.
 * Contains: Play Audio, Hide/Show, Font Size +/-
 */
@Composable
private fun ActionPillToolbar(
    onPlayAudio: () -> Unit,
    onToggleHide: () -> Unit,
    onIncreaseFontSize: () -> Unit,
    onDecreaseFontSize: () -> Unit,
    isHidden: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shadowElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Play audio
            PillToolbarButton(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = stringResource(R.string.play_audio),
                onClick = onPlayAudio
            )

            PillToolbarDivider()

            // Hide / Show text
            PillToolbarButton(
                icon = if (isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = if (isHidden) stringResource(R.string.show_text) else stringResource(R.string.hide_text),
                onClick = onToggleHide
            )

            PillToolbarDivider()

            // Decrease font size
            PillToolbarButton(
                icon = Icons.Default.TextDecrease,
                contentDescription = stringResource(R.string.decrease_font_size),
                onClick = onDecreaseFontSize
            )

            // Increase font size
            PillToolbarButton(
                icon = Icons.Default.TextIncrease,
                contentDescription = stringResource(R.string.increase_font_size),
                onClick = onIncreaseFontSize
            )
        }
    }
}

@Composable
private fun PillToolbarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(40.dp)
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PillToolbarDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(20.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
}
