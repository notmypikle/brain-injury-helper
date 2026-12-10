package com.bih.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.bih.app.data.ApiClient
import com.bih.app.data.ChatMessage
import com.bih.app.data.KeystoreCipher
import com.bih.app.data.Repository
import com.bih.app.notifications.ReminderScheduler
import com.bih.app.ui.CalmPill
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
private data class Message(val text: String, val fromUser: Boolean, val isSafety: Boolean = false)

// Bug fix (reported by user 2026-11-10): the chat lived inside the screen,
// so switching tabs wiped it and reopening showed a blank page. ChatState
// now ALSO persists to encrypted on-device storage, so the conversation
// survives tab switches AND the app being closed/restarted.
private object ChatState {
    private const val KEY = "chat_history"
    private const val MAX_MESSAGES = 100
    val messages = mutableStateListOf<Message>()
    private var prefs: SharedPreferences? = null
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        prefs = context.getSharedPreferences("bih_settings", Context.MODE_PRIVATE)
        prefs?.getString(KEY, null)
            ?.let { KeystoreCipher.decrypt(it) }
            ?.let { runCatching { Json.decodeFromString<List<Message>>(it) }.getOrNull() }
            ?.let { messages.addAll(it) }
    }

    fun save() {
        // Chat history is a convenience. A Keystore failure must not take
        // the conversation down with it (the screen used to throw here).
        runCatching {
            while (messages.size > MAX_MESSAGES) messages.removeAt(0)
            prefs?.edit()
                ?.putString(KEY, KeystoreCipher.encrypt(Json.encodeToString(messages.toList())))
                ?.apply()
        }
    }
}

private val WELCOME = Message(
    "Hi, I'm here. 😊 Type below, or tap the mic to talk. " +
        "Whatever's on your mind — we'll take it one step at a time.",
    fromUser = false,
)

// Voice runs 100% on-device (docs/VOICE_AND_PRODUCTION.md Part 1):
// - Mic uses Android's SpeechRecognizer; the transcript lands in the text
//   box first so the user can check it before sending (risk P5).
// - Replies are spoken with the device's TextToSpeech. The speaker button
//   mutes/unmutes. Text input is always equally available.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(repo: Repository, api: ApiClient, onOpenCalm: () -> Unit) {
    val messages = ChatState.messages
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    // User request 2026-11-11: delete SOME messages, not all-or-nothing.
    // Losing a train of thought is costly — surgical cleanup matters.
    var selectMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Int>() }
    // Ghost Mode: a scrubbed query waiting for the
    // user's yes. Transient on purpose — leaving the screen cancels it.
    var pendingGhostQuery by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    ChatState.init(context)

    // Greet on a fresh/empty chat so the page never looks blank.
    LaunchedEffect(Unit) {
        if (messages.isEmpty()) {
            messages.add(WELCOME)
            ChatState.save()
        }
    }

    // --- Text-to-speech (spoken replies) ---
    var speakReplies by remember { mutableStateOf(true) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.setLanguage(Locale.getDefault())
            }
        }
        tts = engine
        onDispose {
            tts = null
            engine.shutdown()
        }
    }

    fun speak(text: String) {
        if (speakReplies) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bih-reply")
        }
    }

    // --- Speech-to-text (mic) ---
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            // Text goes into the box for review — never sent automatically.
            if (!spoken.isNullOrBlank()) input = spoken
        }
    }

    fun launchMic() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now — you can check the words before sending")
            // Security review fix (Nov 2026): prefer ON-DEVICE speech
            // recognition so dictated audio (which can include medical
            // details) never leaves the phone.
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        // If this device can't recognize speech on-device, say so before the
        // user dictates — their audio may go to the recognizer's server.
        if (Build.VERSION.SDK_INT >= 31 &&
            !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        ) {
            notice = "Heads up: on this device, speech may be processed by the speech service online. Type instead if you prefer."
        }
        try {
            micLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            notice = "Speech recognition isn't available on this device."
        }
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) launchMic() }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        input = ""
        busy = true
        notice = null
        // Recent context for the optional free-form Q&A layer (on-device
        // model via the helper today; Gemini Nano in-app next — see
        // docs/APP_STORE_ROADMAP.md Phase A.5). Safety replies are never
        // sent back. Entries capped below the API's 4000-char limit
        // (bug fix 2026-11-30).
        val history = messages.takeLast(10).filter { !it.isSafety }
            .map { ChatMessage(if (it.fromUser) "user" else "assistant", it.text.take(3900)) }
        messages.add(Message(text, fromUser = true))
        ChatState.save()
        scope.launch {
            // Ghost Mode confirmation step: if a
            // scrubbed query is waiting, this message is the user's answer.
            val pending = pendingGhostQuery
            if (pending != null) {
                pendingGhostQuery = null
                val yes = text.lowercase(Locale.ENGLISH)
                    .trim().trimEnd('.', '!') in listOf("yes", "y", "yeah", "yep", "ok", "okay", "send", "go ahead", "do it")
                if (yes) {
                    messages.add(Message("Looking that up privately…", fromUser = false))
                    ChatState.save()
                    val result = try { repo.ghostSearch(pending) } catch (e: Exception) { null }
                    val reply = when {
                        result != null -> {
                            "Here's what I found (nothing about you was shared — only those words):\n\n" +
                                result.text +
                                (result.sourceUrl?.let { "\n\nMore: $it" } ?: "")
                        }
                        else -> "I looked, but there's no quick answer for that one. " +
                            "It might be worth a fuller search in your browser — or ask me another way."
                    }
                    messages.add(Message(reply, fromUser = false))
                    speak(reply)
                } else {
                    val reply = "No problem — nothing was sent anywhere. 💙"
                    messages.add(Message(reply, fromUser = false))
                    speak(reply)
                }
                ChatState.save()
                busy = false
                listState.animateScrollToItem(messages.size - 1)
                return@launch
            }
            // ON-DEVICE FIRST (v0.2.0 — the self-contained release): crisis
            // check, reminders, notes, routines, calm mode and the everyday
            // answers all happen inside the app. No Termux, no "can't reach
            // the helper" dead-end (user report 2026-12-01: the app shut
            // people OUT when the helper was down).
            val local = try { repo.brainReply(text) } catch (e: Exception) { null }
            if (local != null) {
                messages.add(Message(local.text, fromUser = false, isSafety = local.isSafety))
                speak(local.text)
            } else if (repo.isSearchRequest(text)) {
                // Ghost Mode: explicit "search for …"
                // requests. Opt-in, scrubbed, confirm-before-send — and the
                // crisis check + local intents above always run first.
                if (!repo.ghostModeOn()) {
                    val reply = "I can look things up for you — privately. It's called Ghost Mode " +
                        "and it's off by default: turn it on in Settings (\"Private web search\"). " +
                        "Nothing is ever sent unless you say yes first. 💙"
                    messages.add(Message(reply, fromUser = false))
                    speak(reply)
                } else {
                    val scrubbed = try { repo.scrubSearch(text) } catch (e: Exception) { "" }
                    if (scrubbed.isBlank()) {
                        val reply = "That question is all personal details, so I won't send it " +
                            "anywhere — even privately. Try asking it in a general way, like " +
                            "\"search for brain injury memory tips\"."
                        messages.add(Message(reply, fromUser = false))
                        speak(reply)
                    } else {
                        pendingGhostQuery = scrubbed
                        val reply = "I can look that up privately. I'd send exactly this — " +
                            "nothing about you, just these words:\n\n\"$scrubbed\"\n\n" +
                            "Say \"yes\" to send it, or anything else to cancel."
                        messages.add(Message(reply, fromUser = false))
                        speak(reply)
                    }
                }
            } else {
                // Free-form question — the user-OWNED on-device model
                // answers first (Phase A.5: the open model they downloaded,
                // private and offline). When a model file is on the phone,
                // brainChat returns either the answer or a plain explanation
                // — it does not return null — so the question is not sent to
                // the helper. Only with no model at all do we try the helper,
                // then the calm fallback. Never an error dump.
                if (repo.hasOnDeviceModel()) {
                    notice = "Thinking with your bigger brain. The first answer can take a little while."
                }
                val deviceReply = try {
                    repo.brainChat(text, history.map { it.role to it.content })
                } catch (e: Exception) {
                    null
                }
                notice = null
                when {
                    deviceReply != null -> {
                        messages.add(Message(deviceReply, fromUser = false))
                        speak(deviceReply)
                    }
                    else -> try {
                        val resp = api.chat(text, history)
                        messages.add(Message(resp.reply, fromUser = false, isSafety = resp.safety_flag))
                        speak(resp.reply)
                    } catch (e: ApiClient.ApiException) {
                        val fb = repo.fallbackReply()
                        messages.add(Message(fb, fromUser = false))
                        speak(fb)
                    }
                }
            }
            // Chat can create reminders — keep their alarms in step right
            // away, not just when the Today tab opens.
            try { ReminderScheduler.scheduleAll(context, repo.listReminders()) }
            catch (e: Exception) { /* the Today tab refreshes them too */ }
            ChatState.save()
            busy = false
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        // Core accessibility need (2026-11-10): one tap out of overload,
        // always visible at the top of the chat.
        Row(verticalAlignment = Alignment.CenterVertically) {
            CalmPill(
                onClick = onOpenCalm,
                modifier = Modifier.weight(1f).padding(bottom = 8.dp),
            )
            // User request (2026-11-11): a way to delete chat messages.
            IconButton(
                onClick = { showClearConfirm = true },
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = "Clear chat")
            }
        }
        if (selectMode) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${selected.size} selected", Modifier.weight(1f))
                TextButton(onClick = {
                    // Delete chosen messages, keep the rest (order kept).
                    val remaining = messages.filterIndexed { i, _ -> i !in selected }
                    messages.clear(); messages.addAll(remaining)
                    ChatState.save()
                    selectMode = false
                    selected.clear()  // bug fix 2026-11-30: stale indices
                }, enabled = selected.isNotEmpty()) { Text("Delete selected") }
                TextButton(onClick = {
                    // Keep only the chosen ones — the important ones stay.
                    val kept = messages.filterIndexed { i, _ -> i in selected }
                    messages.clear(); messages.addAll(kept)
                    ChatState.save()
                    selectMode = false
                    selected.clear()  // bug fix 2026-11-30: stale indices
                }, enabled = selected.isNotEmpty()) { Text("Keep only these") }
                TextButton(onClick = { selectMode = false; selected.clear() }) { Text("Cancel") }
            }
        }
        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text("Clear chat?") },
                text = { Text("This deletes every message in this chat. It can't be undone.") },
                confirmButton = {
                    TextButton(onClick = {
                        messages.clear()
                        messages.add(WELCOME)
                        ChatState.save()
                        showClearConfirm = false
                    }) { Text("Delete all") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) { Text("Keep") }
                },
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            items(messages.size) { i ->
                val msg = messages[i]
                val isSelected = selectMode && i in selected
                val bg = when {
                    isSelected -> MaterialTheme.colorScheme.tertiaryContainer
                    msg.isSafety -> MaterialTheme.colorScheme.errorContainer
                    msg.fromUser -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val fg = when {
                    msg.isSafety && !isSelected -> MaterialTheme.colorScheme.onErrorContainer
                    msg.fromUser && !isSelected -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurface
                }
                // Chat-bubble corners: the "tail" side keeps a small radius
                // (bottom-right for me, bottom-left for B.I.H.).
                val bubbleShape = if (msg.fromUser)
                    RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
                else
                    RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        if (msg.fromUser) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // B.I.H.'s avatar: a leaf for our brain-injury green.
                    if (!msg.fromUser) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("🌿", fontSize = 14.sp)
                            }
                        }
                    }
                    Surface(
                        color = bg,
                        shape = bubbleShape,
                        tonalElevation = 1.dp,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .padding(vertical = 3.dp)
                            .combinedClickable(
                                onClick = {
                                    if (selectMode) {
                                        if (i in selected) selected.remove(i) else selected.add(i)
                                    }
                                },
                                onLongClick = {
                                    selectMode = true
                                    if (i !in selected) selected.add(i)
                                },
                            ),
                    ) {
                        Text(
                            (if (isSelected) "✔️ " else "") + msg.text,
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            color = fg,
                        )
                    }
                }
            }
        }
        notice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Floating pill composer: mic, text and send in one soft bar.
            Surface(
                shape = RoundedCornerShape(28.dp),
                tonalElevation = 3.dp,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) launchMic() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }) {
                        Icon(Icons.Outlined.Mic, contentDescription = "Talk")
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Type or tap the mic…") },
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                    )
                    FilledIconButton(
                        onClick = ::send,
                        enabled = !busy,
                        modifier = Modifier.padding(end = 6.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
                    }
                }
            }
            IconButton(onClick = { speakReplies = !speakReplies }) {
                Icon(
                    if (speakReplies) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                    contentDescription = if (speakReplies) "Mute spoken replies" else "Unmute spoken replies",
                )
            }
        }
    }
}
