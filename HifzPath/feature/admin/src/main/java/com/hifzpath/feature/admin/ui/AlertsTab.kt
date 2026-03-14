package com.hifzpath.feature.admin.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hifzpath.feature.admin.AlertSubTab
import com.hifzpath.feature.admin.AlertsState
import com.hifzpath.feature.admin.data.model.AdminBugReport
import com.hifzpath.feature.admin.data.model.AdminSecurityAlert
import java.text.NumberFormat
import java.util.Locale

// ═══════════════════════════════════════
// Severity Colors
// ═══════════════════════════════════════

private val SeverityColorsMap = mapOf(
    "critical" to Color(0xFFD32F2F),
    "high" to Color(0xFFE64A19),
    "medium" to Color(0xFFFF8F00),
    "low" to Color(0xFF388E3C),
    "info" to Color(0xFF1565C0)
)

// ═══════════════════════════════════════
// Alerts Tab
// ═══════════════════════════════════════

@Composable
fun AlertsTab(
    state: AlertsState,
    onSubTabChange: (AlertSubTab) -> Unit,
    onMarkReviewed: (String) -> Unit,
    onResetPoints: (String) -> Unit,
    onRefresh: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-tabs
        AlertsSubTabRow(
            selectedSubTab = state.selectedSubTab,
            alertCount = state.securityAlerts.size + state.highPriorityAlerts.size,
            bugReportCount = state.bugReports.size,
            onSubTabChange = onSubTabChange
        )

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            when (state.selectedSubTab) {
                AlertSubTab.SECURITY -> SecurityAlertsList(
                    alerts = state.highPriorityAlerts + state.securityAlerts,
                    actionInProgress = state.actionInProgress,
                    onMarkReviewed = onMarkReviewed,
                    onResetPoints = onResetPoints,
                    onRefresh = onRefresh
                )
                AlertSubTab.BUG_REPORTS -> BugReportsList(
                    reports = state.bugReports
                )
            }
        }
    }
}

@Composable
private fun AlertsSubTabRow(
    selectedSubTab: AlertSubTab,
    alertCount: Int,
    bugReportCount: Int,
    onSubTabChange: (AlertSubTab) -> Unit
) {
    TabRow(
        selectedTabIndex = AlertSubTab.entries.indexOf(selectedSubTab)
    ) {
        Tab(
            selected = selectedSubTab == AlertSubTab.SECURITY,
            onClick = { onSubTabChange(AlertSubTab.SECURITY) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Security ($alertCount)")
                }
            }
        )
        Tab(
            selected = selectedSubTab == AlertSubTab.BUG_REPORTS,
            onClick = { onSubTabChange(AlertSubTab.BUG_REPORTS) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Bugs ($bugReportCount)")
                }
            }
        )
    }
}

// ═══════════════════════════════════════
// Security Alerts List
// ═══════════════════════════════════════

@Composable
private fun SecurityAlertsList(
    alerts: List<AdminSecurityAlert>,
    actionInProgress: String?,
    onMarkReviewed: (String) -> Unit,
    onResetPoints: (String) -> Unit,
    onRefresh: () -> Unit
) {
    if (alerts.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = Color(0xFF4CAF50)
                )
                Spacer(Modifier.height(8.dp))
                Text("No security alerts", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    val unreviewedCount = alerts.count { !it.reviewed }
    val criticalCount = alerts.count { it.severity.equals("critical", ignoreCase = true) }
    val highCount = alerts.count { it.severity.equals("high", ignoreCase = true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Summary bar
        item {
            AlertsSummaryBar(
                total = alerts.size,
                unreviewed = unreviewedCount,
                critical = criticalCount,
                high = highCount,
                onRefresh = onRefresh
            )
        }

        items(alerts, key = { it.id }) { alert ->
            SecurityAlertCard(
                alert = alert,
                isActionInProgress = actionInProgress == alert.id,
                onMarkReviewed = { onMarkReviewed(alert.id) },
                onResetPoints = { onResetPoints(alert.userId) }
            )
        }
    }
}

@Composable
private fun AlertsSummaryBar(
    total: Int,
    unreviewed: Int,
    critical: Int,
    high: Int,
    onRefresh: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (critical > 0) Color(0xFFD32F2F).copy(alpha = 0.1f)
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$total alerts \u2022 $unreviewed unreviewed",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                if (critical > 0 || high > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (critical > 0) {
                            SeverityBadge("critical", critical)
                        }
                        if (high > 0) {
                            SeverityBadge("high", high)
                        }
                    }
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        }
    }
}

@Composable
private fun SeverityBadge(severity: String, count: Int) {
    val color = SeverityColorsMap[severity.lowercase()] ?: Color.Gray
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.15f)
    ) {
        Text(
            text = "$count ${severity.uppercase()}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = color
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun SecurityAlertCard(
    alert: AdminSecurityAlert,
    isActionInProgress: Boolean,
    onMarkReviewed: () -> Unit,
    onResetPoints: () -> Unit
) {
    val severityColor = SeverityColorsMap[alert.severity.lowercase()] ?: Color.Gray
    var expanded by remember { mutableStateOf(false) }
    val formatter = NumberFormat.getNumberInstance(Locale.US)

    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset User Points") },
            text = { Text("Reset all points for user ${alert.userId.take(12)}...?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetPoints()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFD32F2F))
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (alert.reviewed) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header row
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Severity badge
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = severityColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = alert.severity.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = severityColor
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (alert.isHighPriority) {
                    Spacer(Modifier.width(4.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFFD32F2F).copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "HIGH PRIORITY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD32F2F)
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (alert.reviewed) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Reviewed",
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                // Expand toggle
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // User & attempt info
            Text(
                text = "User: ${alert.userId.take(16)}...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (alert.attemptedPoints > 0) {
                Text(
                    text = "Attempted: ${formatter.format(alert.attemptedPoints)} pts (max: ${formatter.format(alert.maxAllowed)})",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                )
            }
            Text(
                text = "Violation: ${alert.violation}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Expanded details
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        if (alert.deviceInfo.isNotBlank()) {
                            Text(
                                text = "Device: ${alert.deviceInfo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (alert.browserInfo.isNotBlank()) {
                            Text(
                                text = "Browser: ${alert.browserInfo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (alert.flags.isNotEmpty()) {
                            Text(
                                text = "Flags: ${alert.flags.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Source: ${alert.source.ifBlank { "unknown" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Risk score: ${alert.riskScore}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Time: ${alert.timestamp}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Action buttons
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!alert.reviewed) {
                        FilledTonalButton(
                            onClick = onMarkReviewed,
                            enabled = !isActionInProgress,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isActionInProgress) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Mark Reviewed", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        enabled = !isActionInProgress,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Points", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════
// Bug Reports List
// ═══════════════════════════════════════

@Composable
private fun BugReportsList(reports: List<AdminBugReport>) {
    if (reports.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = Color(0xFF4CAF50)
                )
                Spacer(Modifier.height(8.dp))
                Text("No bug reports", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(reports, key = { it.id }) { report ->
            BugReportCard(report)
        }
    }
}

@Composable
private fun BugReportCard(report: AdminBugReport) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.BugReport,
                    contentDescription = null,
                    tint = Color(0xFFFF6F00),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = report.type.ifBlank { "Unknown" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )
                if (report.timestamp > 0) {
                    Text(
                        text = DateUtils.getRelativeTimeSpanString(
                            report.timestamp,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS,
                            DateUtils.FORMAT_ABBREV_RELATIVE
                        ).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (expanded && report.details.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        report.details.forEach { (key, value) ->
                            if (key != "timestamp" && key != "type") {
                                Text(
                                    text = "$key: $value",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
