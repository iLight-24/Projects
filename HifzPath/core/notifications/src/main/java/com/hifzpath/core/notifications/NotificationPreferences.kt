package com.hifzpath.core.notifications

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.notificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notification_preferences"
)

/**
 * Persists notification schedule preferences in a dedicated DataStore,
 * separate from the main app preferences to maintain clean separation.
 */
@Singleton
class NotificationPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private object Keys {
        // Daily Recitation Reminder
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("notif_daily_reminder_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("notif_daily_reminder_hour")
        val DAILY_REMINDER_MINUTE = intPreferencesKey("notif_daily_reminder_minute")

        // Morning Azkar
        val AZKAR_MORNING_ENABLED = booleanPreferencesKey("notif_azkar_morning_enabled")
        val AZKAR_MORNING_HOUR = intPreferencesKey("notif_azkar_morning_hour")
        val AZKAR_MORNING_MINUTE = intPreferencesKey("notif_azkar_morning_minute")

        // Evening Azkar
        val AZKAR_EVENING_ENABLED = booleanPreferencesKey("notif_azkar_evening_enabled")
        val AZKAR_EVENING_HOUR = intPreferencesKey("notif_azkar_evening_hour")
        val AZKAR_EVENING_MINUTE = intPreferencesKey("notif_azkar_evening_minute")

        // Friday Surah Al-Kahf
        val FRIDAY_KAHF_ENABLED = booleanPreferencesKey("notif_friday_kahf_enabled")
        val FRIDAY_KAHF_HOUR = intPreferencesKey("notif_friday_kahf_hour")
        val FRIDAY_KAHF_MINUTE = intPreferencesKey("notif_friday_kahf_minute")

        // Streak Protection Reminder
        val STREAK_REMINDER_ENABLED = booleanPreferencesKey("notif_streak_reminder_enabled")

        // Ayah of the Day
        val AYAH_OF_DAY_ENABLED = booleanPreferencesKey("notif_ayah_of_day_enabled")
        val AYAH_OF_DAY_HOUR = intPreferencesKey("notif_ayah_of_day_hour")
        val AYAH_OF_DAY_MINUTE = intPreferencesKey("notif_ayah_of_day_minute")
    }

    val settings: Flow<NotificationSettings> = context.notificationDataStore.data.map { prefs ->
        NotificationSettings(
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: false,
            dailyReminderHour = prefs[Keys.DAILY_REMINDER_HOUR] ?: 8,
            dailyReminderMinute = prefs[Keys.DAILY_REMINDER_MINUTE] ?: 0,
            azkarMorningEnabled = prefs[Keys.AZKAR_MORNING_ENABLED] ?: false,
            azkarMorningHour = prefs[Keys.AZKAR_MORNING_HOUR] ?: 6,
            azkarMorningMinute = prefs[Keys.AZKAR_MORNING_MINUTE] ?: 0,
            azkarEveningEnabled = prefs[Keys.AZKAR_EVENING_ENABLED] ?: false,
            azkarEveningHour = prefs[Keys.AZKAR_EVENING_HOUR] ?: 17,
            azkarEveningMinute = prefs[Keys.AZKAR_EVENING_MINUTE] ?: 0,
            fridayKahfEnabled = prefs[Keys.FRIDAY_KAHF_ENABLED] ?: false,
            fridayKahfHour = prefs[Keys.FRIDAY_KAHF_HOUR] ?: 10,
            fridayKahfMinute = prefs[Keys.FRIDAY_KAHF_MINUTE] ?: 0,
            streakReminderEnabled = prefs[Keys.STREAK_REMINDER_ENABLED] ?: false,
            ayahOfDayEnabled = prefs[Keys.AYAH_OF_DAY_ENABLED] ?: false,
            ayahOfDayHour = prefs[Keys.AYAH_OF_DAY_HOUR] ?: 9,
            ayahOfDayMinute = prefs[Keys.AYAH_OF_DAY_MINUTE] ?: 0
        )
    }

    suspend fun getSettings(): NotificationSettings = settings.first()

    suspend fun updateDailyReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.notificationDataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_ENABLED] = enabled
            hour?.let { prefs[Keys.DAILY_REMINDER_HOUR] = it }
            minute?.let { prefs[Keys.DAILY_REMINDER_MINUTE] = it }
        }
    }

    suspend fun updateAzkarMorning(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.notificationDataStore.edit { prefs ->
            prefs[Keys.AZKAR_MORNING_ENABLED] = enabled
            hour?.let { prefs[Keys.AZKAR_MORNING_HOUR] = it }
            minute?.let { prefs[Keys.AZKAR_MORNING_MINUTE] = it }
        }
    }

    suspend fun updateAzkarEvening(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.notificationDataStore.edit { prefs ->
            prefs[Keys.AZKAR_EVENING_ENABLED] = enabled
            hour?.let { prefs[Keys.AZKAR_EVENING_HOUR] = it }
            minute?.let { prefs[Keys.AZKAR_EVENING_MINUTE] = it }
        }
    }

    suspend fun updateFridayKahf(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.notificationDataStore.edit { prefs ->
            prefs[Keys.FRIDAY_KAHF_ENABLED] = enabled
            hour?.let { prefs[Keys.FRIDAY_KAHF_HOUR] = it }
            minute?.let { prefs[Keys.FRIDAY_KAHF_MINUTE] = it }
        }
    }

    suspend fun updateStreakReminder(enabled: Boolean) {
        context.notificationDataStore.edit { prefs ->
            prefs[Keys.STREAK_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun updateAyahOfDay(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.notificationDataStore.edit { prefs ->
            prefs[Keys.AYAH_OF_DAY_ENABLED] = enabled
            hour?.let { prefs[Keys.AYAH_OF_DAY_HOUR] = it }
            minute?.let { prefs[Keys.AYAH_OF_DAY_MINUTE] = it }
        }
    }
}

/**
 * Immutable snapshot of all notification preferences.
 */
data class NotificationSettings(
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderHour: Int = 8,
    val dailyReminderMinute: Int = 0,
    val azkarMorningEnabled: Boolean = false,
    val azkarMorningHour: Int = 6,
    val azkarMorningMinute: Int = 0,
    val azkarEveningEnabled: Boolean = false,
    val azkarEveningHour: Int = 17,
    val azkarEveningMinute: Int = 0,
    val fridayKahfEnabled: Boolean = false,
    val fridayKahfHour: Int = 10,
    val fridayKahfMinute: Int = 0,
    val streakReminderEnabled: Boolean = false,
    val ayahOfDayEnabled: Boolean = false,
    val ayahOfDayHour: Int = 9,
    val ayahOfDayMinute: Int = 0
)
