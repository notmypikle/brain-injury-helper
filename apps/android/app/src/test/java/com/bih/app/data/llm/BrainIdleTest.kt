package com.bih.app.data.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrainIdleTest {

    private val free = BrainIdle.Holds()

    @Test
    fun fourQuietMinutesReleasesTheBrain() {
        assertEquals(4 * 60 * 1000L, BrainIdle.IDLE_AFTER_REPLY_MS)
        assertFalse(
            BrainIdle.shouldRelease(free, BrainIdle.IDLE_AFTER_REPLY_MS - 1, BrainIdle.Cause.IDLE),
        )
        assertTrue(
            BrainIdle.shouldRelease(free, BrainIdle.IDLE_AFTER_REPLY_MS, BrainIdle.Cause.IDLE),
        )
    }

    @Test
    fun backgroundReleasesImmediatelyWhenNothingIsBusy() {
        assertTrue(BrainIdle.shouldRelease(free, quietForMs = 0, BrainIdle.Cause.BACKGROUND))
    }

    @Test
    fun aReplyADownloadOrTalkKeepsTheBrain() {
        val busy = listOf(
            BrainIdle.Holds(generating = true),
            BrainIdle.Holds(downloading = true),
            BrainIdle.Holds(loading = true),
            BrainIdle.Holds(talkActive = true),
        )
        for (holds in busy) {
            assertTrue(holds.busy)
            assertFalse(
                BrainIdle.shouldRelease(holds, BrainIdle.IDLE_AFTER_REPLY_MS, BrainIdle.Cause.IDLE),
            )
            assertFalse(
                BrainIdle.shouldRelease(holds, quietForMs = 0, BrainIdle.Cause.BACKGROUND),
            )
        }
    }
}
