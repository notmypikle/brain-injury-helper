package com.bih.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.bih.app.data.ApiClient
import com.bih.app.data.Repository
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
    var url by remember { mutableStateOf(settings.apiUrl) }
    var key by remember { mutableStateOf(settings.apiKey) }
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

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)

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
            "Adds a bigger on-device Q&A model and paperwork templates. Leave this off unless you set it up (see docs/PHONE_SETUP.md).",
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
    }
}
