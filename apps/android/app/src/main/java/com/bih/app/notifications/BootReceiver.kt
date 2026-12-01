package com.bih.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.bih.app.data.Repository

// Bug fix 2026-11-30: exact alarms do NOT survive a phone reboot — a meds
// reminder set the night before would silently never fire after a restart.
// Android wakes us at boot; we re-arm everything from the app's OWN
// storage (v0.2.0 — no waiting for a helper to start anymore).
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            ReminderScheduler.scheduleBootReschedule(context)
        }
    }
}

// Re-arms alarms from the app's on-device database. Instant and offline —
// the retry dance remains only as cheap insurance (e.g. storage briefly
// locked right after boot).
class BootRescheduleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val repo = Repository(applicationContext)
        ReminderScheduler.scheduleAll(applicationContext, repo.listReminders())
        Result.success()
    } catch (e: Exception) {
        if (runAttemptCount < 5) Result.retry() else Result.success()
    }
}
