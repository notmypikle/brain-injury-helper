package com.bih.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bih.app.data.ApiClient
import com.bih.app.data.Repository
import com.bih.app.data.SettingsStore
import com.bih.app.data.SignatureStore
import com.bih.app.notifications.ReminderScheduler
import com.bih.app.ui.screens.*
import com.bih.app.ui.theme.BihTheme

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("chat", "Chat", Icons.Filled.Email),
    Tab("today", "Today", Icons.Filled.CheckCircle),
    Tab("notes", "Notes", Icons.Filled.Edit),
    Tab("routines", "Routines", Icons.Filled.List),
    Tab("forms", "Forms", Icons.Filled.Description),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

// FragmentActivity (not AppCompatActivity): BiometricPrompt needs a
// FragmentActivity, and Theme.BIH is not an AppCompat theme —
// AppCompatActivity crashed on launch (v0.5.0 → hotfix 0.5.1).
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.ensureChannel(this)
        // Android 13+ asks before an app may show notifications.
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val settings = SettingsStore(this)
        val api = ApiClient(settings)
        // v0.2.0: the app's own on-device brain + storage. Chat, Today,
        // Notes and Routines work with no helper at all; the helper API is
        // now an optional add-on (bigger-brain Q&A, paperwork templates).
        val repo = Repository(this)
        setContent {
            // Text size is a live choice (Settings → Text size): changing
            // it re-themes the app immediately.
            var textSize by remember { mutableStateOf(settings.textSize) }
            BihTheme(textSize = textSize) {
                // App lock (user request 2026-12-04, v0.5.0): fingerprint or
                // the phone's passcode before anything private shows.
                var unlocked by remember { mutableStateOf(!settings.appLock) }
                if (settings.appLock) {
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            // Re-lock whenever B.I.H. leaves the screen.
                            if (event == Lifecycle.Event.ON_STOP) unlocked = false
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                }
                if (unlocked) {
                    AppNav(repo, api, settings, onTextSizeChange = { textSize = it })
                } else {
                    LockGate(onUnlocked = { unlocked = true })
                }
            }
        }
    }
}

/** The lock screen: nothing private renders until the system prompt
 *  (fingerprint or phone passcode — DEVICE_CREDENTIAL) succeeds. There is
 *  no bypass button; the only way in is the phone's own lock. */
@Composable
private fun LockGate(onUnlocked: () -> Unit) {
    val activity = LocalLifecycleOwner.current as? FragmentActivity
        ?: androidx.compose.ui.platform.LocalContext.current as? FragmentActivity
    var promptShown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!promptShown && activity != null) {
            promptShown = true
            showLockPrompt(activity, onUnlocked)
        }
    }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("B.I.H. is locked 🔒", style = MaterialTheme.typography.titleLarge)
        Text(
            "Your notes, reminders and forms stay private until it's you.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(
            onClick = { activity?.let { showLockPrompt(it, onUnlocked) } },
            modifier = Modifier.padding(top = 24.dp),
        ) { Text("Unlock") }
    }
}

private fun showLockPrompt(activity: FragmentActivity, onUnlocked: () -> Unit) {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onUnlocked()
            }
            // Errors/cancel just leave the lock screen showing — the
            // Unlock button retries. Never an error dump, never a bypass.
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock B.I.H.")
        .setSubtitle("Fingerprint or your phone's passcode")
        .setAllowedAuthenticators(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
        )
        .build()
    runCatching { prompt.authenticate(info) }
}

@Composable
fun AppNav(
    repo: Repository,
    api: ApiClient,
    settings: SettingsStore,
    onTextSizeChange: (String) -> Unit = {},
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "chat", modifier = Modifier.padding(padding)) {
            composable("chat") { ChatScreen(repo, api, onOpenCalm = { nav.navigate("calm") }) }
            composable("today") { TodayScreen(repo, onOpenCalm = { nav.navigate("calm") }) }
            composable("notes") { NotesScreen(repo) }
            composable("routines") { RoutinesScreen(repo, api) }
            composable("forms") { FormsScreen(api, onOpenSignature = { nav.navigate("signature") }) }
            composable("settings") {
                SettingsScreen(settings, api, repo, onTextSizeChange = onTextSizeChange)
            }
            composable("signature") {
                SignatureScreen(SignatureStore(nav.context), onBack = { nav.popBackStack() })
            }
            composable("calm") { CalmScreen(api, onBack = { nav.popBackStack() }) }
        }
    }
}
