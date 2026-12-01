package com.bih.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.bih.app.data.Reminder
import com.bih.app.data.Repository
import com.bih.app.data.Routine
import com.bih.app.notifications.ReminderScheduler
import kotlinx.coroutines.launch

// "Today" answers one question: what do I need to do right now?
// Shows unfinished reminders, then routine checklists.
// v0.2.0: reads and writes the app's OWN storage (Repository) — no helper
// needed, works on a fresh install with no setup at all.
@Composable
fun TodayScreen(repo: Repository, onOpenCalm: () -> Unit) {
    var reminders by remember { mutableStateOf<List<Reminder>>(emptyList()) }
    var routines by remember { mutableStateOf<List<Routine>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun refresh() {
        scope.launch {
            try {
                reminders = repo.listReminders()
                // Keep the phone's notifications in step RIGHT AWAY —
                // bug fix 2026-11-30: this used to run only if the
                // routines call below also succeeded, so one failed
                // request could leave a saved reminder with no alarm.
                ReminderScheduler.scheduleAll(context, reminders)
                routines = repo.listRoutines()
                error = null
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    var newText by remember { mutableStateOf("") }
    var newDue by remember { mutableStateOf("") }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item { Text("Today", style = MaterialTheme.typography.titleLarge) }
        item {
            OutlinedButton(
                onClick = onOpenCalm,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
                Text("😮‍💨 Too much? Tap here")
            }
        }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }

        // User worry (2026-11-11): "not sure an alarm will actually go
        // off." Without the exact-alarm grant Android may DELAY
        // notifications — say so and offer the one-tap fix.
        if (!ReminderScheduler.exactAlarmsAllowed(context)) {
            item {
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "Reminders might arrive late ⏰",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text("Allow exact alarms so they fire right on time.")
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= 31) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM),
                                    )
                                }
                            },
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text("Allow exact alarms") }
                    }
                }
            }
        }

        item { Text("Reminders", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }

        // Add a reminder: what, and when. Friendly times ("6 pm",
        // "in 30 minutes", "tomorrow 9 am") are parsed on-device.
        item {
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    OutlinedTextField(
                        value = newText,
                        onValueChange = { newText = it },
                        label = { Text("What should I remind you about?") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newDue,
                        onValueChange = { newDue = it },
                        label = { Text("When? e.g. 6 pm, in 30 minutes, tomorrow 9 am") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    Button(
                        onClick = {
                            val text = newText.trim()
                            val due = newDue.trim()
                            if (text.isEmpty() || due.isEmpty()) return@Button
                            scope.launch {
                                try {
                                    repo.addReminder(text, due)
                                    newText = ""; newDue = ""
                                    refresh()
                                } catch (e: Repository.RepoException) { error = e.message }
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text("Save reminder") }
                }
            }
        }

        if (reminders.isEmpty()) {
            item { Text("Nothing due. Nice and calm.", Modifier.padding(vertical = 8.dp)) }
        }
        items(reminders, key = { it.id }) { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(r.text)
                    Text("Due: ${r.due_at}", style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = {
                    scope.launch {
                        try {
                            repo.completeReminder(r.id)
                            ReminderScheduler.cancel(context, r.id)
                            refresh()
                        }
                        catch (e: Exception) { error = e.message }
                    }
                }) { Text("Done") }
            }
        }

        item { Text("Routines", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }
        items(routines, key = { it.id }) { routine ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(routine.name, style = MaterialTheme.typography.titleMedium)
                    routine.steps.forEachIndexed { i, step ->
                        Text("${i + 1}. $step", Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}
