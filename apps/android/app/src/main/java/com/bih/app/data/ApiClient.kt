package com.bih.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

// Thin wrapper around the BIH API. Every call runs off the main thread.
// Errors throw ApiException with a short, calm message for the UI.
class ApiClient(private val settings: SettingsStore) {

    class ApiException(message: String) : Exception(message)

    // Result of the settings-screen safety check.
    enum class ServerKeyStatus { PROTECTED, KEYLESS, UNREACHABLE, UNKNOWN }

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        // 75s read: the optional local LLM may take up to 60s on a phone
        // (BIH_LLM_TIMEOUT) — the app must not give up first (bug fix
        // 2026-11-30: a valid slow reply was shown as "can't reach").
        .readTimeout(75, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json".toMediaType()

    private fun buildRequest(path: String, method: String, body: String? = null): Request {
        val builder = Request.Builder()
            .url(settings.apiUrl.trimEnd('/') + path)
            .method(method, body?.toRequestBody(jsonType))
        if (settings.apiKey.isNotBlank()) {
            builder.header("X-API-Key", settings.apiKey)
        }
        return builder.build()
    }

    private suspend fun <T> call(
        path: String,
        method: String = "GET",
        body: String? = null,
        parse: (String) -> T,
    ): T = withContext(Dispatchers.IO) {
        try {
            http.newCall(buildRequest(path, method, body)).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                when {
                    resp.code == 401 -> throw ApiException("Wrong or missing API key. Check Settings.")
                    resp.code == 404 -> throw ApiException("That item was not found.")
                    // Validation errors carry a friendly explanation from
                    // the API (e.g. how to write a time) — show THAT.
                    resp.code == 422 -> throw ApiException(
                        runCatching {
                            json.parseToJsonElement(text).jsonObject["detail"]?.jsonPrimitive?.content
                        }.getOrNull() ?: "That didn't look right — check what you typed.",
                    )
                    !resp.isSuccessful -> throw ApiException("The helper had a problem (code ${resp.code}).")
                    else -> parse(text)
                }
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException("Can't reach the helper. Is the API running? Check Settings.")
        }
    }

    // history = recent conversation for the optional local LLM (see
    // services/api/app/llm.py); the rule-based assistant ignores it.
    suspend fun chat(message: String, history: List<ChatMessage> = emptyList()): ChatResponse =
        call("/chat", "POST", json.encodeToString(ChatRequest.serializer(), ChatRequest(message, history))) {
            json.decodeFromString(ChatResponse.serializer(), it)
        }

    suspend fun listNotes(): List<Note> = call("/notes") { json.decodeFromString(it) }

    suspend fun getCalmSteps(): List<String> =
        call("/calm/steps") { json.decodeFromString(CalmSteps.serializer(), it).steps }

    suspend fun addNote(text: String, folder: String = ""): Note =
        call("/notes", "POST", json.encodeToString(NoteIn.serializer(), NoteIn(text, folder))) {
            json.decodeFromString(Note.serializer(), it)
        }

    suspend fun listNoteFolders(): List<String> = call("/notes/folders") { json.decodeFromString(it) }

    suspend fun editNote(id: Int, text: String, folder: String): Note =
        call("/notes/$id", "PUT", json.encodeToString(NoteIn.serializer(), NoteIn(text, folder))) {
            json.decodeFromString(Note.serializer(), it)
        }

    suspend fun deleteNote(id: Int): Unit = call("/notes/$id", "DELETE") { }

    suspend fun listReminders(): List<Reminder> = call("/reminders") { json.decodeFromString(it) }

    suspend fun addReminder(text: String, dueAt: String): Reminder =
        call("/reminders", "POST", json.encodeToString(ReminderIn.serializer(), ReminderIn(text, dueAt))) {
            json.decodeFromString(Reminder.serializer(), it)
        }

    suspend fun completeReminder(id: Int): Reminder = call("/reminders/$id/done", "POST", "{}") {
        json.decodeFromString(Reminder.serializer(), it)
    }

    suspend fun listRoutines(): List<Routine> = call("/routines") { json.decodeFromString(it) }

    suspend fun addRoutine(name: String, steps: List<String>): Routine =
        call("/routines", "POST", json.encodeToString(RoutineIn.serializer(), RoutineIn(name, steps))) {
            json.decodeFromString(Routine.serializer(), it)
        }

    suspend fun deleteRoutine(id: Int): Unit = call("/routines/$id", "DELETE") { }

    // --- Paperwork wizard ---

    private fun parseProfile(text: String): Map<String, String> =
        json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.content }

    // Both keep the on-device cache in sync so the autofill service can
    // fill forms without any network call.
    suspend fun getProfile(): Map<String, String> =
        call("/profile") { parseProfile(it) }.also { settings.profileCache = it }

    suspend fun putProfile(fields: Map<String, String>): Map<String, String> =
        call("/profile", "PUT", json.encodeToString(ProfileUpdate.serializer(), ProfileUpdate(fields))) {
            parseProfile(it)
        }.also { settings.profileCache = it }

    // Clearing a field = deleting it (blank values are never stored).
    suspend fun deleteProfileField(key: String): Unit = call("/profile/$key", "DELETE") { }

    suspend fun getTemplates(): List<PaperworkTemplate> =
        call("/paperwork/templates") { json.decodeFromString(it) }

    suspend fun getChecklists(): List<PaperworkChecklist> =
        call("/paperwork/checklists") { json.decodeFromString(it) }

    suspend fun getRoutineSuggestion(name: String): RoutineSuggestion =
        call("/routines/suggest?name=" + java.net.URLEncoder.encode(name, "UTF-8")) {
            json.decodeFromString(RoutineSuggestion.serializer(), it)
        }

    suspend fun fillPaperwork(templateId: String, values: Map<String, String>): PaperworkDocument =
        call(
            "/paperwork/fill", "POST",
            json.encodeToString(FillRequest.serializer(), FillRequest(templateId, values)),
        ) { json.decodeFromString(PaperworkDocument.serializer(), it) }

    suspend fun listDocuments(): List<PaperworkDocument> =
        call("/paperwork/documents") { json.decodeFromString(it) }

    suspend fun deleteDocument(id: Int): Unit = call("/paperwork/documents/$id", "DELETE") { }

    // Security check (review 2026-11-30): asks for a protected endpoint
    // WITHOUT the API key. A 401 means the server requires a key; a 200
    // means it is KEYLESS — and on Android loopback is not an inter-app
    // boundary, so any installed app could then read or delete everything.
    suspend fun serverKeyStatus(): ServerKeyStatus = withContext(Dispatchers.IO) {
        try {
            val probe = Request.Builder()
                .url(settings.apiUrl.trimEnd('/') + "/notes")
                .build()
            http.newCall(probe).execute().use { resp ->
                when (resp.code) {
                    401 -> ServerKeyStatus.PROTECTED
                    200 -> ServerKeyStatus.KEYLESS
                    else -> ServerKeyStatus.UNKNOWN
                }
            }
        } catch (e: Exception) {
            ServerKeyStatus.UNREACHABLE
        }
    }
}
