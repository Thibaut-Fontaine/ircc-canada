package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangeDetectorTest {

    private fun relevantEntry(
        key: String = "https://www.canada.ca/news/1",
        title: String = "Changes to Express Entry",
        summary: String = "New rules for applicants.",
        url: String = key,
        publishedAt: Long = 1_000L,
    ) = FeedEntry(
        entryKey = key,
        title = title,
        url = url,
        summary = summary,
        publishedAt = publishedAt,
    )

    private fun irrelevantEntry(
        key: String = "https://www.canada.ca/news/2",
        title: String = "Statement on International Migrants Day",
        summary: String = "Migration shapes lives and communities around the world.",
        url: String = key,
        publishedAt: Long = 2_000L,
    ) = FeedEntry(
        entryKey = key,
        title = title,
        url = url,
        summary = summary,
        publishedAt = publishedAt,
    )

    @Test
    fun firstRunIsBaselineWithNoNotificationsAndUpsertsEveryDistinctEntry() {
        val relevant = relevantEntry()
        val irrelevant = irrelevantEntry()
        val duplicate = relevantEntry(summary = "Duplicate entry with changed content")
        val entries = listOf(relevant, irrelevant, duplicate)

        val result = ChangeDetector.detect(entries, emptyMap(), baselineDone = false)

        assertTrue(result.baseline)
        assertTrue(result.notifications.isEmpty())
        assertEquals(2, result.seenUpserts.size)
        assertEquals(
            mapOf(
                relevant.entryKey to Hashing.contentHash(relevant),
                irrelevant.entryKey to Hashing.contentHash(irrelevant),
            ),
            result.seenUpserts.associate { it.entryKey to it.contentHash },
        )
    }

    @Test
    fun baselineWithExistingSeenRowsStillNotifiesNothing() {
        val entries = listOf(relevantEntry(), irrelevantEntry())
        val seen = mapOf("https://www.canada.ca/news/1" to "old-hash")

        val result = ChangeDetector.detect(entries, seen, baselineDone = false)

        assertTrue(result.baseline)
        assertTrue(result.notifications.isEmpty())
        assertEquals(2, result.seenUpserts.size)
    }

    @Test
    fun newRelevantEntryNotifiesOnceWithNewDedupeKey() {
        val existing = relevantEntry(key = "https://www.canada.ca/news/existing")
        val fresh = relevantEntry(
            key = "https://www.canada.ca/news/fresh",
            title = "New work permit rules",
            summary = "Details for applicants.",
            url = "https://www.canada.ca/news/fresh",
            publishedAt = 5_000L,
        )
        val seen = mapOf(existing.entryKey to Hashing.contentHash(existing))

        val result = ChangeDetector.detect(listOf(existing, fresh), seen, baselineDone = true)

        assertFalse(result.baseline)
        assertEquals(listOf(fresh.entryKey), result.seenUpserts.map { it.entryKey })
        assertEquals(1, result.notifications.size)

        val notification = result.notifications.single()
        val hash = Hashing.contentHash(fresh)
        assertEquals(Hashing.dedupeKey(fresh.entryKey, hash), notification.dedupeKey)
        assertEquals(fresh.entryKey, notification.entryKey)
        assertEquals(fresh.title, notification.title)
        assertEquals(fresh.url, notification.url)
        assertEquals(fresh.summary, notification.summary)
        assertEquals(fresh.publishedAt, notification.publishedAt)
        assertEquals(hash, notification.contentHash)
        assertFalse(notification.isUpdate)
    }

    @Test
    fun unchangedEntryWithChangedTimestampDoesNotNotifyOrUpsert() {
        val seenEntry = relevantEntry(publishedAt = 1_000L)
        val feedEntry = relevantEntry(publishedAt = 9_999L)
        val seen = mapOf(seenEntry.entryKey to Hashing.contentHash(seenEntry))

        val result = ChangeDetector.detect(listOf(feedEntry), seen, baselineDone = true)

        assertFalse(result.baseline)
        assertTrue(result.seenUpserts.isEmpty())
        assertTrue(result.notifications.isEmpty())
    }

    @Test
    fun newIrrelevantEntryIsUpsertedWithoutNotification() {
        val entry = irrelevantEntry()

        val result = ChangeDetector.detect(listOf(entry), emptyMap(), baselineDone = true)

        assertFalse(result.baseline)
        assertTrue(result.notifications.isEmpty())
        assertEquals(
            listOf(SeenUpsert(entry.entryKey, Hashing.contentHash(entry))),
            result.seenUpserts,
        )
    }

    @Test
    fun changedContentOfExistingEntryEmitsUpdateWithNewDedupeKey() {
        val oldEntry = relevantEntry(summary = "Old summary for applicants.")
        val newEntry = relevantEntry(summary = "New summary for applicants.")
        val oldHash = Hashing.contentHash(oldEntry)
        val newHash = Hashing.contentHash(newEntry)
        assertNotEquals(oldHash, newHash)
        val seen = mapOf(oldEntry.entryKey to oldHash)

        val result = ChangeDetector.detect(listOf(newEntry), seen, baselineDone = true)

        assertEquals(listOf(SeenUpsert(newEntry.entryKey, newHash)), result.seenUpserts)
        assertEquals(1, result.notifications.size)

        val notification = result.notifications.single()
        assertTrue(notification.isUpdate)
        assertEquals(newHash, notification.contentHash)
        assertEquals(Hashing.dedupeKey(newEntry.entryKey, newHash), notification.dedupeKey)
        assertNotEquals(
            Hashing.dedupeKey(oldEntry.entryKey, oldHash),
            notification.dedupeKey,
        )
    }

    @Test
    fun changedContentOfExistingIrrelevantEntryUpdatesSeenOnly() {
        val oldEntry = irrelevantEntry(summary = "Old statement text.")
        val newEntry = irrelevantEntry(summary = "New statement text.")
        val seen = mapOf(oldEntry.entryKey to Hashing.contentHash(oldEntry))

        val result = ChangeDetector.detect(listOf(newEntry), seen, baselineDone = true)

        assertTrue(result.notifications.isEmpty())
        assertEquals(
            listOf(SeenUpsert(newEntry.entryKey, Hashing.contentHash(newEntry))),
            result.seenUpserts,
        )
    }

    @Test
    fun repeatedRunWithSameContentEmitsNothing() {
        val first = relevantEntry()
        val second = irrelevantEntry()
        val entries = listOf(first, second)
        val initialSeen = mapOf(
            first.entryKey to Hashing.contentHash(first),
            second.entryKey to Hashing.contentHash(second),
        )

        val result = ChangeDetector.detect(entries, initialSeen, baselineDone = true)

        assertTrue(result.seenUpserts.isEmpty())
        assertTrue(result.notifications.isEmpty())
    }

    @Test
    fun duplicateEntryKeysInOneFeedAreHandledOnceKeepingFirst() {
        val first = relevantEntry(summary = "First version.")
        val duplicate = relevantEntry(summary = "Second version, different content.")

        val baselineResult = ChangeDetector.detect(listOf(first, duplicate), emptyMap(), baselineDone = false)
        assertEquals(
            listOf(SeenUpsert(first.entryKey, Hashing.contentHash(first))),
            baselineResult.seenUpserts,
        )

        val newResult = ChangeDetector.detect(listOf(first, duplicate), emptyMap(), baselineDone = true)
        assertEquals(
            listOf(SeenUpsert(first.entryKey, Hashing.contentHash(first))),
            newResult.seenUpserts,
        )
        assertEquals(1, newResult.notifications.size)
        assertEquals(Hashing.contentHash(first), newResult.notifications.single().contentHash)

        val unchangedFirstThenDuplicate = ChangeDetector.detect(
            listOf(first, duplicate),
            mapOf(first.entryKey to Hashing.contentHash(first)),
            baselineDone = true,
        )
        assertTrue(unchangedFirstThenDuplicate.seenUpserts.isEmpty())
        assertTrue(unchangedFirstThenDuplicate.notifications.isEmpty())
    }

    @Test
    fun entriesAbsentFromLaterFeedKeepTheirSeenRows() {
        val absent = relevantEntry(key = "https://www.canada.ca/news/absent")
        val present = relevantEntry(key = "https://www.canada.ca/news/present", title = "Work permit update")
        val seen = mapOf(
            absent.entryKey to Hashing.contentHash(absent),
            present.entryKey to Hashing.contentHash(present),
        )

        val result = ChangeDetector.detect(listOf(present), seen, baselineDone = true)

        assertTrue(result.seenUpserts.isEmpty())
        assertTrue(result.notifications.isEmpty())
        assertNull(result.seenUpserts.firstOrNull { it.entryKey == absent.entryKey })
        assertTrue(seen.containsKey(absent.entryKey))
    }

    @Test
    fun baselineUpsertsIrrelevantEntriesToo() {
        val irrelevant = irrelevantEntry()

        val result = ChangeDetector.detect(listOf(irrelevant), emptyMap(), baselineDone = false)

        assertEquals(
            listOf(SeenUpsert(irrelevant.entryKey, Hashing.contentHash(irrelevant))),
            result.seenUpserts,
        )
    }
}
