package com.bih.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.bih.app.data.Reminder
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

// Schedules a local notification for each upcoming reminder.
// All work happens on the device — reminders never leave the phone.
object ReminderScheduler {

    // Channel settings are locked once created — v0.1.17 migrates to a new
    // channel so reminder text is HIDDEN on the lock screen (security review
    // 2026-11-30: medical reminders like "take my seizure meds" were readable
    // by anyone holding the locked phone). Old channels are removed below.
    const val CHANNEL_ID = "reminders-private"
    private val OLD_CHANNEL_IDS = listOf("reminders-alarm", "reminders")
    private const val WORK_PREFIX = "reminder-"
    private const val PREF_SCHEDULED_IDS = "scheduled_reminder_ids"

    // Re-arm reminders after a phone reboot (exact alarms don't survive).
    // WorkManager retries with backoff because the API itself takes
    // ~30–60s to auto-start in Termux after boot.
    fun scheduleBootReschedule(context: Context) {
        val work = OneTimeWorkRequestBuilder<BootRescheduleWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "reminder-boot-reschedule", ExistingWorkPolicy.REPLACE, work,
        )
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        OLD_CHANNEL_IDS.forEach { manager?.deleteNotificationChannel(it) }
        val channel = NotificationChannel(
            CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Due reminders from B.I.H."
            // Ring even when notification volume is down: alarm audio +
            // vibration, so a reminder can actually wake/remind.
            setSound(
                android.media.RingtoneManager.getDefaultUri(
                    android.media.RingtoneManager.TYPE_ALARM,
                ),
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                    .build(),
            )
            enableVibration(true)
            // Show only the redacted public version on the lock screen.
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }
        manager?.createNotificationChannel(channel)
    }

    // One builder for both reminder paths (exact alarm + WorkManager) so the
    // privacy behaviour can't drift between them. The full text shows only
    // on the UNLOCKED phone; the lock screen gets the redacted version.
    fun reminderNotification(context: Context, text: String): android.app.Notification {
        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Reminder")
            .setContentText("Open B.I.H. to view")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Reminder")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .build()
    }

    // Exact alarms need a user grant on Android 12+ (SCHEDULE_EXACT_ALARM).
    // Below 31 it's automatic with the permission declared.
    fun exactAlarmsAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 ||
            (context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true)

    // Re-schedule everything from the current reminder list. Done/past
    // reminders get no notification. When exact alarms are allowed we use
    // AlarmManager (fires on time even in Doze — user worry 2026-11-11:
    // "not sure an alarm will actually go off"); otherwise WorkManager is
    // the fallback and the Today screen nudges the user to allow exact.
    fun scheduleAll(context: Context, reminders: List<Reminder>) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull()
        val am = context.getSystemService(AlarmManager::class.java)
        val exact = exactAlarmsAllowed(context)
        // Bug fix 2026-11-30: a reminder deleted elsewhere (Notes tab,
        // API, data wipe) used to keep its alarm and STILL fire. Cancel
        // anything we scheduled before that is no longer upcoming.
        val prefs = context.getSharedPreferences("bih_settings", Context.MODE_PRIVATE)
        val upcoming = reminders.filter { !it.done }.map { it.id }.toSet()
        val previous = prefs.getStringSet(PREF_SCHEDULED_IDS, emptySet())
            ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        (previous - upcoming).forEach { cancel(context, it) }
        prefs.edit()
            .putStringSet(PREF_SCHEDULED_IDS, upcoming.map { it.toString() }.toSet())
            .apply()
        reminders.filter { !it.done }.forEach { reminder ->
            val dueMs = dueAtMillis(reminder.due_at) ?: return@forEach
            if (dueMs <= System.currentTimeMillis()) return@forEach
            val delay = (dueMs - System.currentTimeMillis()).coerceAtLeast(1_000L)
            val pending = alarmIntent(context, reminder)
            // Exact alarms throw SecurityException when the phone has not
            // granted them. A 5 minute timer must still be set, not crash.
            val exactOk = exact && am != null && runCatching {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueMs, pending)
            }.isSuccess
            val inexactOk = !exactOk && am != null && runCatching {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueMs, pending)
            }.isSuccess
            if (exactOk || inexactOk) {
                wm?.cancelUniqueWork(WORK_PREFIX + reminder.id)
            } else if (wm != null) {
                val work = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(
                        Data.Builder()
                            .putInt(ReminderWorker.KEY_ID, reminder.id)
                            .putString(ReminderWorker.KEY_TEXT, reminder.text)
                            .build(),
                    )
                    .build()
                runCatching {
                    wm.enqueueUniqueWork(
                        WORK_PREFIX + reminder.id,
                        ExistingWorkPolicy.REPLACE,
                        work,
                    )
                }
            }
        }
    }

    fun cancel(context: Context, reminderId: Int) {
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_PREFIX + reminderId)
        }
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, reminderId,
            Intent(context, ReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am?.cancel(pi)
    }

    private fun alarmIntent(context: Context, reminder: Reminder): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            reminder.id,
            Intent(context, ReminderAlarmReceiver::class.java)
                .putExtra(ReminderWorker.KEY_ID, reminder.id)
                .putExtra(ReminderWorker.KEY_TEXT, reminder.text),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    // due_at is ISO 8601; with offset if present, otherwise local time (risk P2).
    fun dueAtMillis(dueAt: String): Long? = try {
        OffsetDateTime.parse(dueAt).toInstant().toEpochMilli()
    } catch (e: Exception) {
        try {
            LocalDateTime.parse(dueAt).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (e2: Exception) {
            null
        }
    }
}
