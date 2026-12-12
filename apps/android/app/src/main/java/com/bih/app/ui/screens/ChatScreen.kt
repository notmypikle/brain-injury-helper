package com.bih.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.bih.app.data.ApiClient
import com.bih.app.data.ChatMessage
import com.bih.app.data.KeystoreCipher
import com.bih.app.data.Repository
import com.bih.app.data.SettingsStore
import com.bih.app.data.llm.LocalLlm
import com.bih.app.data.local.LocalBrain
import com.bih.app.notifications.ReminderScheduler
import com.bih.app.ui.CalmChip
import com.bih.app.voice.TalkLoop
import com.bih.app.voice.VoiceHold
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    var input by rememberSaveable { mutableStateOf("") }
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
    val settingsStore = remember { SettingsStore(context) }
    var menuOpen by remember { mutableStateOf(false) }
    var showPromptDialog by remember { mutableStateOf(false) }
    var showLastPrompt by remember { mutableStateOf(settingsStore.showLastPrompt) }
    var hintSeen by remember { mutableStateOf(settingsStore.talkHintSeen) }

    // Greet on a fresh/empty chat so the page never looks blank.
    LaunchedEffect(Unit) {
        if (messages.isEmpty()) {
            messages.add(WELCOME)
            ChatState.save()
        }
    }

    // Read-aloud stays off until she turns it on, and that choice is remembered.
    var speakReplies by remember { mutableStateOf(settingsStore.readRepliesAloud) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsIdleJob by remember { mutableStateOf<Job?>(null) }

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

    // Hands-free Talk. The one-tap mic above still only fills the text box
    // (risk P5). Talk is a separate loop she turns on.
    var talk by remember { mutableStateOf(TalkLoop.State()) }
    var pendingTalk by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val view = LocalView.current
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val focusRequest = remember {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .build()
    }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var silenceJob by remember { mutableStateOf<Job?>(null) }
    var listenJob by remember { mutableStateOf<Job?>(null) }

    fun stopMic() {
        listenJob?.cancel()
        runCatching { recognizer?.cancel() }
    }

    fun destroyRecognizer() {
        stopMic()
        silenceJob?.cancel()
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    var applyTalk: (TalkLoop.Event) -> Unit = {}
    var askMic: () -> Unit = {}

    fun releaseTts() {
        ttsIdleJob?.cancel()
        ttsIdleJob = null
        val engine = tts ?: return
        tts = null
        runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
        runCatching { engine.stop() }
        runCatching { engine.shutdown() }
    }

    fun scheduleTtsIdle() {
        ttsIdleJob?.cancel()
        ttsIdleJob = scope.launch {
            delay(VoiceHold.QUIET_MS)
            if (!VoiceHold.holdSpeaker(
                    inForeground = true,
                    talkOn = talk.phase != TalkLoop.Phase.OFF,
                    speaking = false,
                    readAloud = speakReplies,
                    quietForMs = VoiceHold.QUIET_MS,
                )
            ) {
                releaseTts()
            }
        }
    }

    fun ensureTts(): TextToSpeech? {
        tts?.let { return it }
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.setLanguage(Locale.getDefault())
            }
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post { ttsIdleJob?.cancel() }
            }
            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (utteranceId == "bih-talk") {
                        audioManager.abandonAudioFocusRequest(focusRequest)
                        if (talk.phase == TalkLoop.Phase.SPEAKING) {
                            applyTalk(TalkLoop.Event.SpeechFinished)
                        }
                    }
                    if (talk.phase == TalkLoop.Phase.OFF) {
                        if (speakReplies) scheduleTtsIdle() else releaseTts()
                    }
                }
            }
            @Deprecated("Use the two-argument onError")
            override fun onError(utteranceId: String?) {
                onDone(utteranceId)
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                onDone(utteranceId)
            }
        })
        tts = engine
        return engine
    }

    fun speak(text: String) {
        if (!speakReplies || text.isBlank()) return
        ttsIdleJob?.cancel()
        ensureTts()?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bih-reply")
    }

    fun speakTalk(text: String) {
        ttsIdleJob?.cancel()
        val engine = ensureTts()
        if (engine == null) {
            if (talk.phase == TalkLoop.Phase.SPEAKING) applyTalk(TalkLoop.Event.SpeechFinished)
            return
        }
        audioManager.requestAudioFocus(focusRequest)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bih-talk")
    }

    fun ensureRecognizer(): SpeechRecognizer? {
        recognizer?.let { return it }
        val created = if (
            Build.VERSION.SDK_INT >= 31 &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
            notice = "Heads up: on this device, speech may be processed by the speech " +
                "service online. Type instead if you prefer."
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
        created?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
            override fun onResults(results: android.os.Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                mainHandler.post {
                    if (talk.phase != TalkLoop.Phase.LISTENING) return@post
                    if (spoken.isNullOrBlank()) {
                        applyTalk(TalkLoop.Event.Failed(TalkLoop.HearError.NO_MATCH))
                    } else {
                        applyTalk(TalkLoop.Event.Heard(spoken))
                    }
                }
            }
            override fun onError(error: Int) {
                val kind = when (error) {
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                    -> TalkLoop.HearError.UNAVAILABLE
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> TalkLoop.HearError.UNAVAILABLE
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_SERVER,
                    SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
                    SpeechRecognizer.ERROR_TOO_MANY_REQUESTS,
                    -> TalkLoop.HearError.BUSY
                    else -> TalkLoop.HearError.NO_MATCH
                }
                mainHandler.post {
                    if (talk.phase != TalkLoop.Phase.LISTENING) return@post
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        notice = "I need the microphone to hear you. You can allow it in " +
                            "phone settings, or type instead."
                        applyTalk(TalkLoop.Event.Stop(TalkLoop.StopReason.BACKGROUND))
                    } else {
                        applyTalk(TalkLoop.Event.Failed(kind))
                    }
                }
            }
        })
        recognizer = created
        return created
    }

    fun startRecognizer() {
        val ear = ensureRecognizer()
        if (ear == null) {
            applyTalk(TalkLoop.Event.Failed(TalkLoop.HearError.UNAVAILABLE))
            return
        }
        val listen = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, TalkLoop.SILENCE_MS)
        }
        runCatching { ear.cancel() }
        runCatching { ear.startListening(listen) }.onFailure {
            applyTalk(TalkLoop.Event.Failed(TalkLoop.HearError.BUSY))
        }
    }

    fun armListen(delayMs: Long, resetSilence: Boolean) {
        listenJob?.cancel()
        if (resetSilence) {
            silenceJob?.cancel()
            silenceJob = scope.launch {
                delay(TalkLoop.SILENCE_MS)
                applyTalk(TalkLoop.Event.Silence)
            }
        }
        listenJob = scope.launch {
            delay(delayMs)
            if (talk.phase == TalkLoop.Phase.LISTENING) startRecognizer()
        }
    }

    fun startTalk() {
        if (talk.phase != TalkLoop.Phase.OFF) return
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            pendingTalk = true
            askMic()
            return
        }
        if (ensureRecognizer() == null) {
            notice = "Speech recognition isn't available on this device. You can type instead."
            return
        }
        applyTalk(TalkLoop.Event.Start)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_STOP) return@LifecycleEventObserver
            if (talk.phase != TalkLoop.Phase.OFF) {
                applyTalk(TalkLoop.Event.Stop(TalkLoop.StopReason.BACKGROUND))
            }
            LocalLlm.setTalkActive(false)
            ttsIdleJob?.cancel()
            if (!VoiceHold.holdSpeaker(
                    inForeground = false,
                    talkOn = false,
                    speaking = false,
                    readAloud = speakReplies,
                    quietForMs = 0L,
                )
            ) {
                releaseTts()
            }
            if (!VoiceHold.holdRecognizer(inForeground = false, talkOn = false)) {
                destroyRecognizer()
            }
            view.keepScreenOn = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            LocalLlm.setTalkActive(false)
            ttsIdleJob?.cancel()
            releaseTts()
            destroyRecognizer()
            view.keepScreenOn = false
        }
    }
    LaunchedEffect(talk.phase) {
        val talking = talk.phase != TalkLoop.Phase.OFF
        LocalLlm.setTalkActive(talking)
        if (talking) ttsIdleJob?.cancel()
        view.keepScreenOn = TalkLoop.keepScreenOn(
            talk.phase,
            settingsStore.keepScreenOnDuringTalk,
        )
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            pendingTalk = false
            notice = "I need the microphone to hear you. You can allow it in phone settings, or type instead."
            return@rememberLauncherForActivityResult
        }
        if (pendingTalk) {
            pendingTalk = false
            startTalk()
        } else {
            launchMic()
        }
    }
    askMic = { micPermission.launch(Manifest.permission.RECORD_AUDIO) }

    fun send(fromTalkText: String? = null) {
        val fromTalk = fromTalkText != null
        val text = (fromTalkText ?: input).trim()
        if (text.isEmpty() || busy) return
        if (!fromTalk) input = ""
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
        fun replyToUser(reply: String) {
            if (!fromTalk) {
                speak(reply)
                return
            }
            if (talk.phase == TalkLoop.Phase.THINKING) {
                talk = TalkLoop.reduce(talk, TalkLoop.Event.ReplyReady).state
                speakTalk(reply)
            }
        }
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
                    replyToUser(reply)
                } else {
                    val reply = "No problem — nothing was sent anywhere. 💙"
                    messages.add(Message(reply, fromUser = false))
                    replyToUser(reply)
                }
                ChatState.save()
                busy = false
                listState.animateScrollToItem(messages.size - 1)
                return@launch
            }
            // Actions and the crisis check run here. Open questions are not
            // answered from a script: the on-device model answers them, or
            // the person is told how to download that brain.
            val modelReady = repo.hasOnDeviceModel()
            val beforeIds = try {
                repo.listReminders().map { it.id }.toSet()
            } catch (e: Exception) {
                emptySet()
            }
            val local = try { repo.brainReply(text) } catch (e: Exception) { null }
            if (local != null) {
                messages.add(Message(local.text, fromUser = false, isSafety = local.isSafety))
                replyToUser(local.text)
            } else if (repo.isSearchRequest(text)) {
                // Ghost Mode: explicit "search for …"
                // requests. Opt-in, scrubbed, confirm-before-send — and the
                // crisis check + local intents above always run first.
                if (!repo.ghostModeOn()) {
                    val reply = "I can look things up for you — privately. It's called Ghost Mode " +
                        "and it's off by default: turn it on in Settings (\"Private web search\"). " +
                        "Nothing is ever sent unless you say yes first. 💙"
                    messages.add(Message(reply, fromUser = false))
                    replyToUser(reply)
                } else {
                    val scrubbed = try { repo.scrubSearch(text) } catch (e: Exception) { "" }
                    if (scrubbed.isBlank()) {
                        val reply = "That question is all personal details, so I won't send it " +
                            "anywhere — even privately. Try asking it in a general way, like " +
                            "\"search for brain injury memory tips\"."
                        messages.add(Message(reply, fromUser = false))
                        replyToUser(reply)
                    } else {
                        pendingGhostQuery = scrubbed
                        val reply = "I can look that up privately. I'd send exactly this — " +
                            "nothing about you, just these words:\n\n\"$scrubbed\"\n\n" +
                            "Say \"yes\" to send it, or anything else to cancel."
                        messages.add(Message(reply, fromUser = false))
                        replyToUser(reply)
                    }
                }
            } else {
                // Open question. The on-device model writes the answer from
                // this question. With no model file, one message explains
                // how to download it. Nothing is sent to the helper.
                if (modelReady) {
                    notice = "Thinking with your bigger brain. The first answer can take a little while."
                }
                val deviceReply = try {
                    repo.brainChat(text, history.map { it.role to it.content })
                } catch (e: Exception) {
                    null
                }
                notice = null
                val reply = deviceReply ?: if (modelReady) {
                    "The bigger brain stumbled on that one. Ask me again in a moment, " +
                        "or try a reminder, a note, or a routine."
                } else {
                    LocalBrain.NO_MODEL
                }
                messages.add(Message(reply, fromUser = false))
                replyToUser(reply)
            }
            // Chat can create and cancel reminders. Dropped ones lose their
            // alarm and WorkManager job here, then the rest are armed again.
            try {
                val upcoming = repo.listReminders()
                (beforeIds - upcoming.map { it.id }.toSet()).forEach { id ->
                    ReminderScheduler.cancel(context, id)
                }
                ReminderScheduler.scheduleAll(context, upcoming)
            } catch (e: Exception) { /* the Today tab refreshes them too */ }
            ChatState.save()
            busy = false
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    applyTalk = { event ->
        val step = TalkLoop.reduce(talk, event)
        talk = step.state
        step.notice?.let { notice = it }
        when (talk.phase) {
            TalkLoop.Phase.OFF -> {
                destroyRecognizer()
                if (event is TalkLoop.Event.Stop &&
                    event.reason != TalkLoop.StopReason.BUTTON
                ) {
                    tts?.stop()
                }
                if (step.speak != null) speakTalk(step.speak)
            }
            TalkLoop.Phase.LISTENING -> {
                tts?.stop()
                armListen(step.delayMs, resetSilence = event !is TalkLoop.Event.Failed)
            }
            TalkLoop.Phase.THINKING -> {
                stopMic()
                silenceJob?.cancel()
                val words = step.userText
                if (!words.isNullOrBlank()) send(words)
            }
            TalkLoop.Phase.SPEAKING -> {
                stopMic()
                silenceJob?.cancel()
                if (step.speak != null) speakTalk(step.speak)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Slim bar. Too much stays one tap away. Everything else is in ⋮.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, end = 4.dp),
        ) {
            Text(
                "Ask B.I.H.",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            CalmChip(
                onClick = {
                    if (talk.phase != TalkLoop.Phase.OFF) {
                        applyTalk(TalkLoop.Event.Stop(TalkLoop.StopReason.TOO_MUCH))
                    }
                    onOpenCalm()
                },
            )
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Clear chat") },
                        onClick = {
                            menuOpen = false
                            showClearConfirm = true
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(if (speakReplies) "Read replies aloud: on" else "Read replies aloud: off")
                        },
                        onClick = {
                            val next = !speakReplies
                            speakReplies = next
                            settingsStore.readRepliesAloud = next
                            menuOpen = false
                            if (!next && talk.phase == TalkLoop.Phase.OFF) {
                                ttsIdleJob?.cancel()
                                releaseTts()
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(if (talk.phase == TalkLoop.Phase.OFF) "Talk" else "Stop talking")
                        },
                        onClick = {
                            menuOpen = false
                            if (talk.phase == TalkLoop.Phase.OFF) startTalk()
                            else applyTalk(TalkLoop.Event.Stop(TalkLoop.StopReason.BUTTON))
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (showLastPrompt) "Show the last prompt: on"
                                else "Show the last prompt: off",
                            )
                        },
                        onClick = {
                            val next = !showLastPrompt
                            showLastPrompt = next
                            settingsStore.showLastPrompt = next
                            menuOpen = false
                            if (!next) LocalLlm.clearLastPrompt()
                            else showPromptDialog = true
                        },
                    )
                }
            }
        }
        if (selectMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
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
        if (showPromptDialog) {
            AlertDialog(
                onDismissRequest = { showPromptDialog = false },
                title = { Text("Last prompt") },
                text = {
                    Text(
                        LocalLlm.lastPrompt.ifBlank {
                            "Send one message, then open More options and choose this again."
                        },
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showPromptDialog = false }) { Text("Close") }
                },
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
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
                            .widthIn(max = 340.dp)
                            .padding(vertical = 6.dp)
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
                            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            color = fg,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
        notice?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
        }
        talk.label?.let { label ->
            val reduceMotion = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
            val green = MaterialTheme.colorScheme.primary
            Surface(
                color = green.copy(alpha = 0.18f),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .heightIn(min = 72.dp)
                    .semantics { contentDescription = if (talk.phase == TalkLoop.Phase.SPEAKING) "$label. Tap to interrupt." else label }
                    .clickable(enabled = talk.phase == TalkLoop.Phase.SPEAKING) {
                        applyTalk(TalkLoop.Event.BargeIn)
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Box(
                        Modifier
                            .size(if (reduceMotion) 16.dp else 18.dp)
                            .background(green, CircleShape),
                    )
                    Text(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        color = green,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
        if (!hintSeen) {
            Text(
                "Hold the mic to start Talk.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .semantics { contentDescription = "Hint. Hold the mic to start Talk." },
            )
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 8.dp, bottom = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        contentDescription = "Dictate into the box. Long press to start Talk."
                    }
                    .combinedClickable(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchMic()
                            else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onLongClick = {
                            if (!hintSeen) {
                                hintSeen = true
                                settingsStore.talkHintSeen = true
                            }
                            if (talk.phase == TalkLoop.Phase.OFF) startTalk()
                            else applyTalk(TalkLoop.Event.Stop(TalkLoop.StopReason.BUTTON))
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .heightIn(min = 48.dp),
                placeholder = { Text("Type here") },
                minLines = 1,
                maxLines = 5,
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(24.dp),
            )
            FilledIconButton(
                onClick = ::send,
                enabled = !busy,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
            }
        }
    }
}
