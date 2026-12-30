package ca.thibaut.irccmonitor.core

/**
 * One parsed Atom feed entry.
 *
 * @param entryKey stable identity: link when present, otherwise the Atom id.
 * @param url article link, or blank when the entry only has an id.
 * @param publishedAt epoch milliseconds from `updated` (fallback `published`), or 0.
 */
data class FeedEntry(
    val entryKey: String,
    val title: String,
    val url: String,
    val summary: String,
    val publishedAt: Long,
)

class FeedParseException(message: String, cause: Throwable? = null) : Exception(message, cause)
