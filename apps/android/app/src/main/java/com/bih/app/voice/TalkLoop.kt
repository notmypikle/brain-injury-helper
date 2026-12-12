package com.bih.app.voice

/**
 * Hands-free conversation, without Android types so the transitions can be
 * tested on their own.
 *
 * The screen listens, sends the words through the normal chat path, speaks
 * the reply, then listens again. The microphone stays off while the reply
 * is spoken, so B.I.H. does not hear itself. A tap during speech is the
 * barge-in: stop speaking, then listen.
 *
 * An earlier mic only dropped words into the text box (risk P5: review
 * before send). A wake word was not built, because an always-on microphone
 * fights the privacy model (docs/JARVIS_VISION.md). This loop runs only
 * after she turns Talk on.
 */
object TalkLoop {

    const val SILENCE_MS = 12_000L
    const val MAX_ERRORS = 3

    enum class Phase { OFF, LISTENING, THINKING, SPEAKING }

    enum class StopReason { BUTTON, TOO_MUCH, BACKGROUND }

    enum class HearError { NO_MATCH, BUSY, UNAVAILABLE }

    data class State(
        val phase: Phase = Phase.OFF,
        val errorStreak: Int = 0,
        /** False when the words being spoken are a goodbye. */
        val resumeAfterSpeech: Boolean = false,
    ) {
        val label: String?
            get() = when (phase) {
                Phase.LISTENING -> "Listening"
                Phase.THINKING -> "Thinking"
                Phase.SPEAKING -> "Speaking"
                Phase.OFF -> null
            }
    }

    data class Step(
        val state: State,
        /** Spoken by the screen. Null when the chat reply is spoken instead. */
        val speak: String? = null,
        val delayMs: Long = 0,
        val userText: String? = null,
        val notice: String? = null,
    )

    const val GOODBYE = "Okay. I'll stop."
    const val QUIET = "I'll stop for now. Tap Talk when you want to speak again."
    const val HEARING_TROUBLE =
        "I'm having trouble hearing. I'll stop. You can type, or tap Talk to try again."
    const val NO_ON_DEVICE =
        "I can't hear you on this phone without sending your voice away. Type instead, " +
            "or turn on the phone's offline speech download."

    private val STOP_PHRASE = Regex(
        """(?i)^\s*(?:please\s+|ok\s+|okay\s+)?""" +
            """(?:stop(?:\s+listening)?|goodbye|good\s*bye|bye|that's all|thats all|that is all)""" +
            """\s*[.!?]*\s*$""",
    )

    fun isStopPhrase(text: String): Boolean = STOP_PHRASE.matches(text.trim())

    /** The screen stays awake only when she opted in and Talk is running. */
    fun keepScreenOn(phase: Phase, optedIn: Boolean): Boolean =
        optedIn && phase != Phase.OFF

    fun backoffMs(streakAfterThisError: Int): Long = when (streakAfterThisError) {
        1 -> 1_000L
        2 -> 2_000L
        else -> 4_000L
    }

    fun reduce(state: State, event: Event): Step = when (event) {
        Event.Start ->
            if (state.phase == Phase.OFF) {
                Step(State(phase = Phase.LISTENING))
            } else {
                Step(state)
            }
        is Event.Heard -> onHeard(state, event.text)
        Event.Silence ->
            if (state.phase == Phase.LISTENING) {
                Step(
                    State(phase = Phase.SPEAKING, resumeAfterSpeech = false),
                    speak = QUIET,
                )
            } else {
                Step(state)
            }
        Event.ReplyReady ->
            if (state.phase == Phase.THINKING) {
                Step(state.copy(phase = Phase.SPEAKING, resumeAfterSpeech = true))
            } else {
                Step(state)
            }
        Event.SpeechFinished ->
            if (state.phase == Phase.SPEAKING && state.resumeAfterSpeech) {
                Step(State(phase = Phase.LISTENING))
            } else if (state.phase == Phase.SPEAKING) {
                Step(State())
            } else {
                Step(state)
            }
        Event.BargeIn ->
            if (state.phase == Phase.SPEAKING) {
                Step(State(phase = Phase.LISTENING))
            } else {
                Step(state)
            }
        is Event.Failed -> onFailed(state, event.kind)
        is Event.Stop -> onStop(state, event.reason)
    }

    private fun onHeard(state: State, text: String): Step {
        if (state.phase != Phase.LISTENING) return Step(state)
        val words = text.trim()
        if (words.isEmpty()) return Step(state)
        if (isStopPhrase(words)) {
            return Step(
                State(phase = Phase.SPEAKING, resumeAfterSpeech = false),
                speak = GOODBYE,
            )
        }
        return Step(
            State(phase = Phase.THINKING),
            userText = words,
        )
    }

    private fun onFailed(state: State, kind: HearError): Step {
        if (state.phase != Phase.LISTENING) return Step(state)
        if (kind == HearError.UNAVAILABLE) {
            return Step(State(), notice = NO_ON_DEVICE)
        }
        val streak = state.errorStreak + 1
        if (streak >= MAX_ERRORS) {
            return Step(
                State(phase = Phase.SPEAKING, resumeAfterSpeech = false),
                speak = HEARING_TROUBLE,
            )
        }
        return Step(
            State(phase = Phase.LISTENING, errorStreak = streak),
            delayMs = backoffMs(streak),
        )
    }

    private fun onStop(state: State, reason: StopReason): Step {
        if (state.phase == Phase.OFF) return Step(state)
        return when (reason) {
            StopReason.BUTTON -> Step(
                State(phase = Phase.SPEAKING, resumeAfterSpeech = false),
                speak = GOODBYE,
            )
            StopReason.TOO_MUCH, StopReason.BACKGROUND -> Step(State())
        }
    }

    sealed class Event {
        data object Start : Event()
        data class Heard(val text: String) : Event()
        data object Silence : Event()
        data object ReplyReady : Event()
        data object SpeechFinished : Event()
        data object BargeIn : Event()
        data class Failed(val kind: HearError) : Event()
        data class Stop(val reason: StopReason) : Event()
    }
}
