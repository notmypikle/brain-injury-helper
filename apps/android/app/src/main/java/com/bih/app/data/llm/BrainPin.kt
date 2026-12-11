package com.bih.app.data.llm

import java.io.File
import java.security.MessageDigest

/** SHA-256 pin for a brain file. Hashing runs on a background thread.
 *  The UI only reads a small side file to see that a check already passed. */
internal object BrainPin {

    const val MISMATCH =
        "The brain download didn't check out, so I removed it. Please try Download my brain again."

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                digest.update(buf, 0, read)
            }
        }
        return hex(digest)
    }

    fun hex(digest: MessageDigest): String =
        digest.digest().joinToString("") { "%02x".format(it) }

    fun matches(actual: String, expected: String?): Boolean =
        expected.isNullOrBlank() || actual.equals(expected, ignoreCase = true)

    private fun markFile(file: File) = File(file.path + ".verified")

    fun markVerified(file: File, hash: String) {
        markFile(file).writeText(hash.lowercase())
    }

    fun clearMark(file: File) {
        markFile(file).delete()
    }

    /** Cheap check: the side file says this pin, and the length matches.
     *  A full read happens when this is false, or on the download stream. */
    fun isVerifiedMark(file: File, expected: String?, sizeBytes: Long?): Boolean {
        if (expected.isNullOrBlank() || sizeBytes == null) return false
        if (!file.isFile || file.length() != sizeBytes) return false
        val mark = markFile(file)
        return mark.isFile && mark.readText().trim().equals(expected, ignoreCase = true)
    }

    /** Full check off the caller’s thread. Deletes the file when the pin fails. */
    fun checkOrDelete(file: File, expected: String?, sizeBytes: Long?): Boolean {
        if (expected.isNullOrBlank()) return true
        if (isVerifiedMark(file, expected, sizeBytes)) return true
        val got = sha256(file)
        if (matches(got, expected) && (sizeBytes == null || file.length() == sizeBytes)) {
            markVerified(file, got)
            return true
        }
        clearMark(file)
        file.delete()
        return false
    }
}
