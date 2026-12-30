package ca.thibaut.irccmonitor.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import ca.thibaut.irccmonitor.core.Hashing
import ca.thibaut.irccmonitor.core.StatusChangeDetector
import ca.thibaut.irccmonitor.core.StatusDecision
import ca.thibaut.irccmonitor.core.StatusState
import ca.thibaut.irccmonitor.core.TextNormalizer

/** One user-visible status-change notification history row. */
data class HistoryItem(
    val id: Long,
    val previousHash: String?,
    val newHash: String,
    val statusText: String,
    val detectedAt: Long,
)

/**
 * Local SQLite storage (schema v2): minimal last IEC status state and
 * notification history. No credentials, cookies or session snapshots are ever
 * stored here.
 */
class MonitorDatabase private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION,
) {

    override fun onCreate(db: SQLiteDatabase) {
        createSchema(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Legacy v1 held public-news seen state and history; replace it.
            db.execSQL("DROP INDEX IF EXISTS $INDEX_HISTORY_DETECTED_AT")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_SEEN")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_HISTORY")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_STATUS_STATE")
            createSchema(db)
        }
    }

    private fun createSchema(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_STATUS_STATE (" +
                "$COLUMN_ID INTEGER PRIMARY KEY CHECK($COLUMN_ID = 1), " +
                "$COLUMN_STATUS_TEXT TEXT NOT NULL, " +
                "$COLUMN_STATUS_HASH TEXT NOT NULL, " +
                "$COLUMN_UPDATED_AT INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_HISTORY (" +
                "$COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "$COLUMN_PREVIOUS_HASH TEXT, " +
                "$COLUMN_NEW_HASH TEXT NOT NULL, " +
                "$COLUMN_STATUS_TEXT TEXT NOT NULL, " +
                "$COLUMN_DETECTED_AT INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS $INDEX_HISTORY_DETECTED_AT " +
                "ON $TABLE_HISTORY ($COLUMN_DETECTED_AT DESC)",
        )
    }

    /**
     * Runs state read, change detection, history insert, and state upsert in a
     * single transaction. Returns the inserted history row only for an actual
     * change, so retries or concurrent workers cannot notify twice.
     */
    fun applyStatus(rawStatusText: String, now: Long): HistoryItem? {
        val statusText = TextNormalizer.normalize(rawStatusText).trim()
        val statusHash = Hashing.sha256Hex(statusText)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val previous = loadStatusState(db)
            val decision = StatusChangeDetector.decide(previous, statusText, statusHash)
            var inserted: HistoryItem? = null
            when (decision) {
                StatusDecision.Ignored -> Unit
                is StatusDecision.Baseline -> {
                    upsertState(db, decision.state, now)
                }
                StatusDecision.Unchanged -> Unit
                is StatusDecision.Changed -> {
                    val values = ContentValues().apply {
                        put(COLUMN_PREVIOUS_HASH, decision.previousHash)
                        put(COLUMN_NEW_HASH, decision.newHash)
                        put(COLUMN_STATUS_TEXT, decision.statusText)
                        put(COLUMN_DETECTED_AT, now)
                    }
                    val rowId = db.insertOrThrow(TABLE_HISTORY, null, values)
                    upsertState(db, StatusState(decision.statusText, decision.newHash), now)
                    inserted = HistoryItem(
                        id = rowId,
                        previousHash = decision.previousHash,
                        newHash = decision.newHash,
                        statusText = decision.statusText,
                        detectedAt = now,
                    )
                }
            }
            db.setTransactionSuccessful()
            return inserted
        } finally {
            db.endTransaction()
        }
    }

    fun loadStatusState(): StatusState? = loadStatusState(readableDatabase)

    private fun loadStatusState(db: SQLiteDatabase): StatusState? {
        db.rawQuery(
            "SELECT $COLUMN_STATUS_TEXT, $COLUMN_STATUS_HASH FROM $TABLE_STATUS_STATE " +
                "WHERE $COLUMN_ID = 1",
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return StatusState(
                statusText = cursor.getString(0),
                statusHash = cursor.getString(1),
            )
        }
    }

    private fun upsertState(db: SQLiteDatabase, state: StatusState, now: Long) {
        val values = ContentValues().apply {
            put(COLUMN_ID, 1)
            put(COLUMN_STATUS_TEXT, state.statusText)
            put(COLUMN_STATUS_HASH, state.statusHash)
            put(COLUMN_UPDATED_AT, now)
        }
        db.insertWithOnConflict(
            TABLE_STATUS_STATE,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun loadHistory(): List<HistoryItem> {
        val items = ArrayList<HistoryItem>()
        readableDatabase.rawQuery(
            "SELECT $COLUMN_ID, $COLUMN_PREVIOUS_HASH, $COLUMN_NEW_HASH, " +
                "$COLUMN_STATUS_TEXT, $COLUMN_DETECTED_AT " +
                "FROM $TABLE_HISTORY ORDER BY $COLUMN_DETECTED_AT DESC, $COLUMN_ID DESC",
            null,
        ).use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(COLUMN_ID)
            val previousIndex = cursor.getColumnIndexOrThrow(COLUMN_PREVIOUS_HASH)
            val newIndex = cursor.getColumnIndexOrThrow(COLUMN_NEW_HASH)
            val statusIndex = cursor.getColumnIndexOrThrow(COLUMN_STATUS_TEXT)
            val detectedIndex = cursor.getColumnIndexOrThrow(COLUMN_DETECTED_AT)
            while (cursor.moveToNext()) {
                items.add(
                    HistoryItem(
                        id = cursor.getLong(idIndex),
                        previousHash = if (cursor.isNull(previousIndex)) {
                            null
                        } else {
                            cursor.getString(previousIndex)
                        },
                        newHash = cursor.getString(newIndex),
                        statusText = cursor.getString(statusIndex),
                        detectedAt = cursor.getLong(detectedIndex),
                    ),
                )
            }
        }
        return items
    }

    companion object {
        const val DATABASE_NAME = "ircc_monitor.db"
        const val DATABASE_VERSION = 2

        const val TABLE_STATUS_STATE = "status_state"
        const val TABLE_HISTORY = "history"
        const val INDEX_HISTORY_DETECTED_AT = "idx_history_detected_at"

        private const val TABLE_SEEN = "seen_entries"
        const val COLUMN_ID = "id"
        const val COLUMN_STATUS_TEXT = "status_text"
        const val COLUMN_STATUS_HASH = "status_hash"
        const val COLUMN_UPDATED_AT = "updated_at"
        const val COLUMN_PREVIOUS_HASH = "previous_hash"
        const val COLUMN_NEW_HASH = "new_hash"
        const val COLUMN_DETECTED_AT = "detected_at"

        @Volatile
        private var instance: MonitorDatabase? = null

        fun getInstance(context: Context): MonitorDatabase =
            instance ?: synchronized(this) {
                instance ?: MonitorDatabase(context).also { instance = it }
            }
    }
}
