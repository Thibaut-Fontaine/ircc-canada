package ca.thibaut.irccmonitor.work

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import ca.thibaut.irccmonitor.core.AtomFeedParser
import ca.thibaut.irccmonitor.core.FeedFetcher
import ca.thibaut.irccmonitor.data.MonitorDatabase
import ca.thibaut.irccmonitor.data.MonitorPreferences
import ca.thibaut.irccmonitor.notify.NotificationHelper

/**
 * Background fetch of the official IRCC Newsroom Atom feed.
 * Network/parse failures are recorded and retried; no raw errors are logged or shown.
 */
class NewsMonitorWorker(
    appContext: Context,
    params: WorkerParameters,
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val preferences = MonitorPreferences(applicationContext)
        if (!preferences.isMonitoringEnabled) {
            return Result.success()
        }

        return try {
            val xml = FeedFetcher.fetch()
            val entries = AtomFeedParser.parse(xml)
            val now = System.currentTimeMillis()

            val inserted = MonitorDatabase.getInstance(applicationContext)
                .applyDetection(entries, preferences.isBaselineDone, now)

            preferences.isBaselineDone = true
            preferences.recordSuccess(now)

            for (candidate in inserted) {
                NotificationHelper.notifyAnnouncement(applicationContext, candidate, now)
            }
            Result.success()
        } catch (_: Exception) {
            preferences.recordFailure()
            Result.retry()
        }
    }
}
