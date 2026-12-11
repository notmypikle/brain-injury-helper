package com.bih.app.data.ghost

// Ghost Mode only starts on a clear search command. "I googled it" and
// "I need to look up what to do" stay in chat.
object SearchIntent {
    private val SEARCH_RE = Regex(
        """^(?:please |can you |could you )?(?:search(?: for| the web for)?|look ?up|google)\s+(.+?)\??\s*$""",
        RegexOption.IGNORE_CASE,
    )

    fun isSearch(message: String): Boolean = SEARCH_RE.containsMatchIn(message.trim())

    fun query(message: String): String =
        SEARCH_RE.find(message.trim())?.groupValues?.get(1)?.trim().orEmpty()
}
