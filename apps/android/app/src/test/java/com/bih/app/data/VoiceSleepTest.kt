package com.bih.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bih.app.data.llm.BrainIdle
import com.bih.app.voice.TalkLoop
import com.bih.app.voice.VoiceHold
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Read-aloud and the Talk screen-wake are remembered, and both default off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceSleepTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    @After
    fun clearVoicePrefs() {
        context.getSharedPreferences("bih_settings", Context.MODE_PRIVATE)
            .edit()
            .remove("read_replies_aloud")
            .remove("keep_screen_on_talk")
            .commit()
    }

    @Test
    fun readAloudAndTalkScreenDefaultOffAndAreRemembered() {
        val first = SettingsStore(context)
        assertFalse(first.readRepliesAloud)
        assertFalse(first.keepScreenOnDuringTalk)

        first.readRepliesAloud = true
        first.keepScreenOnDuringTalk = true

        val again = SettingsStore(context)
        assertTrue(again.readRepliesAloud)
        assertTrue(again.keepScreenOnDuringTalk)

        again.readRepliesAloud = false
        assertFalse(SettingsStore(context).readRepliesAloud)
        assertTrue(SettingsStore(context).keepScreenOnDuringTalk)
    }

    @Test
    fun speakerAndMicLetGoInTheBackgroundOrAfterQuiet() {
        assertEquals(BrainIdle.IDLE_AFTER_REPLY_MS, VoiceHold.QUIET_MS)
        assertFalse(VoiceHold.keepScreenOn(talkOn = true, optedIn = false))
        assertFalse(VoiceHold.keepScreenOn(talkOn = false, optedIn = true))
        assertTrue(VoiceHold.keepScreenOn(talkOn = true, optedIn = true))
        assertEquals(
            VoiceHold.keepScreenOn(talkOn = true, optedIn = true),
            TalkLoop.keepScreenOn(TalkLoop.Phase.LISTENING, optedIn = true),
        )

        assertFalse(VoiceHold.holdRecognizer(inForeground = false, talkOn = true))
        assertFalse(VoiceHold.holdRecognizer(inForeground = true, talkOn = false))
        assertTrue(VoiceHold.holdRecognizer(inForeground = true, talkOn = true))

        assertFalse(
            VoiceHold.holdSpeaker(
                inForeground = false,
                talkOn = true,
                speaking = true,
                readAloud = true,
                quietForMs = 0,
            ),
        )
        assertTrue(
            VoiceHold.holdSpeaker(
                inForeground = true,
                talkOn = false,
                speaking = false,
                readAloud = true,
                quietForMs = VoiceHold.QUIET_MS - 1,
            ),
        )
        assertFalse(
            VoiceHold.holdSpeaker(
                inForeground = true,
                talkOn = false,
                speaking = false,
                readAloud = true,
                quietForMs = VoiceHold.QUIET_MS,
            ),
        )
        assertFalse(
            VoiceHold.holdSpeaker(
                inForeground = true,
                talkOn = false,
                speaking = false,
                readAloud = false,
                quietForMs = 0,
            ),
        )
    }
}
