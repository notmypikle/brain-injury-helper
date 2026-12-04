package com.bih.app.data.ghost

// Ghost Mode layer 1 — THE SCRAMBLER.
// Before a web query may leave the phone, every personal detail is
// stripped: anything from the user's local profile, plus emails, phone
// numbers, ID/case-like numbers and URLs. Companies may see words —
// never words that point at a person.
//
// Design rule (from the plan): allowlist beats blocklist. We can't
// perfectly detect "anything personal" in free text, so the caller shows
// the user the EXACT outbound query for confirmation before sending —
// the scrubber is the first wall, the user's own eyes are the second.
object GhostQuery {

    // Things that are never part of a legitimate search need.
    private val EMAIL_RE = Regex("""\S+@\S+\.\S+""")
    private val PHONE_RE = Regex("""(\+?\d[\d ().-]{6,}\d)""")
    private val LONG_NUMBER_RE = Regex("""\b\d{4,}\b""") // case/account/ID numbers
    private val URL_RE = Regex("""https?://\S+|\bwww\.\S+""", RegexOption.IGNORE_CASE)
    private val MULTI_SPACE_RE = Regex("""\s{2,}""")

    /** Removes profile values and PII-shaped text from [raw].
     *  [profileValues] = every value in the user's local profile (names,
     *  DOB, address, conditions…). Words of 4+ letters from those values
     *  are stripped individually too, so "Sarah" is caught even inside a
     *  longer sentence. Common short words are left alone so normal
     *  questions keep working. */
    fun scrub(raw: String, profileValues: Collection<String>): String {
        var q = raw
        for (value in profileValues) {
            if (value.isBlank()) continue
            q = q.replace(value, " ", ignoreCase = true)
            for (word in value.split(Regex("""\W+"""))) {
                if (word.length >= 4) q = q.replace(word, " ", ignoreCase = true)
            }
        }
        q = URL_RE.replace(q, " ")
        q = EMAIL_RE.replace(q, " ")
        q = PHONE_RE.replace(q, " ")
        q = LONG_NUMBER_RE.replace(q, " ")
        return MULTI_SPACE_RE.replace(q, " ")
            .trim(' ', ',', '.', '?', '!', '-')
    }
}
