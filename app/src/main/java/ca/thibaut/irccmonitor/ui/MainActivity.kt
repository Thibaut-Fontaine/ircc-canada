package ca.thibaut.irccmonitor.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ListView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import ca.thibaut.irccmonitor.R
import ca.thibaut.irccmonitor.core.Urls
import ca.thibaut.irccmonitor.data.HistoryItem
import ca.thibaut.irccmonitor.data.MonitorDatabase
import ca.thibaut.irccmonitor.data.MonitorPreferences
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
    private lateinit var textAccountLastOpened: TextView
    private lateinit var buttonOpenAccount: Button
    private lateinit var textHistoryEmpty: TextView
    private var bindingSwitch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        preferences = MonitorPreferences(this)
        database = MonitorDatabase.getInstance(this)
        listHistory = findViewById(R.id.list_history)

        val header = layoutInflater.inflate(R.layout.view_main_header, listHistory, false)
        switchMonitoring = header.findViewById(R.id.switch_monitoring)
        textMonitoringSummary = header.findViewById(R.id.text_monitoring_summary)
        textAccountLastOpened = header.findViewById(R.id.text_account_last_opened)
        buttonOpenAccount = header.findViewById(R.id.button_open_account)
        textHistoryEmpty = header.findViewById(R.id.text_history_empty)

        listHistory.addHeaderView(header, null, false)
        historyAdapter = HistoryAdapter(this)
        listHistory.adapter = historyAdapter

        switchMonitoring.setOnCheckedChangeListener { _, isChecked ->
            if (!bindingSwitch) {
                handleMonitoringToggled(isChecked)
            }
        }
        buttonOpenAccount.setOnClickListener { openIrccAccount() }
        listHistory.setOnItemClickListener { _, _, position, _ ->
            val itemPosition = position - listHistory.headerViewsCount
            val item = historyAdapter.getItemOrNull(itemPosition) ?: return@setOnItemClickListener
            openHistoryItem(item)
        }
    }

    override fun onResume() {
        super.onResume()
        if (preferences.isMonitoringEnabled) {
            MonitorScheduler.schedule(this)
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
            MonitorScheduler.schedule(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted()) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_NOTIFICATIONS,
                )
            }
        } else {
            preferences.isMonitoringEnabled = false
            MonitorScheduler.cancel(this)
        }
        refreshUi()
    }

    private fun refreshUi() {
        val enabled = preferences.isMonitoringEnabled

        bindingSwitch = true
        switchMonitoring.isChecked = enabled
        bindingSwitch = false

        if (!enabled) {
            textMonitoringSummary.text = getString(R.string.monitoring_summary_off)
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
            textMonitoringSummary.text = parts.joinToString("\n")
        }

        val lastOpened = preferences.lastAccountOpenedAt
        textAccountLastOpened.text = if (lastOpened > 0L) {
            getString(R.string.account_last_opened_format, formatTimestamp(lastOpened))
        } else {
            getString(R.string.account_last_opened_never)
        }
    }

    private fun refreshHistory() {
        val items = database.loadHistory()
        historyAdapter.setItems(items)
        textHistoryEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openIrccAccount() {
        preferences.recordAccountOpened(System.currentTimeMillis())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(ACCOUNT_URL))
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.toast_no_browser, Toast.LENGTH_SHORT).show()
        }
        refreshUi()
    }

    private fun openHistoryItem(item: HistoryItem) {
        if (!Urls.isHttps(item.url)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url.trim()))
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.toast_no_browser, Toast.LENGTH_SHORT).show()
        }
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
        private const val ACCOUNT_URL =
            "https://www.canada.ca/en/immigration-refugees-citizenship/services/application/account.html"
    }
}
