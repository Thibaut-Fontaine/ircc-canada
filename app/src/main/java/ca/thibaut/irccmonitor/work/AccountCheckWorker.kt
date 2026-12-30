package ca.thibaut.irccmonitor.work

import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import ca.thibaut.irccmonitor.core.CookieJar
import ca.thibaut.irccmonitor.core.DashboardClassifier
import ca.thibaut.irccmonitor.core.DashboardFetch
import ca.thibaut.irccmonitor.core.EicStatusParser
import ca.thibaut.irccmonitor.core.IrccDashboardClient
import ca.thibaut.irccmonitor.core.IrccUrls
import ca.thibaut.irccmonitor.data.MonitorDatabase
import ca.thibaut.irccmonitor.data.MonitorPreferences
import ca.thibaut.irccmonitor.data.SessionState
import ca.thibaut.irccmonitor.data.SessionVault
import ca.thibaut.irccmonitor.notify.NotificationHelper

/**
 * Periodic and immediate authenticated GET of the fixed IRCC dashboard.
 * The same call reads the server-rendered IEC status and keeps the session
 * active. No cookies, bodies, tokens or raw errors are logged.
 */
class AccountCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : Worker(appContext, params) {

    override fun doWork(): Result =
        try {
            checkAccount()
        } finally {
            notifyStateChanged()
        }

    private fun checkAccount(): Result {
        val preferences = MonitorPreferences(applicationContext)
        if (!preferences.isMonitoringEnabled ||
            preferences.sessionState != SessionState.ACTIVE
        ) {
            return Result.success()
        }

        val vault = SessionVault(applicationContext)
        val cookie = vault.loadCookieHeader()
        val userAgent = vault.userAgent
        if (cookie.isNullOrBlank() || userAgent.isNullOrBlank()) {
            expireSession(preferences, vault)
            return Result.success()
        }

        return try {
            when (val fetch = IrccDashboardClient.fetch(cookie, userAgent)) {
                DashboardFetch.NetworkError -> transientFailure(preferences)
                is DashboardFetch.Response -> handleResponse(fetch, cookie, preferences, vault)
            }
        } catch (_: Exception) {
            transientFailure(preferences)
        }
    }

    private fun handleResponse(
        response: DashboardFetch.Response,
        currentCookie: String,
        preferences: MonitorPreferences,
        vault: SessionVault,
    ): Result {
        if (DashboardClassifier.isExpiredHttp(response.status, response.location)) {
            expireSession(preferences, vault)
            return Result.success()
        }
        if (response.status != 200) {
            return transientFailure(preferences)
        }
        val body = response.body ?: return transientFailure(preferences)
        val statusText = EicStatusParser.parse(body)
        if (statusText == null) {
            if (DashboardClassifier.isLoginHtml(body)) {
                expireSession(preferences, vault)
                return Result.success()
            }
            return transientFailure(preferences)
        }

        val mergedCookie = CookieJar.merge(currentCookie, response.setCookies)
        if (mergedCookie.isBlank()) {
            expireSession(preferences, vault)
            return Result.success()
        }
        if (!vault.saveCookieHeader(mergedCookie)) {
            return transientFailure(preferences)
        }
        applySetCookiesToWebView(response.setCookies)

        val now = System.currentTimeMillis()
        val historyItem = MonitorDatabase.getInstance(applicationContext)
            .applyStatus(statusText, now)
        preferences.recordSuccess(now)

        if (historyItem != null) {
            try {
                NotificationHelper.notifyStatusChange(applicationContext, historyItem, now)
            } catch (_: Exception) {
                // History is already persisted; notification failure must not retry the check.
            }
        }
        return Result.success()
    }

    private fun applySetCookiesToWebView(setCookies: List<String>) {
        if (setCookies.isEmpty()) return
        try {
            val cookieManager = CookieManager.getInstance()
            for (raw in setCookies) {
                cookieManager.setCookie(IrccUrls.DASHBOARD_URL, raw)
            }
            cookieManager.flush()
        } catch (_: Exception) {
            // The encrypted snapshot remains authoritative; WebView sync is best-effort.
        }
    }

    private fun expireSession(preferences: MonitorPreferences, vault: SessionVault) {
        preferences.recordSessionExpired()
        vault.clear()
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
        } catch (_: Exception) {
            // Best-effort clear; session state is already expired and snapshot cleared.
        }
    }

    private fun transientFailure(preferences: MonitorPreferences): Result {
        preferences.recordFailure()
        return Result.retry()
    }

    private fun notifyStateChanged() {
        try {
            val intent = Intent(ACTION_STATE_CHANGED)
                .setPackage(applicationContext.packageName)
            applicationContext.sendBroadcast(intent)
        } catch (_: Exception) {
            // Persisted state remains authoritative; UI refresh is best-effort.
        }
    }

    companion object {
        const val ACTION_STATE_CHANGED = "ca.thibaut.irccmonitor.action.STATE_CHANGED"
    }
}
