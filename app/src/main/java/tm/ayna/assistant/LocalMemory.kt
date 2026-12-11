package tm.ayna.assistant

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal data class SavedMessage(val text: String, val fromUser: Boolean)

internal data class SavedNote(val id: Long, val text: String, val createdAt: Long)

internal class LocalMemory(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                text TEXT NOT NULL,
                from_user INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                text TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun saveMessage(text: String, fromUser: Boolean) {
        writableDatabase.insertOrThrow(
            "messages",
            null,
            ContentValues().apply {
                put("text", text)
                put("from_user", if (fromUser) 1 else 0)
                put("created_at", System.currentTimeMillis())
            }
        )
    }

    fun loadMessages(): List<SavedMessage> =
        readableDatabase.rawQuery(
            "SELECT text, from_user FROM messages ORDER BY id ASC",
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        SavedMessage(
                            text = cursor.getString(0),
                            fromUser = cursor.getInt(1) == 1
                        )
                    )
                }
            }
        }

    fun saveNote(text: String) {
        writableDatabase.insertOrThrow(
            "notes",
            null,
            ContentValues().apply {
                put("text", text)
                put("created_at", System.currentTimeMillis())
            }
        )
    }

    fun loadNotes(): List<SavedNote> =
        readableDatabase.rawQuery(
            "SELECT id, text, created_at FROM notes ORDER BY id DESC",
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        SavedNote(
                            id = cursor.getLong(0),
                            text = cursor.getString(1),
                            createdAt = cursor.getLong(2)
                        )
                    )
                }
            }
        }

    fun deleteAllNotes(): Int = writableDatabase.delete("notes", null, null)

    companion object {
        private const val DATABASE_NAME = "ayna-local-memory.db"
        private const val DATABASE_VERSION = 1
    }
}
