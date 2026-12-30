package ca.thibaut.irccmonitor.core

import java.net.URI
import java.net.URISyntaxException

/** Fixed IRCC endpoints and URL guards shared by session, WebView and worker code. */
object IrccUrls {

    const val DASHBOARD_HOST = "onlineservices-servicesenligne.cic.gc.ca"
    const val DASHBOARD_PATH_PREFIX = "/mycic/dashboard"
    const val DASHBOARD_URL = "https://$DASHBOARD_HOST$DASHBOARD_PATH_PREFIX"
    const val ACCOUNT_START_URL =
        "https://www.canada.ca/fr/immigration-refugies-citoyennete/services/demande/compte.html"

    private val POST_LOGIN_LANDING_PATHS = setOf(
        "/mycic",
        "/mycic/",
        "/mycic/start",
        "/mycic/start/",
        "/mycic/home",
        "/mycic/home/",
    )

    fun isDashboardUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = parse(url) ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.host.equals(DASHBOARD_HOST, ignoreCase = true)) return false
        val path = uri.path ?: return false
        return path.startsWith(DASHBOARD_PATH_PREFIX)
    }

    fun isPostLoginLandingUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = parse(url) ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.host.equals(DASHBOARD_HOST, ignoreCase = true)) return false
        val path = uri.path ?: return false
        return path in POST_LOGIN_LANDING_PATHS
    }

    fun isAllowedWebViewUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (trimmed == "about:blank") return true
        val uri = parse(trimmed) ?: return false
        return uri.isAbsolute &&
            uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank()
    }

    private fun parse(url: String): URI? = try {
        URI(url.trim())
    } catch (_: URISyntaxException) {
        null
    }
}
