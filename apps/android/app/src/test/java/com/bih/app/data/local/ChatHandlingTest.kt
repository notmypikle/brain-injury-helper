package com.bih.app.data.local

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Open questions must not all collapse to one canned line. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatHandlingTest {

    @Test
    fun distinctQuestionsGetDistinctHandling() {
        val db = LocalDb(ApplicationProvider.getApplicationContext())
        val foot = LocalBrain.respond(db, "show me a foot stretch")!!.text
        val ankle = LocalBrain.respond(db, "how do I stretch my ankle")!!.text
        val neck = LocalBrain.respond(db, "show me a neck stretch")!!.text
        val general = LocalBrain.respond(db, "can you give me some stretching tips?")!!.text
        val open = LocalBrain.respond(db, "what is photosynthesis")
        val reminder = LocalBrain.respond(db, "remind me to stretch at 6 pm")!!.text
        // With the brain file present, the canned full-body script must not
        // answer a specific stretch — that question is for the model.
        val footWithModel = LocalBrain.respond(db, "show me a foot stretch", modelReady = true)

        assertNotEquals(foot, neck)
        assertNotEquals(foot, ankle)
        assertNotEquals(foot, general)
        assertNotEquals(foot, reminder)
        assertTrue(foot.contains("foot", ignoreCase = true))
        assertFalse(foot.startsWith("Gentle stretching can really help"))
        assertTrue(neck.contains("neck", ignoreCase = true))
        assertTrue(ankle.contains("ankle", ignoreCase = true))
        assertTrue(general.startsWith("Gentle stretching can really help"))
        assertNull(open)
        assertNull(footWithModel)
        assertTrue(LocalBrain.NO_MODEL.contains("Download my brain"))
        assertFalse(LocalBrain.NO_MODEL.contains("I'm listening"))
        assertNotEquals(foot, LocalBrain.NO_MODEL)
        db.close()
    }
}
