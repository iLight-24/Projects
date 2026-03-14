package com.hifzpath.feature.admin.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hifzpath.feature.admin.LiveFeedState
import com.hifzpath.feature.admin.data.model.AdminLiveEvent

private val EventColors = mapOf(
    "AC" to Color(0xFF2E7D32), // Ayah Complete
    "AR" to Color(0xFF388E3C), // Ayah Repeat
    "WC" to Color(0xFF43A047), // Word Complete
    "SC" to Color(0xFF1B5E20), // Surah Complete
    "KC" to Color(0xFF004D40), // Khatm Complete
    "ZC" to Color(0xFF0277BD), // Zikr Complete
    "ZS" to Color(0xFF01579B), // Zikr Set Complete
    "AS" to Color(0xFF0288D1), // Azkar Session
    "SM" to Color(0xFFEF6C00), // Streak Maintain
    "SF" to Color(0xFFE65100), // Streak Freeze
    "SL" to Color(0xFFBF360C), // Streak Lost
    "QS" to Color(0xFF6A1B9A), // Quiz Start
    "QA" to Color(0xFF7B1FA2), // Quiz Answer
    "QC" to Color(0xFF4A148C), // Quiz Complete
    "OC" to Color(0xFFF9A825), // Objective Complete
    "CC" to Color(0xFFF57F17), // Challenge Complete
    "BE" to Color(0xFFFF6F00), // Badge Earned
    "TU" to Color(0xFFFF8F00), // Tier Unlock
)

private val EventIcons = mapOf(
    "AC" to "\u2714\uFE0F",    // ✔️
    "AR" to "\uD83D\uDD01",    // 🔁
    "WC" to "\uD83D\uDCDD",    // 📝
    "SC" to "\u2B50",           // ⭐
    "KC" to "\uD83C\uDFC6",    // 🏆
    "ZC" to "\uD83D\uDCFF",    // 📿
    "ZS" to "\u2705",           // ✅
    "AS" to "\uD83E\uDDF9",    // 🧹
    "SM" to "\uD83D\uDD25",    // 🔥
    "SF" to "\u2744\uFE0F",    // ❄️
    "SL" to "\uD83D\uDCA8",    // 💨
    "QS" to "\uD83C\uDFAE",    // 🎮
    "QA" to "\u2753",           // ❓
    "QC" to "\uD83C\uDF89",    // 🎉
    "OC" to "\uD83C\uDFAF",    // 🎯
    "CC" to "\uD83D\uDCA5",    // 💥
    "BE" to "\uD83C\uDF96\uFE0F", // 🎖️
    "TU" to "\uD83D\uDD13",    // 🔓
)

// ═══════════════════════════════════════
// Live Feed Tab
// ═══════════════════════════════════════

@Composable
fun LiveFeedTab(
    state: LiveFeedState,
    onTogglePause: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Feed controls bar
        FeedControlBar(
            eventCount = state.events.size,
            isPaused = state.isPaused,
            onTogglePause = onTogglePause
        )

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.events.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.RssFeed,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "No recent activity",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(state.events, key = { it.id }) { event ->
                    LiveEventItem(event)
                }
            }
        }
    }
}

@Composable
private fun FeedControlBar(
    eventCount: Int,
    isPaused: Boolean,
    onTogglePause: () -> Unit
) {
    Surface(
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Status indicator
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isPaused) Color(0xFFFF9800) else Color(0xFF4CAF50))
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isPaused) "PAUSED" else "LIVE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (isPaused) Color(0xFFFF9800) else Color(0xFF4CAF50),
                    letterSpacing = 1.sp
                )
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "$eventCount events",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )

            // Pause/Resume button
            FilledTonalIconButton(
                onClick = onTogglePause,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (isPaused) "Resume" else "Pause",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveEventItem(event: AdminLiveEvent) {
    val eventIcon = EventIcons[event.eventType] ?: "\uD83D\uDCE1" // 📡
    val eventColor = EventColors[event.eventType] ?: MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Event icon
        Text(
            text = eventIcon,
            fontSize = 18.sp,
            modifier = Modifier.padding(top = 2.dp)
        )

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = event.displayName.ifBlank { event.userId.take(8) },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = eventColor
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (event.points > 0) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = eventColor.copy(alpha = 0.12f),
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        Text(
                            text = "+${event.points}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = eventColor
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (event.description.isNotBlank()) {
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Relative time
        if (event.timestamp > 0) {
            Text(
                text = DateUtils.getRelativeTimeSpanString(
                    event.timestamp,
                    System.currentTimeMillis(),
                    DateUtils.SECOND_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE
                ).toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
