package com.bih.app.autofill

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedAnswersTest {

    @Test
    fun groupsPersonalContactAndFormAnswersAndSkipsBlanks() {
        val items = SavedAnswers.collect(
            mapOf(
                "full_name" to "Mary",
                "phone" to "555-0100",
                "email" to "  ",
                "appeal_reason" to "The letter is wrong",
                "favorite_color" to "green",
                "password" to "should-not-show",
            ),
        )
        val byKey = items.associateBy { it.key }

        assertEquals(SavedAnswers.Group.PERSONAL, byKey.getValue("full_name").group)
        assertEquals("Full name", byKey.getValue("full_name").label)
        assertEquals(SavedAnswers.Group.CONTACT, byKey.getValue("phone").group)
        assertEquals("Phone number", byKey.getValue("phone").label)
        assertEquals(SavedAnswers.Group.FORM, byKey.getValue("appeal_reason").group)
        assertEquals(
            "Why you disagree with the decision",
            byKey.getValue("appeal_reason").label,
        )
        assertEquals("Favorite color", byKey.getValue("favorite_color").label)
        assertTrue("email" !in byKey)
        assertTrue("password" !in byKey)

        val titles = SavedAnswers.sections(items).map { it.title }
        assertEquals(
            listOf("Personal details", "Contact", "Form answers"),
            titles,
        )
    }

    @Test
    fun searchMatchesTheLabelOrTheSavedWords() {
        val items = SavedAnswers.collect(
            mapOf(
                "full_name" to "Mary",
                "phone" to "555-0100",
                "appeal_reason" to "The letter is wrong",
            ),
        )
        assertEquals(listOf("full_name"), SavedAnswers.filter(items, "full").map { it.key })
        assertEquals(listOf("appeal_reason"), SavedAnswers.filter(items, "LETTER").map { it.key })
        assertEquals(3, SavedAnswers.filter(items, "  ").size)
    }
}
