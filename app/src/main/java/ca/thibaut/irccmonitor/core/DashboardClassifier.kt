package ca.thibaut.irccmonitor.core

import java.net.URI
import java.net.URISyntaxException
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Pure classification helpers for the fixed IRCC dashboard response:
 * charset decoding, login redirect detection, and login HTML detection.
 */
object DashboardClassifier {

    private val CHARSET_PARAM = Regex(
        "(?i)(?:^|;)\\s*charset\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^;\\s]+))",
    )

    private val LOGIN_HOSTS = setOf(
        "clegc-gckey.gc.ca",
        "fjgc-gccf.gc.ca",
        "canada.ca",
    )

    private val LOGIN_PATH_FRAGMENTS = listOf(
        "gckey",
        "gccf",
        "sso",
        "saml",
        "login",
        "signin",
        "session",
    )

    private val PASSWORD_INPUT = Regex(
        "(?is)<input\\b[^>]*\\btype\\s*=\\s*[\"']?password\\b",
    )
    private val PASSWORD_FIELD = Regex(
        "(?is)<input\\b[^>]*\\b(?:name|id)\\s*=\\s*[\"']?[^\"'>\\s]*password",
    )
    private val GCKEY_LOGIN_FORM = Regex(
        "(?is)<form\\b[^>]*(?:gckey[_-]login|clegc-gckey|gckey\\.gc\\.ca)[^>]*>",
    )
    private val GCKEY_LOGIN_TITLE = Regex(
        "(?is)<title\\b[^>]*>[^<]*(?:gckey|cl[ée]gc)[^<]*</title\\s*>",
    )
    private val SESSION_EXPIRED = Regex(
        "(?iu)session\\s+(?:est\\s+|a\\s+)?expir(?:ée|é|e|ed)|session\\s+has\\s+expired|" +
            "session\\s+timeout",
    )

    fun charsetFor(contentType: String?): Charset {
        if (contentType.isNullOrBlank()) return StandardCharsets.UTF_8
        val match = CHARSET_PARAM.find(contentType) ?: return StandardCharsets.UTF_8
        val name = match.groupValues[1]
            .ifEmpty { match.groupValues[2].ifEmpty { match.groupValues[3] } }
            .trim()
            .trim('"', '\'')
        if (name.isEmpty()) return StandardCharsets.UTF_8
        return try {
            Charset.forName(name)
        } catch (_: Exception) {
            StandardCharsets.UTF_8
        }
    }

    fun decodeBody(bytes: ByteArray, contentType: String?): String {
        val decoded = String(bytes, charsetFor(contentType))
        return if (decoded.startsWith('\uFEFF')) decoded.substring(1) else decoded
    }

    fun isLoginRedirect(location: String?): Boolean {
        val trimmed = location?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        val uri = try {
            URI(trimmed)
        } catch (_: URISyntaxException) {
            return false
        }
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        if (isLoginHost(host)) return true
        val path = (uri.rawPath ?: uri.path ?: "").lowercase(Locale.ROOT)
        return LOGIN_PATH_FRAGMENTS.any { path.contains(it) }
    }

    fun isLoginHtml(html: String): Boolean {
        if (html.isBlank()) return false
        if (PASSWORD_INPUT.containsMatchIn(html)) return true
        if (PASSWORD_FIELD.containsMatchIn(html)) return true
        if (GCKEY_LOGIN_FORM.containsMatchIn(html)) return true
        if (GCKEY_LOGIN_TITLE.containsMatchIn(html)) return true
        return SESSION_EXPIRED.containsMatchIn(html)
    }

    fun isExpiredHttp(status: Int, location: String?): Boolean =
        status == 401 || (status in 300..399 && isLoginRedirect(location))

    private fun isLoginHost(host: String): Boolean {
        if (host.isEmpty()) return false
        for (loginHost in LOGIN_HOSTS) {
            if (host == loginHost || host.endsWith(".$loginHost")) return true
        }
        return false
    }
}
