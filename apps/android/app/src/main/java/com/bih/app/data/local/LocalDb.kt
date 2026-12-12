package com.bih.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.bih.app.data.Note
import com.bih.app.data.PaperworkDocument
import com.bih.app.data.Reminder
import com.bih.app.data.Routine
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime

// The app's own storage — notes, reminders, routines and profile live INSIDE
// the app from v0.2.0 on. This is what makes B.I.H. self-contained: no
// Termux, no server, no network needed for daily use. The schema mirrors
// services/api/app/db.py so the optional helper import is a straight copy.
class LocalDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    private val json = Json { ignoreUnknownKeys = true }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // WAL: extra crash safety if power is lost mid-write (risk O2).
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        createTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Bug fix 2026-12-02 (risk P17): version 1's onCreate passed the
        // whole schema to ONE execSQL — Android's execSQL only runs the
        // FIRST statement, so the reminders, routines and profile tables
        // were never created and every db-backed chat intent (incl.
        // stretching, which checks routines) silently fell back. Version 2
        // re-runs the schema; all statements are CREATE TABLE IF NOT
        // EXISTS, so this is safe on healthy databases too.
        // Version 3 adds documents so the paperwork wizard works with no
        // helper (Play installs have no Termux API).
        // Version 4 adds checklist_checks so paperwork boxes stay ticked.
        createTables(db)
    }

    private fun createTables(db: SQLiteDatabase) {
        // One statement per execSQL — execSQL executes a single statement
        // only (P17: bundling them silently created just the first table).
        for (statement in SCHEMA_STATEMENTS) db.execSQL(statement)
    }

    fun countRows(table: String): Int {
        // Table names are only ever hardcoded by callers — never user input.
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $table", null).use { c ->
            c.moveToFirst()
            return c.getInt(0)
        }
    }

    // --- Notes ---------------------------------------------------------------

    fun addNote(text: String, folder: String = "", createdAt: String? = null): Note {
        val values = ContentValues().apply {
            put("text", text)
            put("folder", folder)
            put("created_at", createdAt ?: LocalDateTime.now().toString())
        }
        val id = writableDatabase.insert("notes", null, values)
        return getNote(id.toInt())!!
    }

    fun getNote(id: Int): Note? = readableDatabase.rawQuery(
        "SELECT id, text, folder, created_at FROM notes WHERE id = ?",
        arrayOf(id.toString()),
    ).use { c ->
        if (c.moveToFirst()) Note(c.getInt(0), c.getString(1), c.getString(2), c.getString(3)) else null
    }

    fun listNotes(): List<Note> = readableDatabase.rawQuery(
        "SELECT id, text, folder, created_at FROM notes ORDER BY id DESC", null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(Note(c.getInt(0), c.getString(1), c.getString(2), c.getString(3)))
        }
    }

    fun updateNote(id: Int, text: String, folder: String): Note? {
        val values = ContentValues().apply {
            put("text", text)
            put("folder", folder)
        }
        val changed = writableDatabase.update("notes", values, "id = ?", arrayOf(id.toString()))
        return if (changed > 0) getNote(id) else null
    }

    fun deleteNote(id: Int): Boolean =
        writableDatabase.delete("notes", "id = ?", arrayOf(id.toString())) > 0

    fun listNoteFolders(): List<String> = readableDatabase.rawQuery(
        "SELECT DISTINCT folder FROM notes WHERE folder != '' ORDER BY folder", null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(c.getString(0))
        }
    }

    // --- Reminders -----------------------------------------------------------

    fun addReminder(text: String, dueAt: String, createdAt: String? = null): Reminder {
        val values = ContentValues().apply {
            put("text", text)
            put("due_at", dueAt)
            put("done", 0)
            put("created_at", createdAt ?: LocalDateTime.now().toString())
        }
        val id = writableDatabase.insert("reminders", null, values)
        return getReminder(id.toInt())!!
    }

    fun getReminder(id: Int): Reminder? = readableDatabase.rawQuery(
        "SELECT id, text, due_at, done, created_at FROM reminders WHERE id = ?",
        arrayOf(id.toString()),
    ).use { c ->
        if (c.moveToFirst()) reminderAt(c) else null
    }

    fun listReminders(includeDone: Boolean = false): List<Reminder> {
        val sql = "SELECT id, text, due_at, done, created_at FROM reminders" +
            (if (includeDone) "" else " WHERE done = 0") + " ORDER BY due_at ASC"
        return readableDatabase.rawQuery(sql, null).use { c ->
            buildList {
                while (c.moveToNext()) add(reminderAt(c))
            }
        }
    }

    fun completeReminder(id: Int): Reminder? {
        writableDatabase.execSQL("UPDATE reminders SET done = 1 WHERE id = ?", arrayOf(id))
        return getReminder(id)
    }

    fun deleteReminder(id: Int): Boolean =
        writableDatabase.delete("reminders", "id = ?", arrayOf(id.toString())) > 0

    private fun reminderAt(c: android.database.Cursor) =
        Reminder(c.getInt(0), c.getString(1), c.getString(2), c.getInt(3) != 0, c.getString(4))

    // --- Routines ------------------------------------------------------------

    fun addRoutine(name: String, steps: List<String>): Routine {
        val values = ContentValues().apply {
            put("name", name)
            put("steps", json.encodeToString(steps))
            put("created_at", LocalDateTime.now().toString())
        }
        val id = writableDatabase.insert("routines", null, values)
        return getRoutine(id.toInt())!!
    }

    fun getRoutine(id: Int): Routine? = readableDatabase.rawQuery(
        "SELECT id, name, steps, created_at FROM routines WHERE id = ?",
        arrayOf(id.toString()),
    ).use { c ->
        if (c.moveToFirst()) routineAt(c) else null
    }

    fun listRoutines(): List<Routine> = readableDatabase.rawQuery(
        "SELECT id, name, steps, created_at FROM routines ORDER BY name ASC", null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(routineAt(c))
        }
    }

    fun deleteRoutine(id: Int): Boolean =
        writableDatabase.delete("routines", "id = ?", arrayOf(id.toString())) > 0

    private fun routineAt(c: android.database.Cursor) = Routine(
        c.getInt(0), c.getString(1),
        json.decodeFromString(c.getString(2)), c.getString(3),
    )

    // --- Profile (personal details used to auto-fill paperwork) --------------

    fun getProfile(): Map<String, String> = readableDatabase.rawQuery(
        "SELECT key, value FROM profile ORDER BY key", null,
    ).use { c ->
        buildMap {
            while (c.moveToNext()) put(c.getString(0), c.getString(1))
        }
    }

    fun setProfileField(key: String, value: String) {
        writableDatabase.execSQL(
            "INSERT INTO profile (key, value, updated_at) VALUES (?, ?, ?)" +
                " ON CONFLICT(key) DO UPDATE SET value = excluded.value," +
                " updated_at = excluded.updated_at",
            arrayOf(key, value, LocalDateTime.now().toString()),
        )
    }

    fun deleteProfileField(key: String): Boolean =
        writableDatabase.delete("profile", "key = ?", arrayOf(key)) > 0

    // --- Finished paperwork (on-device; no helper) ---------------------------

    fun addDocument(
        templateId: String,
        title: String,
        content: String,
        missing: List<String>,
    ): PaperworkDocument {
        val created = LocalDateTime.now().toString()
        val values = ContentValues().apply {
            put("template_id", templateId)
            put("title", title)
            put("content", content)
            put("missing_fields", json.encodeToString(missing))
            put("created_at", created)
        }
        val id = writableDatabase.insert("documents", null, values)
        return PaperworkDocument(id.toInt(), templateId, title, content, missing, created)
    }

    fun listDocuments(): List<PaperworkDocument> = readableDatabase.rawQuery(
        "SELECT id, template_id, title, content, missing_fields, created_at FROM documents ORDER BY id DESC",
        null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                val missing = runCatching {
                    json.decodeFromString<List<String>>(c.getString(4))
                }.getOrDefault(emptyList())
                add(
                    PaperworkDocument(
                        c.getInt(0), c.getString(1), c.getString(2),
                        c.getString(3), missing, c.getString(5),
                    ),
                )
            }
        }
    }

    fun deleteDocument(id: Int): Boolean =
        writableDatabase.delete("documents", "id = ?", arrayOf(id.toString())) > 0

    fun checklistChecked(checklistId: String): Set<String> = readableDatabase.rawQuery(
        "SELECT item FROM checklist_checks WHERE checklist_id = ? AND checked = 1",
        arrayOf(checklistId),
    ).use { c ->
        buildSet {
            while (c.moveToNext()) add(c.getString(0))
        }
    }

    fun setChecklistItem(checklistId: String, item: String, checked: Boolean) {
        if (checked) {
            writableDatabase.execSQL(
                "INSERT INTO checklist_checks (checklist_id, item, checked) VALUES (?, ?, 1)" +
                    " ON CONFLICT(checklist_id, item) DO UPDATE SET checked = 1",
                arrayOf(checklistId, item),
            )
        } else {
            writableDatabase.delete(
                "checklist_checks",
                "checklist_id = ? AND item = ?",
                arrayOf(checklistId, item),
            )
        }
    }

    companion object {
        private const val DB_NAME = "bih-local.db"
        private const val DB_VERSION = 4

        // Kept as SEPARATE statements: SQLiteDatabase.execSQL executes one
        // statement at a time (risk P17 — bundling created only `notes`).
        private val SCHEMA_STATEMENTS = listOf(
            """
CREATE TABLE IF NOT EXISTS notes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    text TEXT NOT NULL,
    folder TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL
)
""",
            """
CREATE TABLE IF NOT EXISTS reminders (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    text TEXT NOT NULL,
    due_at TEXT NOT NULL,
    done INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL
)
""",
            """
CREATE TABLE IF NOT EXISTS routines (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    steps TEXT NOT NULL,
    created_at TEXT NOT NULL
)
""",
            """
CREATE TABLE IF NOT EXISTS profile (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL,
    updated_at TEXT NOT NULL
)
""",
            """
CREATE TABLE IF NOT EXISTS documents (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    template_id TEXT NOT NULL,
    title TEXT NOT NULL,
    content TEXT NOT NULL,
    missing_fields TEXT NOT NULL,
    created_at TEXT NOT NULL
)
""",
            """
CREATE TABLE IF NOT EXISTS checklist_checks (
    checklist_id TEXT NOT NULL,
    item TEXT NOT NULL,
    checked INTEGER NOT NULL,
    PRIMARY KEY (checklist_id, item)
)
""",
        )
    }
}
