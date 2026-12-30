package ca.thibaut.irccmonitor.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import ca.thibaut.irccmonitor.R
import ca.thibaut.irccmonitor.core.NotificationCandidate
import ca.thibaut.irccmonitor.core.Urls
import ca.thibaut.irccmonitor.ui.MainActivity

/** Platform notification channel and announcement notifications. */
object NotificationHelper {

    const val CHANNEL_ID = "ircc_announcements"
    private const val MAX_BIG_TEXT_LENGTH = 800

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyAnnouncement(
        context: Context,
        candidate: NotificationCandidate,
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
        val notificationId = notificationId(candidate.dedupeKey)
        val contentText = context.getString(
            if (candidate.isUpdate) {
                R.string.notification_updated
            } else {
                R.string.notification_new
            },
        )
        val bigText = truncateSummary(candidate.summary).ifBlank { contentText }
        val contentIntent = buildContentIntent(context, candidate.url, notificationId)

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ircc)
            .setContentTitle(candidate.title)
            .setContentText(contentText)
            .setStyle(Notification.BigTextStyle().bigText(bigText))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_EVENT)
            .setShowWhen(true)
            .setWhen(detectedAt)
            .setContentIntent(contentIntent)
            .build()

        try {
            manager.notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Notifications are blocked; history has already been stored.
        }
    }

    private fun buildContentIntent(context: Context, url: String, notificationId: Int): PendingIntent {
        val intent = if (Urls.isHttps(url)) {
            Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()))
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }
        return PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun notificationId(dedupeKey: String): Int = dedupeKey.hashCode() and Int.MAX_VALUE

    private fun truncateSummary(summary: String): String {
        if (summary.length <= MAX_BIG_TEXT_LENGTH) return summary
        return summary.take(MAX_BIG_TEXT_LENGTH - 1).trimEnd() + "…"
    }
}
