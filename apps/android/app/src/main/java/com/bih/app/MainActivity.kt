package com.bih.app

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bih.app.data.ApiClient
import com.bih.app.data.Repository
import com.bih.app.data.SettingsStore
import com.bih.app.data.llm.LocalLlm
import com.bih.app.data.SignatureStore
import com.bih.app.notifications.ReminderScheduler
import com.bih.app.ui.screens.*
import com.bih.app.ui.theme.BihTheme

private data class Tab(val route: String, val label: String, val icon: ImageVector)

/** Open a screen on top of the one the person is looking at.
 *  The system back button then returns there. It does not jump to Chat. */
private fun NavHostController.open(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) { launchSingleTop = true }
}

private val tabs = listOf(
    Tab("chat", "Chat", Icons.Outlined.Email),
    Tab("today", "Today", Icons.Outlined.CheckCircle),
    Tab("notes", "Notes", Icons.Outlined.Edit),
    Tab("routines", "Routines", Icons.AutoMirrored.Outlined.List),
    Tab("forms", "Forms", Icons.Outlined.Description),
    Tab("settings", "Settings", Icons.Outlined.Settings),
)

// FragmentActivity (not AppCompatActivity): BiometricPrompt needs a
// FragmentActivity, and Theme.BIH is not an AppCompat theme —
// AppCompatActivity crashed on launch (v0.5.0 → hotfix 0.5.1).
class MainActivity : FragmentActivity() {
    private val detailsRequest = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocalLlm.installLifetimeWatcher()
        // Target SDK 36 draws edge-to-edge. Scaffold keeps chat and the
        // tabs clear of the status and navigation bars.
        val bar = android.graphics.Color.parseColor("#161C24")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(bar),
            navigationBarStyle = SystemBarStyle.dark(bar),
        )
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
        if (savedInstanceState == null &&
            intent?.getBooleanExtra(EXTRA_OPEN_DETAILS, false) == true
        ) {
            detailsRequest.value += 1
        }
        setContent {
            BihTheme {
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
                    AppNav(repo, api, settings, detailsRequest = detailsRequest.value)
                } else {
                    LockGate(onUnlocked = { unlocked = true })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_DETAILS, false)) {
            detailsRequest.value += 1
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            LocalLlm.onAppBackground()
        }
    }

    companion object {
        const val EXTRA_OPEN_DETAILS = "com.bih.app.extra.OPEN_DETAILS"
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
    detailsRequest: Int = 0,
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    LaunchedEffect(detailsRequest) {
        if (detailsRequest > 0) nav.open("forms")
    }

    Scaffold(
        bottomBar = {
            // Our own bar, not NavigationBarItem. That item's inner padding
            // was cutting off the last letter of "Routines" and "Settings".
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                        .heightIn(min = 80.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val tint = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 64.dp)
                                .selectable(
                                    selected = selected,
                                    onClick = { nav.open(tab.route) },
                                    role = Role.Tab,
                                )
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                Modifier
                                    .height(32.dp)
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            Color.Transparent
                                        },
                                        RoundedCornerShape(16.dp),
                                    )
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(tab.icon, contentDescription = null, tint = tint)
                            }
                            Text(
                                tab.label,
                                color = tint,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                fontSize = 10.sp,
                                letterSpacing = 0.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "chat", modifier = Modifier.padding(padding)) {
            composable("chat") { ChatScreen(repo, api, onOpenCalm = { nav.open("calm") }) }
            composable("today") {
                TodayScreen(
                    repo,
                    onOpenCalm = { nav.open("calm") },
                    onOpenChat = { nav.open("chat") },
                    onOpenRoutines = { nav.open("routines") },
                    onOpenForms = { nav.open("forms") },
                )
            }
            composable("notes") { NotesScreen(repo) }
            composable("routines") { RoutinesScreen(repo, api) }
            composable("forms") {
                FormsScreen(
                    repo,
                    onOpenSignature = { nav.open("signature") },
                    startDetailsToken = detailsRequest,
                )
            }
            composable("settings") { SettingsScreen(settings, api, repo) }
            composable("signature") {
                SignatureScreen(SignatureStore(nav.context), onBack = { nav.popBackStack() })
            }
            composable("calm") { CalmScreen(api, onBack = { nav.popBackStack() }) }
        }
    }
}
