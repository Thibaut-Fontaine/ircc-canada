package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedFetcherAndUrlsTest {

    @Test
    fun feedUrlIsTheOfficialHttpsAtomEndpoint() {
        assertEquals(
            "https://api.io.canada.ca/io-server/gc/news/en/v2" +
                "?dept=departmentofcitizenshipandimmigration" +
                "&sort=publishedDate&orderBy=desc" +
                "&publishedDate%3E=2021-07-23&pick=50&format=atom" +
                "&atomtitle=Immigration,%20Refugees%20and%20Citizenship%20Canada",
            FeedFetcher.FEED_URL,
        )
        assertTrue(Urls.isHttps(FeedFetcher.FEED_URL))
    }

    @Test
    fun fetchRejectsNonHttpsAndMalformedUrlsWithoutNetwork() {
        assertThrows(FeedFetchException::class.java) {
            FeedFetcher.fetch("http://api.io.canada.ca/feed")
        }
        assertThrows(FeedFetchException::class.java) {
            FeedFetcher.fetch("not a url")
        }
        assertThrows(FeedFetchException::class.java) {
            FeedFetcher.fetch("")
        }
    }

    @Test
    fun isHttpsAcceptsOnlyHttpsUrlsWithHost() {
        assertTrue(Urls.isHttps("https://www.canada.ca/en/immigration-refugees-citizenship/news.html"))
        assertTrue(Urls.isHttps("HTTPS://example.com/path"))
        assertFalse(Urls.isHttps("http://www.canada.ca/"))
        assertFalse(Urls.isHttps("javascript:alert(1)"))
        assertFalse(Urls.isHttps("file:///etc/passwd"))
        assertFalse(Urls.isHttps("https://"))
        assertFalse(Urls.isHttps(""))
        assertFalse(Urls.isHttps("https://example.com/has space"))
    }
}
