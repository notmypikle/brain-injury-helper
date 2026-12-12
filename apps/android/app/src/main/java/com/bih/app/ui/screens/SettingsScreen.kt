package com.bih.app.ui.screens

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.bih.app.data.ApiClient
import com.bih.app.data.Repository
import com.bih.app.data.SecurityCheck
import com.bih.app.data.llm.LocalLlm
import com.bih.app.data.SettingsStore
import com.bih.app.notifications.ReminderScheduler
import kotlinx.coroutines.launch

// v0.2.0: the app is SELF-CONTAINED — chat, reminders, notes and routines
// live on the phone itself. The helper API below is now OPTIONAL (it adds
// the bigger-brain Q&A model and paperwork templates). This screen offers:
//  1. a one-tap move-in that copies existing helper data into the app,
//  2. the optional helper connection + its safety check.
@Composable
fun SettingsScreen(settings: SettingsStore, api: ApiClient, repo: Repository) {
    var url by rememberSaveable { mutableStateOf(settings.apiUrl) }
    var key by rememberSaveable { mutableStateOf(settings.apiKey) }
    var saved by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var keyStatus by remember { mutableStateOf<ApiClient.ServerKeyStatus?>(null) }
    var importing by remember { mutableStateOf(false) }
    var importResult by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Plain HTTP is only allowed to this-device addresses (network security
    // config). Warn live so a LAN http:// address isn't saved by accident.
    val unsafeCleartext = remember(url) {
        val u = url.trim()
        u.startsWith("http://") && runCatching {
            val host = java.net.URI(u).host
            host !in listOf("127.0.0.1", "localhost", "10.0.2.2")
        }.getOrDefault(false)
    }

    // --- Bigger brain (Phase A.5): the user-OWNED on-device model ---
    var modelStatus by remember { mutableStateOf(LocalLlm.status) }
    var modelDetail by remember { mutableStateOf(LocalLlm.statusDetail) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var cancelDownload by remember { mutableStateOf(false) }
    val memoryInfo = remember {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        info
    }
    var chosenModel by remember {
        mutableStateOf(LocalLlm.suggestedModel(memoryInfo.availMem, memoryInfo.lowMemory))
    }
    var brainLine by remember { mutableStateOf("Brain: not downloaded") }
    LaunchedEffect(Unit) {
        LocalLlm.refreshStatus(context)
        modelStatus = LocalLlm.status
        modelDetail = LocalLlm.statusDetail
        brainLine = LocalLlm.brainStatusLine(context)
        val suggested = LocalLlm.suggestedModel(memoryInfo.availMem, memoryInfo.lowMemory)
        val present = LocalLlm.MODELS.filter { LocalLlm.modelFile(context, it).exists() }
        val running = LocalLlm.prefer(present, memoryInfo.availMem, memoryInfo.lowMemory)
        // If the phone can run the smarter brain and it is not downloaded
        // yet, keep that row selected so the download button is for it.
        chosenModel = if (running != null && LocalLlm.modelFile(context, suggested).exists()) {
            running
        } else {
            suggested
        }
    }

    // Automatic safety check (user request 2026-12-01: "can B.I.H. check
    // itself and protect itself from hackers?") — runs every time this
    // screen opens, fully on-device, nothing sent anywhere.
    var safetyItems by remember { mutableStateOf<List<SecurityCheck.Item>?>(null) }
    LaunchedEffect(Unit) { safetyItems = SecurityCheck.run(context, settings) }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)

        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Safety check", style = MaterialTheme.typography.titleMedium)
                Text(
                    "B.I.H. checks itself automatically — right here on your phone, nothing is sent anywhere.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                safetyItems?.forEach { item ->
                    Text(
                        (if (item.ok) "✅ " else "⚠️ ") + item.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.ok) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Bigger brain (optional)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Lets B.I.H. answer open questions, chat, and summarize — on your phone. " +
                        "The model is open and becomes YOURS: one download, no account, no internet " +
                        "needed afterwards, nothing sent anywhere.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (downloadProgress == null) {
                    Text(
                        brainLine,
                        style = MaterialTheme.typography.titleMedium,
                        color = when (brainLine) {
                            "Brain: ready", "Brain: ready · verified" -> MaterialTheme.colorScheme.primary
                            "Brain: failed to load" -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                when {
                    downloadProgress != null -> {
                        LinearProgressIndicator(
                            progress = { downloadProgress ?: 0f },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        Text(
                            "Downloading… ${((downloadProgress ?: 0f) * 100).toInt()}% (you can leave this screen)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        TextButton(onClick = { cancelDownload = true }) { Text("Pause") }
                    }
                    modelStatus == LocalLlm.Status.READY || modelStatus == LocalLlm.Status.LOADED -> {
                        Text(
                            "✅ Your bigger brain is on this phone (${chosenModel.label}). " +
                                "Chat can now answer open questions — all on-device.",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    modelStatus == LocalLlm.Status.FAILED -> {
                        Text(
                            modelDetail.ifBlank {
                                "The bigger brain couldn't start. Chat will use the simple brain."
                            },
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                val offerDownload = downloadProgress == null &&
                    modelStatus != LocalLlm.Status.LOADING &&
                    !LocalLlm.modelFile(context, chosenModel).exists()
                if (downloadProgress == null && modelStatus != LocalLlm.Status.LOADING) {
                    val roomForSmarter = !memoryInfo.lowMemory &&
                        memoryInfo.availMem >= LocalLlm.MODELS.first { it.id == "qwen3-4b" }.minFreeBytes
                    Text(
                        if (roomForSmarter) {
                            "This phone has room for the smarter brain."
                        } else {
                            "Free memory is low. The smaller brain is the safer download."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    LocalLlm.MODELS.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = chosenModel == m, onClick = { chosenModel = m })
                            Text(
                                "${m.label} — ${m.sizeLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (chosenModel.id == m.id) {
                            Text(
                                m.note,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 48.dp, bottom = 4.dp),
                            )
                        }
                    }
                }
                if (offerDownload) {
                    Button(
                        onClick = {
                            cancelDownload = false
                            scope.launch {
                                LocalLlm.download(
                                    context, chosenModel,
                                    onProgress = { downloadProgress = it },
                                    isCancelled = { cancelDownload },
                                )
                                downloadProgress = null
                                modelStatus = LocalLlm.status
                                modelDetail = LocalLlm.statusDetail
                                brainLine = LocalLlm.brainStatusLine(context)
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text("Download this brain") }
                    Text(
                        "Downloads once (${chosenModel.sizeLabel}) from the open-model community. Pause and resume anytime. The file stays on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (modelDetail.isNotBlank() && modelStatus != LocalLlm.Status.FAILED) {
                    Text(modelDetail, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }

        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Voice", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Read replies aloud stays off until you turn it on, and B.I.H. remembers. " +
                        "Talk does not keep the screen awake unless you ask.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                var readAloud by remember { mutableStateOf(settings.readRepliesAloud) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Switch(
                        checked = readAloud,
                        onCheckedChange = {
                            readAloud = it
                            settings.readRepliesAloud = it
                        },
                    )
                    Text(
                        if (readAloud) "Read replies aloud: on" else "Read replies aloud: off",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                var keepScreen by remember { mutableStateOf(settings.keepScreenOnDuringTalk) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Switch(
                        checked = keepScreen,
                        onCheckedChange = {
                            keepScreen = it
                            settings.keepScreenOnDuringTalk = it
                        },
                    )
                    Text(
                        if (keepScreen) "Keep screen on during Talk: on"
                        else "Keep screen on during Talk: off",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }

        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Private web search (Ghost Mode)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Lets B.I.H. look things up for you — without anyone knowing it's you. " +
                        "Before anything is sent, B.I.H. removes your personal details and shows " +
                        "you the exact words. Nothing is sent unless you say yes. Uses DuckDuckGo " +
                        "(no account, no tracking). Off by default.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                var ghostOn by remember { mutableStateOf(settings.ghostMode) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Switch(
                        checked = ghostOn,
                        onCheckedChange = { ghostOn = it; settings.ghostMode = it },
                    )
                    Text(
                        if (ghostOn) "On — say \"search for …\" in chat" else "Off",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }

        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Lock B.I.H. 🔒", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Ask for your fingerprint or phone passcode every time B.I.H. opens, " +
                        "so nobody else can read your notes, reminders or forms.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                val canLock = remember {
                    val km = context.getSystemService(Context.KEYGUARD_SERVICE)
                        as android.app.KeyguardManager
                    km.isDeviceSecure
                }
                var lockOn by remember { mutableStateOf(settings.appLock) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Switch(
                        checked = lockOn,
                        onCheckedChange = { lockOn = it; settings.appLock = it },
                        enabled = canLock,
                    )
                    Text(
                        if (lockOn) "On — locks when B.I.H. opens" else "Off",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                if (!canLock) {
                    Text(
                        "Set up a lock screen on your phone first (Android Settings → Security), then this can turn on.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        Text(
            "B.I.H. now works all by itself — your chat, reminders, notes and routines live on this phone. The helper below is optional.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )

        // One-tap move-in for anyone who used the Termux helper before:
        // copies its notes/reminders/routines/profile into the app. Safe to
        // tap again — nothing is duplicated or overwritten.
        Text("Move in", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        Text(
            "Used the helper (Termux) before? Copy its data into the app — once is enough.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(
            onClick = {
                settings.apiUrl = url.trim()
                settings.apiKey = key.trim()
                importing = true
                importResult = null
                scope.launch {
                    importResult = try {
                        val summary = repo.importFromHelper(api, settings)
                        // Newly imported reminders need their alarms armed.
                        ReminderScheduler.scheduleAll(context, repo.listReminders())
                        summary
                    } catch (e: ApiClient.ApiException) {
                        "Couldn't reach the helper — start it first, or skip this: the app works on its own."
                    } catch (e: Exception) {
                        "Copy didn't finish: ${e.message}"
                    }
                    importing = false
                }
            },
            enabled = !importing && !unsafeCleartext,
            modifier = Modifier.padding(top = 8.dp),
        ) { Text(if (importing) "Copying…" else "Copy my helper data into the app") }
        importResult?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
        }

        Text(
            "Optional helper (advanced)",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 24.dp),
        )
        Text(
            "Only for people who already run the old helper on this phone. Chat, forms, reminders, and autofill work without it.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp),
        )

        OutlinedTextField(
            value = url,
            onValueChange = { url = it; saved = false; keyStatus = null },
            label = { Text("API address") },
            supportingText = { Text("Usually http://127.0.0.1:8000 (helper on this phone). Emulator: http://10.0.2.2:8000. Another computer: use https://") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        if (unsafeCleartext) {
            Text(
                "This address would send your information without encryption, so the app will not connect to it. Use 127.0.0.1 for this phone, or an https:// address.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        OutlinedTextField(
            value = key,
            onValueChange = { key = it; saved = false },
            label = { Text("API key (if set on the server)") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )

        Button(
            onClick = {
                settings.apiUrl = url.trim()
                settings.apiKey = key.trim()
                saved = true
            },
            enabled = !unsafeCleartext,
            modifier = Modifier.padding(top = 16.dp),
        ) { Text("Save") }

        if (saved) {
            Text("Saved.", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
        }

        // Safety check: a keyless server means ANY app on this phone could
        // read or delete everything (loopback is not a sandbox on Android).
        OutlinedButton(
            onClick = {
                settings.apiUrl = url.trim()
                settings.apiKey = key.trim()
                checking = true
                keyStatus = null
                scope.launch {
                    keyStatus = api.serverKeyStatus()
                    checking = false
                }
            },
            enabled = !checking && !unsafeCleartext,
            modifier = Modifier.padding(top = 16.dp),
        ) { Text(if (checking) "Checking…" else "Check server safety") }

        when (keyStatus) {
            ApiClient.ServerKeyStatus.PROTECTED -> Text(
                "Protected: the server requires an API key.",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
            ApiClient.ServerKeyStatus.KEYLESS -> Text(
                "Warning: your server has NO API key. Other apps on this phone could read or delete your information. Set BIH_API_KEY on the server (see the phone setup guide) and put the same key above.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
            ApiClient.ServerKeyStatus.UNREACHABLE -> Text(
                "Can't reach the helper. That's okay for everyday use — the app works on its own now.",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
            ApiClient.ServerKeyStatus.UNKNOWN -> Text(
                "The server answered in an unexpected way — check the address.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
            null -> Unit
        }

        // Version stamp (user report 2026-12-02: "it still isn't talking
        // to me correctly" — turned out we couldn't tell WHICH build was
        // on the phone, because updates with a fresh CI key fail and the
        // old version silently stays installed, risk I8). Now the version
        // is always visible here and in Android's App info.
        Text(
            "B.I.H. version " + com.bih.app.BuildConfig.VERSION_NAME,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 24.dp),
        )
    }
}
