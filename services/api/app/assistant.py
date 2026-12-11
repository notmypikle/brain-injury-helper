"""B.I.H.'s conversational assistant — local, private, free.

USER FEEDBACK (2026-11-10): "B.I.H. only repeats what I asked it. We
definitely have to fix that." This module replaces the placeholder echo
with real help: the assistant USES B.I.H.'s own features (reminders,
notes, routines) and answers in short, calm sentences (low cognitive
load — see docs/IMPLEMENTATION_PLAN.md).

No LLM, no network, no cost. Crisis detection happens BEFORE this module
is called (in main.py) and always wins. An on-device LLM (Gemini Nano /
LiteRT) is queued in PROJECT_STATUS.md as a later upgrade for free-form
conversation; everything here keeps working as the tool-use layer either
way.
"""

import re
import sqlite3
from datetime import datetime, timedelta

from . import db, llm

# A command may start with a short polite lead-in. The rest of the
# message has to be the command. "what to do for a leg cramp" is not
# a request to list reminders.
_LEAD = r"(?:please |can you |could you )?"

REMINDER_RE = re.compile(
    rf"^{_LEAD}(?:remind me (?:to|about)|remember to) (.+)$", re.IGNORECASE
)
NOTE_RE = re.compile(
    rf"^{_LEAD}(?:remember that|note down(?: that)?|note that|write down|make a note(?: that)?)[:\s]+(.+)$",
    re.IGNORECASE,
)
LIST_DAY_RE = re.compile(
    rf"^{_LEAD}(?:"
    r"what'?s due(?: today| tomorrow)?|"
    r"what(?:'s| is) due(?: today| tomorrow)?|"
    r"what(?:'s| is) on(?: (?:today|tomorrow|my day|my list))?|"
    r"what do i have(?: (?:on )?today)?|"
    r"what do i need to do(?: today)?|"
    r"show(?: me)? my reminders|"
    r"list my reminders|"
    r"my reminders|"
    r"what'?s my day|"
    r"my day"
    r")\s*[.!?]*$",
    re.IGNORECASE,
)
# Folder recall (2026-11-11): "what's in my Legal folder?"
FOLDER_RE = re.compile(
    rf"^{_LEAD}(?:show me )?what(?:'s| is) in (?:my |the )?(\w[\w -]*?) folder\s*[.!?]*$",
    re.IGNORECASE,
)
NOTES_LIST_RE = re.compile(
    rf"^{_LEAD}(?:show(?: me)? |read )?(?:my notes|read my notes|what did i ask you to remember|what have i saved)\s*[.!?]*$",
    re.IGNORECASE,
)
LIST_ROUTINES_RE = re.compile(
    rf"^{_LEAD}(?:my routines?|show(?: me)? my routines?|list my routines?|what are my routines)\s*[.!?]*$",
    re.IGNORECASE,
)
ROUTINE_RE = re.compile(
    rf"^{_LEAD}(?:show(?: me)? |start |walk me through )?(?:my |the )?(\w+(?: \w+){{0,2}}) routine\s*[.!?]*$",
    re.IGNORECASE,
)
WHEN_IS_RE = re.compile(
    rf"^{_LEAD}(?:what time is|when is|when'?s) (?:my |the )(.+?)\??\s*$",
    re.IGNORECASE,
)
WHEN_IS_BLOCKED = re.compile(
    r"\b(usually|worse|better|best|tips?|help|should|after|during|before|time|way|do|for|with|about|good|right)\b",
    re.IGNORECASE,
)
IN_MINUTES_RE = re.compile(r"\bin (\d+) (minute|hour)s?\b", re.IGNORECASE)
AT_TIME_RE = re.compile(r"\bat (\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b", re.IGNORECASE)
TOMORROW_RE = re.compile(r"\btomorrow\b", re.IGNORECASE)


def parse_due(text: str) -> datetime | None:
    """Friendly times for the reminder form (user hit a 422 typing
    '6:30 p.m.' on 2026-11-11 — nobody should have to type ISO 8601).
    Accepts '6 pm', '6:30 p.m.', '18:00', 'in 30 minutes', 'tomorrow
    at 9 am'. Returns None when anything is left over we don't
    understand — better to ask than to guess the wrong time."""
    t = text.strip()
    if not t:
        return None
    t = re.sub(r"(?i)\b([ap])\.m\.", r"\1m", t)  # p.m. → pm
    # Bug fix 2026-11-30: the Today screen itself suggests "tomorrow 9 am"
    # but the bare time after tomorrow/today was rejected (422). Normalize
    # it to the "at" form the time engine understands.
    m = re.match(r"(?i)^(tomorrow|today)\s+(.+)$", t)
    if m:
        rest = m.group(2).strip()
        if not re.match(r"(?i)^at\b", rest):
            rest = f"at {rest}"
        t = f"{m.group(1)} {rest}"
    t = re.sub(r"(?i)\btoday\b", "", t).strip()  # "today" = no date change
    # Reuse the assistant's time engine; a bare '6 pm' parses as 'at 6 pm'.
    if not re.match(r"(?i)^(in |at |tomorrow)", t):
        t = f"at {t}"
    due, leftover = _extract_time(t)
    if due is None or leftover.strip(" ,.-"):
        return None
    return due


def match_intent(message: str, conn: sqlite3.Connection) -> str | None:
    """Try the local tool-use intents. Returns None when nothing matches,
    so the caller can offer the message to the optional local LLM
    (llm.py) before settling for the fallback."""
    message = message.strip()
    for handler in (
        _reminder_intent,
        _note_intent,
        _when_is_intent,
        _folder_intent,
        _list_day_intent,
        _notes_list_intent,
        _routine_intent,
    ):
        reply = handler(message, conn)
        if reply is not None:
            return reply
    return None


def respond(
    message: str,
    conn: sqlite3.Connection,
    history: list[dict] | None = None,
) -> str:
    """Turn a user message into a helpful reply, using local features.

    history: recent conversation sent by the app (optional) — forwarded
    only to the local LLM for context, never stored."""
    reply = match_intent(message, conn)
    if reply is not None:
        return reply
    # Optional local LLM (llm.py — opt-in via BIH_LLM_MODEL) for free-form
    # conversation. Nothing is stored server-side, and if the model is off
    # or unreachable we fall back to the rule-based reply (risk P9).
    return llm.chat(message, history) or _fallback()


def fallback_reply() -> str:
    return _fallback()


# --- Reminders -------------------------------------------------------------

def _reminder_intent(message: str, conn: sqlite3.Connection) -> str | None:
    m = REMINDER_RE.search(message)
    if not m:
        return None
    due, task = _extract_time(m.group(1).strip())
    if due is None:
        return (
            f'Okay — "{task}". When should I remind you? '
            'For example: "in 30 minutes" or "at 6 pm".'
        )
    db.add_reminder(conn, task, due.strftime("%Y-%m-%dT%H:%M:%S"))
    return f"Done! I'll remind you to {task} — {_friendly_time(due)}."


def _extract_time(text: str) -> tuple[datetime | None, str]:
    """Pull a time phrase out of the task text. Returns (due, task)."""
    now = datetime.now()
    due: datetime | None = None

    m = IN_MINUTES_RE.search(text)
    if m:
        amount = int(m.group(1))
        due = now + (timedelta(minutes=amount) if m.group(2).lower().startswith("minute")
                     else timedelta(hours=amount))
        text = (text[: m.start()] + text[m.end():]).strip()

    m = AT_TIME_RE.search(text)
    if m:
        hour = int(m.group(1))
        minute = int(m.group(2) or 0)
        meridiem = (m.group(3) or "").lower()
        if meridiem == "pm" and hour < 12:
            hour += 12
        if meridiem == "am" and hour == 12:
            hour = 0
        if hour <= 23 and minute <= 59:
            due = now.replace(hour=hour, minute=minute, second=0, microsecond=0)
            # Bug fix 2026-11-30: don't roll forward when "tomorrow" is
            # also present — the tomorrow step below already moves the
            # date, so rolling here too scheduled TWO days out.
            if due <= now and not TOMORROW_RE.search(text):
                due += timedelta(days=1)
            text = (text[: m.start()] + text[m.end():]).strip()

    if TOMORROW_RE.search(text):
        base = due or now.replace(hour=9, minute=0, second=0, microsecond=0)
        due = base + timedelta(days=1)
        text = TOMORROW_RE.sub("", text).strip()

    return due, re.sub(r"\s{2,}", " ", text).strip(" ,.-")


# --- Notes -----------------------------------------------------------------

def _note_intent(message: str, conn: sqlite3.Connection) -> str | None:
    m = NOTE_RE.search(message)
    if not m:
        return None
    db.add_note(conn, m.group(1).strip())
    return "Saved that to your notes. 📝"


def _notes_list_intent(message: str, conn: sqlite3.Connection) -> str | None:
    if not NOTES_LIST_RE.search(message):
        return None
    notes = db.list_notes(conn)[:5]
    if not notes:
        return "No notes yet. Say \"remember that …\" and I'll keep it safe."
    lines = [f"{i}. {n['text']}" for i, n in enumerate(notes, 1)]
    return "Here's what you've saved:\n" + "\n".join(lines)


def _when_is_intent(message: str, conn: sqlite3.Connection) -> str | None:
    """'What time is my appointment?' → look it up in reminders."""
    m = WHEN_IS_RE.search(message)
    if not m:
        return None
    topic = m.group(1).strip().rstrip("?.!").lower()
    if not topic or WHEN_IS_BLOCKED.search(topic) or len(topic.split()) > 4:
        return None
    matches = [r for r in db.list_reminders(conn) if topic in r["text"].lower()]
    if matches:
        return f"Your {topic}: {_friendly_due(matches[0]['due_at'])}. I've got it noted. ✅"
    return (f"I don't have anything about \"{topic}\" yet. "
            f"Say \"remind me to …\" and I'll keep it for you.")


def _folder_intent(message: str, conn: sqlite3.Connection) -> str | None:
    """'What's in my Legal folder?' → list that folder's notes."""
    m = FOLDER_RE.search(message)
    if not m:
        return None
    folder = m.group(1).strip().lower()
    matches = [n for n in db.list_notes(conn) if n["folder"].lower() == folder][:8]
    if matches:
        lines = [f"{i}. {n['text']}" for i, n in enumerate(matches, 1)]
        return f"Your {m.group(1).strip()} folder:\n" + "\n".join(lines)
    folders = db.list_note_folders(conn)
    if folders:
        names = ", ".join(folders)
        return f"Nothing in \"{folder}\" yet. Your folders: {names}."
    return "You don't have any folders yet. Save a note with a folder name and I'll file it."


# --- Today / reminders overview -------------------------------------------

def _list_day_intent(message: str, conn: sqlite3.Connection) -> str | None:
    if not LIST_DAY_RE.search(message):
        return None
    reminders = db.list_reminders(conn)[:5]
    if not reminders:
        return "Nothing due right now. Nice and calm. 😌"
    lines = [f"• {r['text']} ({_friendly_due(r['due_at'])})" for r in reminders]
    return "Here's what's coming up:\n" + "\n".join(lines)


def _friendly_time(due: datetime) -> str:
    """12-hour clock with am/pm — user feedback 2026-11-11: 24-hour
    'military' time is harder to read (accessibility)."""
    return due.strftime("%d %b at ") + due.strftime("%I:%M %p").lstrip("0").lower()


def _friendly_due(due_at: str) -> str:
    try:
        return _friendly_time(datetime.fromisoformat(due_at))
    except ValueError:
        return due_at


# --- Routines ---------------------------------------------------------------

def _routine_intent(message: str, conn: sqlite3.Connection) -> str | None:
    routines = db.list_routines(conn)
    if LIST_ROUTINES_RE.search(message):
        if not routines:
            return "No routines yet. Make one in the Routines tab and I'll walk you through it."
        names = ", ".join(r["name"] for r in routines)
        return f"Your routines: {names}. Say one of them plus \"routine\" to walk through it."
    m = ROUTINE_RE.search(message)
    if not m:
        return None
    name = m.group(1).strip().lower()
    if name == "":
        if not routines:
            return "No routines yet. Make one in the Routines tab and I'll walk you through it."
        names = ", ".join(r["name"] for r in routines)
        return f"Your routines: {names}. Say one of them plus \"routine\" to walk through it."
    for routine in routines:
        if routine["name"].lower() == name:
            steps = "\n".join(f"{i}. {s}" for i, s in enumerate(routine["steps"], 1))
            return f"Your {routine['name']} routine — one step at a time:\n{steps}\nYou've got this. 💪"
    if routines:
        names = ", ".join(r["name"] for r in routines)
        return f"I don't have a routine called \"{name}\". Yours are: {names}."
    return "No routines yet. Make one in the Routines tab and I'll walk you through it."


def _fallback() -> str:
    return (
        "I can't answer that open question from a script. "
        "On the phone, open Settings and tap \"Download my brain\". "
        "It stays on the phone, and nothing is sent away. "
        "I can still set reminders, save notes, and walk through routines."
    )
