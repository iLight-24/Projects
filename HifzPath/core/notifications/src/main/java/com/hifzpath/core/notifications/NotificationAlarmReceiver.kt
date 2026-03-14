package com.hifzpath.core.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * BroadcastReceiver that fires when an alarm triggers.
 * Builds and shows the appropriate notification based on [NotificationType].
 *
 * After showing the notification, it re-schedules the next occurrence
 * (since we use one-shot exact alarms for reliability).
 */
@AndroidEntryPoint
class NotificationAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var notificationScheduler: NotificationScheduler

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val typeName = intent.getStringExtra(NotificationScheduler.EXTRA_NOTIFICATION_TYPE)
            ?: return
        val type = try {
            NotificationType.valueOf(typeName)
        } catch (_: IllegalArgumentException) {
            return
        }

        if (!hasNotificationPermission(context)) return

        val (channelId, title, body, notificationId) = getNotificationContent(context, type)

        // Deep link intent: opens the app's main activity.
        // The activity should route to the relevant screen based on the extra.
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", getDeepLinkRoute(type))
            }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)

        // Re-schedule the next occurrence (exact alarms are one-shot)
        val pendingResult = goAsync()
        scope.launch {
            try {
                notificationScheduler.scheduleAllEnabled()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun getNotificationContent(
        context: Context,
        type: NotificationType
    ): NotificationContent {
        return when (type) {
            NotificationType.DAILY_REMINDER -> NotificationContent(
                channelId = NotificationChannelManager.CHANNEL_DAILY_REMINDER,
                title = context.getString(R.string.notif_daily_title),
                body = context.getString(R.string.notif_daily_body),
                notificationId = 2001
            )
            NotificationType.AZKAR_MORNING -> NotificationContent(
                channelId = NotificationChannelManager.CHANNEL_AZKAR,
                title = context.getString(R.string.notif_azkar_morning_title),
                body = context.getString(R.string.notif_azkar_morning_body),
                notificationId = 2002
            )
            NotificationType.AZKAR_EVENING -> NotificationContent(
                channelId = NotificationChannelManager.CHANNEL_AZKAR,
                title = context.getString(R.string.notif_azkar_evening_title),
                body = context.getString(R.string.notif_azkar_evening_body),
                notificationId = 2003
            )
            NotificationType.FRIDAY_KAHF -> NotificationContent(
                channelId = NotificationChannelManager.CHANNEL_FRIDAY_KAHF,
                title = context.getString(R.string.notif_kahf_title),
                body = context.getString(R.string.notif_kahf_body),
                notificationId = 2004
            )
            NotificationType.STREAK_PROTECTION -> NotificationContent(
                channelId = NotificationChannelManager.CHANNEL_STREAK,
                title = context.getString(R.string.notif_streak_title),
                body = context.getString(R.string.notif_streak_body),
                notificationId = 2005
            )
            NotificationType.AYAH_OF_DAY -> NotificationContent(
                channelId = NotificationChannelManager.CHANNEL_AYAH_OF_DAY,
                title = context.getString(R.string.notif_ayah_title),
                body = context.getString(R.string.notif_ayah_body),
                notificationId = 2006
            )
        }
    }

    private fun getDeepLinkRoute(type: NotificationType): String {
        return when (type) {
            NotificationType.DAILY_REMINDER -> "recitation"
            NotificationType.AZKAR_MORNING, NotificationType.AZKAR_EVENING -> "azkar"
            NotificationType.FRIDAY_KAHF -> "mushaf/surah/18/ayah/1"
            NotificationType.STREAK_PROTECTION -> "home"
            NotificationType.AYAH_OF_DAY -> "home"
        }
    }

    private data class NotificationContent(
        val channelId: String,
        val title: String,
        val body: String,
        val notificationId: Int
    )
}
