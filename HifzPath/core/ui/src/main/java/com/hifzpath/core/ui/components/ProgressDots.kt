package com.hifzpath.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hifzpath.core.ui.theme.*

/**
 * Pagination dots matching the web app's progress dots.
 *
 * - 12dp diameter circles
 * - Active dot: gold/secondary color
 * - Completed dots: primary green
 * - Pending dots: border color (gray)
 */
@Composable
fun ProgressDots(
    totalDots: Int,
    currentIndex: Int,
    modifier: Modifier = Modifier,
    dotSize: Dp = 12.dp,
    spacing: Dp = 6.dp,
    onDotClick: ((Int) -> Unit)? = null
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(totalDots) { index ->
            val dotColor by animateColorAsState(
                targetValue = when {
                    index == currentIndex -> Secondary   // Active = gold
                    index < currentIndex -> Primary      // Completed = green
                    else -> MaterialTheme.colorScheme.outlineVariant // Pending = gray
                },
                label = "dot_$index"
            )

            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(dotColor)
                    .then(
                        if (onDotClick != null) {
                            Modifier.clickable { onDotClick(index) }
                        } else Modifier
                    )
            )
        }
    }
}
