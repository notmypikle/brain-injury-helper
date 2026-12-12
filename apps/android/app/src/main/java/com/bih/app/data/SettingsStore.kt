package com.bih.app.data

import android.content.Context
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Stores the API address and API key in private app storage.
// Secrets (API key, profile cache) are encrypted with the Android Keystore
// (risk S4); the non-sensitive API address stays plaintext.
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("bih_settings", Context.MODE_PRIVATE)

    var apiUrl: String
        get() = prefs.getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL
        set(value) = prefs.edit().putString(KEY_URL, value).apply()

    var apiKey: String
        get() = prefs.getString(KEY_KEY, null)
            ?.let { KeystoreCipher.decrypt(it) }
            ?: ""
        set(value) = prefs.edit().putString(KEY_KEY, KeystoreCipher.encrypt(value)).apply()

    // Ghost Mode (private web search): opt-in, OFF by
    // default. Not sensitive, so plaintext prefs are fine.
    var ghostMode: Boolean
        get() = prefs.getBoolean(KEY_GHOST, false)
        set(value) = prefs.edit().putBoolean(KEY_GHOST, value).apply()

    // App lock (user request 2026-12-04): require fingerprint or the
    // phone's passcode before B.I.H. opens. Off by default; enabling it
    // requires a secure lock screen (checked in Settings).
    var appLock: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_APP_LOCK, value).apply()

    // Off by default. When on, the last chat prompt is kept in memory so
    // Settings can show it. The words are not written to disk.
    var showLastPrompt: Boolean
        get() = prefs.getBoolean(KEY_SHOW_PROMPT, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_PROMPT, value).apply()

    /** The "hold the mic" hint on Ask B.I.H. Shows once. */
    var talkHintSeen: Boolean
        get() = prefs.getBoolean(KEY_TALK_HINT, false)
        set(value) = prefs.edit().putBoolean(KEY_TALK_HINT, value).apply()

    // Off until the person turns it on. Remembered, so chat does not
    // start speaking again every time Ask B.I.H. opens.
    var readRepliesAloud: Boolean
        get() = prefs.getBoolean(KEY_READ_ALOUD, false)
        set(value) = prefs.edit().putBoolean(KEY_READ_ALOUD, value).apply()

    // Off until the person opts in. Talk used to keep the screen awake
    // for the whole conversation.
    var keepScreenOnDuringTalk: Boolean
        get() = prefs.getBoolean(KEY_KEEP_SCREEN_TALK, false)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_SCREEN_TALK, value).apply()

    // Local copy of the paperwork profile, written whenever the app fetches
    // or saves the profile. The autofill service reads ONLY this cache — it
    // never makes network calls while filling a form. Encrypted at rest.
    var profileCache: Map<String, String>
        get() = prefs.getString(KEY_PROFILE, null)
            ?.let { KeystoreCipher.decrypt(it) }
            ?.let { runCatching { Json.decodeFromString<Map<String, String>>(it) }.getOrNull() }
            ?: emptyMap()
        set(value) {
            val encoded = Json.encodeToString(value)
            val stored = runCatching { KeystoreCipher.encrypt(encoded) }.getOrNull() ?: return
            prefs.edit().putString(KEY_PROFILE, stored).apply()
        }

    /** Small private text, encrypted the same way as the API key. */
    fun putEncrypted(key: String, plain: String) {
        val stored = runCatching { KeystoreCipher.encrypt(plain) }.getOrElse { plain }
        prefs.edit().putString(key, stored).apply()
    }

    fun getEncrypted(key: String): String? =
        prefs.getString(key, null)?.let { KeystoreCipher.decrypt(it) }

    companion object {
        private const val KEY_URL = "api_url"
        private const val KEY_KEY = "api_key"
        private const val KEY_PROFILE = "profile_cache"
        private const val KEY_GHOST = "ghost_mode"
        private const val KEY_APP_LOCK = "app_lock"
        private const val KEY_SHOW_PROMPT = "show_last_prompt"
        private const val KEY_TALK_HINT = "talk_hint_seen"
        private const val KEY_READ_ALOUD = "read_replies_aloud"
        private const val KEY_KEEP_SCREEN_TALK = "keep_screen_on_talk"
        // Default for the real setup (see docs/PHONE_SETUP.md): the API
        // runs in Termux on the SAME phone, so loopback is correct.
        // Emulator developers: use http://10.0.2.2:8000 instead.
        const val DEFAULT_URL = "http://127.0.0.1:8000"
    }
}
