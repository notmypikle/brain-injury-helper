package com.bih.app.data.llm

/**
 * When the on-device brain may leave memory.
 *
 * A reply that is still being written, a brain file that is still
 * downloading, and Talk mode all keep it. Anything else may release it
 * once the app is in the background, or after [IDLE_AFTER_REPLY_MS] of
 * quiet in the foreground. The file stays on disk so the next question
 * can load it again.
 */
internal object BrainIdle {
    const val IDLE_AFTER_REPLY_MS = 4 * 60 * 1000L

    data class Holds(
        val generating: Boolean = false,
        val downloading: Boolean = false,
        val loading: Boolean = false,
        val talkActive: Boolean = false,
    ) {
        val busy: Boolean get() = generating || downloading || loading || talkActive
    }

    enum class Cause { IDLE, BACKGROUND }

    fun shouldRelease(holds: Holds, quietForMs: Long, cause: Cause): Boolean {
        if (holds.busy) return false
        return when (cause) {
            Cause.BACKGROUND -> true
            Cause.IDLE -> quietForMs >= IDLE_AFTER_REPLY_MS
        }
    }
}
