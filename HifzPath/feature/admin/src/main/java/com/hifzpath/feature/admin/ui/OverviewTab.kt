package com.hifzpath.feature.admin.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hifzpath.feature.admin.data.model.AdminGlobalStats
import com.hifzpath.feature.admin.data.model.AdminUserSummary
import com.hifzpath.feature.admin.OverviewState
import java.text.NumberFormat
import java.util.Locale

// ═══════════════════════════════════════
// Colors
// ═══════════════════════════════════════

private val AdminPrimary = Color(0xFF1B5E20)
private val AdminAccent = Color(0xFFFF6F00)
private val CardGreen = Color(0xFF2E7D32)
private val CardBlue = Color(0xFF1565C0)
private val CardOrange = Color(0xFFEF6C00)
private val CardPurple = Color(0xFF6A1B9A)

// ═══════════════════════════════════════
// Overview Tab
// ═══════════════════════════════════════

@Composable
fun OverviewTab(
    state: OverviewState,
    onUserClick: (String) -> Unit
) {
    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── Section: Global Stats Cards ──
        item {
            Text(
                text = "Global Statistics",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        item {
            GlobalStatsCards(state.globalStats)
        }

        // ── Section: Top Users This Week ──
        item {
            Text(
                text = "Top Users This Week",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
        }

        item {
            if (state.topUsersThisWeek.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = "No activity this week yet",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                TopUsersRow(
                    users = state.topUsersThisWeek,
                    onUserClick = onUserClick
                )
            }
        }
    }
}

@Composable
private fun GlobalStatsCards(stats: AdminGlobalStats) {
    val formatter = NumberFormat.getNumberInstance(Locale.US)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Public,
                label = "Global Counter",
                value = formatter.format(stats.globalCounter),
                color = CardGreen
            )
            StatCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.People,
                label = "Total Users",
                value = formatter.format(stats.totalUsers),
                color = CardBlue
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Stars,
                label = "Points Distributed",
                value = formatter.format(stats.totalPointsDistributed),
                color = CardOrange
            )
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    color: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun TopUsersRow(
    users: List<AdminUserSummary>,
    onUserClick: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(users, key = { it.uid }) { user ->
            TopUserChip(
                user = user,
                rank = users.indexOf(user) + 1,
                onClick = { onUserClick(user.uid) }
            )
        }
    }
}

@Composable
private fun TopUserChip(
    user: AdminUserSummary,
    rank: Int,
    onClick: () -> Unit
) {
    val medal = when (rank) {
        1 -> "\uD83E\uDD47"
        2 -> "\uD83E\uDD48"
        3 -> "\uD83E\uDD49"
        else -> "#$rank"
    }

    Card(
        modifier = Modifier
            .width(130.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = medal, fontSize = 20.sp)
            Spacer(Modifier.height(4.dp))

            // Avatar
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(AdminPrimary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = user.displayName.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = AdminPrimary
                    )
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = user.displayName.ifBlank { "Anonymous" },
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "\u2B50 ${NumberFormat.getNumberInstance(Locale.US).format(user.totalPoints)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
