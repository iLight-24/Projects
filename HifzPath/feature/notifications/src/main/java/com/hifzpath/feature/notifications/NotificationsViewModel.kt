package com.hifzpath.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.notifications.NotificationPreferences
import com.hifzpath.core.notifications.NotificationScheduler
import com.hifzpath.core.notifications.NotificationSettings
import com.hifzpath.core.notifications.StreakReminderWorker
import com.hifzpath.gamification.TopBarStateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationsUiState(
    val settings: NotificationSettings = NotificationSettings(),
    val hasNotificationPermission: Boolean = false,
    val canScheduleExactAlarms: Boolean = true,
    val isLoading: Boolean = true
)

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val preferences: NotificationPreferences,
    private val scheduler: NotificationScheduler,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    init {
        topBarStateProvider.initialize()
        viewModelScope.launch {
            preferences.settings.collect { settings ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        canScheduleExactAlarms = scheduler.canScheduleExactAlarms(),
                        isLoading = false
                    )
                }
            }
        }
    }

    fun updateNotificationPermissionState(granted: Boolean) {
        _uiState.update { it.copy(hasNotificationPermission = granted) }
    }

    fun refreshExactAlarmPermission() {
        _uiState.update { it.copy(canScheduleExactAlarms = scheduler.canScheduleExactAlarms()) }
    }

    fun getExactAlarmSettingsIntent() = scheduler.getExactAlarmSettingsIntent()

    // ── Daily Reminder ──

    fun toggleDailyReminder(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateDailyReminder(enabled)
            scheduler.scheduleAllEnabled()
        }
    }

    fun updateDailyReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = preferences.getSettings()
            preferences.updateDailyReminder(current.dailyReminderEnabled, hour, minute)
            if (current.dailyReminderEnabled) {
                scheduler.scheduleAllEnabled()
            }
        }
    }

    // ── Morning Azkar ──

    fun toggleAzkarMorning(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateAzkarMorning(enabled)
            scheduler.scheduleAllEnabled()
        }
    }

    fun updateAzkarMorningTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = preferences.getSettings()
            preferences.updateAzkarMorning(current.azkarMorningEnabled, hour, minute)
            if (current.azkarMorningEnabled) {
                scheduler.scheduleAllEnabled()
            }
        }
    }

    // ── Evening Azkar ──

    fun toggleAzkarEvening(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateAzkarEvening(enabled)
            scheduler.scheduleAllEnabled()
        }
    }

    fun updateAzkarEveningTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = preferences.getSettings()
            preferences.updateAzkarEvening(current.azkarEveningEnabled, hour, minute)
            if (current.azkarEveningEnabled) {
                scheduler.scheduleAllEnabled()
            }
        }
    }

    // ── Friday Al-Kahf ──

    fun toggleFridayKahf(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateFridayKahf(enabled)
            scheduler.scheduleAllEnabled()
        }
    }

    fun updateFridayKahfTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = preferences.getSettings()
            preferences.updateFridayKahf(current.fridayKahfEnabled, hour, minute)
            if (current.fridayKahfEnabled) {
                scheduler.scheduleAllEnabled()
            }
        }
    }

    // ── Streak Protection ──

    fun toggleStreakReminder(enabled: Boolean, context: android.content.Context) {
        viewModelScope.launch {
            preferences.updateStreakReminder(enabled)
            if (enabled) {
                StreakReminderWorker.enqueue(context)
            } else {
                StreakReminderWorker.cancel(context)
            }
        }
    }

    // ── Ayah of the Day ──

    fun toggleAyahOfDay(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateAyahOfDay(enabled)
            scheduler.scheduleAllEnabled()
        }
    }

    fun updateAyahOfDayTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = preferences.getSettings()
            preferences.updateAyahOfDay(current.ayahOfDayEnabled, hour, minute)
            if (current.ayahOfDayEnabled) {
                scheduler.scheduleAllEnabled()
            }
        }
    }
}
