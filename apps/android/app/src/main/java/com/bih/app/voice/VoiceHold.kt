package com.bih.app.voice

/**
 * When the microphone, the speaker, and the Talk screen-wake may stay on.
 * Background always lets go. Read-aloud keeps the speaker only while the
 * screen is open and the last spoken reply is still recent.
 */
internal object VoiceHold {
    const val QUIET_MS = 4 * 60 * 1000L

    fun keepScreenOn(talkOn: Boolean, optedIn: Boolean): Boolean = talkOn && optedIn

    fun holdRecognizer(inForeground: Boolean, talkOn: Boolean): Boolean =
        inForeground && talkOn

    fun holdSpeaker(
        inForeground: Boolean,
        talkOn: Boolean,
        speaking: Boolean,
        readAloud: Boolean,
        quietForMs: Long,
    ): Boolean {
        if (!inForeground) return false
        if (talkOn || speaking) return true
        if (!readAloud) return false
        return quietForMs < QUIET_MS
    }
}
