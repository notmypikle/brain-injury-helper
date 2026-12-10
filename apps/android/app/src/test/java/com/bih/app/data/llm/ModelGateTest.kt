package com.bih.app.data.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModelGateTest {

    @Test
    fun tinyOrBadMagicFileIsDamagedAndDeleted() {
        val file = File.createTempFile("bih-model", ".litertlm")
        file.writeBytes("not-a-model".toByteArray())
        try {
            assertEquals(ModelGate.FileVerdict.DAMAGED, ModelGate.inspect(file, minBytes = 8))
            assertTrue(ModelGate.shouldDelete(ModelGate.FileVerdict.DAMAGED))
            assertTrue(ModelGate.message(ModelGate.FileVerdict.DAMAGED)!!.contains("simple brain"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun majorVersionOneIsAccepted() {
        val file = tempHeader(major = 1, minBytes = 32)
        try {
            assertEquals(ModelGate.FileVerdict.OK, ModelGate.inspect(file, minBytes = 32))
            assertNull(ModelGate.message(ModelGate.FileVerdict.OK))
        } finally {
            file.delete()
        }
    }

    @Test
    fun newerMajorIsKeptButNotLoaded() {
        val file = tempHeader(major = 9, minBytes = 32)
        try {
            assertEquals(ModelGate.FileVerdict.WRONG_FORMAT, ModelGate.inspect(file, minBytes = 32))
            assertFalse(ModelGate.shouldDelete(ModelGate.FileVerdict.WRONG_FORMAT))
            val message = ModelGate.message(ModelGate.FileVerdict.WRONG_FORMAT)!!
            assertTrue(message.contains("won't open"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun deviceAndMemoryGates() {
        assertNull(ModelGate.rejectDevice(listOf("arm64-v8a")))
        assertNull(ModelGate.rejectDevice(listOf("x86_64")))
        assertTrue(ModelGate.rejectDevice(listOf("armeabi-v7a"))!!.contains("64-bit"))
        assertNull(ModelGate.rejectMemory(availBytes = 2L * 1024 * 1024 * 1024, lowMemory = false))
        assertTrue(
            ModelGate.rejectMemory(availBytes = 200L * 1024 * 1024, lowMemory = false)!!
                .contains("free memory"),
        )
        assertTrue(ModelGate.rejectMemory(availBytes = Long.MAX_VALUE, lowMemory = true)!!.contains("free memory"))
    }

    @Test
    fun thinkingTraceIsStripped() {
        val raw = "<think>long reasoning the person should not have to read</think>Take a short break."
        assertEquals("Take a short break.", ModelGate.stripThinking(raw))
        assertEquals("Paris.", ModelGate.stripThinking("reasoning first</think>Paris."))
    }

    private fun tempHeader(major: Int, minBytes: Int): File {
        val bytes = ByteArray(minBytes)
        "LITERTLM".toByteArray(Charsets.US_ASCII).copyInto(bytes)
        bytes[8] = (major and 0xff).toByte()
        bytes[9] = ((major shr 8) and 0xff).toByte()
        bytes[10] = ((major shr 16) and 0xff).toByte()
        bytes[11] = ((major shr 24) and 0xff).toByte()
        return File.createTempFile("bih-header", ".litertlm").apply { writeBytes(bytes) }
    }
}
