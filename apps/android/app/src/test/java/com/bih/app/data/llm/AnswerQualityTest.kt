package com.bih.app.data.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The prompt and the history sent to the model must not teach filler. */
class AnswerQualityTest {

    @Test
    fun promptAllowsAGreetingAndLimitsTheSafetyLine() {
        val prompt = LocalLlm.PERSONA
        assertTrue(prompt.contains("You may say hello."))
        assertTrue(prompt.contains("You can set reminders and timers"))
        assertTrue(prompt.contains("Never tell them to use the Clock app"))
        assertTrue(prompt.contains("Do not invent a task."))
        assertTrue(prompt.contains("Give only the steps that fit."))
        assertTrue(prompt.contains("severe, sudden, or dangerous"))
        assertFalse(prompt.contains("No greeting"))
        assertFalse(prompt.contains("Start with what to do"))
        assertFalse(prompt.contains("You may mention"))
        assertFalse(prompt.contains("suggest talking to a professional"))
        assertFalse(prompt.contains("💙"))
    }

    @Test
    fun greetingIsNotSentBackToTheModel() {
        val turns = LocalLlm.turnsForModel(
            listOf(
                "assistant" to "Hi, I'm here. 😊 Whatever's on your mind — we'll take it one step at a time.",
                "user" to "What helps with a headache after reading?",
                "assistant" to "Rest your eyes for a few minutes.",
            ),
        )
        assertEquals(2, turns.size)
        assertEquals("user", turns[0].first)
        assertTrue(turns[0].second.contains("headache"))
        assertFalse(turns.any { it.second.startsWith("Hi, I'm here") })
    }

    @Test
    fun tidyKeepsTheStepsAndDropsTheClosingFiller() {
        val raw = "Reading can tire your eyes. Rest them. Look at something far away. " +
            "You don't have to do anything wrong. Headache after reading is common. " +
            "💙 Let me know what's on your mind.<|im_end|>"
        val answer = LocalLlm.tidyAnswer(raw)
        assertTrue(answer.contains("Rest them"))
        assertTrue(answer.contains("far away"))
        assertTrue(answer.contains("Headache after reading is common"))
        assertFalse(answer.contains("on your mind"))
        assertFalse(answer.contains("anything wrong"))
        assertFalse(answer.contains("💙"))
        assertFalse(answer.contains("im_end"))
    }

    @Test
    fun aClockAppRefusalIsReplaced() {
        val answer = LocalLlm.tidyAnswer(
            "I can't set reminders directly. Try using the Clock app or a reminder app on your phone.",
        )
        assertFalse(answer.contains("Clock app"))
        assertFalse(answer.contains("reminder app"))
        assertTrue(answer.contains("this phone"))
    }
}
