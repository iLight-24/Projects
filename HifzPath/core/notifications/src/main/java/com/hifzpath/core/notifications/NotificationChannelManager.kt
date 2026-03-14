package com.hifzpath.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Defines and creates all notification channels for the app.
 * Each notification type gets its own channel so users can control them
 * independently in system settings.
 */
@Singleton
class NotificationChannelManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        const val CHANNEL_DAILY_REMINDER = "daily_recitation_reminder"
        const val CHANNEL_STREAK = "streak_reminder"
        const val CHANNEL_FRIDAY_KAHF = "friday_kahf"
        const val CHANNEL_AZKAR = "azkar_reminder"
        const val CHANNEL_AYAH_OF_DAY = "ayah_of_day"
    }

    fun createAllChannels() {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_DAILY_REMINDER,
                context.getString(R.string.channel_daily_reminder),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_daily_reminder_desc)
            },
            NotificationChannel(
                CHANNEL_STREAK,
                context.getString(R.string.channel_streak),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_streak_desc)
            },
            NotificationChannel(
                CHANNEL_FRIDAY_KAHF,
                context.getString(R.string.channel_friday_kahf),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_friday_kahf_desc)
            },
            NotificationChannel(
                CHANNEL_AZKAR,
                context.getString(R.string.channel_azkar),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_azkar_desc)
            },
            NotificationChannel(
                CHANNEL_AYAH_OF_DAY,
                context.getString(R.string.channel_ayah_of_day),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_ayah_of_day_desc)
            }
        )

        notificationManager.createNotificationChannels(channels)
    }
}
