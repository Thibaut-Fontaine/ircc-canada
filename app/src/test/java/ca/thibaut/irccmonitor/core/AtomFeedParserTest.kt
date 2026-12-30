package ca.thibaut.irccmonitor.core

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AtomFeedParserTest {

    private val validFeed = """
        <?xml version="1.0" encoding="utf-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom">
          <title>Immigration, Refugees and Citizenship Canada</title>
          <entry>
            <title>Changes to Express Entry</title>
            <link rel="alternate" type="text/html" href="https://www.canada.ca/en/ircc/news/1.html"/>
            <id>tag:ircc,2026:1</id>
            <updated>2026-10-16T14:30:00-04:00</updated>
            <summary type="html">&lt;p&gt;New &amp;amp; improved &lt;b&gt;rules&lt;/b&gt;.&lt;/p&gt;</summary>
          </entry>
          <entry>
            <title>  Working Holiday   update </title>
            <link href=""/>
            <id>tag:ircc,2026:2</id>
            <published>2026-09-01T08:00:00Z</published>
            <summary>Plain summary</summary>
          </entry>
          <entry>
            <title>   </title>
            <link href="https://example.invalid/skip"/>
            <id>skip</id>
          </entry>
          <entry>
            <title>No key entry</title>
            <summary>ignored</summary>
          </entry>
        </feed>
    """.trimIndent()

    @Test
    fun parsesValidEntriesAndSkipsBlankTitleOrMissingKey() {
        val entries = AtomFeedParser.parse(validFeed)

        assertEquals(2, entries.size)

        val first = entries[0]
        assertEquals("https://www.canada.ca/en/ircc/news/1.html", first.entryKey)
        assertEquals("Changes to Express Entry", first.title)
        assertEquals("https://www.canada.ca/en/ircc/news/1.html", first.url)
        assertEquals("New & improved rules.", first.summary)
        assertEquals(
            OffsetDateTime.parse("2026-10-16T14:30:00-04:00").toInstant().toEpochMilli(),
            first.publishedAt,
        )

        val second = entries[1]
        assertEquals("tag:ircc,2026:2", second.entryKey)
        assertEquals("", second.url)
        assertEquals("Working Holiday update", second.title)
        assertEquals("Plain summary", second.summary)
        assertEquals(
            OffsetDateTime.parse("2026-09-01T08:00:00Z").toInstant().toEpochMilli(),
            second.publishedAt,
        )
    }

    @Test
    fun invalidOrMissingUpdatedFallsBackToPublished() {
        val feed = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Fallback date</title>
                <link href="https://www.canada.ca/fallback"/>
                <updated>not-a-date</updated>
                <published>2026-01-02T03:04:05+05:30</published>
                <summary>Summary</summary>
              </entry>
              <entry>
                <title>No dates</title>
                <id>only-id</id>
                <summary>Summary</summary>
              </entry>
            </feed>
        """.trimIndent()

        val entries = AtomFeedParser.parse(feed)

        assertEquals(2, entries.size)
        assertEquals(
            OffsetDateTime.parse("2026-01-02T03:04:05+05:30").toInstant().toEpochMilli(),
            entries[0].publishedAt,
        )
        assertEquals(0L, entries[1].publishedAt)
    }

    @Test
    fun prefersAlternateLinkOverNonAlternateLink() {
        val feed = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Multiple links</title>
                <link rel="enclosure" href="https://www.canada.ca/file.pdf"/>
                <link rel="alternate" href="https://www.canada.ca/article"/>
                <id>tag:ircc,multi</id>
                <updated>2026-01-01T00:00:00Z</updated>
                <summary>Summary</summary>
              </entry>
            </feed>
        """.trimIndent()

        val entries = AtomFeedParser.parse(feed)

        assertEquals(1, entries.size)
        assertEquals("https://www.canada.ca/article", entries[0].entryKey)
        assertEquals("https://www.canada.ca/article", entries[0].url)
    }

    @Test
    fun malformedXmlThrowsFeedParseException() {
        assertThrows(FeedParseException::class.java) {
            AtomFeedParser.parse("<feed><entry><title>broken")
        }
    }

    @Test
    fun doctypeIsRejectedCaseInsensitively() {
        val upper = """
            <!DOCTYPE feed [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <feed xmlns="http://www.w3.org/2005/Atom"><title>&xxe;</title></feed>
        """.trimIndent()
        val lower = """
            <!doctype feed [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <feed xmlns="http://www.w3.org/2005/Atom"><title>&xxe;</title></feed>
        """.trimIndent()

        assertThrows(FeedParseException::class.java) { AtomFeedParser.parse(upper) }
        assertThrows(FeedParseException::class.java) { AtomFeedParser.parse(lower) }
    }

    @Test
    fun nonFeedRootIsRejected() {
        val rss = """
            <rss version="2.0"><channel><title>Not Atom</title></channel></rss>
        """.trimIndent()

        assertThrows(FeedParseException::class.java) { AtomFeedParser.parse(rss) }
    }

    @Test
    fun emptyFeedReturnsEmptyList() {
        val feed = """
            <feed xmlns="http://www.w3.org/2005/Atom"><title>Empty</title></feed>
        """.trimIndent()

        assertTrue(AtomFeedParser.parse(feed).isEmpty())
    }
}
