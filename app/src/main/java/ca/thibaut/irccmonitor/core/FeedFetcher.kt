package ca.thibaut.irccmonitor.core

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URL

class FeedFetchException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Fetches the official IRCC Atom feed over HTTPS only. */
object FeedFetcher {

    const val FEED_URL =
        "https://api.io.canada.ca/io-server/gc/news/en/v2?dept=departmentofcitizenshipandimmigration&sort=publishedDate&orderBy=desc&publishedDate%3E=2021-07-23&pick=50&format=atom&atomtitle=Immigration,%20Refugees%20and%20Citizenship%20Canada"

    const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val USER_AGENT = "IRCCMonitor/1.0 (Android)"
    private const val ACCEPT = "application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.1"
    private const val READ_BUFFER_BYTES = 8 * 1024

    fun fetch(): String = fetch(FEED_URL)

    fun fetch(feedUrl: String): String {
        val initialUrl = try {
            URL(feedUrl)
        } catch (e: MalformedURLException) {
            throw FeedFetchException("Invalid feed URL", e)
        }
        if (!initialUrl.protocol.equals("https", ignoreCase = true)) {
            throw FeedFetchException("Feed URL must use HTTPS")
        }

        var connection: HttpURLConnection? = null
        try {
            connection = initialUrl.openConnection() as? HttpURLConnection
                ?: throw FeedFetchException("Unsupported feed connection")
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.useCaches = false
            connection.setRequestProperty("Accept", ACCEPT)
            connection.setRequestProperty("User-Agent", USER_AGENT)

            val status = connection.responseCode
            val finalUrl = connection.url
            if (finalUrl == null || !finalUrl.protocol.equals("https", ignoreCase = true)) {
                throw FeedFetchException("Feed redirected to a non-HTTPS URL")
            }
            if (status !in 200..299) {
                throw FeedFetchException("Feed request failed with HTTP $status")
            }

            val bytes = connection.inputStream.use { readLimited(it) }
            return decodeUtf8(bytes)
        } catch (e: FeedFetchException) {
            throw e
        } catch (e: IOException) {
            throw FeedFetchException("Feed request failed", e)
        } catch (e: SecurityException) {
            throw FeedFetchException("Feed request blocked", e)
        } finally {
            connection?.disconnect()
        }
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
                throw FeedFetchException("Feed response is too large")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun decodeUtf8(bytes: ByteArray): String {
        val text = String(bytes, Charsets.UTF_8)
        return if (text.startsWith('\uFEFF')) text.substring(1) else text
    }
}
