package com.bih.app.data.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A phone with room gets Qwen3. A tight phone stays on the smaller brain. */
class ModelChoiceTest {

    private val qwen = LocalLlm.MODELS.first { it.id == "qwen3-4b" }
    private val small = LocalLlm.MODELS.first { it.id == "lfm3-1.7b" }
    private val both = listOf(qwen, small)

    @Test
    fun flagshipFreeMemorySuggestsTheSmarterBrain() {
        val sixGb = 6L * 1024 * 1024 * 1024
        assertEquals("qwen3-4b", LocalLlm.suggestedModel(sixGb, lowMemory = false).id)
        assertEquals("qwen3-4b", LocalLlm.prefer(both, sixGb, lowMemory = false)!!.id)
    }

    @Test
    fun tightMemorySuggestsTheSmallerBrain() {
        val oneAndAHalfGb = 1500L * 1024 * 1024
        assertEquals("lfm3-1.7b", LocalLlm.suggestedModel(oneAndAHalfGb, lowMemory = false).id)
        assertEquals("lfm3-1.7b", LocalLlm.prefer(both, oneAndAHalfGb, lowMemory = false)!!.id)
    }

    @Test
    fun lowMemoryFlagDoesNotStartTheSmarterBrain() {
        val sixGb = 6L * 1024 * 1024 * 1024
        assertEquals("lfm3-1.7b", LocalLlm.suggestedModel(sixGb, lowMemory = true).id)
        assertNull(LocalLlm.prefer(both, sixGb, lowMemory = true))
    }
}