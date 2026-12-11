package com.bih.app.data.local

import androidx.test.core.app.ApplicationProvider
import com.bih.app.data.ghost.SearchIntent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A question that merely contains a command word goes to the model.
 *  A clear command still runs the action. Crisis still wins. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IntentGateTest {

    @Test
    fun realQuestionsAreNotCommands() {
        val db = LocalDb(ApplicationProvider.getApplicationContext())
        val questions = listOf(
            "can you give me a few tips on what to do for a leg cramp",
            "tips on what to do",
            "I need to do laundry, any tips?",
            "what to do for a headache after reading",
            "what helps with a leg cramp today",
            "what should I do today if my head hurts",
            "how was my day",
            "what's on your mind",
            "what time is a good time to stretch",
            "when is the best time to ice a cramp",
            "when is the pain usually worse",
            "is it time for a walk",
            "I lost my notes about the cramp, any tips?",
            "take note of the swelling, what helps?",
            "I want a bedtime routine, any tips?",
            "tips for a stretching routine",
            "do I need to remember to take my pills?",
            "remind me why my leg cramps",
            "what can you do",
            "how do I pace myself on a busy day",
            "hello",
            "hey",
            "I googled leg cramps yesterday, what else helps?",
            "I need to look up what to do for a cramp",
        )
        for (question in questions) {
            val got = LocalBrain.respond(db, question)
            assertNull(
                "\"$question\" should reach the model, got: ${got?.text}",
                got,
            )
        }
        db.close()
    }

    @Test
    fun clearCommandsStillRun() {
        val db = LocalDb(ApplicationProvider.getApplicationContext())
        val due = LocalBrain.respond(db, "what's due")!!
        assertTrue(due.text.contains("Nothing due"))
        assertTrue(LocalBrain.respond(db, "what's on today?")!!.text.contains("Nothing due"))
        assertTrue(LocalBrain.respond(db, "what do I have today")!!.text.contains("Nothing due"))
        assertTrue(LocalBrain.respond(db, "show my reminders")!!.text.contains("Nothing due"))
        assertTrue(LocalBrain.respond(db, "what do I need to do")!!.text.contains("Nothing due"))
        assertTrue(LocalBrain.respond(db, "my day")!!.text.contains("Nothing due"))

        val asked = LocalBrain.respond(db, "remind me to call the doctor")!!
        assertTrue(asked.text.contains("When should I remind you"))
        val saved = LocalBrain.respond(db, "remind me to stretch at 6 pm")!!
        assertTrue(saved.text.contains("remind", ignoreCase = true))
        assertTrue(LocalBrain.respond(db, "please remember to drink water in 1 hour")!!.text.contains("Done"))

        assertTrue(LocalBrain.respond(db, "what time is it")!!.text.contains("right now"))
        assertTrue(LocalBrain.respond(db, "what's the time")!!.text.contains("right now"))
        assertNull(LocalBrain.respond(db, "what time is it usually when a cramp starts"))
        assertTrue(LocalBrain.respond(db, "what's the date")!!.text.contains("Today is"))
        assertTrue(LocalBrain.respond(db, "what's today")!!.text.contains("Today is"))
        assertTrue(LocalBrain.respond(db, "what day is it")!!.text.contains("Today is"))
        assertNull(LocalBrain.respond(db, "what's today good for a headache"))

        LocalBrain.respond(db, "remind me about the dentist at 9 am")
        assertTrue(LocalBrain.respond(db, "when is my dentist?")!!.text.contains("9:00 am"))
        assertNull(LocalBrain.respond(db, "when is the best time to stretch"))

        assertTrue(LocalBrain.respond(db, "remember that parking is level 2")!!.text.contains("Saved"))
        assertTrue(LocalBrain.respond(db, "read my notes")!!.text.contains("parking is level 2"))
        assertTrue(LocalBrain.respond(db, "my notes")!!.text.contains("parking is level 2"))
        assertTrue(
            LocalBrain.respond(db, "what's in my legal folder")!!.text.contains("folder", ignoreCase = true),
        )

        assertTrue(LocalBrain.respond(db, "morning routine")!!.text.contains("routine", ignoreCase = true))
        assertTrue(LocalBrain.respond(db, "my routines")!!.text.contains("routine", ignoreCase = true))
        assertNull(LocalBrain.respond(db, "tips for a morning routine"))

        val crisis = LocalBrain.respond(db, "I want to die, what to do")!!
        assertTrue(crisis.isSafety)
        assertTrue(crisis.text.contains("988"))
        db.close()
    }

    @Test
    fun searchStartsOnlyOnAClearCommand() {
        assertTrue(SearchIntent.isSearch("search for leg cramp tips"))
        assertTrue(SearchIntent.isSearch("please look up a gentle stretch"))
        assertTrue(SearchIntent.isSearch("google leg cramp tips"))
        assertEqualsQuery("leg cramp tips", SearchIntent.query("search for leg cramp tips"))
        assertFalse(SearchIntent.isSearch("I need to look up what to do for a cramp"))
        assertFalse(SearchIntent.isSearch("I googled leg cramps yesterday"))
        assertFalse(SearchIntent.isSearch("can you give me a few tips on what to do for a leg cramp"))
    }

    private fun assertEqualsQuery(expected: String, actual: String) {
        org.junit.Assert.assertEquals(expected, actual)
    }
}
