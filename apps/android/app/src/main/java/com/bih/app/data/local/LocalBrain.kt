package com.bih.app.data.local

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// The on-device brain — a Kotlin port of services/api/app/assistant.py
// (plus the crisis check from main.py). Reminders, notes, routines and
// the crisis reply work with NO server and NO network.
//
// Open questions are not answered here. They go to the on-device model,
// or to NO_MODEL when that file is not on the phone. No topic scripts.
//
// Rules that stay:
// - Crisis detection runs FIRST and always wins.
// - Real actions (save a reminder, read notes, walk a saved routine)
//   beat free-form chat.
// - Friendly 12-hour times ("6:00 pm"), never 24-hour (accessibility).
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

    // A command may start with a short polite lead-in. The rest of the
    // message has to be the command itself. A question that merely
    // contains "to do", "today", or "note" is not a command.
    private const val LEAD = """(?:please |can you |could you )?"""

    // The phone's own clock. The whole message is the question.
    private val TIME_RE = Regex(
        "^$LEAD(?:what time is it|what'?s the time)\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val DATE_RE = Regex(
        "^$LEAD(?:what'?s the date|what day is it(?: today)?|what'?s today)\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )

    /** Open question, and the bigger brain is not on the phone. The only
     *  canned line for a question this brain does not act on. */
    const val NO_MODEL =
        "I can't answer that open question yet — my bigger brain isn't on this phone. " +
            "Open Settings and tap \"Download my brain\". It stays on your phone, and " +
            "nothing is sent away. I can still set reminders, save notes, and walk through routines."

    // --- Intent patterns (ports — same order as assistant.py match_intent) ---
    private val NOTE_RE = Regex(
        "^$LEAD(?:remember that|note down(?: that)?|note that|write down|make a note(?: that)?)[:\\s]+(.+)${'$'}",
        RegexOption.IGNORE_CASE,
    )
    // "to do" used to match any question. Only a whole-message list command.
    private val LIST_DAY_RE = Regex(
        "^$LEAD(?:" +
            "what'?s due(?: today| tomorrow)?|" +
            "what(?:'s| is) due(?: today| tomorrow)?|" +
            "what(?:'s| is) on(?: (?:today|tomorrow|my day|my list))?|" +
            "what do i have(?: (?:on )?today)?|" +
            "what do i need to do(?: today)?|" +
            "show(?: me)? my reminders|" +
            "list my reminders|" +
            "my reminders|" +
            "what'?s my day|" +
            "my day" +
            ")\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val FOLDER_RE = Regex(
        "^$LEAD(?:show me )?what(?:'s| is) in (?:my |the )?(\\w[\\w -]*?) folder\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val NOTES_LIST_RE = Regex(
        "^$LEAD(?:show(?: me)? |read )?(?:my notes|read my notes|what did i ask you to remember|what have i saved)\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val LIST_ROUTINES_RE = Regex(
        "^$LEAD(?:my routines?|show(?: me)? my routines?|list my routines?|what are my routines)\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val ROUTINE_RE = Regex(
        "^$LEAD(?:show(?: me)? |start |walk me through )?(?:my |the )?(\\w+(?: \\w+){0,2}) routine\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    // "my" or "the" is required, and the topic stays a short name.
    private val WHEN_IS_RE = Regex(
        "^$LEAD(?:what time is|when is|when'?s) (?:my |the )(.+?)\\??\\s*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val WHEN_IS_BLOCKED = Regex(
        """\b(usually|worse|better|best|tips?|help|should|after|during|before|time|way|do|for|with|about|good|right)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val IN_MINUTES_RE = Regex(
        """\bin (\d+) (seconds|minutes|hours)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val LEAD_STRIP = Regex(
        """^(?:(?:please|can you|could you|i (?:need|want)(?: you)? to|i'd like(?: you)? to)\s+)+""",
        RegexOption.IGNORE_CASE,
    )
    private val NUDGE_RE = Regex(
        """^(?:wake me(?: up)?|ping me|alert me|buzz me)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val REMIND_START_RE = Regex(
        """^(?:remind me\s+(?:to|about|in|at|for)|remember to)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val KIND_RE = Regex(
        """\b(?:reminders?|timers?|alarms?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private const val COURTESY = """please|pls|thanks|thank you|for me|now"""
    private val CANCEL_RE = Regex(
        """^(?:cancel|delete|stop|drop|clear|never mind)\s+""" +
            """(?:all|that|this|my last|the last|last|my|the)?\s*""" +
            """(?:reminder|timer|alarm)s?\b""",
        RegexOption.IGNORE_CASE,
    )
    private val SCHEDULE_START_RE = Regex(
        """^(?:(?:set|start|begin|add|create|make|schedule)\b|""" +
            """(?:a |an |the )?(?:reminder|timer|alarm)s?\b|""" +
            """\d+\b|""" +
            """(?:one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|""" +
            """thirteen|fourteen|fifteen|twenty|thirty|forty|fifty|sixty|ninety|half|a|an)\b)""",
        RegexOption.IGNORE_CASE,
    )
    private val RECALL_ROUTINE_RE = Regex(
        "^$LEAD(?:" +
            "remind me about (?:my |the )?routines?|" +
            "remind me what (?:my |the )?routines? are|" +
            "what(?:'s| is| are) (?:my |the )?routines?|" +
            "show(?: me)? (?:my |the )?routines?" +
            ")\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val RECALL_NOTES_RE = Regex(
        "^$LEAD(?:" +
            "remind me what I (?:wrote|saved|noted)|" +
            "remind me about (?:my |the )?notes?|" +
            "what did I (?:write|save|note)" +
            ")\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val RECALL_REMINDERS_RE = Regex(
        "^$LEAD(?:" +
            "remind me about (?:my |the )?reminders?|" +
            "remind me what (?:my |the )?reminders? are" +
            ")\\s*[.!?]*${'$'}",
        RegexOption.IGNORE_CASE,
    )
    private val AT_TIME_RE = Regex(
        """\bat (\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE,
    )
    private val TOMORROW_RE = Regex("""\btomorrow\b""", RegexOption.IGNORE_CASE)

    /** Crisis first — always. Then actions that read or write the user's
     *  own reminders, notes, and routines, plus the phone's clock. Returns
     *  null for everything else so chat can ask the on-device model. */
    fun respond(db: LocalDb, message: String): BrainReply? {
        val text = message.trim()
        if (CRISIS_RE.containsMatchIn(text)) {
            return BrainReply(CRISIS_REPLY, isSafety = true)
        }
        return matchIntent(db, text)?.let { BrainReply(it) }
    }

    private fun matchIntent(db: LocalDb, message: String): String? {
        // Recall before scheduling, so "remind me about my routine?" reads
        // the routine instead of creating a reminder.
        recallIntent(db, message)?.let { return it }
        cancelIntent(db, message)?.let { return it }
        scheduleIntent(db, message)?.let { return it }
        noteIntent(db, message)?.let { return it }
        timeIntent(message)?.let { return it }
        dateIntent(message)?.let { return it }
        whenIsIntent(db, message)?.let { return it }
        folderIntent(db, message)?.let { return it }
        listDayIntent(db, message)?.let { return it }
        notesListIntent(db, message)?.let { return it }
        routineIntent(db, message)?.let { return it }
        return null
    }

    // --- Friendly time parsing (port of parse_due + _extract_time) -----------

    /** Accepts "6 pm", "6:30 p.m.", "18:00", "in 30 minutes", "tomorrow at
     *  9 am". Returns null when anything is left over we don't understand —
     *  better to ask than to guess the wrong time. */
    fun parseDue(text: String): LocalDateTime? {
        var t = FriendlyTime.normalize(text.trim())
        if (t.isEmpty()) return null
        // "p.m." → "pm"
        t = Regex("""\b([ap])\.m\.""", RegexOption.IGNORE_CASE)
            .replace(t) { m -> m.groupValues[1] + "m" }
        // "tomorrow 9 am" → "tomorrow at 9 am" (the Today screen itself
        // suggests this format — bug fix port 2026-11-30).
        Regex("""^(tomorrow|today)\s+(.+)${'$'}""", RegexOption.IGNORE_CASE).find(t)?.let { m ->
            val rest = m.groupValues[2].trim()
            val clock = if (rest.startsWith("at ", ignoreCase = true)) rest else "at $rest"
            t = "${m.groupValues[1]} $clock"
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
        var text = FriendlyTime.normalize(textIn)
        var due: LocalDateTime? = null

        IN_MINUTES_RE.find(text)?.let { m ->
            val amount = m.groupValues[1].toLong()
            val unit = m.groupValues[2].lowercase()
            due = when {
                unit.startsWith("second") -> now.plusSeconds(amount)
                unit.startsWith("hour") -> now.plusHours(amount)
                else -> now.plusMinutes(amount)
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

    // --- Timers and recall (before creating a new reminder) -------------------

    private fun durationLabel(duration: java.time.Duration): String {
        val seconds = duration.seconds
        return when {
            seconds >= 3600 && seconds % 3600 == 0L -> {
                val hours = seconds / 3600
                if (hours == 1L) "1 hour" else "$hours hours"
            }
            seconds >= 60 && seconds % 60 == 0L -> {
                val minutes = seconds / 60
                if (minutes == 1L) "1 minute" else "$minutes minutes"
            }
            seconds == 1L -> "1 second"
            else -> "$seconds seconds"
        }
    }

    /** A whole-message request to set a reminder, timer, or alarm.
     *  Questions that only mention those words are left for the model. */
    private fun looksLikeSchedule(body: String): Boolean {
        if (NUDGE_RE.containsMatchIn(body) || REMIND_START_RE.containsMatchIn(body)) return true
        if (!KIND_RE.containsMatchIn(body)) return false
        val asking = body.trimEnd().endsWith("?") &&
            !Regex(
                """^(?:set|start|begin|add|create|make|schedule|reminder|timer|alarm)\b""",
                RegexOption.IGNORE_CASE,
            ).containsMatchIn(body)
        if (asking) return false
        return SCHEDULE_START_RE.containsMatchIn(body)
    }

    /** The thing to be reminded about, with the command and the time removed. */
    private fun taskFrom(body: String): String {
        var text = FriendlyTime.normalize(body)
        text = Regex(
            """(?:\bin\s+)?\d+\s+(?:seconds|minutes|hours)\b""",
            RegexOption.IGNORE_CASE,
        ).replace(text, " ")
        text = Regex(
            """\bat\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)?\b""",
            RegexOption.IGNORE_CASE,
        ).replace(text, " ")
        text = Regex("""\b(?:tomorrow|today)\b""", RegexOption.IGNORE_CASE).replace(text, " ")
        while (true) {
            val next = text
                .replace(
                    Regex(
                        """^\s*(?:set|start|begin|add|create|make|schedule)\s+(?:a |an |the )?""",
                        RegexOption.IGNORE_CASE,
                    ),
                    "",
                )
                .replace(
                    Regex("""^\s*(?:remind me|remember to)\s+""", RegexOption.IGNORE_CASE),
                    "",
                )
                .replace(
                    Regex(
                        """^\s*(?:a |an |the )?(?:reminders?|timers?|alarms?)\s+""",
                        RegexOption.IGNORE_CASE,
                    ),
                    "",
                )
                .replace(Regex("""^\s*(?:$COURTESY)\s+""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s+(?:$COURTESY)\s*$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""^\s*(?:$COURTESY)\s*$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""^\s*(?:to|for|in|about|up)\s+""", RegexOption.IGNORE_CASE), "")
            if (next == text) break
            text = next
        }
        text = KIND_RE.replace(text, " ")
        text = Regex("""\s+\b(?:to|for|in|about|up)$""", RegexOption.IGNORE_CASE).replace(text, " ")
        text = Regex("""^\s*(?:$COURTESY)\s*$""", RegexOption.IGNORE_CASE).replace(text, "")
        text = Regex("""\s+(?:$COURTESY)\s*$""", RegexOption.IGNORE_CASE).replace(text, "")
        return text.replace(Regex("""\s{2,}"""), " ").trim(' ', ',', '.', '-')
    }

    /** "6-minute" for a reply, "6 minute" for the saved title. */
    private fun spanWords(duration: java.time.Duration, hyphen: Boolean): String {
        val seconds = duration.seconds
        val (count, unit) = when {
            seconds >= 3600 && seconds % 3600 == 0L -> seconds / 3600 to "hour"
            seconds >= 60 && seconds % 60 == 0L -> seconds / 60 to "minute"
            else -> seconds to "second"
        }
        val join = if (hyphen) "-" else " "
        return "$count$join$unit"
    }

    private fun clockOnly(due: LocalDateTime): String =
        due.format(TIME_FMT).removePrefix("0").lowercase(Locale.ENGLISH)

    private fun cancelIntent(db: LocalDb, message: String): String? {
        val body = LEAD_STRIP.replace(message.trim().trimEnd('.', '!', '?'), "").trim()
        val match = CANCEL_RE.find(body) ?: return null
        val after = body.substring(match.range.last + 1).trim()
        val follow = Regex("""^and\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(after)?.groupValues?.get(1)?.trim()
        val all = Regex("""\ball\b""", RegexOption.IGNORE_CASE).containsMatchIn(match.value)
        val open = db.listReminders()
        val targets = when {
            open.isEmpty() -> emptyList()
            all -> open
            else -> listOf(open.maxBy { it.id })
        }
        val canceled = if (targets.isEmpty()) {
            "You don't have a reminder to cancel."
        } else {
            val line = if (targets.size == 1) {
                val one = targets[0]
                "Canceled \"${one.text}\" — ${friendlyDue(one.due_at)}."
            } else {
                val names = targets.joinToString("; ") { "\"${it.text}\" (${friendlyDue(it.due_at)})" }
                "Canceled ${targets.size} reminders: $names."
            }
            targets.forEach { db.deleteReminder(it.id) }
            line
        }
        if (follow != null) {
            val scheduled = scheduleIntent(db, follow)
            if (scheduled != null) return "$canceled $scheduled"
        }
        return canceled
    }

    private fun scheduleIntent(db: LocalDb, message: String): String? {
        val body = LEAD_STRIP.replace(message.trim().trimEnd('.', '!', '?'), "").trim()
        if (!looksLikeSchedule(body)) return null
        val duration = FriendlyTime.duration(body)
        val (clockDue, _) = extractTime(body)
        val due = if (duration != null) {
            FriendlyTime.plus(LocalDateTime.now(), duration)
        } else {
            clockDue
        }
        val task = taskFrom(body)
        if (due == null) {
            val label = task.ifBlank { "that" }
            return "Okay — \"$label\". When should I remind you? " +
                "For example: \"in five minutes\", \"in 45 minutes\", or \"at 6:15 pm\"."
        }
        if (task.isBlank()) {
            val askedReminder = Regex("""\breminders?\b""", RegexOption.IGNORE_CASE).containsMatchIn(body)
            if (askedReminder && duration != null) {
                val title = "${spanWords(duration, hyphen = false)} reminder"
                db.addReminder(title, due.toString())
                return "Done! ${spanWords(duration, hyphen = true)} reminder set for ${clockOnly(due)}."
            }
            db.addReminder("Timer", due.toString())
            val lead = if (duration != null) "Timer set for ${durationLabel(duration)}." else "Timer set."
            return "$lead I'll remind you — ${friendlyTime(due)}."
        }
        db.addReminder(task, due.toString())
        return "Done! I'll remind you to $task — ${friendlyTime(due)}."
    }

    private fun recallIntent(db: LocalDb, message: String): String? {
        if (RECALL_ROUTINE_RE.containsMatchIn(message)) {
            val routines = db.listRoutines()
            if (routines.isEmpty()) {
                return "No routines yet. Make one in the Routines tab and I'll walk you through it."
            }
            return routines.joinToString("\n\n") { routine ->
                val steps = routine.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
                "Your ${routine.name} routine:\n$steps"
            }
        }
        if (RECALL_NOTES_RE.containsMatchIn(message)) return notesListIntent(db, "my notes")
        if (RECALL_REMINDERS_RE.containsMatchIn(message)) return listDayIntent(db, "my reminders")
        return null
    }

    // --- Reminders -----------------------------------------------------------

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
        val topic = m.groupValues[1].trim().trimEnd('?', '.', '!').lowercase()
        if (topic.isEmpty() || WHEN_IS_BLOCKED.containsMatchIn(topic)) return null
        if (topic.split(Regex("""\s+""")).size > 4) return null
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
        val routines = db.listRoutines()
        if (LIST_ROUTINES_RE.containsMatchIn(message)) {
            if (routines.isEmpty()) {
                return "No routines yet. Make one in the Routines tab and I'll walk you through it."
            }
            val names = routines.joinToString(", ") { it.name }
            return "Your routines: $names. Say one of them plus \"routine\" to walk through it."
        }
        val m = ROUTINE_RE.find(message) ?: return null
        val name = m.groupValues[1].trim().lowercase()
        if (name.isEmpty()) {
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

    // --- Clock (the phone's own time, not a script) --------------------------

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

}
