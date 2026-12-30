package ca.thibaut.irccmonitor.core

import java.net.URI
import java.net.URISyntaxException

/** Small URL validation helper shared by UI and notifications. */
object Urls {

    fun isHttps(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = URI(trimmed)
            uri.isAbsolute &&
                uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank()
        } catch (_: URISyntaxException) {
            false
        }
    }
}
