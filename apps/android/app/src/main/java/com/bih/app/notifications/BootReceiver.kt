package com.bih.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.bih.app.data.ApiClient
import com.bih.app.data.SettingsStore

// Bug fix 2026-11-30: exact alarms do NOT survive a phone reboot — a meds
// reminder set the night before would silently never fire after a restart.
// Android wakes us at boot; we re-fetch the reminder list from the API and
// re-arm everything (ReminderScheduler.scheduleBootReschedule handles the
// retry-while-the-API-starts dance).
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            ReminderScheduler.scheduleBootReschedule(context)
        }
    }
}

// Fetches reminders and re-arms alarms; retries with backoff because the
// Termux API takes ~30–60s to come up after boot.
class BootRescheduleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val api = ApiClient(SettingsStore(applicationContext))
        ReminderScheduler.scheduleAll(applicationContext, api.listReminders())
        Result.success()
    } catch (e: Exception) {
        if (runAttemptCount < 5) Result.retry() else Result.success()
    }
}
