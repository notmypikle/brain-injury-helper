package com.bih.app.data.local

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// The on-device brain — a Kotlin port of services/api/app/assistant.py
// (plus the crisis check from main.py). This is what makes B.I.H.
// self-contained: reminders, notes, routines, calm mode and the safety
// reply all work with NO server, NO Termux, NO network.
//
// The port keeps the API's hard-won rules:
// - Crisis detection runs FIRST and always wins (sacred — a test guards it).
// - Tool-use intents beat free-form chat.
// - Friendly 12-hour times ("6:00 pm"), never 24-hour (accessibility).
// - Short, calm sentences (low cognitive load — docs/IMPLEMENTATION_PLAN.md).
// When you change a pattern or reply here, mirror it in assistant.py
// until the in-app brain becomes the only one (docs/APP_STORE_ROADMAP.md).
object LocalBrain {

    data class BrainReply(val text: String, val isSafety: Boolean = false)

    // --- Safety (port of main.py CRISIS_PATTERN/CRISIS_REPLY — keep in sync) ---
    private val CRISIS_RE = Regex(
        """\b(kill(ing)? (myself|me)|suicid\w*|end(ing)? (my|it) (life|all)|want(ing)? to die|self[- ]?harm|hurt(ing)? myself)\b""",
        RegexOption.IGNORE_CASE,
    )

    val CRISIS_REPLY =
        "I'm really glad you told me that. Your safety matters most right now. " +
            "Please reach out to someone who can help right away: call your local " +
            "emergency number, or a crisis line — in the US you can call or text 988 " +
            "(Suicide & Crisis Lifeline). If you can, tell someone near you how " +
            "you're feeling. I'm here with you."

    // Port of calm.py OVERLOAD_REPLY.
    private const val OVERLOAD_REPLY =
        "That sounds like a lot right now. Everything can wait — nothing " +
            "needs doing this minute. Try this with me: breathe in slowly — " +
            "1, 2, 3, 4… and out gently. 💙\n" +
            "Or tap the \"Too much\" button and I'll walk you through calming " +
            "down, one tiny step at a time."

    // Real-user miss (2026-12-01): "What are some gentle ways to pace
    // myself on a busy day?" fell through to the generic fallback. Pacing
    // and energy management are everyday brain-injury questions — answer
    // them on-device, no model needed.
    // Internet-capability intents (user request 2026-12-01): answer the
    // question on-device by pointing to where the info lives — nothing is
    // sent anywhere unless the user opts into the lookup toggle later.
    private val WEATHER_RE = Regex(
        """\b(what'?s the weather|weather (today|tomorrow|like|outside)|is it (raining|snowing|hot|cold|sunny)|rain(ing)? today)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val NEWS_RE = Regex(
        """\b(what'?s in the news|the news|any news|news today|latest headlines)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val TIME_RE = Regex(
        """\bwhat time is it\b""", RegexOption.IGNORE_CASE,
    )
    private val DATE_RE = Regex(
        """\b(what'?s the date|what day is it|what'?s today)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val PACING_RE = Regex(
        """\b(pace (myself|yourself)|pacing|busy day|too much to do|running out of (energy|spoons)|low energy|no energy|so tired|exhausted|burn(ing|t)? out)\b""",
        RegexOption.IGNORE_CASE,
    )
    private const val PACING_REPLY =
        "Pacing is a real skill, and it genuinely helps on busy days. 💙\n" +
            "• Pick ONE most-important thing. Do that first.\n" +
            "• Break jobs into tiny pieces — 10 or 15 minutes each.\n" +
            "• Rest BEFORE you feel empty, not after. A short sit-down every hour.\n" +
            "• It's okay to move things to tomorrow — say \"remind me tomorrow\" and I'll hold them for you.\n" +
            "• If it gets to be too much, tap the \"Too much\" button and I'll help you slow down.\n" +
            "One thing at a time is enough. You're doing fine."

    // Real-user miss (2026-12-01): "bih didnt give me stretching tips or
    // routines" — "stretching routine" hit the routine lookup ("I don't
    // have a routine called 'stretching'") and "stretching tips" fell to
    // the fallback. Gentle movement is everyday brain-injury self-care —
    // answer on-device, and run BEFORE the routine intent on purpose.
    private val STRETCHING_RE = Regex(
        """\b(stretch|stretches|stretching)\b""",
        RegexOption.IGNORE_CASE,
    )
    private const val STRETCHING_REPLY =
        "Gentle stretching can really help a stiff or tired body. Go slowly, " +
            "and stop if anything hurts or makes you dizzy. 💙\n" +
            "• Neck: tilt your ear toward one shoulder. Hold 10 seconds. Then the other side.\n" +
            "• Shoulders: roll them up, back and down — 5 slow circles.\n" +
            "• Side: reach one arm overhead, lean gently sideways. Hold 10 seconds. Switch arms.\n" +
            "• Back: sit tall and twist gently to one side. Hold 10 seconds. Switch sides.\n" +
            "• Legs: sitting down, straighten one leg out in front, then lower it. A few each side.\n" +
            "Breathe slowly through every stretch — never bounce or force it. " +
            "If your doctor or physio gave you stretches, theirs always come first.\n" +
            "Want a nudge? Say \"remind me to stretch at 10 am\"."

    val FALLBACK =
        "I'm listening. I can set reminders, save notes, walk through " +
            "routines, or help with paperwork — just tell me which you'd like."

    /** Open question, and the bigger brain is not on the phone. Not the
     *  listening line — that one hid the fact that no model was answering. */
    const val NO_MODEL =
        "I can't answer that open question yet — my bigger brain isn't on this phone. " +
            "Open Settings and tap \"Download my brain\". It stays on your phone, and " +
            "nothing is sent away. I can still set reminders, save notes, and walk through routines."

    private val BODY_STRETCHES = listOf(
        "foot" to (
            "A gentle foot stretch, sitting down. Stop if it hurts or makes you dizzy. " +
                "Your physio's stretches come first — this is not medical advice. 💙\n" +
                "• Sit tall and lift one foot a little.\n" +
                "• Point the toes away, then pull them back toward your shin. Slow. 5 times.\n" +
                "• Draw small circles with the ankle, one way, then the other.\n" +
                "• Put the foot down. Do the other foot."
            ),
        "ankle" to (
            "A gentle ankle stretch, sitting down. Stop if it hurts. " +
                "This is not medical advice. 💙\n" +
                "• Sit with one foot off the floor.\n" +
                "• Slowly circle the ankle 5 times each way.\n" +
                "• Point the toes, then flex them. Hold each for 5 seconds.\n" +
                "• Switch feet."
            ),
        "neck" to (
            "A gentle neck stretch. Stop if it hurts or you feel dizzy. " +
                "This is not medical advice. 💙\n" +
                "• Sit tall. Drop your right ear toward your right shoulder. Hold 10 seconds.\n" +
                "• Come back to the middle. Do the left side.\n" +
                "• Look slowly over your right shoulder, then your left. Don't force it."
            ),
        "shoulder" to (
            "A gentle shoulder stretch. Stop if it hurts. This is not medical advice. 💙\n" +
                "• Sit or stand tall.\n" +
                "• Roll both shoulders up, back, and down. 5 slow circles.\n" +
                "• Hug yourself, hands on opposite shoulders. Hold 10 seconds. Breathe."
            ),
        "back" to (
            "A gentle back stretch, sitting down. Stop if it hurts. This is not medical advice. 💙\n" +
                "• Sit tall at the front of the chair.\n" +
                "• Hug yourself and turn slowly to the right. Hold 10 seconds.\n" +
                "• Come back to the middle. Turn to the left. Hold 10 seconds."
            ),
        "hip" to (
            "A gentle hip stretch, sitting down. Stop if it hurts. This is not medical advice. 💙\n" +
                "• Sit tall. Cross your right ankle over your left knee, only as far as is easy.\n" +
                "• Sit a little taller. Hold 10 seconds. Breathe.\n" +
                "• Switch sides."
            ),
        "wrist" to (
            "A gentle wrist stretch. Stop if it hurts. This is not medical advice. 💙\n" +
                "• Hold your right arm out, palm up.\n" +
                "• With the other hand, ease the fingers back toward you. Hold 10 seconds.\n" +
                "• Turn the palm down and ease the hand the other way. Hold 10 seconds.\n" +
                "• Switch hands."
            ),
        "leg" to (
            "A gentle leg stretch, sitting down. Stop if it hurts. This is not medical advice. 💙\n" +
                "• Sit tall. Straighten one leg out in front of you.\n" +
                "• Flex the foot so the toes point up. Hold 10 seconds.\n" +
                "• Lower the leg. Do the other side. A few each."
            ),
    )

    // --- Intent patterns (ports — same order as assistant.py match_intent) ---
    private val REMINDER_RE = Regex(
        """\b(?:remind me (?:to|about)|remember to) (.+)${'$'}""", RegexOption.IGNORE_CASE,
    )
    private val NOTE_RE = Regex(
        """\b(?:remember that|note(?: down)?(?: that)?|write down)[:\s]+(.+)${'$'}""",
        RegexOption.IGNORE_CASE,
    )
    private val LIST_DAY_RE = Regex(
        """\b(what'?s on|my reminders|to ?do|what do i need to do|my day)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val FOLDER_RE = Regex(
        """\bwhat(?:'?s| is) in (?:my )?(?:the )?(\w[\w -]*?) folder\b""", RegexOption.IGNORE_CASE,
    )
    private val NOTES_LIST_RE = Regex(
        """\b(my notes|read my notes|what did i ask you to remember|what have i saved)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val ROUTINE_RE = Regex("""(?:my |the )?(\w[\w -]*?) routine""", RegexOption.IGNORE_CASE)
    private val WHEN_IS_RE = Regex(
        """\b(?:what time is|when is|when'?s) (?:my |the )?(.+?)\??\s*${'$'}""",
        RegexOption.IGNORE_CASE,
    )
    private val OVERLOAD_RE = Regex(
        """\b(too much|overwhelm\w*|too loud|too busy|can'?t cope|can'?t think""" +
            """|too many (things|people|sounds|noises)|sensory overload""" +
            """|shut ?down|meltdown)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val GREETING_RE = Regex(
        """^\s*(hi+|hello+|hey+|good (morning|afternoon|evening))\b""", RegexOption.IGNORE_CASE,
    )
    private val THANKS_RE = Regex("""\b(thank|thanks|thx)\b""", RegexOption.IGNORE_CASE)
    private val HELP_RE = Regex("""\b(help|what can you do)\b""", RegexOption.IGNORE_CASE)

    private val IN_MINUTES_RE = Regex("""\bin (\d+) (minute|hour)s?\b""", RegexOption.IGNORE_CASE)
    private val AT_TIME_RE = Regex(
        """\bat (\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE,
    )
    private val TOMORROW_RE = Regex("""\btomorrow\b""", RegexOption.IGNORE_CASE)

    /** Crisis first — always. Then the local tool-use intents. Returns null
     *  when nothing matches so chat can ask the on-device model.
     *  [modelReady] means a bigger-brain file is already on the phone: a
     *  stretch question is then left for the model. The full-body script
     *  must not answer "show me a foot stretch". */
    fun respond(db: LocalDb, message: String, modelReady: Boolean = false): BrainReply? {
        if (CRISIS_RE.containsMatchIn(message)) {
            return BrainReply(CRISIS_REPLY, isSafety = true)
        }
        return matchIntent(db, message, modelReady)?.let { BrainReply(it) }
    }

    private fun matchIntent(db: LocalDb, message: String, modelReady: Boolean): String? {
        overloadIntent(message)?.let { return it }
        reminderIntent(db, message)?.let { return it }
        noteIntent(db, message)?.let { return it }
        whenIsIntent(db, message)?.let { return it }
        folderIntent(db, message)?.let { return it }
        listDayIntent(db, message)?.let { return it }
        notesListIntent(db, message)?.let { return it }
        pacingIntent(message)?.let { return it }
        stretchingIntent(db, message, modelReady)?.let { return it }
        timeIntent(message)?.let { return it }
        dateIntent(message)?.let { return it }
        weatherIntent(message)?.let { return it }
        newsIntent(message)?.let { return it }
        routineIntent(db, message)?.let { return it }
        greetingIntent(message)?.let { return it }
        thanksIntent(message)?.let { return it }
        helpIntent(message)?.let { return it }
        return null
    }

    // --- Friendly time parsing (port of parse_due + _extract_time) -----------

    /** Accepts "6 pm", "6:30 p.m.", "18:00", "in 30 minutes", "tomorrow at
     *  9 am". Returns null when anything is left over we don't understand —
     *  better to ask than to guess the wrong time. */
    fun parseDue(text: String): LocalDateTime? {
        var t = text.trim()
        if (t.isEmpty()) return null
        // "p.m." → "pm"
        t = Regex("""\b([ap])\.m\.""", RegexOption.IGNORE_CASE)
            .replace(t) { m -> m.groupValues[1] + "m" }
        // "tomorrow 9 am" → "tomorrow at 9 am" (the Today screen itself
        // suggests this format — bug fix port 2026-11-30).
        Regex("""^(tomorrow|today)\s+(.+)${'$'}""", RegexOption.IGNORE_CASE).find(t)?.let { m ->
            t = "${m.groupValues[1]} at ${m.groupValues[2]}"
        }
        // "today" = no date change
        t = Regex("""\btoday\b""", RegexOption.IGNORE_CASE).replace(t, "").trim()
        // A bare "6 pm" parses as "at 6 pm".
        if (!Regex("""^(in |at |tomorrow)""", RegexOption.IGNORE_CASE).containsMatchIn(t)) {
            t = "at $t"
        }
        val (due, leftover) = extractTime(t)
        if (due == null || leftover.isNotEmpty()) return null
        return due
    }

    /** Pulls a time phrase out of task text. Returns (due, remaining task). */
    private fun extractTime(textIn: String): Pair<LocalDateTime?, String> {
        val now = LocalDateTime.now()
        var text = textIn
        var due: LocalDateTime? = null

        IN_MINUTES_RE.find(text)?.let { m ->
            val amount = m.groupValues[1].toLong()
            due = if (m.groupValues[2].lowercase().startsWith("minute")) {
                now.plusMinutes(amount)
            } else {
                now.plusHours(amount)
            }
            text = (text.substring(0, m.range.first) + text.substring(m.range.last + 1)).trim()
        }

        AT_TIME_RE.find(text)?.let { m ->
            var hour = m.groupValues[1].toInt()
            val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
            val meridiem = m.groupValues[3].lowercase()
            if (meridiem == "pm" && hour < 12) hour += 12
            if (meridiem == "am" && hour == 12) hour = 0
            if (hour <= 23 && minute <= 59) {
                var candidate = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
                // Bug fix port 2026-11-30: don't roll forward when
                // "tomorrow" is also present — the tomorrow step below
                // already moves the date, so rolling here scheduled TWO
                // days out.
                if (!candidate.isAfter(now) && !TOMORROW_RE.containsMatchIn(text)) {
                    candidate = candidate.plusDays(1)
                }
                due = candidate
                text = (text.substring(0, m.range.first) + text.substring(m.range.last + 1)).trim()
            }
        }

        if (TOMORROW_RE.containsMatchIn(text)) {
            val base = due ?: now.withHour(9).withMinute(0).withSecond(0).withNano(0)
            due = base.plusDays(1)
            text = TOMORROW_RE.replace(text, "").trim()
        }

        val leftover = text.replace(Regex("""\s{2,}"""), " ").trim(' ', ',', '.', '-')
        return due to leftover
    }

    private val DAY_FMT = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
    private val TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

    /** 12-hour clock with am/pm — 24-hour "military" time is harder to
     *  read (user feedback 2026-11-11, accessibility). */
    fun friendlyTime(due: LocalDateTime): String =
        due.format(DAY_FMT) + " at " +
            due.format(TIME_FMT).removePrefix("0").lowercase(Locale.ENGLISH)

    fun friendlyDue(dueAt: String): String = try {
        friendlyTime(LocalDateTime.parse(dueAt))
    } catch (e: Exception) {
        dueAt
    }

    // --- Reminders -----------------------------------------------------------

    private fun reminderIntent(db: LocalDb, message: String): String? {
        val m = REMINDER_RE.find(message) ?: return null
        val (due, task) = extractTime(m.groupValues[1].trim())
        if (due == null) {
            return "Okay — \"$task\". When should I remind you? " +
                "For example: \"in 30 minutes\" or \"at 6 pm\"."
        }
        db.addReminder(task, due.toString())
        return "Done! I'll remind you to $task — ${friendlyTime(due)}."
    }

    // --- Notes ---------------------------------------------------------------

    private fun noteIntent(db: LocalDb, message: String): String? {
        val m = NOTE_RE.find(message) ?: return null
        db.addNote(m.groupValues[1].trim())
        return "Saved that to your notes. 📝"
    }

    private fun notesListIntent(db: LocalDb, message: String): String? {
        if (!NOTES_LIST_RE.containsMatchIn(message)) return null
        val notes = db.listNotes().take(5)
        if (notes.isEmpty()) {
            return "No notes yet. Say \"remember that …\" and I'll keep it safe."
        }
        val lines = notes.mapIndexed { i, n -> "${i + 1}. ${n.text}" }
        return "Here's what you've saved:\n" + lines.joinToString("\n")
    }

    private fun whenIsIntent(db: LocalDb, message: String): String? {
        val m = WHEN_IS_RE.find(message) ?: return null
        val topic = m.groupValues[1].trim().lowercase()
        val match = db.listReminders().firstOrNull { topic in it.text.lowercase() }
        if (match != null) {
            return "Your $topic: ${friendlyDue(match.due_at)}. I've got it noted. ✅"
        }
        return "I don't have anything about \"$topic\" yet. " +
            "Say \"remind me to …\" and I'll keep it for you."
    }

    private fun folderIntent(db: LocalDb, message: String): String? {
        val m = FOLDER_RE.find(message) ?: return null
        val folder = m.groupValues[1].trim()
        val matches = db.listNotes().filter { it.folder.lowercase() == folder.lowercase() }.take(8)
        if (matches.isNotEmpty()) {
            val lines = matches.mapIndexed { i, n -> "${i + 1}. ${n.text}" }
            return "Your $folder folder:\n" + lines.joinToString("\n")
        }
        val folders = db.listNoteFolders()
        if (folders.isNotEmpty()) {
            return "Nothing in \"${folder.lowercase()}\" yet. Your folders: ${folders.joinToString(", ")}."
        }
        return "You don't have any folders yet. Save a note with a folder name and I'll file it."
    }

    // --- Today / reminders overview ------------------------------------------

    private fun listDayIntent(db: LocalDb, message: String): String? {
        if (!LIST_DAY_RE.containsMatchIn(message)) return null
        val reminders = db.listReminders().take(5)
        if (reminders.isEmpty()) return "Nothing due right now. Nice and calm. 😌"
        val lines = reminders.map { "• ${it.text} (${friendlyDue(it.due_at)})" }
        return "Here's what's coming up:\n" + lines.joinToString("\n")
    }

    // --- Routines --------------------------------------------------------------

    private fun routineIntent(db: LocalDb, message: String): String? {
        val m = ROUTINE_RE.find(message) ?: return null
        val name = m.groupValues[1].trim().lowercase()
        val routines = db.listRoutines()
        if (name.isEmpty() || name == "my" || name == "s") {
            if (routines.isEmpty()) {
                return "No routines yet. Make one in the Routines tab and I'll walk you through it."
            }
            val names = routines.joinToString(", ") { it.name }
            return "Your routines: $names. Say one of them plus \"routine\" to walk through it."
        }
        for (routine in routines) {
            if (routine.name.lowercase() == name) {
                val steps = routine.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
                return "Your ${routine.name} routine — one step at a time:\n$steps\nYou've got this. 💪"
            }
        }
        if (routines.isNotEmpty()) {
            val names = routines.joinToString(", ") { it.name }
            return "I don't have a routine called \"$name\". Yours are: $names."
        }
        return "No routines yet. Make one in the Routines tab and I'll walk you through it."
    }

    // --- Pacing / energy (everyday brain-injury questions) ------------------

    private fun pacingIntent(message: String): String? =
        if (PACING_RE.containsMatchIn(message)) PACING_REPLY else null

    // --- Stretching (gentle movement self-care) ----------------------------

    /** If the user made their OWN stretching routine, walk through it and
     *  still attach the tips; otherwise just give the tips. The routine
     *  lookup is best-effort (runCatching): tips must NEVER depend on the
     *  database being healthy — this is an answer, not a lookup (P17). */
    /** Body-part questions ("show me a foot stretch") get that stretch,
     *  not the same general list every time. Null when this isn't a
     *  stretch question. The general list is for a vague ask. */
    internal fun stretchReply(message: String): String? {
        if (!STRETCHING_RE.containsMatchIn(message)) return null
        for ((part, reply) in BODY_STRETCHES) {
            if (Regex("""\b$part\b""", RegexOption.IGNORE_CASE).containsMatchIn(message)) {
                return reply
            }
        }
        return STRETCHING_REPLY
    }

    private fun stretchingIntent(db: LocalDb, message: String, modelReady: Boolean): String? {
        if (stretchReply(message) == null) return null
        val namesARoutine = ROUTINE_RE.containsMatchIn(message)
        // The downloaded brain answers real stretch questions. The canned
        // full-body list is only for a vague ask when that brain isn't here.
        // "stretching routine" stays local so it doesn't get scolded as a
        // missing routine.
        if (modelReady && !namesARoutine) return null
        val specific = stretchReply(message)!!
        if (specific != STRETCHING_REPLY) return specific
        val own = runCatching {
            db.listRoutines().firstOrNull {
                it.name.lowercase() in listOf("stretch", "stretches", "stretching")
            }
        }.getOrNull()
        if (own != null) {
            val steps = own.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
            return "Your ${own.name} routine — one step at a time:\n$steps\n\n" + STRETCHING_REPLY
        }
        return specific
    }

    // --- Time / date / weather / news (device-local answers) ----------------

    private fun timeIntent(message: String): String? =
        if (TIME_RE.containsMatchIn(message)) {
            "It's " + java.time.LocalTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH))
                .lowercase(java.util.Locale.ENGLISH) + " right now."
        } else {
            null
        }

    private fun dateIntent(message: String): String? =
        if (DATE_RE.containsMatchIn(message)) {
            "Today is " + java.time.LocalDate.now().format(
                java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d", java.util.Locale.ENGLISH),
            ) + "."
        } else {
            null
        }

    private fun weatherIntent(message: String): String? =
        if (WEATHER_RE.containsMatchIn(message)) {
            "I can't check live weather on my own yet — your phone's weather app or widget " +
                "will have it. Or turn on Ghost Mode in Settings and say \"search for weather " +
                "in your area\" — it looks things up privately, and nothing is sent unless you " +
                "say yes. 💙"
        } else {
            null
        }

    private fun newsIntent(message: String): String? =
        if (NEWS_RE.containsMatchIn(message)) {
            "I don't fetch the news on my own — your favorite news app is the best place for " +
                "that. Or with Ghost Mode (Settings → Private web search) you can say \"search " +
                "for today's headlines\" and I'll look privately."
        } else {
            null
        }

    // --- Overstimulation / calm mode -------------------------------------------

    private fun overloadIntent(message: String): String? =
        if (OVERLOAD_RE.containsMatchIn(message)) OVERLOAD_REPLY else null

    // --- Small talk / guidance ---------------------------------------------------

    private fun greetingIntent(message: String): String? =
        if (GREETING_RE.containsMatchIn(message)) {
            "Hello! 😊 What can I do for you — set a reminder, save a note, " +
                "walk through a routine, or help with paperwork?"
        } else {
            null
        }

    private fun thanksIntent(message: String): String? =
        if (THANKS_RE.containsMatchIn(message)) "Anytime. I'm always here. 💙" else null

    private fun helpIntent(message: String): String? =
        if (HELP_RE.containsMatchIn(message)) {
            "I can:\n" +
                "• Remind you — \"remind me to take meds at 6 pm\"\n" +
                "• Remember things — \"remember that my red folder has my forms\"\n" +
                "• Show your day — \"what's on today\"\n" +
                "• Walk through routines — \"morning routine\"\n" +
                "• Help with paperwork — the Forms tab\n" +
                "One thing at a time is absolutely fine."
        } else {
            null
        }
}
