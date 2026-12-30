package ca.thibaut.irccmonitor.ui

import android.app.Activity
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.Toast
import ca.thibaut.irccmonitor.R
import ca.thibaut.irccmonitor.core.CookieJar
import ca.thibaut.irccmonitor.core.IrccUrls
import ca.thibaut.irccmonitor.data.MonitorPreferences
import ca.thibaut.irccmonitor.data.SessionState
import ca.thibaut.irccmonitor.data.SessionVault
import ca.thibaut.irccmonitor.work.MonitorScheduler

/**
 * Embedded WebView for manual IRCC sign-in (GCKey or Sign-In Partner) and 2FA.
 * No JavaScript interface, password capture, autofill, logging, or SSL bypass is
 * present. Once the official dashboard is reached, the app captures only the
 * IRCC session cookie header and WebView User-Agent into encrypted local storage.
 */
class IrccLoginActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var vault: SessionVault
    private lateinit var preferences: MonitorPreferences
    private var finalizing = false
    private var redirectedToDashboard = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        vault = SessionVault(this)
        preferences = MonitorPreferences(this)
        webView = findViewById(R.id.web_login)
        findViewById<Button>(R.id.button_close_login).setOnClickListener { finish() }

        configureWebView()
        restoreStoredCookies()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return true
                return !IrccUrls.isAllowedWebViewUrl(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (url != null && IrccUrls.isDashboardUrl(url)) {
                    finalizeSession()
                } else if (!redirectedToDashboard && IrccUrls.isPostLoginLandingUrl(url)) {
                    redirectedToDashboard = true
                    view?.loadUrl(IrccUrls.DASHBOARD_URL)
                }
            }
        }
        webView.loadUrl(IrccUrls.ACCOUNT_START_URL)
    }

    private fun configureWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            @Suppress("DEPRECATION")
            saveFormData = false
            setSupportMultipleWindows(false)
        }
        webView.webChromeClient = WebChromeClient()
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)
    }

    private fun restoreStoredCookies() {
        val header = vault.loadCookieHeader() ?: return
        try {
            val cookieManager = CookieManager.getInstance()
            for ((name, value) in CookieJar.headerPairs(header)) {
                cookieManager.setCookie(IrccUrls.DASHBOARD_URL, "$name=$value")
            }
            cookieManager.flush()
        } catch (_: Exception) {
            // Best-effort restore; the user can still sign in manually.
        }
    }

    private fun finalizeSession() {
        if (finalizing) return
        finalizing = true
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.flush()
            val cookie = cookieManager.getCookie(IrccUrls.DASHBOARD_URL)
            if (cookie.isNullOrBlank()) {
                finalizing = false
                Toast.makeText(this, R.string.login_cookies_missing, Toast.LENGTH_SHORT).show()
                return
            }
            if (!vault.saveCookieHeader(cookie)) {
                finalizing = false
                Toast.makeText(this, R.string.login_save_failed, Toast.LENGTH_SHORT).show()
                return
            }
            val userAgent = webView.settings.userAgentString
            if (userAgent.isNullOrBlank() || !vault.saveUserAgent(userAgent)) {
                vault.clear()
                finalizing = false
                Toast.makeText(this, R.string.login_save_failed, Toast.LENGTH_SHORT).show()
                return
            }

            preferences.sessionState = SessionState.ACTIVE
            if (preferences.isMonitoringEnabled) {
                MonitorScheduler.schedulePeriodic(this)
                MonitorScheduler.enqueueImmediateCheck(this)
            }
            setResult(RESULT_OK)
            finish()
        } catch (_: Exception) {
            finalizing = false
            Toast.makeText(this, R.string.login_save_failed, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.destroy()
        }
        super.onDestroy()
    }
}
