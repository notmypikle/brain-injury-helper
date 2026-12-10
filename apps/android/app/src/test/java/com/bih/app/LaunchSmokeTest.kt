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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** CI used to compile the app and never launch it (v0.5.1 died on open,
 *  v0.5.2 died in chat). This starts the real main activity and sends a
 *  message that the on-device brain answers without a network or a model. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LaunchSmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityOpensChat() {
        compose.onNodeWithText("Too much? Tap here", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Hi, I'm here.", substring = true).assertIsDisplayed()
    }

    @Test
    fun chatAnswersALocalQuestion() {
        compose.onNode(hasSetTextAction()).performTextInput("stretching tips")
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Gentle stretching", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Gentle stretching", substring = true).assertIsDisplayed()
    }
}
