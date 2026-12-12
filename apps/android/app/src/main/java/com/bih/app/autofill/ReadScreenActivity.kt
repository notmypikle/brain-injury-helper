package com.bih.app.autofill

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bih.app.data.Repository
import com.bih.app.ui.theme.BihTheme
import com.bih.app.voice.VoiceHold
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

// "Read this screen" — rebuilt from first real use (user, 2026-11-11):
// "I can't interact with what it's reading. No pause, no save, no
// repeat this section. Stuff like that."
//
// The text is split into SECTIONS (one per line) so the user stays in
// control: play/pause, back/next section, repeat, tap any section to
// start reading there, and save the whole thing to Notes for later.
// The section being read is highlighted and kept scrolled into view —
// following along with eyes + ears together helps comprehension.
class ReadScreenActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val text = intent.getStringExtra(EXTRA_SCREEN_TEXT)
        if (text.isNullOrBlank()) {
            finish(); return
        }
        val content: String = text
        val sections = content.split("\n").filter { it.isNotBlank() }

        setContent {
            BihTheme {
                Surface(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    var speaking by remember { mutableStateOf(false) }
                    var paused by remember { mutableStateOf(false) }
                    var currentIndex by remember { mutableIntStateOf(0) }
                    // User feedback 2026-11-11: saving only one section at a
                    // time was "very inconvenient" — select mode lets the
                    // user tap several sections and save them together.
                    var selectMode by remember { mutableStateOf(false) }
                    val selected = remember { mutableStateListOf<Int>() }
                    var notice by remember { mutableStateOf<String?>(null) }
                    var showSaveDialog by remember { mutableStateOf(false) }
                    var folderInput by remember { mutableStateOf("") }
                    var knownFolders by remember { mutableStateOf<List<String>>(emptyList()) }
                    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
                    val listState = rememberLazyListState()
                    val scope = rememberCoroutineScope()
                    val repo = remember { Repository(this@ReadScreenActivity) }
                    val sectionSpeaker = remember { SpeakerRef() }
                    var readerIdle by remember { mutableStateOf<Job?>(null) }

                    fun releaseReader() {
                        readerIdle?.cancel()
                        readerIdle = null
                        val engine = tts ?: return
                        tts = null
                        runCatching { engine.stop() }
                        runCatching { engine.shutdown() }
                    }

                    fun noteReaderQuiet() {
                        readerIdle?.cancel()
                        readerIdle = scope.launch {
                            delay(VoiceHold.QUIET_MS)
                            if (!speaking) releaseReader()
                        }
                    }

                    fun ensureReader(): TextToSpeech? {
                        tts?.let { return it }
                        var engine: TextToSpeech? = null
                        engine = TextToSpeech(this@ReadScreenActivity) { status ->
                            if (status == TextToSpeech.SUCCESS) {
                                engine?.setLanguage(Locale.getDefault())
                            }
                        }
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) {}
                            override fun onError(id: String?) {
                                this@ReadScreenActivity.runOnUiThread { speaking = false }
                            }
                            override fun onDone(id: String?) {
                                val done = id?.removePrefix("sec-")?.toIntOrNull() ?: return
                                this@ReadScreenActivity.runOnUiThread {
                                    if (paused) return@runOnUiThread
                                    if (done + 1 < sections.size) {
                                        currentIndex = done + 1
                                        sectionSpeaker.go(done + 1)
                                    } else {
                                        speaking = false
                                        noteReaderQuiet()
                                    }
                                }
                            }
                        })
                        tts = engine
                        return engine
                    }

                    fun speakSection(i: Int) {
                        val engine = ensureReader() ?: return
                        // TTS accepts ~4000 chars per call — split long
                        // sections at word boundaries. The LAST chunk
                        // carries the section id so we know when the
                        // whole section has finished.
                        val chunks = mutableListOf<String>()
                        var rest = sections[i]
                        while (rest.length > 3500) {
                            val cut = rest.lastIndexOf(' ', 3500).takeIf { it > 0 } ?: 3500
                            chunks.add(rest.take(cut))
                            rest = rest.drop(cut).trimStart()
                        }
                        chunks.add(rest)
                        chunks.forEachIndexed { idx, chunk ->
                            engine.speak(
                                chunk,
                                if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                                null,
                                if (idx == chunks.size - 1) "sec-$i" else "part-$i-$idx",
                            )
                        }
                    }
                    sectionSpeaker.go = { speakSection(it) }

                    // User request (2026-11-11): "pause on a section and
                    // save that section in a folder of my choosing."
                    fun saveNote(textToSave: String) {
                        val folder = folderInput.trim()
                        scope.launch {
                            try {
                                repo.addNote(textToSave, folder)
                                notice = if (folder.isEmpty()) "Saved to your notes 📝"
                                         else "Saved in $folder 📝"
                                showSaveDialog = false
                                folderInput = ""
                            } catch (e: Exception) {
                                notice = e.message ?: "Couldn't save that. It's still on this screen."
                            }
                        }
                    }

                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_STOP) {
                                speaking = false
                                paused = true
                                releaseReader()
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(observer)
                            releaseReader()
                        }
                    }

                    // Keep the section being read on screen.
                    LaunchedEffect(currentIndex, speaking) {
                        if (speaking && sections.isNotEmpty()) {
                            listState.animateScrollToItem(currentIndex)
                        }
                    }

                    if (showSaveDialog) {
                        AlertDialog(
                            onDismissRequest = { showSaveDialog = false },
                            title = { Text("Save to notes") },
                            text = {
                                Column {
                                    OutlinedTextField(
                                        value = folderInput,
                                        onValueChange = { folderInput = it },
                                        label = { Text("Folder (optional)") },
                                        placeholder = { Text("e.g. Health") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (knownFolders.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            knownFolders.take(3).forEach { name ->
                                                AssistChip(
                                                    onClick = { folderInput = name },
                                                    label = { Text(name) },
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    if (selected.isNotEmpty()) {
                                        Button(
                                            onClick = {
                                                val picked = selected.sorted()
                                                    .joinToString("\n") { sections[it] }
                                                selected.clear(); selectMode = false
                                                saveNote(picked)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("💾 Save the selected sections") }
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    Button(
                                        onClick = { saveNote(sections[currentIndex]) },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("💾 Save this section") }
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { saveNote("Read from screen:\n$content") },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Save the whole screen") }
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
                            },
                        )
                    }

                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text("What's on your screen", style = MaterialTheme.typography.titleLarge)
                        notice?.let {
                            Text(it, color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                            itemsIndexed(sections) { i, section ->
                                val isCurrent = i == currentIndex
                                Surface(
                                    color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surface,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                        .clickable {
                                            if (selectMode) {
                                                // Tap toggles selection.
                                                if (i in selected) selected.remove(i) else selected.add(i)
                                            } else {
                                                // Tap any paragraph to jump there.
                                                currentIndex = i
                                                if (speaking) speakSection(i)
                                            }
                                        },
                                ) {
                                    Text(
                                        (if (selectMode && i in selected) "✔️ " else "") + section,
                                        style = if (isCurrent) MaterialTheme.typography.titleMedium
                                                else MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.padding(8.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (speaking) {
                                    paused = true
                                    speaking = false
                                    tts?.stop()
                                    noteReaderQuiet()
                                } else {
                                    readerIdle?.cancel()
                                    paused = false
                                    speaking = true
                                    speakSection(currentIndex)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        ) { Text(if (speaking) "⏸ Pause" else "▶️ Read to me") }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (currentIndex > 0) {
                                        currentIndex -= 1
                                        if (speaking) speakSection(currentIndex)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("⏮ Back") }
                            OutlinedButton(
                                onClick = {
                                    // Repeat the current section, then carry on.
                                    readerIdle?.cancel()
                                    paused = false
                                    speaking = true
                                    speakSection(currentIndex)
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("🔁 Repeat") }
                            OutlinedButton(
                                onClick = {
                                    if (currentIndex < sections.size - 1) {
                                        currentIndex += 1
                                        if (speaking) speakSection(currentIndex)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("⏭ Next") }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    selectMode = !selectMode
                                    if (!selectMode) selected.clear()
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(if (selectMode) "Done selecting (${selected.size})" else "✔️ Select sections") }
                            OutlinedButton(
                                onClick = {
                                    showSaveDialog = true
                                    // Folder chips are a convenience — the
                                    // dialog works even if this fails.
                                    scope.launch {
                                        try { knownFolders = repo.listNoteFolders() }
                                        catch (e: Exception) { }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("💾 Save to notes") }
                            OutlinedButton(
                                onClick = { finish() },
                                modifier = Modifier.weight(1f),
                            ) { Text("Close") }
                        }
                    }
                }
            }
        }
    }

    private class SpeakerRef {
        var go: (Int) -> Unit = {}
    }

    companion object {
        private const val EXTRA_SCREEN_TEXT = "bih.extra.READ_SCREEN_TEXT"

        fun buildIntent(context: Context, screenText: String): Intent =
            Intent(context, ReadScreenActivity::class.java).apply {
                putExtra(EXTRA_SCREEN_TEXT, screenText)
            }
    }
}
