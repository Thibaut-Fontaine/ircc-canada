package ca.thibaut.irccmonitor.core

import java.util.Locale

/**
 * Pure cookie header merge helper. Keeps app-private session state in sync
 * with `Set-Cookie` response headers without depending on Android framework
 * classes, so it can be exercised by JVM unit tests.
 */
object CookieJar {

    private val COOKIE_NAME = Regex("[!#$%&'*+\\-.^_`|~0-9A-Za-z]+")
    private val ATTRIBUTE_NAMES = setOf(
        "path",
        "domain",
        "expires",
        "max-age",
        "secure",
        "httponly",
        "samesite",
        "priority",
        "partitioned",
    )

    fun merge(existingHeader: String?, setCookieHeaders: List<String>): String {
        val cookies = LinkedHashMap<String, String>()
        for ((name, value) in headerPairs(existingHeader)) {
            cookies[name] = value
        }
        for (raw in setCookieHeaders) {
            val parsed = parseSetCookie(raw) ?: continue
            if (parsed.delete) {
                cookies.remove(parsed.name)
            } else {
                cookies[parsed.name] = parsed.value
            }
        }
        return cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    /** Splits a stored `Cookie` header into name/value pairs for WebView restore. */
    fun headerPairs(header: String?): List<Pair<String, String>> {
        if (header.isNullOrBlank()) return emptyList()
        val result = ArrayList<Pair<String, String>>()
        for (segment in header.split(';')) {
            val part = segment.trim()
            if (part.isEmpty() || hasControlCharacter(part)) continue
            val equals = part.indexOf('=')
            if (equals <= 0) continue
            val name = part.substring(0, equals).trim()
            val value = part.substring(equals + 1).trim()
            if (!COOKIE_NAME.matches(name)) continue
            result.add(name to value)
        }
        return result
    }

    private data class ParsedSetCookie(
        val name: String,
        val value: String,
        val delete: Boolean,
    )

    private fun parseSetCookie(raw: String): ParsedSetCookie? {
        if (raw.isBlank() || hasControlCharacter(raw)) return null
        val parts = raw.split(';')
        val first = parts[0].trim()
        val equals = first.indexOf('=')
        if (equals <= 0) return null
        val name = first.substring(0, equals).trim()
        if (!COOKIE_NAME.matches(name)) return null
        if (name.lowercase(Locale.ROOT) in ATTRIBUTE_NAMES) return null
        val value = first.substring(equals + 1).trim()

        var delete = false
        for (index in 1 until parts.size) {
            val attribute = parts[index].trim()
            if (attribute.isEmpty()) continue
            val attrEquals = attribute.indexOf('=')
            val attrName = (if (attrEquals >= 0) attribute.substring(0, attrEquals) else attribute)
                .trim()
                .lowercase(Locale.ROOT)
            if (attrName == "max-age" && attrEquals >= 0) {
                val rawSeconds = attribute.substring(attrEquals + 1).trim().trim('"')
                val seconds = rawSeconds.toLongOrNull()
                if (seconds != null && seconds <= 0L) {
                    delete = true
                }
            }
        }
        return ParsedSetCookie(name, value, delete)
    }

    private fun hasControlCharacter(value: String): Boolean =
        value.any { it == '\r' || it == '\n' || it == '\u0000' }
}
