package com.bih.app.data.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The exact prompt string each brain is given. No notes or reminders are added. */
class ChatPromptTest {

    @Test
    fun qwenHiIsChatMlWithASystemTurnAndThinkingClosed() {
        val turns = LocalLlm.turnsForModel(
            listOf("assistant" to "Hi, I'm here. Type below, or tap the mic."),
        )
        val prompt = ChatPrompt.render("qwen3-4b", LocalLlm.PERSONA, turns, "hi")
        assertEquals(
            "<|im_start|>system\n" + LocalLlm.PERSONA + "<|im_end|>\n" +
                "<|im_start|>user\nhi<|im_end|>\n" +
                "<|im_start|>assistant\n" +
                "<think>\n\n</think>\n\n",
            prompt,
        )
        assertTrue(prompt.contains("You may say hello."))
        assertTrue(prompt.contains("Do not invent a task."))
        assertFalse(prompt.contains("No greeting"))
        assertFalse(prompt.contains("Hi, I'm here"))
        assertFalse(prompt.contains("Gentle stretching"))
        assertFalse(prompt.contains("remind me to"))
    }

    @Test
    fun qwenQuestionKeepsTheQuestionAndDoesNotAddSavedNotes() {
        val prompt = ChatPrompt.render(
            "qwen3-4b",
            LocalLlm.PERSONA,
            listOf(
                "user" to "What helps with a headache after reading?",
                "assistant" to "Rest your eyes for a minute.",
            ),
            "What about the neck?",
        )
        assertEquals(
            "<|im_start|>system\n" + LocalLlm.PERSONA + "<|im_end|>\n" +
                "<|im_start|>user\nWhat helps with a headache after reading?<|im_end|>\n" +
                "<|im_start|>assistant\nRest your eyes for a minute.<|im_end|>\n" +
                "<|im_start|>user\nWhat about the neck?<|im_end|>\n" +
                "<|im_start|>assistant\n" +
                "<think>\n\n</think>\n\n",
            prompt,
        )
        assertFalse(prompt.contains("folder:"))
        assertTrue(ChatPrompt.templateFor("qwen3-4b")!!.contains("<|im_start|>system"))
        assertTrue(ChatPrompt.templateFor("qwen3-4b")!!.contains("<think>\\n\\n</think>"))
        assertTrue(ChatPrompt.templateFor("qwen3-4b")!!.contains("default(false)"))
    }

    @Test
    fun lfmUsesChatMlWithoutTheQwenThinkClose() {
        val prompt = ChatPrompt.render("lfm3-1.7b", LocalLlm.PERSONA, emptyList(), "hi")
        assertEquals(
            "<|im_start|>system\n" + LocalLlm.PERSONA + "<|im_end|>\n" +
                "<|im_start|>user\nhi<|im_end|>\n" +
                "<|im_start|>assistant\n",
            prompt,
        )
        assertFalse(prompt.contains("<think>"))
        assertNull(ChatPrompt.templateFor("lfm3-1.7b"))
    }

    @Test
    fun gemmaUsesItsOwnTurnMarkers() {
        val prompt = ChatPrompt.render("gemma3-1b", LocalLlm.PERSONA, emptyList(), "hi")
        assertEquals(
            "<start_of_turn>system\n" + LocalLlm.PERSONA + "<end_of_turn>\n" +
                "<start_of_turn>user\nhi<end_of_turn>\n" +
                "<start_of_turn>model\n",
            prompt,
        )
        assertFalse(prompt.contains("<|im_start|>"))
        assertNull(ChatPrompt.templateFor("gemma3-2b"))
        val qwen = LocalLlm.MODELS.first { it.id == "qwen3-4b" }
        assertEquals(0.7, qwen.temperature, 0.0001)
        assertEquals(0.9, qwen.topP, 0.0001)
        assertEquals(20, qwen.topK)
        assertTrue(qwen.disableThinking)
    }
}
