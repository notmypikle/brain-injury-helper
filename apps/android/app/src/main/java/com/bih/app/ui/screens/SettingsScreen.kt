package com.bih.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.bih.app.data.ApiClient
import com.bih.app.data.SettingsStore
import kotlinx.coroutines.launch

// Where the app finds the helper API.
// This-phone default (http://127.0.0.1:8000) is pre-filled.
@Composable
fun SettingsScreen(settings: SettingsStore, api: ApiClient) {
    var url by remember { mutableStateOf(settings.apiUrl) }
    var key by remember { mutableStateOf(settings.apiKey) }
    var saved by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var keyStatus by remember { mutableStateOf<ApiClient.ServerKeyStatus?>(null) }
    val scope = rememberCoroutineScope()

    // Plain HTTP is only allowed to this-device addresses (network security
    // config). Warn live so a LAN http:// address isn't saved by accident —
    // it would send the API key + profile over the network in cleartext,
    // and the app now refuses to connect to it at all.
    val unsafeCleartext = remember(url) {
        val u = url.trim()
        u.startsWith("http://") && runCatching {
            val host = java.net.URI(u).host
            host !in listOf("127.0.0.1", "localhost", "10.0.2.2")
        }.getOrDefault(false)
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
            value = url,
            onValueChange = { url = it; saved = false; keyStatus = null },
            label = { Text("API address") },
            supportingText = { Text("Usually http://127.0.0.1:8000 (helper on this phone). Emulator: http://10.0.2.2:8000. Another computer: use https://") },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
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
                "Can't reach the helper. Is the API running?",
                color = MaterialTheme.colorScheme.error,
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
