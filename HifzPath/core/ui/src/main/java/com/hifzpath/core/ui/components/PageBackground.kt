package com.hifzpath.core.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin
import kotlin.random.Random
import com.hifzpath.core.ui.theme.*

/**
 * Full-screen background matching the web app's `.page-background`.
 *
 * Layers:
 * 1. Multi-stop radial gradients — emerald green hues
 * 2. Diamond pattern overlay at low opacity
 * 3. Golden shimmer bar (4dp) at top
 * 4. Floating animated particles
 */
@Composable
fun PageBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = !MaterialTheme.colorScheme.background.luminance().let { it > 0.5f }

    // Particle animation
    val infiniteTransition = rememberInfiniteTransition(label = "bg_particles")
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )

    // Shimmer pulse
    val shimmerAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_alpha"
    )

    // Particle data — stable across recompositions
    val particles = remember {
        List(5) {
            ParticleData(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                size = Random.nextFloat() * 4f + 2f,
                speed = Random.nextFloat() * 0.5f + 0.5f,
                alpha = Random.nextFloat() * 0.15f + 0.05f
            )
        }
    }

    // Colors based on theme
    val bgGreen1 = if (isDark) Color(0xFF0D2B1F) else Color(0xFFE8F5E9)
    val bgGreen2 = if (isDark) Color(0xFF1A3D2E) else Color(0xFFC8E6C9)
    val bgGreen3 = if (isDark) Color(0xFF132E22) else Color(0xFFDCEDC8)
    val bgBase = MaterialTheme.colorScheme.background
    val patternColor = if (isDark) Color.White.copy(alpha = 0.04f)
    else Primary.copy(alpha = 0.06f)
    val shimmerColor = Secondary.copy(alpha = shimmerAlpha)
    val particleColor = if (isDark) Secondary.copy(alpha = 0.08f)
    else Secondary.copy(alpha = 0.12f)

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Layer 1: Base background
            drawRect(color = bgBase)

            // Layer 2: Radial gradients
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(bgGreen1.copy(alpha = 0.6f), Color.Transparent),
                    center = Offset(w * 0.2f, h * 0.3f),
                    radius = w * 0.6f
                ),
                center = Offset(w * 0.2f, h * 0.3f),
                radius = w * 0.6f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(bgGreen2.copy(alpha = 0.4f), Color.Transparent),
                    center = Offset(w * 0.8f, h * 0.6f),
                    radius = w * 0.5f
                ),
                center = Offset(w * 0.8f, h * 0.6f),
                radius = w * 0.5f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(bgGreen3.copy(alpha = 0.3f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.1f),
                    radius = w * 0.4f
                ),
                center = Offset(w * 0.5f, h * 0.1f),
                radius = w * 0.4f
            )

            // Layer 3: Diamond pattern
            drawDiamondPattern(patternColor)

            // Layer 4: Golden shimmer bar at top
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        shimmerColor,
                        shimmerColor.copy(alpha = shimmerAlpha * 0.5f),
                        Color.Transparent
                    )
                ),
                topLeft = Offset.Zero,
                size = Size(w, 4f)
            )

            // Layer 5: Floating particles
            particles.forEach { p ->
                val yOffset = sin((particlePhase + p.speed) * 2 * Math.PI).toFloat() * 25f
                val px = p.x * w
                val py = p.y * h + yOffset
                drawCircle(
                    color = particleColor.copy(alpha = p.alpha),
                    radius = p.size,
                    center = Offset(px, py)
                )
            }
        }

        content()
    }
}

private data class ParticleData(
    val x: Float,
    val y: Float,
    val size: Float,
    val speed: Float,
    val alpha: Float
)

private fun DrawScope.drawDiamondPattern(color: Color) {
    val spacing = 40f
    val diamondSize = 8f
    val path = Path()

    var x = 0f
    while (x < size.width + spacing) {
        var y = 0f
        while (y < size.height + spacing) {
            path.reset()
            path.moveTo(x, y - diamondSize)
            path.lineTo(x + diamondSize, y)
            path.lineTo(x, y + diamondSize)
            path.lineTo(x - diamondSize, y)
            path.close()
            drawPath(path, color)
            y += spacing
        }
        x += spacing
    }
}
