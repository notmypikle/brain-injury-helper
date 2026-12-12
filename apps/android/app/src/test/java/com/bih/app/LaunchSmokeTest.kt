package com.bih.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** CI used to compile the app and never launch it (v0.5.1 died on open,
 *  v0.5.2 died in chat). This starts the real main activity and sends a
 *  reminder, which the app saves without a network or a model. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LaunchSmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun freshVoicePrefs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("bih_settings", Context.MODE_PRIVATE)
            .edit()
            .remove("read_replies_aloud")
            .remove("keep_screen_on_talk")
            .commit()
    }

    @Test
    fun mainActivityOpensChat() {
        compose.onNodeWithText("Ask B.I.H.").assertIsDisplayed()
        compose.onNodeWithText("Too much").assertIsDisplayed()
        compose.onNodeWithContentDescription("More options").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dictate into the box. Long press to start Talk.")
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Send").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithText("Too much? Tap here").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Talk").fetchSemanticsNodes().size)
        compose.onNodeWithText("Hi, I'm here.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Hold the mic to start Talk.").assertIsDisplayed()

        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Clear chat").assertIsDisplayed()
        compose.onNodeWithText("Read replies aloud: off").assertIsDisplayed()
        compose.onNodeWithText("Talk").assertIsDisplayed()
        compose.onNodeWithText("Show the last prompt: off").assertIsDisplayed()
        compose.onNodeWithText("Clear chat").performClick()
        compose.onNodeWithText("Clear chat?").assertIsDisplayed()
        compose.onNodeWithText("Keep").performClick()
    }

    @Test
    fun chatAnswersALocalQuestion() {
        compose.onNode(hasSetTextAction()).performTextInput("remind me to drink water at 6 pm")
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("I'll remind you", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("I'll remind you", substring = true).assertIsDisplayed()
    }
}
