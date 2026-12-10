package com.bih.app.data.llm

import java.io.File

// Checks that run BEFORE the native LiteRT-LM loader. A bad file, a 32-bit
// phone, or a phone that is already out of memory used to reach Engine()
// and abort the process — native crashes are not catchable (v0.5.0 / v0.5.2,
// risk P19). These checks stay in plain Kotlin so a unit test can prove them
// without loading liblitertlm_jni.so.
internal object ModelGate {

    const val MIN_BYTES = 50L * 1024 * 1024
    const val SUPPORTED_MAJOR = 1

    /** About 1.2 GB free. The int4 LFM3 file is ~850 MB and the runtime
     *  needs room for the KV cache on top of that. Below this we refuse
     *  instead of letting the system kill the app. */
    const val MIN_AVAIL_BYTES = 1200L * 1024 * 1024

    private val MAGIC = "LITERTLM".toByteArray(Charsets.US_ASCII)

    enum class FileVerdict { OK, DAMAGED, WRONG_FORMAT }

    const val DAMAGED =
        "The downloaded brain file looks damaged, so I set it aside. " +
            "Tap \"Download my brain\" in Settings to try again. " +
            "I'll keep answering with the simple brain."

    const val WRONG_FORMAT =
        "This brain file was built for a different engine than this version of B.I.H. " +
            "I won't open it — that can close the app. " +
            "Your download is kept. I'll keep answering with the simple brain."

    const val UNSUPPORTED_DEVICE =
        "This phone can't run the bigger brain. It needs a 64-bit phone. " +
            "Everything else in B.I.H. still works, and I'll keep answering with the simple brain."

    const val LOW_MEMORY =
        "This phone doesn't have enough free memory to run the bigger brain right now. " +
            "Close other apps and ask me again. Your download is still saved, " +
            "and I'll keep answering with the simple brain."

    const val COULD_NOT_START =
        "I couldn't start the bigger brain on this phone. " +
            "I'll keep answering with the simple brain. Your download is still saved."

    const val STUMBLE =
        "The bigger brain stumbled on that one. I'll answer with the simple brain instead."

    fun inspect(file: File, minBytes: Long = MIN_BYTES): FileVerdict {
        if (!file.isFile || file.length() < minBytes) return FileVerdict.DAMAGED
        val header = ByteArray(12)
        val read = file.inputStream().use { it.read(header) }
        if (read < 12 || !header.copyOf(8).contentEquals(MAGIC)) return FileVerdict.DAMAGED
        val major = (header[8].toInt() and 0xff) or
            ((header[9].toInt() and 0xff) shl 8) or
            ((header[10].toInt() and 0xff) shl 16) or
            ((header[11].toInt() and 0xff) shl 24)
        if (major != SUPPORTED_MAJOR) return FileVerdict.WRONG_FORMAT
        return FileVerdict.OK
    }

    fun message(verdict: FileVerdict): String? = when (verdict) {
        FileVerdict.OK -> null
        FileVerdict.DAMAGED -> DAMAGED
        FileVerdict.WRONG_FORMAT -> WRONG_FORMAT
    }

    /** A damaged file is useless and dangerous to hand to the loader.
     *  A wrong-format file is kept — a later app update may be able to read it. */
    fun shouldDelete(verdict: FileVerdict): Boolean = verdict == FileVerdict.DAMAGED

    fun rejectDevice(abis: List<String>): String? =
        if (abis.any { it == "arm64-v8a" || it == "x86_64" }) null else UNSUPPORTED_DEVICE

    fun rejectMemory(availBytes: Long, lowMemory: Boolean, minAvail: Long = MIN_AVAIL_BYTES): String? =
        if (lowMemory || availBytes < minAvail) LOW_MEMORY else null

    /** LFM3's template can put a reasoning trace in the text before the
     *  answer. The person using B.I.H. should see the answer, not the trace. */
    fun stripThinking(raw: String): String {
        var text = raw.replace("\u0000", "")
        val closers = listOf("</think>", "<|/think|>", "<|end_think|>")
        for (closer in closers) {
            val at = text.lastIndexOf(closer)
            if (at >= 0) text = text.substring(at + closer.length)
        }
        text = text.replace(Regex("(?is)<think>.*?</think>"), "")
        text = text.replace(Regex("(?is)<\\|think\\|>.*?<\\|/think\\|>"), "")
        for (opener in listOf("<think>", "<|think|>")) {
            val at = text.indexOf(opener)
            if (at >= 0) text = text.substring(0, at)
        }
        return text.trim()
    }
}
