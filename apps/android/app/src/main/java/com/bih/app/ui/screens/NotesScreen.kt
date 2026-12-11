package com.bih.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bih.app.data.Note
import com.bih.app.data.Repository
import kotlinx.coroutines.launch

// Memory journal: save things you want to remember, find them later.
// v0.2.0: stored in the app's own on-device database (Repository).
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(repo: Repository) {
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    var input by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    // Press-and-hold a note to edit it (user request 2026-11-11).
    var editingId by rememberSaveable { mutableStateOf(-1) }
    var editText by rememberSaveable { mutableStateOf("") }
    var editFolder by rememberSaveable { mutableStateOf("") }
    val editing = notes.firstOrNull { it.id == editingId }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            try { notes = repo.listNotes(); error = null }
            catch (e: Exception) { error = e.message }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Notes", style = MaterialTheme.typography.titleLarge)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Something to remember…") },
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                val text = input.trim()
                if (text.isEmpty()) return@Button
                scope.launch {
                    try { repo.addNote(text); input = ""; refresh() }
                    catch (e: Repository.RepoException) { error = e.message }
                }
            }) { Text("Save") }
        }

        editing?.let { note ->
            AlertDialog(
                onDismissRequest = { editingId = -1 },
                title = { Text("Edit note") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = editText,
                            onValueChange = { editText = it },
                            label = { Text("Note") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = editFolder,
                            onValueChange = { editFolder = it },
                            label = { Text("Folder") },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            try {
                                repo.editNote(note.id, editText, editFolder)
                                editingId = -1
                                refresh()
                            } catch (e: Repository.RepoException) { error = e.message }
                        }
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { editingId = -1 }) { Text("Cancel") }
                },
            )
        }

        LazyColumn {
            items(notes, key = { it.id }) { note ->
                Card(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                editingId = note.id
                                editText = note.text
                                editFolder = note.folder
                            },
                        ),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (note.folder.isNotBlank()) {
                                Text(
                                    "📁 ${note.folder}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(note.text)
                            Text(note.created_at, style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = {
                            scope.launch {
                                try { repo.deleteNote(note.id); refresh() }
                                catch (e: Exception) { error = e.message }
                            }
                        }) { Text("Delete") }
                    }
                }
            }
        }
    }
}
