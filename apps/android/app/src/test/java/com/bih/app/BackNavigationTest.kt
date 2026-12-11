package com.bih.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Back follows the screens the person actually opened. It does not jump to Chat. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BackNavigationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun backFromALaterTabReturnsToThePreviousTab() {
        compose.onNode(hasText("Today") and isSelectable()).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Next reminder").assertExists()

        compose.onNode(hasText("Settings") and isSelectable()).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("API address").assertExists()

        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        compose.onNodeWithText("Next reminder").assertExists()
        assertEquals(0, compose.onAllNodesWithText("API address").fetchSemanticsNodes().size)

        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        compose.onNodeWithText("Hold the mic to start Talk.").assertExists()
        assertEquals(0, compose.onAllNodesWithText("Next reminder").fetchSemanticsNodes().size)
    }

    @Test
    fun signatureBackReturnsToPaperwork() {
        compose.onNode(hasText("Forms") and isSelectable()).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("My signature").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Draw your signature", substring = true).assertExists()

        compose.onNodeWithText("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Paperwork").assertExists()
        assertEquals(0, compose.onAllNodesWithText("Draw your signature", substring = true).fetchSemanticsNodes().size)

        compose.onNodeWithText("My signature").performClick()
        compose.waitForIdle()
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        compose.onNodeWithText("Paperwork").assertExists()
    }

    @Test
    fun backClosesTheRoutineFormBeforeLeavingTheScreen() {
        compose.onNode(hasText("Routines") and isSelectable()).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Add").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Routine name").assertExists()

        compose.activity.onBackPressedDispatcher.onBackPressed()
        // Do not call waitForIdle() here. A text cursor or a layout pass
        // that is still finishing makes Espresso wait until its 60 second
        // limit. Poll for the form to close instead.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Routine name").fetchSemanticsNodes().isEmpty()
        }
        org.junit.Assert.assertTrue(compose.onAllNodesWithText("Routines").fetchSemanticsNodes().isNotEmpty())
    }
}
