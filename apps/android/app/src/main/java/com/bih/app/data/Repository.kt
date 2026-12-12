package com.bih.app.data

import android.content.Context
import com.bih.app.data.ghost.GhostQuery
import com.bih.app.data.ghost.GhostSearch
import com.bih.app.data.ghost.SearchIntent
import com.bih.app.data.local.LocalBrain
import com.bih.app.data.local.LocalDb
import com.bih.app.data.local.LocalPaperwork
import com.bih.app.data.llm.LocalLlm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The app's own data + brain (v0.2.0 — the self-contained release).
// Screens talk to THIS, not to the network: chat, reminders, notes,
// routines and calm mode all work with no Termux and no server.
// The helper API stays as an OPTIONAL add-on (bigger-brain LLM chat,
// paperwork templates) — see docs/APP_STORE_ROADMAP.md.
class Repository(private val appContext: Context) {

    class RepoException(message: String) : Exception(message)

    private val db = LocalDb(appContext.applicationContext)

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    // --- Chat brain ---
    // Returns null when no local action matches. The caller then asks the
    // on-device model, or shows LocalBrain.NO_MODEL. No helper call.
    suspend fun brainReply(message: String): LocalBrain.BrainReply? =
        io { LocalBrain.respond(db, message) }

    fun fallbackReply(): String = LocalBrain.NO_MODEL

    // Free-form Q&A (Phase A.5 — the user-OWNED bigger brain): tries the
    // on-device open model the user downloaded. Returns null when no model
    // is ready or it can't answer — the caller shows NO_MODEL.
    // Privacy: only the question + recent chat go to the model, never
    // database contents (S5/S10, same rule as the API's llm.py).
    suspend fun brainChat(
        message: String,
        history: List<Pair<String, String>>,
    ): String? = io {
        LocalLlm.chat(appContext, message, history)
    }

    /** True when a model file is already on the phone. Chat uses it to say
     *  the first answer may take a while, and to stay off the network. */
    fun hasOnDeviceModel(): Boolean = LocalLlm.hasOnDeviceModel(appContext)

    // --- Paperwork (on-device; no helper required) ---

    suspend fun loadProfile(): Map<String, String> = io { OnDeviceProfile.load(appContext) }

    suspend fun saveProfile(fields: Map<String, String>): Map<String, String> = io {
        fields.forEach { (key, value) ->
            if (value.isBlank()) db.deleteProfileField(key) else db.setProfileField(key, value)
        }
        val profile = db.getProfile()
        // Keep the encrypted cache in step so anything still reading it
        // (and a later helper import) sees the same details.
        SettingsStore(appContext).profileCache = profile
        profile
    }

    fun paperworkTemplates(): List<PaperworkTemplate> = LocalPaperwork.templates()

    fun paperworkChecklists(): List<PaperworkChecklist> = LocalPaperwork.checklists()

    fun checklistChecked(checklistId: String): Set<String> = db.checklistChecked(checklistId)

    /** A ticked gather-list item. The database keeps it, and an encrypted
     *  copy is written beside the other private settings. */
    fun setChecklistChecked(checklistId: String, item: String, checked: Boolean) {
        db.setChecklistItem(checklistId, item, checked)
        runCatching {
            val joined = db.checklistChecked(checklistId).joinToString("\n")
            SettingsStore(appContext).putEncrypted("checks_$checklistId", joined)
        }
    }

    suspend fun fillPaperwork(templateId: String, values: Map<String, String>): PaperworkDocument = io {
        val profile = db.getProfile().ifEmpty { OnDeviceProfile.load(appContext) }
        val rendered = LocalPaperwork.render(templateId, profile, values)
            ?: throw RepoException("That form isn't available on this phone.")
        val (content, missing) = rendered
        val title = LocalPaperwork.title(templateId) ?: "Document"
        db.addDocument(templateId, title, content, missing)
    }

    suspend fun listDocuments(): List<PaperworkDocument> = io { db.listDocuments() }

    suspend fun deleteDocument(id: Int): Boolean = io { db.deleteDocument(id) }

    // --- Ghost Mode (private web search) -------------

    private val settings by lazy { SettingsStore(appContext.applicationContext) }

    /** True when the user typed an explicit search request. */
    fun isSearchRequest(message: String): Boolean = SearchIntent.isSearch(message)

    /** Ghost Mode is opt-in, off by default (owner rule: nothing leaves
     *  the phone unless the user turns it on). */
    fun ghostModeOn(): Boolean = settings.ghostMode

    /** Scrubs the requested search text: strips profile values and
     *  PII-shaped text. Returns the exact query that WOULD be sent — the
     *  UI shows it to the user for confirmation before anything goes out
     *  (confirm-before-send, same principle as autofill). */
    suspend fun scrubSearch(message: String): String = io {
        val raw = SearchIntent.query(message)
        if (raw.isEmpty()) return@io ""
        GhostQuery.scrub(raw, db.getProfile().values)
    }

    /** Runs a confirmed, already-scrubbed query. Never call with raw chat
     *  text — scrub + user confirmation come first. */
    suspend fun ghostSearch(scrubbedQuery: String): GhostSearch.Result? = io {
        GhostSearch.search(scrubbedQuery)
    }

    // --- Notes ---
    suspend fun listNotes(): List<Note> = io { db.listNotes() }

    suspend fun addNote(text: String, folder: String = ""): Note {
        val clean = text.trim()
        if (clean.isEmpty()) throw RepoException("Tell me what to remember first.")
        return io { db.addNote(clean, folder.trim()) }
    }

    suspend fun editNote(id: Int, text: String, folder: String): Note? {
        val clean = text.trim()
        if (clean.isEmpty()) throw RepoException("A note can't be empty — delete it instead.")
        return io { db.updateNote(id, clean, folder.trim()) }
    }

    suspend fun deleteNote(id: Int): Boolean = io { db.deleteNote(id) }

    suspend fun listNoteFolders(): List<String> = io { db.listNoteFolders() }

    // --- Reminders ---
    suspend fun listReminders(): List<Reminder> = io { db.listReminders() }

    // dueWhen accepts friendly words ("6 pm", "in 30 minutes",
    // "tomorrow 9 am") — nobody should have to type ISO 8601
    // (user feedback 2026-11-11; port of the API's _parse_due_at).
    suspend fun addReminder(text: String, dueWhen: String): Reminder {
        val clean = text.trim()
        if (clean.isEmpty()) throw RepoException("Tell me what to remind you about.")
        val due = LocalBrain.parseDue(dueWhen)
            ?: throw RepoException(
                "I couldn't understand that time. Try \"6 pm\", \"in 30 minutes\", or \"tomorrow 9 am\".",
            )
        return io { db.addReminder(clean, due.toString()) }
    }

    suspend fun completeReminder(id: Int): Reminder? = io { db.completeReminder(id) }

    suspend fun deleteReminder(id: Int): Boolean = io { db.deleteReminder(id) }

    // --- Routines ---
    suspend fun listRoutines(): List<Routine> = io { db.listRoutines() }

    suspend fun addRoutine(name: String, steps: List<String>): Routine {
        if (name.isBlank() || steps.isEmpty()) {
            throw RepoException("A routine needs a name and at least one step.")
        }
        return io { db.addRoutine(name.trim(), steps) }
    }

    suspend fun deleteRoutine(id: Int): Boolean = io { db.deleteRoutine(id) }

    // --- One-time move-in from the helper API ---
    // Copies everything the Termux helper holds into the app. Safe to tap
    // more than once: a table that already has app-side rows is skipped,
    // so nothing is ever duplicated or overwritten.
    suspend fun importFromHelper(api: ApiClient, settings: SettingsStore): String {
        val notes = api.listNotes()
        val reminders = api.listReminders()
        val routines = api.listRoutines()
        // Also refreshes the encrypted profile cache the autofill service
        // reads, so form-filling keeps working with no network calls.
        val profile = api.getProfile()
        val (n, r, ro) = io {
            var addedNotes = 0
            var addedReminders = 0
            var addedRoutines = 0
            if (db.countRows("notes") == 0) {
                notes.forEach { db.addNote(it.text, it.folder, it.created_at); addedNotes++ }
            }
            if (db.countRows("reminders") == 0) {
                reminders.forEach { db.addReminder(it.text, it.due_at, it.created_at); addedReminders++ }
            }
            if (db.countRows("routines") == 0) {
                routines.forEach { db.addRoutine(it.name, it.steps); addedRoutines++ }
            }
            if (db.countRows("profile") == 0) {
                profile.forEach { (k, v) -> db.setProfileField(k, v) }
            }
            Triple(addedNotes, addedReminders, addedRoutines)
        }
        return if (n + r + ro == 0) {
            "Everything is already in the app — nothing new to copy."
        } else {
            "Moved in: $n notes, $r reminders, $ro routines. It's all on your phone now. 💙"
        }
    }
}
