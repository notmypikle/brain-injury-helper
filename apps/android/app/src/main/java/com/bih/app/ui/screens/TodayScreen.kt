package com.bih.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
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
import com.bih.app.ui.CalmPill
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

// "Today" answers one question: what do I need to do right now?
// Shows unfinished reminders, then routine checklists.
// v0.2.0: reads and writes the app's OWN storage (Repository) — no helper
// needed, works on a fresh install with no setup at all.
@Composable
fun TodayScreen(
    repo: Repository,
    onOpenCalm: () -> Unit,
    onOpenChat: () -> Unit = {},
    onOpenRoutines: () -> Unit = {},
    onOpenForms: () -> Unit = {},
) {
    var reminders by remember { mutableStateOf<List<Reminder>>(emptyList()) }
    var routines by remember { mutableStateOf<List<Routine>>(emptyList()) }
    var firstName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun refresh() {
        scope.launch {
            try {
                firstName = repo.loadProfile()["full_name"].orEmpty()
                    .trim().substringBefore(' ')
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

    var newText by rememberSaveable { mutableStateOf("") }
    var newDue by rememberSaveable { mutableStateOf("") }

    val hour = LocalTime.now().hour
    val hello = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    val greeting = if (firstName.isBlank()) hello else "$hello, $firstName"
    val next = reminders.filter { !it.done }.minByOrNull { it.due_at }
    val routine = routines.firstOrNull()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        item {
            Text(greeting, style = MaterialTheme.typography.titleLarge)
            CalmPill(
                onClick = onOpenCalm,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) } }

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

        item {
            HomeCard(onClick = onOpenChat) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Next reminder", style = MaterialTheme.typography.titleMedium)
                        Text(
                            next?.text ?: "Nothing due. Nice and calm.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (next != null) {
                        Text(
                            friendlyWhen(next.due_at),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        item {
            HomeCard(onClick = onOpenRoutines) {
                Text(
                    routine?.name ?: "Today's routine",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (routine == null) "No routine yet."
                    else "${routine.steps.size} steps",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { 0f },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outline,
                )
            }
        }
        item {
            HomeCard(onClick = onOpenChat) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ask B.I.H.", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Talk or type. One step at a time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledIconButton(
                        onClick = onOpenChat,
                        modifier = Modifier.size(56.dp),
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = "Ask B.I.H.")
                    }
                }
            }
        }
        item {
            HomeCard(onClick = onOpenForms) {
                Text("Paperwork", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Forms and letters, on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                        label = { Text("When? e.g. 6:15 pm, in five minutes, tomorrow at 9") },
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

@Composable
private fun HomeCard(onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

private fun friendlyWhen(due: String): String = try {
    OffsetDateTime.parse(due).format(DateTimeFormatter.ofPattern("h:mm a"))
} catch (_: Exception) {
    due
}
