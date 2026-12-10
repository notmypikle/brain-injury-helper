package com.bih.app.data.llm

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A damaged download must not reach the native loader. v0.5.2 died in
 *  chat because that loader aborted the process. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalLlmGuardTest {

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
    fun damagedModelExplainsInsteadOfCrashing() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = LocalLlm.modelFile(context, LocalLlm.MODELS.first())
        file.parentFile?.mkdirs()
        file.writeText("this is not a litertlm model")

        val reply = LocalLlm.chat(context, "What is a good way to pace a busy day?", emptyList())

        assertNotNull(reply)
        assertTrue(reply!!.contains("simple brain"))
        assertEqualsFailed()
        assertFalse(file.exists())
    }

    private fun assertEqualsFailed() {
        assertTrue(LocalLlm.status == LocalLlm.Status.FAILED)
    }
}
