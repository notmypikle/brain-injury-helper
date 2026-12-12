package com.bih.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Narrow phone: "Routines" and "Settings" must be fully visible. */
@RunWith(androidx.test.ext.junit.runners.AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class NavLabelFitTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun routinesAndSettingsAreNotClipped() {
        for (label in listOf("Routines", "Settings")) {
            val node = compose.onNode(hasText(label) and isSelectable()).fetchSemanticsNode()
            val results = mutableListOf<TextLayoutResult>()
            val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)
            assertTrue(action != null)
            action!!.action!!.invoke(results)
            assertEquals(1, results.sumOf { it.lineCount })
            // The label is given the whole tab, so the last letter is not
            // squeezed out by the bar's inner padding.
            assertTrue(
                "$label was not given the full tab",
                results.all { it.layoutInput.constraints.maxWidth >= node.size.width - 2 },
            )
        }
    }
}
