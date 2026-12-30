package ca.thibaut.irccmonitor.data

import android.content.Context
import android.content.SharedPreferences

/** Local, non-sensitive monitor state stored in SharedPreferences. */
class MonitorPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isMonitoringEnabled: Boolean
        get() = prefs.getBoolean(KEY_MONITORING_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MONITORING_ENABLED, value).apply()
        }

    var isBaselineDone: Boolean
        get() = prefs.getBoolean(KEY_BASELINE_DONE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_BASELINE_DONE, value).apply()
        }

    val lastSuccessAt: Long
        get() = prefs.getLong(KEY_LAST_SUCCESS_AT, 0L)

    val lastCheckFailed: Boolean
        get() = prefs.getBoolean(KEY_LAST_CHECK_FAILED, false)

    val lastAccountOpenedAt: Long
        get() = prefs.getLong(KEY_LAST_ACCOUNT_OPENED_AT, 0L)

    fun recordSuccess(timestamp: Long) {
        prefs.edit()
            .putLong(KEY_LAST_SUCCESS_AT, timestamp)
            .putBoolean(KEY_LAST_CHECK_FAILED, false)
            .apply()
    }

    fun recordFailure() {
        prefs.edit()
            .putBoolean(KEY_LAST_CHECK_FAILED, true)
            .apply()
    }

    fun recordAccountOpened(timestamp: Long) {
        prefs.edit()
            .putLong(KEY_LAST_ACCOUNT_OPENED_AT, timestamp)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "monitor_prefs"
        const val KEY_MONITORING_ENABLED = "monitoring_enabled"
        const val KEY_BASELINE_DONE = "baseline_done"
        const val KEY_LAST_SUCCESS_AT = "last_success_at"
        const val KEY_LAST_CHECK_FAILED = "last_check_failed"
        const val KEY_LAST_ACCOUNT_OPENED_AT = "last_account_opened_at"
    }
}
