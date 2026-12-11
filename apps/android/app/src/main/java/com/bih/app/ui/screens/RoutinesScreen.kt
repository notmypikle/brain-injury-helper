package com.bih.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bih.app.data.ApiClient
import com.bih.app.data.Repository
import com.bih.app.data.Routine
import kotlinx.coroutines.launch

// Step-by-step checklists, e.g. a morning routine. Add steps one per line.
// v0.2.0: routines live in the app's own storage (Repository). The "suggest
// steps" helper still asks the optional API when it's around, and simply
// stays quiet when it isn't.
@Composable
fun RoutinesScreen(repo: Repository, api: ApiClient) {
    var routines by remember { mutableStateOf<List<Routine>>(emptyList()) }
    var name by rememberSaveable { mutableStateOf("") }
    var stepsText by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            try { routines = repo.listRoutines(); error = null }
            catch (e: Exception) { error = e.message }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    BackHandler(enabled = showAdd) { showAdd = false }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Routines", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { showAdd = !showAdd }) { Text(if (showAdd) "Close" else "Add") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        // The add card stays outside the scrolling list. A text box that
        // asks for several lines, inside a list that offers unlimited
        // height, can measure forever. Closing it then never lets the
        // screen settle.
        if (showAdd) {
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Routine name") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Suggested steps from the name (user request
                    // 2026-11-11) — editable before saving. Optional:
                    // needs the helper API; silently does nothing when
                    // the helper is off.
                    TextButton(onClick = {
                        scope.launch {
                            try {
                                val s = api.getRoutineSuggestion(name)
                                if (s.matched && s.steps.isNotEmpty()) {
                                    stepsText = s.steps.joinToString("\n")
                                }
                            } catch (e: ApiClient.ApiException) { /* optional help */ }
                        }
                    }, enabled = name.isNotBlank()) { Text("✨ Suggest steps") }
                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it },
                        label = { Text("Steps, one per line") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .heightIn(min = 96.dp, max = 160.dp),
                        maxLines = 6,
                    )
                    Button(
                        onClick = {
                            val steps = stepsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                            if (name.isBlank() || steps.isEmpty()) return@Button
                            scope.launch {
                                try {
                                    repo.addRoutine(name, steps)
                                    name = ""; stepsText = ""; showAdd = false
                                    refresh()
                                } catch (e: Repository.RepoException) { error = e.message }
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text("Save routine") }
                }
            }
        }

        LazyColumn(Modifier.weight(1f)) {
            items(routines, key = { it.id }) { routine ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(routine.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                scope.launch {
                                    try { repo.deleteRoutine(routine.id); refresh() }
                                    catch (e: Exception) { error = e.message }
                                }
                            }) { Text("Delete") }
                        }
                        routine.steps.forEachIndexed { i, step ->
                            Text("${i + 1}. $step", Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}
