package com.bih.app.data.local

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Flexible times, timers, and "remind me about my routine" read-back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KidsFixesTest {

    private fun db() = LocalDb(ApplicationProvider.getApplicationContext())

    @Test
    fun spelledOutAndShortTimesSetThatDuration() {
        val phrases = listOf(
            "remind me to drink water in five minutes" to 5L,
            "remind me to drink water in 1 min" to 1L,
            "remind me to drink water in 45 minutes" to 45L,
            "remind me to drink water in ten minutes" to 10L,
            "remind me to drink water in half an hour" to 30L,
            "remind me to drink water in a minute" to 1L,
            "remind me to drink water in an hour" to 60L,
            "remind me to drink water in two hours" to 120L,
            "remind me to drink water in 2 hours" to 120L,
        )
        val database = db()
        for ((phrase, minutes) in phrases) {
            val before = LocalDateTime.now()
            val reply = LocalBrain.respond(database, phrase)!!
            assertTrue(reply.text, reply.text.contains("Done"))
            assertFalse(reply.text, reply.text.contains("When should I remind you"))
            val due = LocalDateTime.parse(database.listReminders().maxBy { it.id }.due_at)
            val delta = Duration.between(before, due).seconds
            val expected = minutes * 60
            assertTrue("$phrase was $delta seconds out", delta in (expected - 30)..(expected + 30))
        }
    }

    @Test
    fun clockTimesAndTomorrowAreAccepted() {
        val database = db()
        val afternoon = LocalBrain.respond(database, "remind me to take meds at 6:15 pm")!!
        assertTrue(afternoon.text, afternoon.text.contains("6:15 pm"))
        assertFalse(afternoon.text.contains("When should I remind you"))
        val morning = LocalBrain.respond(database, "remind me to wake up at 7am")!!
        assertTrue(morning.text, morning.text.contains("7:00 am"))
        val tomorrow = LocalBrain.respond(database, "remind me to call tomorrow at 9")!!
        assertTrue(tomorrow.text.contains("Done"))
        val due = LocalDateTime.parse(database.listReminders().maxBy { it.id }.due_at)
        assertEquals(LocalDate.now().plusDays(1), due.toLocalDate())
        assertEquals(9, due.hour)
        assertNotNull(LocalBrain.parseDue("in five minutes"))
        assertNotNull(LocalBrain.parseDue("in 1 min"))
        assertNotNull(LocalBrain.parseDue("tomorrow at 9"))
    }

    @Test
    fun timerPhrasesSetThatExactDuration() {
        val phrases = listOf(
            "set a timer for 5 minutes" to (5L * 60),
            "five minute timer" to (5L * 60),
            "start a 90 second timer" to 90L,
            "timer for 20 min" to (20L * 60),
        )
        val database = db()
        for ((phrase, seconds) in phrases) {
            val before = LocalDateTime.now()
            val reply = LocalBrain.respond(database, phrase)!!
            assertTrue(reply.text, reply.text.contains("Timer set"))
            assertFalse(reply.text, reply.text.contains("When should I remind you"))
            val saved = database.listReminders().maxBy { it.id }
            assertEquals("Timer", saved.text)
            val due = LocalDateTime.parse(saved.due_at)
            val delta = Duration.between(before, due).seconds
            assertTrue("$phrase was $delta seconds out", delta in (seconds - 5)..(seconds + 5))
        }
        val five = LocalBrain.respond(database, "set a timer for 5 minutes")!!
        assertTrue(five.text, five.text.contains("5 minutes"))
        val ninety = LocalBrain.respond(database, "start a 90 second timer")!!
        assertTrue(ninety.text, ninety.text.contains("90 seconds"))
        val twenty = LocalBrain.respond(database, "timer for 20 min")!!
        assertTrue(twenty.text, twenty.text.contains("20 minutes"))
    }

    @Test
    fun everydayReminderPhrasesStayOnThePhone() {
        val phrases = listOf(
            "set a 6 minute reminder to drink water",
            "set a five minute reminder for laundry",
            "set a reminder for 6 minutes to drink water",
            "set a reminder to drink water in 6 minutes",
            "add a 6 minute reminder to drink water",
            "create a reminder to drink water in 6 minutes",
            "make a reminder to drink water in 6 minutes",
            "schedule a reminder for 6 minutes to drink water",
            "6 minute reminder to drink water",
            "remind me in 6 minutes to drink water",
        )
        val database = db()
        for (phrase in phrases) {
            val before = LocalDateTime.now()
            val reply = LocalBrain.respond(database, phrase)!!
            assertTrue(reply.text, reply.text.contains("Done"))
            assertTrue(reply.text, reply.text.contains("drink water") || reply.text.contains("laundry"))
            assertFalse(reply.text, reply.text.contains("Clock app"))
            assertFalse(reply.text, reply.text.contains("When should I remind you"))
            val saved = database.listReminders().maxBy { it.id }
            assertFalse(saved.text, saved.text.contains("reminder"))
            val due = LocalDateTime.parse(saved.due_at)
            val delta = Duration.between(before, due).seconds
            val expected = if (phrase.contains("five")) 5L * 60 else 6L * 60
            assertTrue("$phrase was $delta seconds out", delta in (expected - 15)..(expected + 15))
        }
        val bare = listOf(
            "set an alarm for 6 minutes",
            "set a 6 minute alarm",
            "6 minute timer",
            "timer 6 minutes",
        )
        for (phrase in bare) {
            val reply = LocalBrain.respond(database, phrase)!!
            assertTrue(reply.text, reply.text.contains("Timer set for 6 minutes"))
            assertFalse(reply.text, reply.text.contains("Clock app"))
        }
        val wake = LocalBrain.respond(database, "wake me up in 6 minutes")!!
        assertTrue(wake.text, wake.text.contains("wake me up"))
        val ping = LocalBrain.respond(database, "ping me in 6 minutes")!!
        assertTrue(ping.text, ping.text.contains("ping me"))
        val alert = LocalBrain.respond(database, "alert me in 6 minutes")!!
        assertTrue(alert.text, alert.text.contains("alert me"))
        val needsTime = LocalBrain.respond(database, "create a reminder to drink water")!!
        assertTrue(needsTime.text, needsTime.text.contains("When should I remind you"))
        assertFalse(needsTime.text.contains("Clock app"))
    }

    @Test
    fun pleaseIsNotSavedAndCancelReallyRemovesTheReminder() {
        val database = db()
        val polite = LocalBrain.respond(database, "set a 6 minute reminder please")!!
        assertFalse(polite.text, polite.text.contains("please"))
        assertFalse(polite.text, polite.text.contains("to please"))
        assertTrue(polite.text, polite.text.contains("6-minute reminder set"))
        val saved = database.listReminders().maxBy { it.id }
        assertEquals("6 minute reminder", saved.text)
        val delta = Duration.between(LocalDateTime.now(), LocalDateTime.parse(saved.due_at)).seconds
        assertTrue("$delta", delta in (5 * 60)..(7 * 60))

        val cancel = LocalBrain.respond(database, "cancel that reminder")!!
        assertTrue(cancel.text, cancel.text.contains("Canceled"))
        assertTrue(cancel.text, cancel.text.contains("6 minute reminder"))
        assertTrue(database.listReminders().none { it.id == saved.id })

        val again = LocalBrain.respond(database, "set a 6 minute reminder please")!!
        assertTrue(again.text.contains("6-minute reminder set"))
        val old = database.listReminders().maxBy { it.id }
        val started = LocalDateTime.now()
        val both = LocalBrain.respond(
            database,
            "cancel that reminder and set a reminder to drink water im 5 minutes",
        )!!
        assertTrue(both.text, both.text.contains("Canceled"))
        assertTrue(both.text, both.text.contains("drink water"))
        assertFalse(both.text, both.text.contains("please"))
        assertTrue(database.listReminders().none { it.id == old.id })
        val water = database.listReminders().maxBy { it.id }
        assertEquals("drink water", water.text)
        val waterIn = Duration.between(started, LocalDateTime.parse(water.due_at)).seconds
        assertTrue("$waterIn", waterIn in (4 * 60)..(6 * 60))

        val typo = LocalBrain.respond(database, "remind me to stretch im 10 mins")!!
        assertTrue(typo.text, typo.text.contains("stretch"))
        assertFalse(typo.text.contains("When should I remind you"))
    }

    @Test
    fun askingAboutARoutineDoesNotCreateAReminder() {
        val database = db()
        val asked = LocalBrain.respond(database, "can you remind me about my routine?")!!
        assertFalse(asked.text, asked.text.contains("When should I remind you"))
        assertTrue(asked.text, asked.text.contains("routine", ignoreCase = true))
        val what = LocalBrain.respond(database, "what is my routine")!!
        assertTrue(what.text.contains("routine", ignoreCase = true))
        assertFalse(what.text.contains("When should I remind you"))
        val which = LocalBrain.respond(database, "remind me what my routines are")!!
        assertFalse(which.text.contains("When should I remind you"))
        val saved = LocalBrain.respond(database, "remind me what I saved")!!
        assertFalse(saved.text, saved.text.contains("When should I remind you"))
        assertTrue(saved.text.contains("note", ignoreCase = true) || saved.text.contains("saved"))
        val dentist = LocalBrain.respond(database, "remind me about the dentist at 9 am")!!
        assertTrue(dentist.text, dentist.text.contains("Done"))
        assertTrue(dentist.text.contains("dentist"))
    }

    @Test
    fun everyGuideListsTheQuestionsItWillAsk() {
        for (guide in LocalPaperwork.checklists()) {
            assertTrue(guide.title, guide.asks.isNotEmpty())
        }
    }
}
