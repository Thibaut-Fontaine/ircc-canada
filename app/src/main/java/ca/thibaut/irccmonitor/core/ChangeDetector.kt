package ca.thibaut.irccmonitor.core

/** A seen-state row to upsert. */
data class SeenUpsert(
    val entryKey: String,
    val contentHash: String,
)

/** A relevant new or changed announcement that should be recorded in history. */
data class NotificationCandidate(
    val dedupeKey: String,
    val entryKey: String,
    val title: String,
    val url: String,
    val summary: String,
    val publishedAt: Long,
    val contentHash: String,
    val isUpdate: Boolean,
)

/** Pure result of comparing feed entries with the stored seen state. */
data class DetectionResult(
    val baseline: Boolean,
    val seenUpserts: List<SeenUpsert>,
    val notifications: List<NotificationCandidate>,
)

/**
 * Pure change and relevance detection.
 *
 * - The first completed run (`baselineDone == false`) records every distinct entry
 *   without emitting notifications.
 * - Later runs upsert only new or changed entries and emit notifications only for
 *   relevant ones. Entries absent from the feed are left untouched.
 */
object ChangeDetector {

    fun detect(
        entries: List<FeedEntry>,
        seen: Map<String, String>,
        baselineDone: Boolean,
    ): DetectionResult {
        val distinct = distinctByEntryKey(entries)
        val upserts = ArrayList<SeenUpsert>()

        if (!baselineDone) {
            for (entry in distinct) {
                upserts.add(SeenUpsert(entry.entryKey, Hashing.contentHash(entry)))
            }
            return DetectionResult(
                baseline = true,
                seenUpserts = upserts,
                notifications = emptyList(),
            )
        }

        val notifications = ArrayList<NotificationCandidate>()
        for (entry in distinct) {
            val contentHash = Hashing.contentHash(entry)
            val oldHash = seen[entry.entryKey]
            if (oldHash == contentHash) continue

            upserts.add(SeenUpsert(entry.entryKey, contentHash))
            if (RelevanceFilter.isRelevant(entry.title, entry.summary)) {
                notifications.add(
                    NotificationCandidate(
                        dedupeKey = Hashing.dedupeKey(entry.entryKey, contentHash),
                        entryKey = entry.entryKey,
                        title = entry.title,
                        url = entry.url,
                        summary = entry.summary,
                        publishedAt = entry.publishedAt,
                        contentHash = contentHash,
                        isUpdate = oldHash != null,
                    ),
                )
            }
        }

        return DetectionResult(
            baseline = false,
            seenUpserts = upserts,
            notifications = notifications,
        )
    }

    private fun distinctByEntryKey(entries: List<FeedEntry>): List<FeedEntry> {
        val keys = HashSet<String>(entries.size)
        val result = ArrayList<FeedEntry>(entries.size)
        for (entry in entries) {
            if (keys.add(entry.entryKey)) {
                result.add(entry)
            }
        }
        return result
    }
}
