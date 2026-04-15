package com.deceptiondetector.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.deceptiondetector.ml.AnalysisMode
import com.deceptiondetector.viewmodel.HistoryEntry

class DetectionHistoryRepository(context: Context) {
    private val helper = DetectionHistoryDbHelper(context.applicationContext)

    fun save(entry: HistoryEntry, createdAtMillis: Long = System.currentTimeMillis()): Long {
        val values = ContentValues().apply {
            put(COLUMN_CREATED_AT, createdAtMillis)
            put(COLUMN_TIMESTAMP_LABEL, entry.timestampLabel)
            put(COLUMN_LABEL, entry.label)
            put(COLUMN_SCORE, entry.score.toDouble())
            put(COLUMN_MODE, entry.mode.name)
            put(COLUMN_TRANSCRIPT_PREVIEW, entry.transcriptPreview)
            put(COLUMN_TRANSCRIPT_TEXT, entry.transcriptFull)
            put(COLUMN_USER_DETECTED, if (entry.userDetected) 1 else 0)
        }
        return helper.writableDatabase.insert(TABLE_NAME, null, values)
    }

    fun loadRecent(limit: Int): List<HistoryEntry> {
        val safeLimit = limit.coerceAtLeast(0)
        val db = helper.readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            arrayOf(
                COLUMN_ID,
                COLUMN_TIMESTAMP_LABEL,
                COLUMN_LABEL,
                COLUMN_SCORE,
                COLUMN_MODE,
                COLUMN_TRANSCRIPT_PREVIEW,
                COLUMN_TRANSCRIPT_TEXT,
                COLUMN_USER_DETECTED
            ),
            null,
            null,
            null,
            null,
            "$COLUMN_CREATED_AT DESC",
            safeLimit.toString()
        )

        cursor.use {
            val items = mutableListOf<HistoryEntry>()
            while (it.moveToNext()) {
                val mode = runCatching {
                    AnalysisMode.valueOf(it.getString(it.getColumnIndexOrThrow(COLUMN_MODE)))
                }.getOrDefault(AnalysisMode.DEMO)
                items += HistoryEntry(
                    timestampLabel = it.getString(it.getColumnIndexOrThrow(COLUMN_TIMESTAMP_LABEL)),
                    label = it.getString(it.getColumnIndexOrThrow(COLUMN_LABEL)),
                    score = it.getFloat(it.getColumnIndexOrThrow(COLUMN_SCORE)),
                    mode = mode,
                    transcriptPreview = it.getString(it.getColumnIndexOrThrow(COLUMN_TRANSCRIPT_PREVIEW)),
                    transcriptFull = it.getString(it.getColumnIndexOrThrow(COLUMN_TRANSCRIPT_TEXT)),
                    id = it.getLong(it.getColumnIndexOrThrow(COLUMN_ID)),
                    userDetected = it.getInt(it.getColumnIndexOrThrow(COLUMN_USER_DETECTED)) != 0
                )
            }
            return items
        }
    }

    fun markAsUserDetected(id: Long, detected: Boolean) {
        val values = ContentValues().apply {
            put(COLUMN_USER_DETECTED, if (detected) 1 else 0)
        }
        helper.writableDatabase.update(TABLE_NAME, values, "$COLUMN_ID = ?", arrayOf(id.toString()))
    }

    fun clearAll() {
        helper.writableDatabase.delete(TABLE_NAME, null, null)
    }

    fun close() {
        helper.close()
    }

    private class DetectionHistoryDbHelper(context: Context) : SQLiteOpenHelper(
        context,
        DATABASE_NAME,
        null,
        DATABASE_VERSION
    ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_NAME (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    created_at INTEGER NOT NULL,
                    timestamp_label TEXT NOT NULL,
                    label TEXT NOT NULL,
                    score REAL NOT NULL,
                    mode TEXT NOT NULL,
                    transcript_preview TEXT NOT NULL DEFAULT '',
                    transcript_text TEXT NOT NULL DEFAULT '',
                    user_detected INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Perform non-destructive incremental migrations where possible.
            if (oldVersion < 3) {
                try {
                    db.execSQL("ALTER TABLE $TABLE_NAME ADD COLUMN transcript_preview TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {
                    // Column may already exist; ignore
                }
                try {
                    db.execSQL("ALTER TABLE $TABLE_NAME ADD COLUMN transcript_text TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {
                    // ignore
                }
            }

            if (oldVersion < 4) {
                try {
                    db.execSQL("ALTER TABLE $TABLE_NAME ADD COLUMN user_detected INTEGER NOT NULL DEFAULT 0")
                } catch (_: Exception) {
                    // ignore
                }
            }
        }
    }

    private companion object {
        const val DATABASE_NAME = "detection_history.db"
        const val DATABASE_VERSION = 4
        const val TABLE_NAME = "detections"
        const val COLUMN_CREATED_AT = "created_at"
        const val COLUMN_ID = "id"
        const val COLUMN_TIMESTAMP_LABEL = "timestamp_label"
        const val COLUMN_LABEL = "label"
        const val COLUMN_SCORE = "score"
        const val COLUMN_MODE = "mode"
        const val COLUMN_TRANSCRIPT_PREVIEW = "transcript_preview"
        const val COLUMN_TRANSCRIPT_TEXT = "transcript_text"
        const val COLUMN_USER_DETECTED = "user_detected"
    }
}
