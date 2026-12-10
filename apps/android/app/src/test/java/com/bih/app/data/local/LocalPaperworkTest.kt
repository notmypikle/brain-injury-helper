package com.bih.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPaperworkTest {

    @Test
    fun legalLettersSayTheyAreNotAdvice() {
        val legal = LocalPaperwork.templates().filter { it.id.endsWith("-letter") }
        assertTrue(legal.size >= 4)
        legal.forEach { form ->
            assertTrue(
                "${form.id} must say it is not legal advice",
                form.description.lowercase().contains("not legal advice"),
            )
        }
    }

    @Test
    fun appealLetterFillsFromProfileAndKeepsAnExplicitBlank() {
        val profile = mapOf("full_name" to "Sam Lee", "address" to "1 High St", "phone" to "555")
        val (content, missing) = LocalPaperwork.render(
            "benefits-appeal-letter",
            profile,
            mapOf("what_disagree" to "They refused my claim", "phone" to "  "),
        )!!
        assertTrue(content.startsWith("Sam Lee\n1 High St"))
        assertTrue(content.contains("They refused my claim"))
        assertTrue(missing.contains("reference"))
        // An explicit blank must not resurrect the saved phone number.
        assertTrue(content.contains(LocalPaperwork.BLANK))
        assertTrue(!content.contains("555"))
    }

    @Test
    fun checklistsAreOnThePhone() {
        assertTrue(LocalPaperwork.checklists().any { it.id == "benefits-application" })
    }
}
