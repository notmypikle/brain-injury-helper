package com.bih.app.data.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class BrainPinTest {

    @Test
    fun sha256MatchesAKnownValue() {
        val file = File.createTempFile("bih-pin", ".bin")
        try {
            file.writeText("abc")
            assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                BrainPin.sha256(file),
            )
        } finally {
            file.delete()
            BrainPin.clearMark(file)
        }
    }

    @Test
    fun streamingHashMatchesAFullRead() {
        val file = File.createTempFile("bih-pin-stream", ".bin")
        try {
            file.writeBytes(ByteArray(200_000) { (it % 251).toByte() })
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(1024)
                var n: Int
                while (input.read(buf).also { n = it } != -1) digest.update(buf, 0, n)
            }
            assertEquals(BrainPin.sha256(file), BrainPin.hex(digest))
        } finally {
            file.delete()
        }
    }

    @Test
    fun mismatchDeletesTheFile() {
        val file = File.createTempFile("bih-pin-bad", ".litertlm")
        try {
            file.writeText("not the brain")
            val ok = BrainPin.checkOrDelete(file, "ab".repeat(32), file.length())
            assertFalse(ok)
            assertFalse(file.exists())
            assertEquals(
                "The brain download didn't check out, so I removed it. Please try Download my brain again.",
                BrainPin.MISMATCH,
            )
        } finally {
            BrainPin.clearMark(file)
        }
    }

    @Test
    fun aMatchingPinIsRememberedWithoutReadingTheFileAgain() {
        val file = File.createTempFile("bih-pin-ok", ".litertlm")
        try {
            file.writeText("abc")
            val hash = BrainPin.sha256(file)
            assertTrue(BrainPin.checkOrDelete(file, hash, file.length()))
            assertTrue(file.exists())
            assertTrue(BrainPin.isVerifiedMark(file, hash, file.length()))
            file.writeText("tampered-but-we-only-trust-the-mark-when-length-matches")
            assertFalse(BrainPin.isVerifiedMark(file, hash, 3L))
        } finally {
            file.delete()
            BrainPin.clearMark(file)
        }
    }

    @Test
    fun pinnedBrainHashesAreTheHuggingFaceLfsValues() {
        val qwen = LocalLlm.MODELS.first { it.id == "qwen3-4b" }
        val lfm = LocalLlm.MODELS.first { it.id == "lfm3-1.7b" }
        assertEquals(
            "4877b236f09c0b519958612afeb3c6fc6575c7ce56080d0d3a5406150e0ff9ce",
            qwen.sha256,
        )
        assertEquals(2272935936L, qwen.fileBytes)
        assertEquals(
            "8dc4f5dc3c94c25c25f149a7aa0f534ae8f061dd351ca02685216455443f4f49",
            lfm.sha256,
        )
        assertEquals(888866720L, lfm.fileBytes)
    }
}
