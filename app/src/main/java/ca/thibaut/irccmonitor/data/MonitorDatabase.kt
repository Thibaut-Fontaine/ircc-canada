package ca.thibaut.irccmonitor.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import ca.thibaut.irccmonitor.core.ChangeDetector
import ca.thibaut.irccmonitor.core.FeedEntry
import ca.thibaut.irccmonitor.core.NotificationCandidate

/** One user-visible notification history row. */
data class HistoryItem(
    val dedupeKey: String,
    val title: String,
    val url: String,
    val publishedAt: Long,
    val detectedAt: Long,
)

/**
 * Local SQLite storage (schema v1): seen entry hashes and notification history.
 * No credentials or browser data are ever stored here.
 */
class MonitorDatabase private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION,
) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE $TABLE_SEEN (" +
                "$COLUMN_ENTRY_KEY TEXT PRIMARY KEY NOT NULL, " +
                "$COLUMN_CONTENT_HASH TEXT NOT NULL, " +
                "$COLUMN_LAST_SEEN_AT INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE $TABLE_HISTORY (" +
                "$COLUMN_DEDUPE_KEY TEXT PRIMARY KEY NOT NULL, " +
                "$COLUMN_ENTRY_KEY TEXT NOT NULL, " +
                "$COLUMN_TITLE TEXT NOT NULL, " +
                "$COLUMN_URL TEXT NOT NULL, " +
                "$COLUMN_PUBLISHED_AT INTEGER NOT NULL, " +
                "$COLUMN_DETECTED_AT INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE INDEX $INDEX_HISTORY_DETECTED_AT ON $TABLE_HISTORY ($COLUMN_DETECTED_AT DESC)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema v1: no migrations exist yet. Rollback is clearing app data/uninstall.
    }

    /**
     * Runs change detection and persistence in one transaction.
     * Returns only history rows that were actually inserted (CONFLICT_IGNORE guard),
     * so retries cannot notify twice.
     */
    fun applyDetection(
        entries: List<FeedEntry>,
        baselineDone: Boolean,
        now: Long,
    ): List<NotificationCandidate> {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val seen = loadSeen(db)
            val result = ChangeDetector.detect(entries, seen, baselineDone)

            for (upsert in result.seenUpserts) {
                val values = ContentValues().apply {
                    put(COLUMN_ENTRY_KEY, upsert.entryKey)
                    put(COLUMN_CONTENT_HASH, upsert.contentHash)
                    put(COLUMN_LAST_SEEN_AT, now)
                }
                db.insertWithOnConflict(TABLE_SEEN, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }

            val inserted = ArrayList<NotificationCandidate>()
            for (candidate in result.notifications) {
                val values = ContentValues().apply {
                    put(COLUMN_DEDUPE_KEY, candidate.dedupeKey)
                    put(COLUMN_ENTRY_KEY, candidate.entryKey)
                    put(COLUMN_TITLE, candidate.title)
                    put(COLUMN_URL, candidate.url)
                    put(COLUMN_PUBLISHED_AT, candidate.publishedAt)
                    put(COLUMN_DETECTED_AT, now)
                }
                val rowId = db.insertWithOnConflict(
                    TABLE_HISTORY,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
                if (rowId != -1L) {
                    inserted.add(candidate)
                }
            }

            db.setTransactionSuccessful()
            return inserted
        } finally {
            db.endTransaction()
        }
    }

    fun loadHistory(): List<HistoryItem> {
        val items = ArrayList<HistoryItem>()
        readableDatabase.rawQuery(
            "SELECT $COLUMN_DEDUPE_KEY, $COLUMN_TITLE, $COLUMN_URL, " +
                "$COLUMN_PUBLISHED_AT, $COLUMN_DETECTED_AT " +
                "FROM $TABLE_HISTORY ORDER BY $COLUMN_DETECTED_AT DESC, rowid DESC",
            null,
        ).use { cursor ->
            val dedupeIndex = cursor.getColumnIndexOrThrow(COLUMN_DEDUPE_KEY)
            val titleIndex = cursor.getColumnIndexOrThrow(COLUMN_TITLE)
            val urlIndex = cursor.getColumnIndexOrThrow(COLUMN_URL)
            val publishedIndex = cursor.getColumnIndexOrThrow(COLUMN_PUBLISHED_AT)
            val detectedIndex = cursor.getColumnIndexOrThrow(COLUMN_DETECTED_AT)
            while (cursor.moveToNext()) {
                items.add(
                    HistoryItem(
                        dedupeKey = cursor.getString(dedupeIndex),
                        title = cursor.getString(titleIndex),
                        url = cursor.getString(urlIndex),
                        publishedAt = cursor.getLong(publishedIndex),
                        detectedAt = cursor.getLong(detectedIndex),
                    ),
                )
            }
        }
        return items
    }

    private fun loadSeen(db: SQLiteDatabase): Map<String, String> {
        val seen = HashMap<String, String>()
        db.rawQuery(
            "SELECT $COLUMN_ENTRY_KEY, $COLUMN_CONTENT_HASH FROM $TABLE_SEEN",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                seen[cursor.getString(0)] = cursor.getString(1)
            }
        }
        return seen
    }

    companion object {
        const val DATABASE_NAME = "ircc_monitor.db"
        const val DATABASE_VERSION = 1

        const val TABLE_SEEN = "seen_entries"
        const val TABLE_HISTORY = "history"
        const val INDEX_HISTORY_DETECTED_AT = "idx_history_detected_at"

        const val COLUMN_ENTRY_KEY = "entry_key"
        const val COLUMN_CONTENT_HASH = "content_hash"
        const val COLUMN_LAST_SEEN_AT = "last_seen_at"
        const val COLUMN_DEDUPE_KEY = "dedupe_key"
        const val COLUMN_TITLE = "title"
        const val COLUMN_URL = "url"
        const val COLUMN_PUBLISHED_AT = "published_at"
        const val COLUMN_DETECTED_AT = "detected_at"

        @Volatile
        private var instance: MonitorDatabase? = null

        fun getInstance(context: Context): MonitorDatabase =
            instance ?: synchronized(this) {
                instance ?: MonitorDatabase(context).also { instance = it }
            }
    }
}
