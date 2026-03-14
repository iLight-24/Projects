package com.hifzpath.core.ui.theme

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import kotlinx.coroutines.delay

// ═══════════════════════════════════════════════════════════════
// EASINGS — matching web CSS cubic-bezier curves
// ═══════════════════════════════════════════════════════════════

/** Web: cubic-bezier(0.34, 1.56, 0.64, 1) — overshoot bounce for words, buttons.
 *  Snaps near-boundary fractions to exact 0/1, working around a Compose
 *  CubicBezierEasing solver precision bug with overshoot curves. */
private val _overshootBezier = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
val OvershootEasing: Easing = Easing { fraction ->
    when {
        fraction <= 0.0001f -> 0f
        fraction >= 0.9999f -> 1f
        else -> _overshootBezier.transform(fraction)
    }
}

/** Web: cubic-bezier(0.4, 0, 0.2, 1) — Material standard */
val StandardEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** Web: cubic-bezier(0, 0, 0.2, 1) — Material decelerate for enter */
val DecelerateEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

/** Web: cubic-bezier(0.4, 0, 1, 1) — Material accelerate for exit */
val AccelerateEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

// ═══════════════════════════════════════════════════════════════
// DURATION CONSTANTS — from web CSS transitions
// ═══════════════════════════════════════════════════════════════

object HifzPathDurations {
    const val QUICK = 150
    const val STANDARD = 300
    const val MEDIUM = 400
    const val SLOW = 600
    const val WORD_CASCADE = 500
    const val PULSE = 1500
    const val STAGGER_DELAY = 50
}

// ═══════════════════════════════════════════════════════════════
// ANIMATION SPECS — reusable TweenSpec / SpringSpec
// ═══════════════════════════════════════════════════════════════

fun <T> overshootSpec(durationMs: Int = HifzPathDurations.WORD_CASCADE): TweenSpec<T> =
    tween(durationMillis = durationMs, easing = OvershootEasing)

fun <T> standardSpec(durationMs: Int = HifzPathDurations.STANDARD): TweenSpec<T> =
    tween(durationMillis = durationMs, easing = StandardEasing)

fun <T> snappySpring(): SpringSpec<T> =
    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)

fun <T> gentleSpring(): SpringSpec<T> =
    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)

// ═══════════════════════════════════════════════════════════════
// TRANSITION SPECS — for AnimatedVisibility enter/exit
// ═══════════════════════════════════════════════════════════════

fun wordChipEnter(delayMs: Int = 0): EnterTransition =
    scaleIn(
        initialScale = 0f,
        animationSpec = tween(
            durationMillis = HifzPathDurations.WORD_CASCADE,
            delayMillis = delayMs,
            easing = OvershootEasing
        )
    ) + fadeIn(
        animationSpec = tween(
            durationMillis = HifzPathDurations.STANDARD,
            delayMillis = delayMs
        )
    )

fun cardEnter(delayMs: Int = 0): EnterTransition =
    slideInVertically(
        initialOffsetY = { it / 4 },
        animationSpec = tween(
            durationMillis = HifzPathDurations.MEDIUM,
            delayMillis = delayMs,
            easing = DecelerateEasing
        )
    ) + fadeIn(
        animationSpec = tween(
            durationMillis = HifzPathDurations.STANDARD,
            delayMillis = delayMs
        )
    )

fun standardExit(): ExitTransition =
    fadeOut(animationSpec = tween(HifzPathDurations.QUICK))

// ═══════════════════════════════════════════════════════════════
// COMPOSABLE HELPERS
// ═══════════════════════════════════════════════════════════════

@Composable
fun StaggeredAnimatedItem(
    index: Int,
    delayPerItem: Int = HifzPathDurations.STAGGER_DELAY,
    maxStaggerIndex: Int = 15,
    content: @Composable () -> Unit
) {
    // Items beyond maxStaggerIndex render immediately to prevent slow loading on scroll
    var visible by remember { mutableStateOf(index > maxStaggerIndex) }

    LaunchedEffect(index) {
        if (!visible) {
            delay((index * delayPerItem).toLong())
            visible = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(HifzPathDurations.STANDARD, easing = StandardEasing),
        label = "stagger_alpha_$index"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.8f,
        animationSpec = tween(HifzPathDurations.WORD_CASCADE, easing = OvershootEasing),
        label = "stagger_scale_$index"
    )

    Box(modifier = Modifier.alpha(alpha).scale(scale)) {
        content()
    }
}

@Composable
fun pulseScale(enabled: Boolean): Float {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (enabled) 1.15f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(HifzPathDurations.PULSE, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    return scale
}

@Composable
fun pulseAlpha(enabled: Boolean): Float {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_alpha")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = if (enabled) 0.8f else 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(HifzPathDurations.PULSE, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha_value"
    )
    return alpha
}
