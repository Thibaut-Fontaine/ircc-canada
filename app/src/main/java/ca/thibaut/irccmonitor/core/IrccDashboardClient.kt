package ca.thibaut.irccmonitor.core

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Raw result of the fixed authenticated dashboard GET. */
sealed class DashboardFetch {
    data class Response(
        val status: Int,
        val location: String?,
        val contentType: String?,
        val body: String?,
        val setCookies: List<String>,
    ) : DashboardFetch()

    data object NetworkError : DashboardFetch()
}

/**
 * Fetches the fixed server-rendered IRCC dashboard over HTTPS only.
 * Redirects are never followed so login redirects can be classified as expiry.
 * No body, cookie, or raw error is logged.
 */
object IrccDashboardClient {

    const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val READ_BUFFER_BYTES = 8 * 1024

    private const val ACCEPT =
        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
    private const val ACCEPT_LANGUAGE = "fr-CA,fr;q=0.9,en;q=0.8"
    private const val CACHE_CONTROL = "no-cache"

    fun fetch(cookieHeader: String, userAgent: String): DashboardFetch {
        val url = try {
            URL(IrccUrls.DASHBOARD_URL)
        } catch (_: Exception) {
            return DashboardFetch.NetworkError
        }
        if (!url.protocol.equals("https", ignoreCase = true) ||
            !url.host.equals(IrccUrls.DASHBOARD_HOST, ignoreCase = true)
        ) {
            return DashboardFetch.NetworkError
        }

        var connection: HttpURLConnection? = null
        try {
            connection = url.openConnection() as? HttpURLConnection
                ?: return DashboardFetch.NetworkError
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Cookie", cookieHeader)
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty("Accept", ACCEPT)
            connection.setRequestProperty("Accept-Language", ACCEPT_LANGUAGE)
            connection.setRequestProperty("Cache-Control", CACHE_CONTROL)

            val status = connection.responseCode
            val location = connection.getHeaderField("Location")
            val contentType = connection.contentType
            val setCookies = collectSetCookies(connection)
            val body = if (status == 200) {
                val bytes = connection.inputStream.use { readLimited(it) }
                DashboardClassifier.decodeBody(bytes, contentType)
            } else {
                try {
                    connection.errorStream?.close()
                } catch (_: IOException) {
                    // Best-effort cleanup only; no body is used for non-200 responses.
                }
                null
            }
            return DashboardFetch.Response(
                status = status,
                location = location,
                contentType = contentType,
                body = body,
                setCookies = setCookies,
            )
        } catch (_: IOException) {
            return DashboardFetch.NetworkError
        } catch (_: SecurityException) {
            return DashboardFetch.NetworkError
        } catch (_: Exception) {
            return DashboardFetch.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun collectSetCookies(connection: HttpURLConnection): List<String> {
        val cookies = ArrayList<String>()
        for ((name, values) in connection.headerFields) {
            if (name != null && name.equals("Set-Cookie", ignoreCase = true) && values != null) {
                cookies.addAll(values)
            }
        }
        return cookies
    }

    private fun readLimited(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(READ_BUFFER_BYTES)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > MAX_RESPONSE_BYTES) {
                throw IOException("Dashboard response is too large")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}
