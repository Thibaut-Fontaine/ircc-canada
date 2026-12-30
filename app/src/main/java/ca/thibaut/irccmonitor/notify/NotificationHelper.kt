package ca.thibaut.irccmonitor.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import ca.thibaut.irccmonitor.R
import ca.thibaut.irccmonitor.core.EicStatusParser
import ca.thibaut.irccmonitor.data.HistoryItem
import ca.thibaut.irccmonitor.ui.MainActivity

/** Platform notification channel and IEC status change notifications. */
object NotificationHelper {

    const val CHANNEL_ID = "ircc_iec_status"
    const val NOTIFICATION_ID = 1001
    private const val MAX_BIG_TEXT_LENGTH = 800

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyStatusChange(
        context: Context,
        item: HistoryItem,
        detectedAt: Long,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        createChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val isInvitation = EicStatusParser.isInvitation(item.statusText)
        val title = context.getString(
            if (isInvitation) {
                R.string.notification_title_invitation
            } else {
                R.string.notification_title_changed
            },
        )
        val contentText = truncate(item.statusText)
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ircc)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(Notification.BigTextStyle().bigText(contentText))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_EVENT)
            .setShowWhen(true)
            .setWhen(detectedAt)
            .setContentIntent(contentIntent)
            .build()

        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notifications are blocked; history has already been stored.
        }
    }

    private fun truncate(text: String): String {
        if (text.length <= MAX_BIG_TEXT_LENGTH) return text
        return text.take(MAX_BIG_TEXT_LENGTH - 1).trimEnd() + "…"
    }
}
