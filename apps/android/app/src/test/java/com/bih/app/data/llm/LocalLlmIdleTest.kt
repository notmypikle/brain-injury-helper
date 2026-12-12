package com.bih.app.data.llm

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The brain leaves memory when it is quiet or the app is hidden, and stays
 *  while a reply, a download, or Talk is in progress. No native model is loaded. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalLlmIdleTest {

    private val clock = ManualClock()

    @Before
    fun reset() {
        LocalLlm.resetForTests()
        clock.install()
    }

    @After
    fun cleanup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        LocalLlm.modelDir(context).deleteRecursively()
        LocalLlm.resetForTests()
    }

    @Test
    fun idleWaitsFourMinutesThenTheNextQuestionMayLoadAgain() {
        LocalLlm.markEngineHeldForTests()
        LocalLlm.noteReplyFinishedForTests()

        assertEquals(BrainIdle.IDLE_AFTER_REPLY_MS, clock.delayMs)
        assertTrue(LocalLlm.engineHeldForTests())

        clock.time = BrainIdle.IDLE_AFTER_REPLY_MS - 1
        clock.pending!!.invoke()
        assertTrue(LocalLlm.engineHeldForTests())

        clock.time = BrainIdle.IDLE_AFTER_REPLY_MS
        LocalLlm.fireIdleForTests()
        assertFalse(LocalLlm.engineHeldForTests())
        assertEquals(LocalLlm.Status.READY, LocalLlm.status)
        assertTrue(LocalLlm.readyForReload())
    }

    @Test
    fun backgroundDuringAReplyDoesNotUnloadUntilTheReplyFinishes() {
        LocalLlm.markEngineHeldForTests()
        LocalLlm.beginGenerationForTests()
        LocalLlm.onAppBackground()

        assertTrue(LocalLlm.engineHeldForTests())
        assertEquals(LocalLlm.Status.LOADED, LocalLlm.status)

        LocalLlm.endGenerationForTests()
        assertFalse(LocalLlm.engineHeldForTests())
        assertEquals(LocalLlm.Status.READY, LocalLlm.status)
        assertTrue(LocalLlm.readyForReload())
    }

    @Test
    fun backgroundDuringADownloadDoesNotUnload() {
        LocalLlm.markEngineHeldForTests()
        LocalLlm.beginDownloadForTests()
        LocalLlm.onAppBackground()

        assertTrue(LocalLlm.engineHeldForTests())
        assertEquals(LocalLlm.Status.DOWNLOADING, LocalLlm.status)

        LocalLlm.finishDownloadForTests(LocalLlm.Status.READY)
        assertFalse(LocalLlm.engineHeldForTests())
        assertEquals(LocalLlm.Status.READY, LocalLlm.status)
        assertTrue(LocalLlm.readyForReload())
    }

    @Test
    fun backgroundDuringTalkDoesNotUnload() {
        LocalLlm.markEngineHeldForTests()
        LocalLlm.setTalkActive(true)
        LocalLlm.noteReplyFinishedForTests()
        LocalLlm.onAppBackground()

        assertNull(clock.pending)
        assertTrue(LocalLlm.engineHeldForTests())

        LocalLlm.setTalkActive(false)
        assertFalse(LocalLlm.engineHeldForTests())
        assertEquals(LocalLlm.Status.READY, LocalLlm.status)
        assertTrue(LocalLlm.readyForReload())
    }

    @Test
    fun comingBackBeforeTheReplyFinishesKeepsTheBrainForTheIdleWindow() {
        LocalLlm.markEngineHeldForTests()
        LocalLlm.beginGenerationForTests()
        LocalLlm.onAppBackground()
        LocalLlm.onAppForeground()
        LocalLlm.endGenerationForTests()

        assertTrue(LocalLlm.engineHeldForTests())
        assertEquals(BrainIdle.IDLE_AFTER_REPLY_MS, clock.delayMs)
        assertEquals(LocalLlm.Status.LOADED, LocalLlm.status)
    }

    @Test
    fun chatHoldsTheEngineWhileItTriesToAnswer() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = LocalLlm.modelFile(context, LocalLlm.MODELS.first())
        file.parentFile?.mkdirs()
        file.writeText("this is not a litertlm model")
        LocalLlm.markEngineHeldForTests()

        var heldDuring = false
        LocalLlm.onGenerationEntered = {
            LocalLlm.onAppBackground()
            heldDuring = LocalLlm.engineHeldForTests()
        }

        val reply = LocalLlm.chat(context, "What helps a headache?", emptyList())

        assertTrue(heldDuring)
        assertNotNull(reply)
        assertFalse(LocalLlm.engineHeldForTests())
    }

    private class ManualClock {
        var time = 0L
        var delayMs = -1L
        var pending: (() -> Unit)? = null

        fun install() {
            LocalLlm.idleNow = { time }
            LocalLlm.idleSchedule = { delay, block ->
                delayMs = delay
                pending = block
                val cancel: () -> Unit = { if (pending == block) pending = null }
                cancel
            }
        }
    }
}
