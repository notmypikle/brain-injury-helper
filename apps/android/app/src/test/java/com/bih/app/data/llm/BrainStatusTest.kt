package com.bih.app.data.llm

import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.FileOutputStream

/** The brain status is the file on disk. A finished download must show as
 *  ready without an app restart, and a bad file must not show as ready. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BrainStatusTest {

    @Before
    fun reset() {
        LocalLlm.resetForTests()
    }

    @After
    fun cleanup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        LocalLlm.modelDir(context).deleteRecursively()
        LocalLlm.resetForTests()
    }

    @Test
    fun missingFileIsNotDownloaded() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertFalse(LocalLlm.hasOnDeviceModel(context))
        assertEquals("Brain: not downloaded", LocalLlm.brainStatusLine(context))
        val file = LocalLlm.modelFile(context, LocalLlm.MODELS.first { it.id == "lfm3-1.7b" })
        assertTrue(file.path.endsWith("models/lfm3-1.7b.litertlm"))
    }

    @Test
    fun validFileIsReadyWithoutRestart() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = LocalLlm.modelFile(context, LocalLlm.MODELS.first { it.id == "lfm3-1.7b" })
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            val header = ByteArray(12)
            "LITERTLM".toByteArray(Charsets.US_ASCII).copyInto(header)
            header[8] = 1
            out.write(header)
            val chunk = ByteArray(1024 * 1024)
            var left = ModelGate.MIN_BYTES - header.size
            while (left > 0) {
                val n = minOf(chunk.size.toLong(), left).toInt()
                out.write(chunk, 0, n)
                left -= n
            }
        }
        // status is still the process default. Chat and Settings both
        // re-read the file, so no restart and no extra flag flip.
        assertEquals(LocalLlm.Status.NOT_DOWNLOADED, LocalLlm.status)
        assertTrue(LocalLlm.hasOnDeviceModel(context))
        assertEquals("Brain: ready", LocalLlm.brainStatusLine(context))
        assertEquals(LocalLlm.Status.READY, LocalLlm.status)
    }

    @Test
    fun badFileIsFailedToLoad() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = LocalLlm.modelFile(context, LocalLlm.MODELS.first { it.id == "lfm3-1.7b" })
        file.parentFile?.mkdirs()
        file.writeText("not a model")
        assertEquals("Brain: failed to load", LocalLlm.brainStatusLine(context))
        assertEquals(LocalLlm.Status.FAILED, LocalLlm.status)
        assertTrue(file.exists())
    }
}
