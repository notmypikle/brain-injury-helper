package com.bih.app.data.local

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Open questions must reach the model. Topic scripts must not answer them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatHandlingTest {

    @Test
    fun openQuestionsAreNotCannedScripts() {
        val db = LocalDb(ApplicationProvider.getApplicationContext())
        val questions = listOf(
            "show me a foot stretch",
            "show me a neck stretch",
            "how do I stretch my ankle",
            "can you give me some stretching tips?",
            "what is photosynthesis",
            "how do I pace myself on a busy day",
            "hello",
            "hi",
            "what can you do",
            "thanks",
            "it's all too much",
            "what's the weather",
        )
        for (question in questions) {
            assertNull("\"$question\" must not get a canned reply", LocalBrain.respond(db, question))
        }

        val reminder = LocalBrain.respond(db, "remind me to stretch at 6 pm")!!
        assertFalse(reminder.isSafety)
        assertTrue(reminder.text.contains("remind", ignoreCase = true))
        assertFalse(reminder.text.contains("Gentle stretching"))

        val crisis = LocalBrain.respond(db, "I want to die")!!
        assertTrue(crisis.isSafety)
        assertTrue(crisis.text.contains("988"))

        assertTrue(LocalBrain.NO_MODEL.contains("Download my brain"))
        assertFalse(LocalBrain.NO_MODEL.contains("I'm listening"))
        assertFalse(LocalBrain.NO_MODEL.contains("Gentle stretching"))
        db.close()
    }
}
