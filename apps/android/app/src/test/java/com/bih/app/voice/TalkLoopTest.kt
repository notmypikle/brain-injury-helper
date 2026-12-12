package com.bih.app.voice

import com.bih.app.voice.TalkLoop.Event
import com.bih.app.voice.TalkLoop.HearError
import com.bih.app.voice.TalkLoop.Phase
import com.bih.app.voice.TalkLoop.StopReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkLoopTest {

    private val off = TalkLoop.State()

    @Test
    fun startListensThenThinksThenSpeaksThenListensAgain() {
        val listening = TalkLoop.reduce(off, Event.Start)
        assertEquals(Phase.LISTENING, listening.state.phase)
        assertEquals("Listening", listening.state.label)

        val thinking = TalkLoop.reduce(listening.state, Event.Heard("what helps a headache"))
        assertEquals(Phase.THINKING, thinking.state.phase)
        assertEquals("what helps a headache", thinking.userText)
        assertEquals("Thinking", thinking.state.label)

        val speaking = TalkLoop.reduce(thinking.state, Event.ReplyReady)
        assertEquals(Phase.SPEAKING, speaking.state.phase)
        assertTrue(speaking.state.resumeAfterSpeech)
        assertEquals("Speaking", speaking.state.label)

        val again = TalkLoop.reduce(speaking.state, Event.SpeechFinished)
        assertEquals(Phase.LISTENING, again.state.phase)
        assertEquals(0, again.state.errorStreak)
    }

    @Test
    fun stopWordsEndAfterAGoodbye() {
        val listening = TalkLoop.reduce(off, Event.Start).state
        for (phrase in listOf("stop", "goodbye", "that's all", "Please stop", "bye")) {
            val step = TalkLoop.reduce(listening, Event.Heard(phrase))
            assertEquals(phrase, Phase.SPEAKING, step.state.phase)
            assertFalse(step.state.resumeAfterSpeech)
            assertEquals(TalkLoop.GOODBYE, step.speak)
            val done = TalkLoop.reduce(step.state, Event.SpeechFinished)
            assertEquals(Phase.OFF, done.state.phase)
        }
        assertFalse(TalkLoop.isStopPhrase("don't stop the reminder"))
        assertFalse(TalkLoop.isStopPhrase("what helps with a headache"))
    }

    @Test
    fun silenceStopsGently() {
        val listening = TalkLoop.reduce(off, Event.Start).state
        val step = TalkLoop.reduce(listening, Event.Silence)
        assertEquals(Phase.SPEAKING, step.state.phase)
        assertEquals(TalkLoop.QUIET, step.speak)
        assertFalse(step.state.resumeAfterSpeech)
        assertTrue(TalkLoop.SILENCE_MS in 10_000L..15_000L)
        val done = TalkLoop.reduce(step.state, Event.SpeechFinished)
        assertEquals(Phase.OFF, done.state.phase)
    }

    @Test
    fun silenceAndErrorsDoNothingWhileSpeaking() {
        val speaking = TalkLoop.State(phase = Phase.SPEAKING, resumeAfterSpeech = true)
        assertEquals(Phase.SPEAKING, TalkLoop.reduce(speaking, Event.Silence).state.phase)
        assertEquals(Phase.SPEAKING, TalkLoop.reduce(speaking, Event.Failed(HearError.NO_MATCH)).state.phase)
    }

    @Test
    fun errorsBackOffThenStop() {
        var state = TalkLoop.reduce(off, Event.Start).state
        val first = TalkLoop.reduce(state, Event.Failed(HearError.NO_MATCH))
        assertEquals(Phase.LISTENING, first.state.phase)
        assertEquals(1, first.state.errorStreak)
        assertEquals(1_000L, first.delayMs)

        val second = TalkLoop.reduce(first.state, Event.Failed(HearError.BUSY))
        assertEquals(2, second.state.errorStreak)
        assertEquals(2_000L, second.delayMs)
        assertEquals(Phase.LISTENING, second.state.phase)

        val third = TalkLoop.reduce(second.state, Event.Failed(HearError.NO_MATCH))
        assertEquals(Phase.SPEAKING, third.state.phase)
        assertEquals(TalkLoop.HEARING_TROUBLE, third.speak)
        assertFalse(third.state.resumeAfterSpeech)
    }

    @Test
    fun unavailableDoesNotRetry() {
        val listening = TalkLoop.reduce(off, Event.Start).state
        val step = TalkLoop.reduce(listening, Event.Failed(HearError.UNAVAILABLE))
        assertEquals(Phase.OFF, step.state.phase)
        assertNull(step.speak)
        assertTrue(step.notice!!.contains("voice away"))
    }

    @Test
    fun bargeInReturnsToListening() {
        val speaking = TalkLoop.State(phase = Phase.SPEAKING, resumeAfterSpeech = true)
        val step = TalkLoop.reduce(speaking, Event.BargeIn)
        assertEquals(Phase.LISTENING, step.state.phase)
        assertEquals(0, step.state.errorStreak)
        val ignored = TalkLoop.reduce(off, Event.BargeIn)
        assertEquals(Phase.OFF, ignored.state.phase)
    }

    @Test
    fun buttonSaysGoodbyeButTooMuchAndBackgroundStopQuietly() {
        val listening = TalkLoop.reduce(off, Event.Start).state
        val button = TalkLoop.reduce(listening, Event.Stop(StopReason.BUTTON))
        assertEquals(TalkLoop.GOODBYE, button.speak)
        assertFalse(button.state.resumeAfterSpeech)

        val tooMuch = TalkLoop.reduce(listening, Event.Stop(StopReason.TOO_MUCH))
        assertEquals(Phase.OFF, tooMuch.state.phase)
        assertNull(tooMuch.speak)

        val background = TalkLoop.reduce(
            TalkLoop.State(phase = Phase.SPEAKING, resumeAfterSpeech = true),
            Event.Stop(StopReason.BACKGROUND),
        )
        assertEquals(Phase.OFF, background.state.phase)
        assertNull(background.speak)
    }

    @Test
    fun screenStaysAwakeOnlyWhenTalkIsOnAndSheOptedIn() {
        assertFalse(TalkLoop.keepScreenOn(Phase.OFF, optedIn = true))
        assertFalse(TalkLoop.keepScreenOn(Phase.LISTENING, optedIn = false))
        assertFalse(TalkLoop.keepScreenOn(Phase.SPEAKING, optedIn = false))
        assertTrue(TalkLoop.keepScreenOn(Phase.LISTENING, optedIn = true))
        assertTrue(TalkLoop.keepScreenOn(Phase.THINKING, optedIn = true))
        assertTrue(TalkLoop.keepScreenOn(Phase.SPEAKING, optedIn = true))
    }

    @Test
    fun aRealQuestionResetsTheErrorStreak() {
        val afterError = TalkLoop.reduce(
            TalkLoop.reduce(off, Event.Start).state,
            Event.Failed(HearError.BUSY),
        ).state
        assertEquals(1, afterError.errorStreak)
        val heard = TalkLoop.reduce(afterError, Event.Heard("remind me to rest at 6 pm"))
        assertEquals(Phase.THINKING, heard.state.phase)
        assertEquals(0, heard.state.errorStreak)
    }
}
