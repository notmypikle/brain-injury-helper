package com.bih.app.autofill

/**
 * What to do when Mary taps a saved answer. A password or payment box is
 * never written. A normal box is filled directly, then pasted, then copied
 * if the page refuses both.
 */
object AnswerFill {

    enum class Kind { NONE, EDITABLE, PASSWORD }

    enum class Step { SET_TEXT, PASTE, COPY, REFUSE }

    private val SECRET_TEXT = Regex(
        """(?i)(password|passcode|passphrase|(?<![a-z])pin(?![a-z])|cvv|cvc|card[\s_-]*number|credit[\s_-]*card|debit[\s_-]*card|(?<![a-z])ssn(?![a-z])|social[\s_-]*security)""",
    )

    fun kind(
        hasField: Boolean,
        editable: Boolean,
        password: Boolean,
        hint: String? = null,
        viewId: String? = null,
    ): Kind {
        val hay = listOfNotNull(hint, viewId).joinToString(" ")
        if (password || SECRET_TEXT.containsMatchIn(hay)) return Kind.PASSWORD
        if (!hasField || !editable) return Kind.NONE
        return Kind.EDITABLE
    }

    /**
     * Ordered attempts. [canSetText] and [canPaste] are what the focused
     * box says it supports. An empty action list means "try both".
     */
    fun steps(kind: Kind, canSetText: Boolean, canPaste: Boolean): List<Step> = when (kind) {
        Kind.PASSWORD -> listOf(Step.REFUSE)
        Kind.NONE -> listOf(Step.COPY)
        Kind.EDITABLE -> buildList {
            if (canSetText) add(Step.SET_TEXT)
            if (canPaste) add(Step.PASTE)
            add(Step.COPY)
        }
    }
}
