package ca.thibaut.irccmonitor.data

import android.content.Context
import android.content.SharedPreferences
import java.util.Locale

/** Honest IRCC session states surfaced by the UI. */
enum class SessionState {
    NOT_CONNECTED,
    ACTIVE,
    EXPIRED,
}

/** Local, non-sensitive monitor state stored in SharedPreferences. */
class MonitorPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isMonitoringEnabled: Boolean
        get() = prefs.getBoolean(KEY_MONITORING_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MONITORING_ENABLED, value).apply()
        }

    var sessionState: SessionState
        get() {
            val raw = prefs.getString(KEY_SESSION_STATE, null) ?: return SessionState.NOT_CONNECTED
            return try {
                SessionState.valueOf(raw.uppercase(Locale.ROOT))
            } catch (_: IllegalArgumentException) {
                SessionState.NOT_CONNECTED
            }
        }
        set(value) {
            prefs.edit().putString(KEY_SESSION_STATE, value.name).apply()
        }

    val lastSuccessAt: Long
        get() = prefs.getLong(KEY_LAST_SUCCESS_AT, 0L)

    val lastCheckFailed: Boolean
        get() = prefs.getBoolean(KEY_LAST_CHECK_FAILED, false)

    fun recordSuccess(timestamp: Long) {
        prefs.edit()
            .putLong(KEY_LAST_SUCCESS_AT, timestamp)
            .putBoolean(KEY_LAST_CHECK_FAILED, false)
            .putString(KEY_SESSION_STATE, SessionState.ACTIVE.name)
            .apply()
    }

    fun recordFailure() {
        prefs.edit()
            .putBoolean(KEY_LAST_CHECK_FAILED, true)
            .apply()
    }

    fun recordSessionExpired() {
        prefs.edit()
            .putString(KEY_SESSION_STATE, SessionState.EXPIRED.name)
            .putBoolean(KEY_LAST_CHECK_FAILED, false)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "monitor_prefs"
        const val KEY_MONITORING_ENABLED = "monitoring_enabled"
        const val KEY_SESSION_STATE = "session_state"
        const val KEY_LAST_SUCCESS_AT = "last_success_at"
        const val KEY_LAST_CHECK_FAILED = "last_check_failed"
    }
}
