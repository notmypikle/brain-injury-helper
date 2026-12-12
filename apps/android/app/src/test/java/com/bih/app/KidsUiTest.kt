package com.bih.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Checklist boxes, form answers, and one-line bottom tabs. */
@RunWith(androidx.test.ext.junit.runners.AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp")
class KidsUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomLabelsStayOnOneLine() {
        val labels = listOf("Chat", "Today", "Notes", "Routines", "Forms", "Settings")
        for (label in labels) {
            val node = compose.onNode(hasText(label) and isSelectable()).fetchSemanticsNode()
            val results = mutableListOf<TextLayoutResult>()
            val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)
            assertTrue("$label has no text layout", action != null)
            action!!.action!!.invoke(results)
            val lines = results.sumOf { it.lineCount }
            assertEquals("$label wrapped onto $lines lines", 1, lines)
            assertTrue(
                "$label was not given the full tab",
                results.all { it.layoutInput.constraints.maxWidth >= node.size.width - 2 },
            )
        }
    }

    private fun reveal(text: String) {
        compose.waitUntil(timeoutMillis = 8_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun housingChecklistTogglesAndKeepsAnswers() {
        compose.onNode(hasText("Forms") and isSelectable()).performClick()
        reveal("Housing / rent assistance")
        compose.onNodeWithText("Housing / rent assistance").performClick()
        reveal("Answers this form will ask for")
        compose.onNodeWithText("Answers this form will ask for").assertExists()
        reveal("Lease or rental agreement")
        compose.onNodeWithText("Lease or rental agreement").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onNodeWithText("Lease or rental agreement")
                .fetchSemanticsNode()
                .config
                .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)
                ?.any { it.endsWith(", checked") } == true
        }
        reveal("Monthly rent")
        compose.onNodeWithText("Monthly rent").performTextInput("1200")
        reveal("Back")
        compose.onNodeWithText("Back").performClick()
        reveal("Housing / rent assistance")
        compose.onNodeWithText("Housing / rent assistance").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onNodeWithText("Lease or rental agreement")
                .fetchSemanticsNode()
                .config
                .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)
                ?.any { it.endsWith(", checked") } == true
        }
        reveal("1200")
        compose.onNodeWithText("1200").assertExists()
    }
}
