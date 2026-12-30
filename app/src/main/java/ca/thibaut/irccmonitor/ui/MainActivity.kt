package ca.thibaut.irccmonitor.ui

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ListView
import android.widget.Switch
import android.widget.TextView
import ca.thibaut.irccmonitor.R
import ca.thibaut.irccmonitor.data.MonitorDatabase
import ca.thibaut.irccmonitor.data.MonitorPreferences
import ca.thibaut.irccmonitor.data.SessionState
import ca.thibaut.irccmonitor.work.AccountCheckWorker
import ca.thibaut.irccmonitor.work.MonitorScheduler
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {

    private lateinit var preferences: MonitorPreferences
    private lateinit var database: MonitorDatabase
    private lateinit var historyAdapter: HistoryAdapter
    private lateinit var listHistory: ListView
    private lateinit var switchMonitoring: Switch
    private lateinit var textMonitoringSummary: TextView
    private lateinit var textAccountStatus: TextView
    private lateinit var textAccountLastChecked: TextView
    private lateinit var buttonConnectAccount: Button
    private lateinit var textHistoryEmpty: TextView
    private var bindingSwitch = false
    private var stateReceiverRegistered = false
    private val stateChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AccountCheckWorker.ACTION_STATE_CHANGED) return
            refreshUi()
            refreshHistory()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        preferences = MonitorPreferences(this)
        database = MonitorDatabase.getInstance(this)
        listHistory = findViewById(R.id.list_history)

        val header = layoutInflater.inflate(R.layout.view_main_header, listHistory, false)
        switchMonitoring = header.findViewById(R.id.switch_monitoring)
        textMonitoringSummary = header.findViewById(R.id.text_monitoring_summary)
        textAccountStatus = header.findViewById(R.id.text_account_status)
        textAccountLastChecked = header.findViewById(R.id.text_account_last_checked)
        buttonConnectAccount = header.findViewById(R.id.button_connect_account)
        textHistoryEmpty = header.findViewById(R.id.text_history_empty)

        listHistory.addHeaderView(header, null, false)
        historyAdapter = HistoryAdapter(this)
        listHistory.adapter = historyAdapter

        switchMonitoring.setOnCheckedChangeListener { _, isChecked ->
            if (!bindingSwitch) {
                handleMonitoringToggled(isChecked)
            }
        }
        buttonConnectAccount.setOnClickListener {
            startActivity(Intent(this, IrccLoginActivity::class.java))
        }
    }

    @Suppress("UnspecifiedRegisterReceiverFlag")
    override fun onStart() {
        super.onStart()
        if (!stateReceiverRegistered) {
            val filter = IntentFilter(AccountCheckWorker.ACTION_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(stateChangedReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(stateChangedReceiver, filter)
            }
            stateReceiverRegistered = true
        }
    }

    override fun onStop() {
        if (stateReceiverRegistered) {
            unregisterReceiver(stateChangedReceiver)
            stateReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (preferences.isMonitoringEnabled) {
            MonitorScheduler.schedulePeriodic(this)
            if (preferences.sessionState == SessionState.ACTIVE) {
                MonitorScheduler.enqueueImmediateCheck(this)
            }
        }
        refreshUi()
        refreshHistory()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            refreshUi()
        }
    }

    private fun handleMonitoringToggled(enabled: Boolean) {
        if (enabled) {
            preferences.isMonitoringEnabled = true
            MonitorScheduler.schedulePeriodic(this)
            if (preferences.sessionState == SessionState.ACTIVE) {
                MonitorScheduler.enqueueImmediateCheck(this)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted()) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_NOTIFICATIONS,
                )
            }
        } else {
            preferences.isMonitoringEnabled = false
            MonitorScheduler.cancelAll(this)
        }
        refreshUi()
    }

    private fun refreshUi() {
        val enabled = preferences.isMonitoringEnabled

        bindingSwitch = true
        switchMonitoring.isChecked = enabled
        bindingSwitch = false

        textMonitoringSummary.text = if (!enabled) {
            getString(R.string.monitoring_summary_off)
        } else {
            val parts = ArrayList<String>()
            parts.add(getString(R.string.monitoring_summary_on))
            val lastSuccess = preferences.lastSuccessAt
            if (lastSuccess > 0L) {
                parts.add(getString(R.string.last_checked_format, formatTimestamp(lastSuccess)))
            }
            if (preferences.lastCheckFailed) {
                parts.add(getString(R.string.last_check_failed))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted()) {
                parts.add(getString(R.string.notifications_blocked))
            }
            parts.joinToString("\n")
        }

        val sessionState = preferences.sessionState
        textAccountStatus.text = getString(
            when (sessionState) {
                SessionState.NOT_CONNECTED -> R.string.account_status_not_connected
                SessionState.ACTIVE -> R.string.account_status_active
                SessionState.EXPIRED -> R.string.account_status_expired
            },
        )
        buttonConnectAccount.text = getString(
            if (sessionState == SessionState.NOT_CONNECTED) {
                R.string.account_connect_button
            } else {
                R.string.account_reconnect_button
            },
        )

        val lastChecked = preferences.lastSuccessAt
        textAccountLastChecked.text = if (lastChecked > 0L) {
            getString(R.string.account_last_checked_format, formatTimestamp(lastChecked))
        } else {
            getString(R.string.account_last_checked_never)
        }
    }

    private fun refreshHistory() {
        val items = database.loadHistory()
        historyAdapter.setItems(items)
        textHistoryEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun formatTimestamp(epochMillis: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(epochMillis))

    companion object {
        private const val REQUEST_NOTIFICATIONS = 1001
    }
}
