package com.hifzpath.feature.notifications

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.ui.components.*
import com.hifzpath.core.ui.theme.*

@Composable
fun NotificationsScreen(
    onMenuClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // ── Android 13+ POST_NOTIFICATIONS permission ──
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateNotificationPermissionState(granted)
    }

    // Request permission on first composition if needed
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.updateNotificationPermissionState(true)
        }
    }

    // Refresh exact alarm permission when resuming
    LaunchedEffect(Unit) {
        viewModel.refreshExactAlarmPermission()
    }

    PageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()
            HifzPathTopBar(
                topBarState = topBarState,
                title = stringResource(R.string.notifications_title),
                onMenuClick = onMenuClick,
                onProfileClick = { onNavigate("profile") }
            )

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // ── Permission Warnings ──
                    if (!uiState.hasNotificationPermission &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        PermissionWarningCard(
                            text = stringResource(R.string.notif_permission_needed),
                            buttonText = stringResource(R.string.notif_grant_permission),
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        )
                    }

                    if (!uiState.canScheduleExactAlarms) {
                        PermissionWarningCard(
                            text = stringResource(R.string.notif_exact_alarm_needed),
                            buttonText = stringResource(R.string.notif_open_settings),
                            onClick = {
                                viewModel.getExactAlarmSettingsIntent()?.let {
                                    context.startActivity(it)
                                }
                            }
                        )
                    }

                    // ═══════════════════════════════════
                    // Daily Recitation Reminder
                    // ═══════════════════════════════════
                    NotificationSection(
                        title = stringResource(R.string.section_daily_reminder),
                        icon = Icons.Default.MenuBook
                    ) {
                        NotificationToggleWithTime(
                            title = stringResource(R.string.daily_reminder_title),
                            subtitle = stringResource(R.string.daily_reminder_subtitle),
                            enabled = uiState.settings.dailyReminderEnabled,
                            hour = uiState.settings.dailyReminderHour,
                            minute = uiState.settings.dailyReminderMinute,
                            onToggle = { viewModel.toggleDailyReminder(it) },
                            onTimeChange = { h, m -> viewModel.updateDailyReminderTime(h, m) }
                        )
                    }

                    // ═══════════════════════════════════
                    // Azkar Reminders
                    // ═══════════════════════════════════
                    NotificationSection(
                        title = stringResource(R.string.section_azkar),
                        icon = Icons.Default.AutoStories
                    ) {
                        NotificationToggleWithTime(
                            title = stringResource(R.string.azkar_morning_title),
                            subtitle = stringResource(R.string.azkar_morning_subtitle),
                            enabled = uiState.settings.azkarMorningEnabled,
                            hour = uiState.settings.azkarMorningHour,
                            minute = uiState.settings.azkarMorningMinute,
                            onToggle = { viewModel.toggleAzkarMorning(it) },
                            onTimeChange = { h, m -> viewModel.updateAzkarMorningTime(h, m) }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        NotificationToggleWithTime(
                            title = stringResource(R.string.azkar_evening_title),
                            subtitle = stringResource(R.string.azkar_evening_subtitle),
                            enabled = uiState.settings.azkarEveningEnabled,
                            hour = uiState.settings.azkarEveningHour,
                            minute = uiState.settings.azkarEveningMinute,
                            onToggle = { viewModel.toggleAzkarEvening(it) },
                            onTimeChange = { h, m -> viewModel.updateAzkarEveningTime(h, m) }
                        )
                    }

                    // ═══════════════════════════════════
                    // Friday Surah Al-Kahf
                    // ═══════════════════════════════════
                    NotificationSection(
                        title = stringResource(R.string.section_friday_kahf),
                        icon = Icons.Default.Mosque
                    ) {
                        NotificationToggleWithTime(
                            title = stringResource(R.string.friday_kahf_title),
                            subtitle = stringResource(R.string.friday_kahf_subtitle),
                            enabled = uiState.settings.fridayKahfEnabled,
                            hour = uiState.settings.fridayKahfHour,
                            minute = uiState.settings.fridayKahfMinute,
                            onToggle = { viewModel.toggleFridayKahf(it) },
                            onTimeChange = { h, m -> viewModel.updateFridayKahfTime(h, m) }
                        )
                    }

                    // ═══════════════════════════════════
                    // Streak Protection
                    // ═══════════════════════════════════
                    NotificationSection(
                        title = stringResource(R.string.section_streak),
                        icon = Icons.Default.LocalFireDepartment
                    ) {
                        NotificationToggle(
                            title = stringResource(R.string.streak_reminder_title),
                            subtitle = stringResource(R.string.streak_reminder_subtitle),
                            enabled = uiState.settings.streakReminderEnabled,
                            onToggle = { viewModel.toggleStreakReminder(it, context) }
                        )
                    }

                    // ═══════════════════════════════════
                    // Ayah of the Day
                    // ═══════════════════════════════════
                    NotificationSection(
                        title = stringResource(R.string.section_ayah_of_day),
                        icon = Icons.Default.FormatQuote
                    ) {
                        NotificationToggleWithTime(
                            title = stringResource(R.string.ayah_of_day_title),
                            subtitle = stringResource(R.string.ayah_of_day_subtitle),
                            enabled = uiState.settings.ayahOfDayEnabled,
                            hour = uiState.settings.ayahOfDayHour,
                            minute = uiState.settings.ayahOfDayMinute,
                            onToggle = { viewModel.toggleAyahOfDay(it) },
                            onTimeChange = { h, m -> viewModel.updateAyahOfDayTime(h, m) }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    IslamicPatternDivider()
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

// ═══════════════════════════════════════════
// Reusable Composables
// ═══════════════════════════════════════════

@Composable
private fun PermissionWarningCard(
    text: String,
    buttonText: String,
    onClick: () -> Unit
) {
    HifzPathCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onClick,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(buttonText)
                }
            }
        }
    }
}

@Composable
private fun NotificationSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        SectionHeader(title = title, icon = icon)
        Spacer(modifier = Modifier.height(8.dp))
        HifzPathCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(4.dp)) { content() }
        }
    }
}

@Composable
private fun NotificationToggle(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }
}

@Composable
private fun NotificationToggleWithTime(
    title: String,
    subtitle: String,
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onToggle: (Boolean) -> Unit,
    onTimeChange: (Int, Int) -> Unit
) {
    var showTimePicker by remember { mutableStateOf(false) }
    val timeText = String.format("%02d:%02d", hour, minute)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }

        if (enabled) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { showTimePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.scheduled_at, timeText),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onConfirm = { h, m ->
                onTimeChange(h, m)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        title = { Text(stringResource(R.string.select_time)) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = state)
            }
        }
    )
}
