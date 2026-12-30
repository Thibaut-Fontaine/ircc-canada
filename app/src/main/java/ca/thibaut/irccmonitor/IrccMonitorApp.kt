package ca.thibaut.irccmonitor

import android.app.Application
import ca.thibaut.irccmonitor.data.MonitorPreferences
import ca.thibaut.irccmonitor.data.SessionState
import ca.thibaut.irccmonitor.notify.NotificationHelper
import ca.thibaut.irccmonitor.work.MonitorScheduler

class IrccMonitorApp : Application() {

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
        val preferences = MonitorPreferences(this)
        if (preferences.isMonitoringEnabled) {
            MonitorScheduler.schedulePeriodic(this)
            if (preferences.sessionState == SessionState.ACTIVE) {
                MonitorScheduler.enqueueImmediateCheck(this)
            }
        }
    }
}
