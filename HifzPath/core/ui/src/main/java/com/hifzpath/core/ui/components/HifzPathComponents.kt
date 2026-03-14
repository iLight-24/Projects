package com.hifzpath.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hifzpath.core.ui.theme.*

// ═══════════════════════════════════════════════════════════════
// HifzPathCard — frosted glass card matching web .card-glass
// ═══════════════════════════════════════════════════════════════

@Composable
fun HifzPathCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.hifzPathColors
    val surfaceColor = MaterialTheme.colorScheme.surface

    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }

    Surface(
        modifier = cardModifier
            .shadow(
                elevation = 2.dp,
                shape = shape,
                ambientColor = colors.shadow,
                spotColor = colors.shadow
            ),
        shape = shape,
        color = surfaceColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// GradientButton — web .primary-btn gradient style
// ═══════════════════════════════════════════════════════════════

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    gradient: Brush = PrimaryGradient,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        label = "btn_alpha"
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(gradient, alpha = alpha)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// GoldButton — secondary gold-accent button
// ═══════════════════════════════════════════════════════════════

@Composable
fun GoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    GradientButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        gradient = GoldGradient,
        icon = icon
    )
}

// ═══════════════════════════════════════════════════════════════
// HifzPathTopAppBar — DEPRECATED: use HifzPathTopBar instead
// ═══════════════════════════════════════════════════════════════

@Deprecated(
    message = "Use HifzPathTopBar with TopBarState instead",
    replaceWith = ReplaceWith("HifzPathTopBar(topBarState, title)")
)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HifzPathTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        modifier = modifier,
        title = {
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        },
        navigationIcon = {
            if (onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            scrolledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.primary
        )
    )
}

// ═══════════════════════════════════════════════════════════════
// AnimatedWordChip — matches web .word-chip with state colors
// ═══════════════════════════════════════════════════════════════

enum class WordChipState {
    PENDING, CORRECT, WRONG, MISSING, REVEALED, ACTIVE, HIDDEN
}

@Composable
fun AnimatedWordChip(
    text: String,
    state: WordChipState,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 0f,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.hifzPathColors
    val arabicTypo = MaterialTheme.arabicTypography

    val chipStyle = if (fontSizeSp > 0f) {
        arabicTypo.wordChip.copy(
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.667f).sp
        )
    } else {
        arabicTypo.wordChip
    }

    val bgColor by animateColorAsState(
        targetValue = when (state) {
            WordChipState.PENDING -> Color.Transparent
            WordChipState.CORRECT -> Color.Transparent
            WordChipState.WRONG -> colors.wordWrong
            WordChipState.MISSING -> colors.wordMissing
            WordChipState.REVEALED -> colors.wordRevealed
            WordChipState.ACTIVE -> colors.wordActive.copy(alpha = 0.15f)
            WordChipState.HIDDEN -> colors.wordHidden.copy(alpha = 0.3f)
        },
        animationSpec = standardSpec(),
        label = "word_bg"
    )

    val textColor = when (state) {
        WordChipState.PENDING -> MaterialTheme.colorScheme.onSurface
        WordChipState.CORRECT -> colors.wordCorrect
        WordChipState.WRONG, WordChipState.MISSING, WordChipState.REVEALED -> Color.White
        WordChipState.ACTIVE -> MaterialTheme.colorScheme.primary
        WordChipState.HIDDEN -> Color.Transparent
    }

    val borderColor = when (state) {
        WordChipState.ACTIVE -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }

    // ── Pop animation: scale 1.0 -> 1.25 -> 1.0 when word becomes CORRECT ──
    val popScale = remember { Animatable(1f) }
    LaunchedEffect(state) {
        if (state == WordChipState.CORRECT) {
            popScale.animateTo(
                targetValue = 1.25f,
                animationSpec = tween(150, easing = FastOutSlowInEasing)
            )
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(200, easing = FastOutSlowInEasing)
            )
        }
    }

    // ── Breathing pulse for ACTIVE word ──
    val breatheTransition = rememberInfiniteTransition(label = "breathe")
    val breatheScale by breatheTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe_scale"
    )
    val breatheAlpha by breatheTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe_alpha"
    )

    val finalScale = when (state) {
        WordChipState.ACTIVE -> breatheScale
        WordChipState.CORRECT -> popScale.value
        else -> 1f
    }

    val finalBgColor = if (state == WordChipState.ACTIVE)
        colors.wordActive.copy(alpha = breatheAlpha)
    else bgColor

    Surface(
        modifier = modifier
            .scale(finalScale)
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ) else Modifier
            ),
        shape = MaterialTheme.shapes.small,
        color = finalBgColor,
        border = if (borderColor != Color.Transparent)
            androidx.compose.foundation.BorderStroke(2.dp, borderColor) else null
    ) {
        Text(
            text = text,
            style = chipStyle,
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// GradientProgressBar — web progress bar with gradient fill
// ═══════════════════════════════════════════════════════════════

@Composable
fun GradientProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    gradient: Brush = ProgressGradient,
    trackColor: Color = MaterialTheme.hifzPathColors.border,
    height: Dp = 8.dp,
    shape: Shape = RoundedCornerShape(height / 2)
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = standardSpec(),
        label = "progress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .clip(shape)
                .background(gradient)
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// CounterCircle — azkar counter, matching web .counter-circle
// ═══════════════════════════════════════════════════════════════

@Composable
fun CounterCircle(
    count: Int,
    maxCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 100.dp
) {
    val progress = if (maxCount > 0) count.toFloat() / maxCount else 0f
    val completed = count >= maxCount

    val bgColor by animateColorAsState(
        targetValue = if (completed) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.primaryContainer,
        label = "counter_bg"
    )

    val textColor = if (completed) Color.White
    else MaterialTheme.colorScheme.onPrimaryContainer

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.size(size),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
            strokeWidth = 3.dp,
            trackColor = Color.Transparent
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.headlineLarge,
            color = textColor
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// SectionHeader — web section header with gold accent line
// ═══════════════════════════════════════════════════════════════

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(20.dp)
                .background(Secondary, RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(10.dp))
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Secondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// IslamicPatternDivider — decorative divider with ✦
// ═══════════════════════════════════════════════════════════════

@Composable
fun IslamicPatternDivider(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.hifzPathColors.border
        )
        Text(
            text = "✦",
            color = Secondary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.hifzPathColors.border
        )
    }
}
