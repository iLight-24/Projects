package com.hifzpath.core.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules and cancels notification alarms using [AlarmManager].
 *
 * Uses exact alarms for time-critical reminders (daily recitation, azkar, Al-Kahf)
 * and handles Android 12+ exact alarm permission requirements.
 */
@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: NotificationPreferences
) {

    companion object {
        // Request codes for PendingIntent — unique per notification type
        const val REQUEST_DAILY_REMINDER = 1001
        const val REQUEST_AZKAR_MORNING = 1002
        const val REQUEST_AZKAR_EVENING = 1003
        const val REQUEST_FRIDAY_KAHF = 1004
        const val REQUEST_AYAH_OF_DAY = 1005

        // Intent extras
        const val EXTRA_NOTIFICATION_TYPE = "notification_type"
    }

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /**
     * Returns true if the app can schedule exact alarms (always true on API < 31,
     * permission-dependent on API 31+).
     */
    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    /**
     * Returns an intent that opens system settings for granting exact alarm permission.
     * Only relevant on Android 12+.
     */
    fun getExactAlarmSettingsIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        } else {
            null
        }
    }

    /**
     * Schedules all enabled notifications based on current preferences.
     * Call this on app startup, after permission grants, and after boot.
     */
    suspend fun scheduleAllEnabled() {
        val settings = preferences.getSettings()

        if (settings.dailyReminderEnabled) {
            scheduleDailyAlarm(
                REQUEST_DAILY_REMINDER,
                NotificationType.DAILY_REMINDER,
                settings.dailyReminderHour,
                settings.dailyReminderMinute
            )
        } else {
            cancelAlarm(REQUEST_DAILY_REMINDER)
        }

        if (settings.azkarMorningEnabled) {
            scheduleDailyAlarm(
                REQUEST_AZKAR_MORNING,
                NotificationType.AZKAR_MORNING,
                settings.azkarMorningHour,
                settings.azkarMorningMinute
            )
        } else {
            cancelAlarm(REQUEST_AZKAR_MORNING)
        }

        if (settings.azkarEveningEnabled) {
            scheduleDailyAlarm(
                REQUEST_AZKAR_EVENING,
                NotificationType.AZKAR_EVENING,
                settings.azkarEveningHour,
                settings.azkarEveningMinute
            )
        } else {
            cancelAlarm(REQUEST_AZKAR_EVENING)
        }

        if (settings.fridayKahfEnabled) {
            scheduleWeeklyAlarm(
                REQUEST_FRIDAY_KAHF,
                NotificationType.FRIDAY_KAHF,
                Calendar.FRIDAY,
                settings.fridayKahfHour,
                settings.fridayKahfMinute
            )
        } else {
            cancelAlarm(REQUEST_FRIDAY_KAHF)
        }

        if (settings.ayahOfDayEnabled) {
            scheduleDailyAlarm(
                REQUEST_AYAH_OF_DAY,
                NotificationType.AYAH_OF_DAY,
                settings.ayahOfDayHour,
                settings.ayahOfDayMinute
            )
        } else {
            cancelAlarm(REQUEST_AYAH_OF_DAY)
        }
    }

    /**
     * Schedules a repeating daily alarm at the specified hour and minute.
     * If the time has already passed today, schedules for tomorrow.
     */
    private fun scheduleDailyAlarm(
        requestCode: Int,
        type: NotificationType,
        hour: Int,
        minute: Int
    ) {
        val calendar = getNextTriggerTime(hour, minute)
        val pendingIntent = createPendingIntent(requestCode, type)

        scheduleExactAlarm(calendar.timeInMillis, pendingIntent)
    }

    /**
     * Schedules a weekly alarm for a specific day of week.
     */
    private fun scheduleWeeklyAlarm(
        requestCode: Int,
        type: NotificationType,
        dayOfWeek: Int,
        hour: Int,
        minute: Int
    ) {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, dayOfWeek)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)

            // If the calculated time is in the past, move to next week
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.WEEK_OF_YEAR, 1)
            }
        }

        val pendingIntent = createPendingIntent(requestCode, type)
        scheduleExactAlarm(calendar.timeInMillis, pendingIntent)
    }

    private fun scheduleExactAlarm(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        if (!canScheduleExactAlarms()) return

        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }

    fun cancelAlarm(requestCode: Int) {
        val intent = Intent(context, NotificationAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        pendingIntent?.let { alarmManager.cancel(it) }
    }

    private fun createPendingIntent(requestCode: Int, type: NotificationType): PendingIntent {
        val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
            putExtra(EXTRA_NOTIFICATION_TYPE, type.name)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun getNextTriggerTime(hour: Int, minute: Int): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)

            // If time has already passed today, schedule for tomorrow
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
    }
}
