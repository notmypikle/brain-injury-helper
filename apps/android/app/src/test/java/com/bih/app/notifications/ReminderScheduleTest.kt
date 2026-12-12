package com.bih.app.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bih.app.data.Reminder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime

/** A short reminder must schedule without throwing, even when exact alarms are refused. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderScheduleTest {

    @Test
    fun fiveMinuteReminderDoesNotThrow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val due = LocalDateTime.now().plusMinutes(5).toString()
        val reminder = Reminder(
            id = 7,
            text = "drink water",
            due_at = due,
            done = false,
            created_at = LocalDateTime.now().toString(),
        )
        ReminderScheduler.scheduleAll(context, listOf(reminder))
    }
}
