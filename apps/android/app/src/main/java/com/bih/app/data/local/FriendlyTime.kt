package com.bih.app.data.local

import java.time.Duration
import java.time.LocalDateTime

// Turns everyday time words into a moment on the clock.
// Digits, spelled-out numbers, and short forms all count:
// "in 5 minutes", "in five minutes", "in 1 min", "in half an hour",
// "in a minute", "at 6:15 pm", "at 7am", "tomorrow at 9".
internal object FriendlyTime {

    private val ONES = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen",
    )
    private val TENS = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60,
        "seventy" to 70, "eighty" to 80, "ninety" to 90,
    )

    // Only real number words. A looser "[a-z]+" pattern also swallowed
    // the word before the number ("in five minutes") and then gave up.
    private val NUMBER_WORD: String = buildString {
        append("a|an")
        for (ten in TENS.keys) {
            for (one in ONES.drop(1)) append("|$ten[ -]$one")
            append("|$ten")
        }
        for (one in ONES.sortedByDescending { it.length }) append("|$one")
    }
    private val WORD_UNIT = Regex(
        """\b($NUMBER_WORD)\s+(seconds?|minutes?|hours?|secs?|mins?|hrs?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val DURATION = Regex(
        """(?:\bin\s+)?(\d+)\s+(seconds|minutes|hours)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun wordNumber(raw: String): Int? {
        val text = raw.lowercase().replace('-', ' ').trim()
        if (text == "a" || text == "an") return 1
        val index = ONES.indexOf(text)
        if (index >= 0) return index
        val parts = text.split(' ')
        if (parts.size == 2) {
            val tens = TENS[parts[0]] ?: return null
            val ones = ONES.indexOf(parts[1])
            if (ones in 1..9) return tens + ones
            return null
        }
        return TENS[text]
    }

    /** Spelled numbers and short units become "5 minutes" style words. */
    fun normalize(raw: String): String {
        var text = raw
        // "im 5 minutes" is the usual phone typo for "in 5 minutes".
        text = Regex(
            """\bim\s+(\d+|a|an|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|fifty|sixty|ninety|half)\b""",
            RegexOption.IGNORE_CASE,
        ).replace(text) { "in ${it.groupValues[1]}" }
        text = Regex("""\bhalf an hour\b""", RegexOption.IGNORE_CASE).replace(text, "30 minutes")
        text = Regex("""\b(?:a|an)\s+second\b""", RegexOption.IGNORE_CASE).replace(text, "1 second")
        text = Regex("""\b(?:a|an)\s+minute\b""", RegexOption.IGNORE_CASE).replace(text, "1 minute")
        text = Regex("""\b(?:a|an)\s+hour\b""", RegexOption.IGNORE_CASE).replace(text, "1 hour")
        text = WORD_UNIT.replace(text) { match ->
            val number = wordNumber(match.groupValues[1])
            if (number == null) match.value
            else "$number ${match.groupValues[2]}"
        }
        text = Regex("""\bsecs?\b""", RegexOption.IGNORE_CASE).replace(text, "seconds")
        text = Regex("""\bmins?\b""", RegexOption.IGNORE_CASE).replace(text, "minutes")
        text = Regex("""\bhrs?\b""", RegexOption.IGNORE_CASE).replace(text, "hours")
        text = Regex("""\bsecond\b""", RegexOption.IGNORE_CASE).replace(text, "seconds")
        text = Regex("""\bminute\b""", RegexOption.IGNORE_CASE).replace(text, "minutes")
        text = Regex("""\bhour\b""", RegexOption.IGNORE_CASE).replace(text, "hours")
        return text
    }

    /** The first duration in the phrase, if it is one we understand. */
    fun duration(raw: String): Duration? {
        val match = DURATION.find(normalize(raw)) ?: return null
        val amount = match.groupValues[1].toLongOrNull() ?: return null
        if (amount <= 0) return null
        return when {
            match.groupValues[2].startsWith("second") -> Duration.ofSeconds(amount)
            match.groupValues[2].startsWith("hour") -> Duration.ofHours(amount)
            else -> Duration.ofMinutes(amount)
        }
    }

    fun plus(now: LocalDateTime, duration: Duration): LocalDateTime =
        now.plusSeconds(duration.seconds)
}
