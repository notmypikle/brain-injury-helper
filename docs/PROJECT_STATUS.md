# Project Status — B.I.H.

*Where the project stands and what's next. Update this file at the end of
every work session so the next session can pick up without re-discovery.*

Last updated: 2026-12-12

## 📋 v0.5.15 — My Answers, tap to fill (2026-12-12)
Tap the accessibility button, then **My Answers**. A floating drawer
lists what is saved in My details and in each form's "Answers this
form will ask for". Tap a row to drop that answer into the box that
was focused. If the page will not take it, the words are copied and
the screen says to tap the box and Paste. Each row also has Copy.
Password and payment boxes are left alone. Nothing is submitted.
The drawer only looks at the screen when it opens or a row is tapped,
so scrolling in other apps still does not wake B.I.H.

versionCode 24 / 0.5.15. The debug signing key is unchanged
(`BIH_DEBUG_KEYSTORE` stays unset), so this installs over v0.5.14.

## 🔋 v0.5.14 — let the phone rest (2026-12-12)
The on-device brain unloads after 4 quiet minutes, and when B.I.H.
leaves the screen. It stays loaded while a reply is being written,
while a brain file is downloading, and while Talk is on. The next
open question loads it again.

The accessibility service no longer wakes up on every scroll and
keystroke in other apps. The accessibility button, Read Lens, and
autofill still run only when you ask.

Read replies aloud stays off until you turn it on, in Chat or in
Settings, and it remembers. Talk no longer keeps the screen awake
unless you turn that on in Settings. Speech and read-aloud let go of
the microphone and the speaker when you leave, or after they have
been quiet.

versionCode 23 / 0.5.14. The debug signing key is unchanged
(`BIH_DEBUG_KEYSTORE` stays unset), so this installs over v0.5.13.

## 🧹 v0.5.13 — cancel a reminder, and ignore "please" (2026-12-12)
"Set a 6 minute reminder please" no longer saves the word "please"
as the reminder. "Cancel that reminder" really removes it, including
its alarm, and "cancel that reminder and set a reminder to drink
water im 5 minutes" does both. "im 5 minutes" is read as "in 5
minutes". versionCode 22 / 0.5.13. The debug signing key is unchanged.

## ⏱️ v0.5.12 — every way to ask for a reminder (2026-12-12)
"Set a 6 minute reminder to drink water" and the other everyday ways
to ask ("add a reminder", "set an alarm for 6 minutes", "wake me up
in 6 minutes", "6 minute timer") are handled on the phone. They no
longer fall through to a reply that says to use the Clock app. The
bottom tabs use a slightly smaller label so "Routines" and "Settings"
fit without the last letter being cut off. versionCode 21 / 0.5.12.
The debug signing key is unchanged.

## 🧒 v0.5.11 — times, routines, and form checklists (2026-12-12)
"in five minutes" and "set a timer for 5 minutes" now set that exact
time, including spelled-out numbers and short forms like "20 min".
A failed exact alarm no longer stops the reminder. "Remind me about
my routine?" reads the saved routine instead of making a new reminder.
Paperwork checklists have tappable boxes that stay checked, and each
guide lists the answers that form will ask for. Bottom tab names stay
on one line. versionCode 20 / 0.5.11. The debug signing key is unchanged.

## 🔙 v0.5.10 — back returns to the screen you left (2026-12-11)
The back button and back gesture used to jump to Chat from any tab,
because each tab tap cleared the history. They now return one screen
at a time: Settings after Today goes back to Today, then to Chat.
Back from Chat still leaves the app. A form, a checklist, My details,
and the add-routine card close themselves first. Words you typed are
kept when you come back. The debug APK is still signed with the
committed debug key, and versionCode 19 is higher than 0.5.9, so it
installs over that APK. versionCode 19 / 0.5.10.

## 📋 v0.5.9 — a tip question is not a to-do list (2026-12-11)
"can you give me a few tips on what to do for a leg cramp" was answered
"Nothing due right now." The today-list rule matched the words "to do"
inside the question, before the brain saw it. A command now has to be
the whole message: "what's due", "show my reminders", "remind me to …".
A question that only contains those words goes to the brain. The 988
check still runs first. versionCode 18 / 0.5.9.

## 💬 v0.5.8 — a hello stays a hello (2026-12-11)
On Qwen3 4B, typing "hi" came back as "Check your phone. Look for
messages. Open apps..." The ChatML template in that brain file was
already wrapping the system turn, and thinking was already switched
off. The system words were the problem: they said "No greeting. Start
with what to do. Give concrete steps," so a hello was treated as a
task. Small talk now gets one or two friendly sentences. A real
question still gets only the steps that fit it. Notes, reminders, and
routines are still not copied into the prompt. Qwen3 sampling for a
reply with thinking off is temperature 0.7, top-p 0.9, top-k 20.
Ask B.I.H. has a slim bar: the title, a compact green Too much chip,
and a ⋮ menu. Clear chat, read-aloud, Talk, and Show the last prompt
live in that menu. The typing row is the mic, one line of text, and
send. Hold the mic to start Talk. The 988 crisis reply still runs
before the brain. versionCode 17 / 0.5.8.

## 🔐 v0.5.7 — the brain file is checked (2026-12-10)
Qwen3 4B and LFM3 1.7B now have a pinned SHA-256 from Hugging Face
(the LFS hash of each file). The download adds those bytes up while it
saves them, so the screen does not freeze on a 2.3 GB file. If the
hash does not match, the file is removed and chat says: "The brain
download didn't check out, so I removed it. Please try Download my
brain again." When the check passes, Settings says **Brain: ready ·
verified**. A later open uses a small side note plus the file length,
and reads the whole file again only if that note is missing. Gemma
downloads are still not pinned. versionCode 16 / 0.5.7.

## 🎙️ v0.5.6 — Talk mode (2026-12-10)
Hands-free conversation on Ask B.I.H. The old mic only filled the text box
and waited, on purpose (review the words before send). A wake word was
never built, because an always-on mic fights the privacy model. Talk is a
button she turns on: listen, answer through the same chat, speak, listen
again. The mic stays off while she is being spoken to. Silence of about
12 seconds, "stop" / "goodbye" / "that's all", Stop, Too much, or leaving
the app ends it. versionCode 15 / 0.5.6.
What is still missing for the J.A.R.V.I.S. vision, in a suggested order,
with the files each step would touch:
[What's left to build](JARVIS_VISION.md#whats-left-to-build).

## 🐛 v0.5.5 — chat no longer answers from topic scripts (2026-12-10)
"show me a foot stretch" was matching one hard-coded stretching script
(neck, shoulders, back, legs) before the on-device model ever saw the
question. The same pattern covered pacing, "too much", weather, news,
hello, thanks, and "what can you do". Those scripts are gone. A question
is answered by the on-device model from the words the person typed. With
no model file, every open question gets one line: open Settings and tap
"Download my brain". Chat still sets reminders, saves and reads notes,
lists the day, walks through a saved routine, tells the phone's time and
date, and shows the 988 crisis message. The Too much button still walks
its own calm steps when tapped. No new network call.
On v0.5.4 a finished download still got the stretch script, because that
script ran before the model. The download is the file
`files/models/lfm3-1.7b.litertlm`. Chat looks for that file on every
question, so no restart is required. Settings now says "Brain: ready",
"Brain: not downloaded", or "Brain: failed to load". A file that is there
but is not a usable brain counts as failed, not ready.
Answer quality: the prompt now asks for concrete steps and a doctor line
only when symptoms sound severe. The on-screen greeting is not sent back
to the model. Sampling stays at temperature 0.1 and top-k 50; top-p is 1.0
and the repetition penalty is off. Replies stop at 180 tokens.
Phones with about 3 GB free are offered Qwen3 4B (about 2.3 GB, public
download, CPU on the same LiteRT-LM 0.18.1). LFM3 1.7B stays for tight
memory. Settings shows both sizes and lets her pick. Gemma 3n E4B
(about 4.9 GB, sign-in required) and Llama 3.2 3B (license sign-in)
were left out.
versionCode 14 / 0.5.5. The CI log that said a missing BIH_DEBUG_KEYSTORE
means a fresh debug key was wrong: debug builds use the committed
debug.keystore unless that secret is set. The workflow message now says so,
and the debug build type is pinned to that signing config.

## 🌙 v0.5.4 — Evening Calm (2026-12-10)
Visual refresh only. Evening Calm is the default: warm charcoal
(#161C24), off-white text, 20dp cards, hairline borders, thin icons.
The awareness green stays. On this dark background the original
#1B5E20 is too dark to see, so the accent is #327E36 — the old
secondary #2E7D32 lifted just enough to clear WCAG AA (white text
5.0:1, green on the cards 3.0:1). The light theme is still in the
code, restyled warm off-white with the original #1B5E20. versionCode
13 / 0.5.4. Debug APKs now share apps/android/app/debug.keystore so
sideload updates install over each other unless BIH_DEBUG_* overrides it.

## 🔧 CI follow-up — Robolectric jars (2026-12-10)
The first `main` build after v0.5.3 failed in the launch tests, not in the
app. Robolectric downloads its Android stubs itself, and Maven Central
rejected that download on GitHub Actions, so no debug APK was uploaded.
The release App Bundle job already skipped cleanly (upload key not set).
Gradle now downloads those stubs and the tests read them from a local
folder. versionCode stays 12 / 0.5.3.

## 📦 v0.5.3 — bigger brain actually loads, Play-ready shell (2026-12-10)
The on-device model path and the Play closed-test gaps, in one release.
versionCode 12 / 0.5.3.

**Root cause of the model failure (investigated, not taken from the
report).** The LFM3 1.7B file the app downloads was exported and verified
against LiteRT-LM **0.18.1** (the model card on Hugging Face; the status
note that said 0.19.x was a step ahead of the file). The app shipped
0.16.1. Loading that graph aborted inside native code, which Java cannot
catch, so chat died (v0.5.0, risk P19). v0.5.2 stopped the crash by
refusing to load the file at all (`needsNewerRuntime`), so after a
successful download the model still never answered. A second hazard in
the old loader: it tried the NPU first, and NPU is untested for this
model. The download itself was fine.

**Fix.** Runtime is `litertlm-android:0.18.1` (Kotlin 2.3.21, which can
read the library's metadata). Chat loads on the CPU backend only (the
backend the model card verified). The persona is a system instruction,
not a fake user turn. Before any native call the app checks the file
magic, the format major version, a 64-bit CPU, and free memory. A damaged
file is removed. A wrong-format file is kept and not opened. Low memory,
an unsupported phone, or a loader exception becomes a plain sentence and
the simple brain answers. When a model file is on the phone, that
question is not sent to the helper. The arm64 native library in 0.18.1
is 16 KB-aligned (`Align 0x4000`), which Play requires.

**Play shell, same release.**
- `targetSdk` / `compileSdk` 36. Edge-to-edge is on; screens pad for the
  system bars. No foreground service. Exact alarms stay
  `SCHEDULE_EXACT_ALARM` (user grants them from Today). `USE_EXACT_ALARM`
  is intentionally not requested — Play only allows it for alarm clocks
  and calendars.
- `allowBackup=false`, plus backup and device-transfer rules that exclude
  the whole app data set.
- Paperwork, My details, finished documents, and the reader’s “save to
  notes” now use the on-device database. Autofill and screen-fill read
  that profile, so a Play install with no Termux helper can fill forms.
  Letters still say they are not legal advice.
- Signed App Bundle: `bundleRelease` reads `BIH_UPLOAD_*` from the
  environment. CI builds it only when the secret is set. Debug builds
  use `BIH_DEBUG_*` when those secrets exist, so sideload updates can
  install over each other (I8). No key is in the repo. Steps for the
  owner: `docs/PLAY_RELEASE.md`.

**Verified here:** `testDebugUnitTest` (file/memory/device gates, legal
letter text, launch of MainActivity, a stretching question in chat, a
damaged model file that must not reach native code) and `assembleDebug`.
The 850 MB model was not executed — there is no phone in this environment.

**Owner must still do, on a real phone and in Play Console:** see
`docs/PLAY_RELEASE.md`. Short version: create the upload key and the
stable debug key, enroll in Play App Signing, upload the AAB, then
download LFM3 and ask a free-form question (including in airplane mode),
and open Paperwork with the helper turned off.

## 🚑 v0.5.2 — hotfix: downloaded brain crashed chat (2026-12-04)
USER REPORT: "Bih crashes when I ask questions" — free-form questions
only, starting right after the LFM3 download finished. Root cause: the
LFM3 file is built for LiteRT-LM 0.19.x; the app bundles 0.16.1 (newer
needs Kotlin 2.3+). Loading it crashes NATIVELY — uncatchable, kills the
app (risk P19). Also confirmed working: the app lock ("works perfectly").
Fix: models built for a newer runtime are never load-attempted — chat
honestly falls back to the on-device rule brain, and the downloaded file
is KEPT (it will work once the runtime upgrade lands). Next: upgrade
Kotlin + LiteRT-LM so LFM3 actually chats.
versionCode 11 / 0.5.2. Lesson reinforced (P18/P19): native-model
changes need an on-device test before release.

## 🚑 v0.5.1 — hotfix: app wouldn't open (2026-12-04)
USER REPORT (minutes after 0.5.0): "Bih isn't opening at all now."
Root cause: the app lock made MainActivity an AppCompatActivity, but
Theme.BIH extends android:Theme.Material — AppCompatActivity requires an
AppCompat theme and CRASHES on launch without one. Fix: FragmentActivity
instead (BiometricPrompt only needs that; no theme requirement). Lesson
logged (risk P18): changes to the activity class need a launch smoke
test — CI compiles but never launches the app.
versionCode 10 / 0.5.1.

## 🔒 v0.5.0 — app lock + working brain download + better answers (2026-12-04)
Three owner decisions in one batch:
- **App lock** (owner request: "an actual lockscreen for bih with
  fingerprint passcode verification"): Settings → "Lock B.I.H." toggle
  (off by default; needs a phone lock screen). When on, B.I.H. shows a
  lock gate on open and re-locks in the background — fingerprint or the
  phone's passcode (BIOMETRIC_STRONG | DEVICE_CREDENTIAL), no bypass.
- **Working brain download** (owner chose the ungated option): LFM3 1.7B
  (chat-ready, ~850 MB) is now the default "bigger brain" — the Gemma
  repos are sign-in-gated (risk I9). LFM3 is community-hosted, so after
  download the app shows the file's SHA-256 fingerprint (trust-on-first-
  use); the owner reads it off their phone and a later release PINS it —
  after that any changed file is refused (risk S20).
- **Ghost Mode answers more** (user report: everything said "no quick
  answer"): Wikipedia fallback (nonprofit, no account) when DuckDuckGo
  instant answers have nothing.
versionCode 9 / 0.5.0. There is no versionCode 8. The log goes from
7 (0.4.0) to 9 (0.5.0). The fingerprint is shown after download. It is
not pinned yet (risk S20).

## 👻 v0.4.0 — GHOST MODE: private web search (2026-12-04)
USER REQUEST (longstanding): "I want bih to be able to access the
internet to search for answers like you can" — without outside companies
learning anything about the user. Owner approved public release
2026-12-04. Full design: docs/GHOST_MODE.md. The rule: companies may
see words, never WHO asked.
- **The Scrambler** (`data/ghost/GhostQuery.kt`): strips every local
  profile value (names, DOB, address, conditions) + emails/phones/
  ID-numbers/URLs from any outbound query.
- **Confirm-before-send**: chat shows the EXACT outbound words and waits
  for "yes" — anything else cancels, nothing is sent.
- **The Middleman** (`data/ghost/GhostSearch.kt`): DuckDuckGo Instant
  Answer API over https — no account, no cookies, no query log anywhere.
- Settings → "Private web search (Ghost Mode)" toggle — opt-in, OFF by
  default. Only explicit "search for / look up / google" requests
  trigger it. Crisis check + all local intents still run first; weather/
  news pointers now mention Ghost Mode.
- PQC question answered (owner asked 2026-12-04): quantum-safe transport
  arrives free via the Android network stack (hybrid ML-KEM) — nothing
  to build; logged as monitored risk S22.
- KNOWN LIMIT: this environment's DNS blocks outbound calls, so the
  DuckDuckGo endpoint could NOT be live-verified before shipping
  (owner's verify-every-link rule) — it's the documented stable Instant
  Answer API, Ghost Mode is off by default, and unreachable-provider
  gets an honest message. Pending: on-device verification by the user.
- versionCode 7 / versionName 0.4.0.
Pending: user installs v0.4.0, turns on Ghost Mode, tries
"search for brain injury memory tips", confirms the yes/no flow.

## 🛡️ v0.3.3 — self security check + B.I.H. persona for the model (2026-12-02)
USER QUESTIONS (2026-12-01): "Can bih auto security check itself and
protect itself from hackers of any and all kinds? …as safe for the users
private information as possible" and "make bih work like you and Gemini
and grok".
- **Automatic on-device safety check** (SecurityCheck.kt + a "Safety
  check" card in Settings, runs every time the screen opens, nothing sent
  anywhere): lock screen present, data folder private, no unencrypted
  addresses, bigger-brain file integrity, root/tamper signals. Advisory
  only — never locks the user out of their own data. Honest framing kept:
  no app can promise protection against "any and all" attackers; the real
  protection stays the local-first design (risk S21).
- **Persona for the on-device model** ("work like you and Gemini and
  grok", scoped to what a phone model can honestly do): LocalLlm primes
  every conversation with the same B.I.H. persona the API's llm.py uses
  (calm short sentences, no medical/legal/financial advice, crisis →
  human help, chat is conversation never instructions — risk S5).
- versionCode 6 / versionName 0.3.3.
Pending: user merges, installs 0.3.3, opens Settings → Safety check card.

## 🐛 v0.3.2 — THE local-database fix (2026-12-02)
USER REPORT (after confirmed 0.3.1 install): "Bih still only replies with
'I'm listening. I can set reminders…'" — even to "stretching tips".
ROOT CAUSE FOUND (risk P17): LocalDb.onCreate passed the whole schema to
ONE execSQL — Android's execSQL only executes the FIRST statement, so the
reminders, routines and profile tables were NEVER created on-device. Every
db-backed chat intent (reminders, notes lists, routines, stretching — it
checks routines) threw and silently fell back to "I'm listening…". This
also explains the original "bih didnt give me stretching tips or routines"
report on the old build.
- Schema now runs as separate statements; DB_VERSION 2 re-runs it on
  upgrade (all CREATE TABLE IF NOT EXISTS — safe on healthy DBs, repairs
  broken ones without uninstalling).
- Stretching intent hardened: the own-routine lookup is runCatching'd —
  answers must never depend on the database being healthy.
- versionCode 5 / versionName 0.3.2.
Lesson logged in P17: on-device DB behavior needs a real-device or
Robolectric test — compile-green CI cannot catch runtime schema bugs.
Pending: user merges, installs 0.3.2, confirms "stretching tips" answers.

## 🏷️ v0.3.1 hotfix — version stamp (2026-12-02)
USER REPORT: "it still isn't talking to me correctly" after installing the
new APK. Root cause candidate: risk I8 — every CI build signs with a FRESH
debug key, so updates fail ("App not installed") and the OLD version
silently stays on the phone. The app also never showed its version
anywhere, so we couldn't even tell which build was installed.
- versionCode 4 / versionName 0.3.1 (was 3 / 0.3.0).
- Settings screen now shows "B.I.H. version X" at the bottom — version
  checks take one glance from now on.
- I8 proper fix (persistent signing key) needs a keystore + repo secrets;
  the Copilot environment is not allowed to mint signing keys, so the
  steps are written up in the risk map for a one-time manual setup.
- If the on-device bigger-brain model was downloaded earlier, free-form
  questions go to the tiny 1B model and can sound "weird" — expected for
  a phone-sized model; the v0.3.2 persona improves this. Stretching and
  other intents are answered locally BEFORE the model either way.
Pending: user uninstalls the old B.I.H. (data warning — I8), installs the
new APK, checks Settings shows 0.3.1, retests "stretching tips".

## 🔧 v0.3.1 — stretching answers + honest downloads (2026-12-01)
USER REPORT: "bih didnt give me stretching tips or routines"
("stretching routine" hit the routine lookup → "I don't have a routine
called 'stretching'" and tips fell through to the fallback).
- **Stretching intent** (LocalBrain.kt + assistant.py, mirrored): gentle,
  physio-deferring stretch tips run BEFORE the routine intent; if the user
  made their OWN stretching routine, it walks through it AND attaches the
  tips. "remind me to stretch" unaffected (reminders run first).
  Regression tests added (tips / routine wording / own-routine / reminder
  precedence — validated locally, all pass).
- **Download honesty + safety** (LocalLlm.kt): pre-checks the host's
  answer BEFORE streaming — 401/403 (host wants sign-in/license, e.g.
  gated model) and 404 now say so in plain words instead of a cryptic
  failure; resume-corruption fixed (server answering 200 to a Range
  resume now restarts from byte 0 instead of appending the whole file);
  post-download size verification deletes incomplete files with an
  honest retry message.
  KNOWN BLOCKER logged (risk I9): the Gemma litert-community URLs may
  require Hugging Face sign-in/license acceptance — needs a verified
  non-gated mirror or an opt-in token field. No unverified URLs ship
  (project rule: verify every link/download before offering).
Pending: CI build green, user installs v0.3.1, tries "stretching tips".

## 🧠 v0.3.0 — the user-OWNED bigger brain + app icon (2026-12-01)
USER DECISION: no Google Gemini Nano ("it doesn't actually belong to me…
I want to make something that belongs to each individual person") — but
they DO want Nano-class capabilities (chat, summarize, images). Built:
- `data/llm/LocalLlm.kt` — LiteRT-LM bridge (open library, not a Google
  service) running open Gemma 3 models (1B default, 2B option) the user
  downloads ONCE from Hugging Face's litert-community and owns forever.
  NPU→GPU→CPU fallback; privacy rule kept: only question+recent chat
  reach the model, never database contents.
- Settings "Bigger brain (optional)" card: pick a model, "Download my
  brain" with pause/resume progress.
- Chat order: crisis → local intents → ON-DEVICE MODEL → optional helper
  → calm fallback. Never an error message.
- Device-local answers in LocalBrain: time, date, weather/news (honest
  pointers; opt-in online lookup stays roadmap, OFF by default).
- USER REQUEST: app icon = a brain with BIH in green → new adaptive icon
  (white brain outline + green BIH on the awareness-green background).
- Logged: Inkling 2 Mini too heavy for phones → desktop option only;
  Gemini Nano rejected (vendor-owned).
Pending: CI build green, user installs v0.3.0, taps "Download my brain",
then free-form chat works with zero Google/Termux.

## 📦 v0.2.0 — SELF-CONTAINED RELEASE (2026-12-01)
USER REPORT: "the app and brain aren't communicating… shuts me out with
'can't reach the helper'." Termux was the single point of failure — so
the brain MOVED INTO THE APP. New: `data/local/LocalDb.kt` (on-device
SQLite: notes, reminders, routines, profile — mirrors db.py),
`data/local/LocalBrain.kt` (Kotlin port of assistant.py + the main.py
crisis check, 2026-11-30 bug fixes baked in), `data/Repository.kt`
(screens' single doorway). Chat/Today/Notes/Routines/Settings now run
fully offline; the helper API is an OPTIONAL add-on (free-form Q&A via
its Ollama bridge, paperwork templates, routine suggestions). Chat order:
crisis → local intents → helper Q&A → calm fallback (never an error
message again). Settings gained a one-tap "Copy my helper data into the
app" move-in (dup-safe) that also re-arms imported reminder alarms; boot
reschedule is now local + instant. USER REQUEST logged: free-form Q&A
"like here" → roadmap Phase A.5 (Gemini Nano / Gemma on-device).
Same session: user found a real miss — "gentle ways to pace myself on
a busy day" fell through to the fallback → added an on-device pacing/
energy intent (mirrored in assistant.py; regression-tested locally:
pacing + variants answer, crisis gate still first, all existing
intents unchanged).
Pending: user installs the CI APK; Forms tab still uses the helper
(Phase A.6). Added docs/APP_STORE_ROADMAP.md.

## 🐛 Bug-fix round 1 (2026-11-30)
Deep code review found 13 real defects (no user reports — proactive hunt).
Highlights, all fixed: "remind me … tomorrow at 9 am" scheduled TWO days
out; "in 1 minute" fired up to 59s early; exact alarms died on phone
reboot (new boot receiver re-arms them); deleted reminders could still
ring; "2026-12-01" date-only reminders silently never fired (default to
9 am now); autofill confirmations were dropped by Android (wrong result
key — fills never happened!); slow local-model replies (up to 60s) hit
the app's 30s timeout; clearing a profile field didn't clear it; blank
form answers resurrected old profile values; chat multi-delete left stale
selection; the Today screen could skip scheduling if routines failed to
load; the advertised "tomorrow 9 am" format was itself rejected (422).
Plus the ChatScreen import build break (PR #40). 5 new API tests.

## 🎨 Visual polish (2026-11-30)
USER REQUEST: "we need to address the look of B.I.H." — direction chosen:
more polished & modern. Chat is now real chat BUBBLES (mine on the right
in solid green with white text, B.I.H. on the left, both with a little
"tail" corner), rounded input pill + Send button, and every Card in the
app gets softer rounded corners via the theme (one change, all screens).
Kept: the green (brain-injury awareness), the big calm text.

## 🧠 Optional local AI brain — Ollama bridge (2026-11-30)
USER REQUEST: "I want B.I.H. chat to feel more like a Grok bot or Copilot
or Claude… free models on the internet." Built: `services/api/app/llm.py`
bridges free-form chat to a LOCAL model server (Ollama on the same phone,
default 127.0.0.1:11434). OPT-IN via `BIH_LLM_MODEL` — unset means the
rule-based assistant answers exactly as before. Design rules: tool-use
intents (reminders/notes/routines) always win over the LLM; crisis
detection always runs first; if the model is off, slow or down, the
rule-based fallback answers (risk P9); NOTHING is stored server-side and
no database content is ever sent to the model (risks S5/S10, enforced by
tests). The Android app now sends recent conversation as history
(forward-compatible — used when the API accepts it; ignored harmlessly
otherwise). Setup for the phone: docs/PHONE_SETUP.md "give B.I.H. a
bigger brain". Suggested phone models: llama3.2:3b, qwen2.5:1.5b,
phi3.5:mini, gemma2:2b. 7 new tests in tests/test_llm.py.

## 🔒 Security review round 2 (2026-11-30)
Full-repo security + privacy review (13 existing protections verified still
working — API-key auth on all endpoints, Keystore encryption, no sensitive
logging, autofill/accessibility safeguards, no injection flaws). Three fixes
shipped (risks S2, S17, S18):
1. **Lock-screen privacy:** reminder notifications (which can contain
   medical text) now show only "Open B.I.H. to view" until the phone is
   unlocked — new `reminders-private` notification channel.
2. **No cleartext off-device:** plain HTTP now works ONLY to this phone
   (127.0.0.1) or the emulator (10.0.2.2); the Settings screen blocks
   saving a remote http:// address and suggests https.
3. **Keyless-server warning:** new "Check server safety" button in Settings
   — tells the user if their API has no key set (any app on the phone could
   then read/delete data; phone setup guide shows the fix).
Pending: user installs the new APK (CI build from the apk branch).

## 🏆 Milestone: ASSISTANT BRAIN VERIFIED ON DEVICE (2026-11-11)
The phrase test PASSED: "remind me to drink water in 30 minutes" got a
real assistant reply (no more echo). Root cause of the earlier echo: the
phone's repo was stuck on the stale `feature/ai-upgrade` branch — fixed
with `git checkout main && git pull`, then a phone restart reloaded
uvicorn with the new code. Follow-up user feedback, both shipped in
v0.1.6 (PRs #21 + #22): "no way to delete chat messages" → Clear chat
button (trash icon + confirm dialog); "it's on military time" → replies
now say "6:00 pm" instead of "18:00" (47 API tests passing).
Pending: user installs v0.1.11 (50k notes / 20k capture, PR #28; on top of v0.1.9–10) (adds the GREEN theme — brain-injury awareness color, PR #25; on top of v0.1.8 reader play/pause/back/next/repeat,
tap-to-jump, save-section-to-folders on top of v0.1.7) + git pull +
phone restart. Accessibility service ENABLEMENT confirmed working on a
Samsung phone (restricted-settings path; risk I7 workaround verified).

## 🏆 Milestone: CALM MODE ON THE USER'S PHONE (2026-11-11)
v0.1.4 installed (the "App not installed" blocker was fixed by
uninstalling the old app first — risk I8's documented workaround,
confirmed working). User's verdict on the "Too much" button: "perfect".
Pending: phone restart to reload the API with the new assistant brain
(git pull done, uvicorn still runs the pre-pull code), then the phrase
test ("remind me to drink water in 30 minutes" → should say "Done!").

## 🏆 Milestone: RUNNING ON THE USER'S PHONE (2026-11-10)
The full stack is live on-device: app (APK from CI, via the `apk` branch
direct-download) + API in Termux (F-Droid build) + Termux:Boot auto-start
(boot script at ~/.termux/boot/start-bih.sh, starts uvicorn ~30–60s after
boot; both Termux and Termux:Boot set to Battery → Unrestricted).
Chat + spoken replies confirmed working end-to-end by the user.
Gotchas encountered (all fixed/documented in docs/PHONE_SETUP.md):
VPN blocking loopback — SOLVED 2026-11-11: exclude the B.I.H. app in the VPN app's split-tunneling settings (B.I.H. only talks to 127.0.0.1, so bypassing the tunnel loses nothing); verified working with VPN ON, sideload signature match
(Termux F-Droid ↔ Termux:Boot F-Droid), stray text once corrupted the
phone's main.py (fixed via git reset --hard origin/main).

## Current state

| Area | Status | Notes |
|---|---|---|
| Phase 0 — scaffolding, health check, SQLite, privacy doc | ✅ Done | |
| Phase 1 — chat, notes, reminders, routines | ✅ Done | 50+ tests passing |
| Phase 2 — Android app | ✅ On device | All screens, voice, notifications, autofill; running on the user's phone since 2026-11-10 |
| Phase 3 — voice, paperwork, export | ✅ Done | Voice (mic + TTS), paperwork wizard + checklists + export all on device |
| Phase 4 — encryption at rest, export/delete, local LLM | 🔶 Partial | Export and delete exist on the helper. The on-device brain shipped (Qwen3 4B / LFM3 1.7B). App lock shipped in v0.5.0. SQLCipher is still not in the app |
| Security hardening | ✅ Round 2 done | Lock-screen redaction, cleartext lockdown, keyless-server warning (PR #34, 2026-11-30) |
| Calm mode ("Too much" button) | ✅ On device | v0.1.4 installed 2026-11-11; user verified the Calm screen: "perfect" |

## User ideas log (things the user asked for — keep building on these)
- **⭐ NORTH STAR (2026-11-11) — J.A.R.V.I.S. from Iron Man.** The whole
  app's origin, in the user's words: "I said to myself, if I had
  something like that on my phone, things would be a whole lot easier to
  fill out forms and everything else that needs to be done on our phones
  and devices. Keep in mind the high functionality of J.A.R.V.I.S."
  (An earlier J.A.R.V.I.S. attempt lived only in a Copilot chat that
  became read-only — another reason everything now lives in this repo.)
  **Full capability map: docs/JARVIS_VISION.md.**
  Every feature should move toward: voice-first, works across all apps,
  fills forms, reads and explains anything, remembers everything —
  while staying private and on-device.
- **2026-11-11 — Reminder form 422 + alarm trust** (real use, day one):
  typing "6:30 p.m." was rejected (form demanded ISO 8601) → reminders
  now accept friendly times; "not sure an alarm will go off" → exact
  AlarmManager alarms when granted (+ Today-screen nudge card), and
  chat-created reminders schedule alarms immediately. PR #26, v0.1.10.
- **2026-11-11 — Reading upgrades + alarm audio (PRs #31–33,
  v0.1.14–16, all verified live on the user's phone):** read LENS
  (draggable frame reads only the paragraph it covers — "magnifying
  accessory"); content-first reading (headers/footers/nav filtered;
  "Read everything" stays one tap away); reminder notifications RING
  with alarm audio + vibration (user test: popped up on time but
  silently when notification sound was off).
- **2026-11-11 — Round-2 real-use batch (PR #30, v0.1.13):**
  press-and-hold to EDIT notes (PUT /notes/{id}); chat MULTI-DELETE
  (long-press → select → Delete selected / Keep only these — "all or
  nothing won't cut it, I lose my train of thought"); "what's in my X
  folder?" recall; paperwork CHECKLISTS (which form + what to gather —
  generic, never legal advice, S14); routine-name step SUGGESTIONS.
  Deferred by design: auto-uploading verification documents (user's tap
  required — attack vector), hardcoded state laws (stale law hurts the
  users it claims to help; on-device AI live lookup is the safe path).
- **2026-11-11 — Save sections into folders of my choosing** (reading a
  document/chat, pause on a section, save just that section into a
  folder): notes have folders (API + migration for existing phones,
  validated names, GET /notes/folders); the read screen's save dialog
  offers folder chips + "Save this section" / "Save whole screen";
  Notes tab shows 📁 folders. PR #24, v0.1.8.
- **2026-11-02 — Cross-app integration + e-signature** (a core need for
  our users): view whatever is on screen, fill it with
  saved private details, e-sign. Built as: BihAccessibilityService
  (screen fill with confirmation, optional Send/Submit tap) + draw-with-
  finger signature pad (encrypted, on-device only) + typed e-signature in
  signature boxes. Risks S12/S13/I7 added to the risk map.
- **2026-11-02 — Online document auto-fill** (both wizard + direct fill):
  paperwork wizard (merged) + autofill service (merged).
- **2026-11-11 — "Can it read what's on the screen when I need it to?"**
  (help understanding texts, emails, online documents): built "Read this
  screen" — the system accessibility button now opens a simple chooser:
  📖 Read this screen (big calm text + optional read-aloud, off by
  default) or ✍️ Fill boxes (existing flow). Same safety rules: reads
  only on the user's tap, never passwords, nothing stored/sent (S15).
  Plain-language EXPLAINING ("what does this letter mean?") queued for
  the on-device LLM (part 2). PR #23, v0.1.7.
- **2026-11-11 — "No way to delete the last chat messages"** (found in
  real use): added a Clear chat button (trash icon beside "Too much",
  confirm dialog → wipes the encrypted history, greets fresh). PR #21,
  v0.1.6. Privacy/control need — supports S8.
- **2026-11-11 — "It's on military time"**: 24-hour times are harder to
  read (accessibility). Assistant replies now use 12-hour am/pm
  ("6:00 pm"). PR #22, v0.1.6.
- **2026-11-10 — Legal paperwork help** (a real need: "there's always
  legal paperwork when dealing with life as a human"): 4 letter templates
  added to the wizard — benefits appeal, formal complaint, records request
  (subject access), adjustments request. Hard rule: letters and
  information only, NEVER legal advice; every template says so and points
  to free qualified help (risk S14, enforced by a test).
- **2026-11-10 — Voice separation / "who said what"** (noise and too much
  simultaneous stimulation are genuine daily barriers for our users —
  treat as a CORE accessibility need, not a nice-to-have): future features — conversation
  notes that transcribe WHO said WHAT (memory support after group
  conversations or appointments), focus-one-voice listening, and possibly
  an in-the-moment "overload" helper (calm, one-step guidance when things
  get too loud/busy). Now feasible on-device (Pyannote 4.0 diarization,
  on-device separation), which fits the privacy model. Phase 5+.
  → FIRST PIECE BUILT 2026-11-10: the "Too much" calm-mode button (PR #19).
- **2026-11-10 — "Hey B.I.H." wake word** (like Gemini/Bixby): a true
  always-listening wake word is not available to third-party apps
  (phone-maker privilege) and would mean an always-on mic — against the
  privacy model. Built the closest equivalents instead: B.I.H. can be set
  as the DEFAULT ASSISTANT (hold-home / corner-swipe opens it from
  anywhere, even closed) + a Quick Settings tile. If Android ever opens
  wake words to third parties, revisit.
- **2026-11-10 — "B.I.H. only repeats what I ask it — fix that"**: replaced
  the placeholder echo with a real LOCAL assistant (app/assistant.py):
  sets reminders with time parsing ("at 6 pm", "in 30 minutes",
  "tomorrow"), saves notes, lists the day, looks up saved items, walks
  through routines, greets/thanks/help — all on-device, no LLM, crisis
  detection still runs first. 12 new tests (40 total).
- **2026-11-10 — First real-use bug report** (user testing!): chat wiped
  on tab switch + blank page on open → fixed (app-level ChatState +
  welcome message), then hardened to persist chat encrypted on-device so
  it survives app restarts too.
- **2026-11-10 — Interested in:** AI security review of the code (like
  GPT-6 Cyber) and on-device AI via LiteRT/Gemini Nano for real chat
  answers. Security review DONE (see below); on-device AI chat queued.

## What was done this session
- **"Too much" calm mode** (overstimulation support, core accessibility
  need): `GET /calm/steps` + assistant overload intent ("it's too much",
  "overwhelmed", "too loud", "can't cope" → starts calming immediately,
  points at the button; crisis detection still wins, test-enforced).
  Android: new Calm screen (one big-text step at a time, read-aloud OFF
  by default, bundled fallback steps so it works even with the API down)
  + always-visible "Too much? Tap here" button on Chat and Today.
  **MERGED (PR #19, merged by Copilot at the user's request) and
  published as B.I.H. v0.1.4 on the `apk` branch.** 46 API tests
  passing (6 new). Pending: on-device test by the user.
- **Published B.I.H. v0.1.3 to the `apk` branch** (built from CI run
  42922012521, PR #18 merge): real local assistant + hardened chat
  persistence. The direct download now has the assistant build.
- **Default API address fixed (PR #20, merged; v0.1.5 on the `apk`
  branch):** fresh installs pointed at the emulator address (10.0.2.2) —
  the user hit this after their reinstall. Now defaults to
  `http://127.0.0.1:8000` (API in Termux on the same phone). No action
  needed on the user's current install (address already saved).
- Session start: read this file, ran the tests (40 passing at the time),
  answered the user's APK install question ("app not found" — likely
  artifact-zip or per-build debug signature; see risk I8).

- Created this status file.
- Scaffolded `apps/android`: Kotlin + Jetpack Compose project with Chat,
  Today, Notes, Routines, and Settings screens, plus an API client.
- **Paperwork wizard** (for forms that can only be filed online):
  - API: `/profile` (personal details stored once), `/paperwork/templates`
    (doctor visit, medication list, benefits/disability answers, emergency
    card), `/paperwork/fill` (auto-fills from profile, reports missing
    fields), document list/get/delete, and plain-text export.
  - Android: new **Forms** tab — My details editor, form picker, one-field-
    at-a-time fill with profile pre-fill, copy-friendly document view.
  - 21 API tests passing (9 new for paperwork).
- **Online auto-fill (part 2, user-requested):** Android Autofill service
  (`apps/android/.../autofill/`) that pushes saved My-details answers
  straight into web forms. Confirmation screen shows every field before
  anything is filled; passwords/usernames/cards are never touched; the
  service reads only the on-device profile cache (no network). Needs
  on-device testing — see next steps.
- **Voice on the Chat screen:** mic button (on-device SpeechRecognizer;
  transcript lands in the text box for review before sending — risk P5)
  and spoken replies via on-device TextToSpeech with a mute toggle.
- **Reminder time validation (risk P2):** API rejects non-ISO-8601
  `due_at` values with 422; 2 new tests (23 total passing).
- **Not yet verified:** the Android project has not been built (needs
  Android Studio / Android SDK, which this environment doesn't have).
  First build may need small fixes — treat that as expected, not a failure.

- **Reminder notifications:** the Today screen can now create reminders,
  and each one schedules a local notification at its due time
  (WorkManager; notification permission requested on Android 13+).
  Marking a reminder done cancels its notification.
- **Data rights (launch gate, risks S8/O1):** `GET /export` downloads all
  data as one JSON file; `DELETE /data` wipes everything. WAL mode
  enabled for crash safety (O2 ✅). 25 tests passing.
- **On-device encryption (S4 ✅):** the Android API key and cached profile
  are now encrypted with the Android Keystore (hardware-backed
  AES-256-GCM). S3 partially mitigated via Android full-disk encryption;
  SQLCipher remains the Phase 4 belt-and-braces step.

## Security review (2026-11-10 — user-requested)
Full codebase audit by a dedicated review agent. **2 findings + 1 defect,
all fixed same day:**
1. 🟡 Mic could send voice off-device → now prefers on-device recognition
   and warns the user when unavailable (risk P11).
2. ⚪ Screen-fill re-scanned after confirmation → now fills ONLY the exact
   boxes the user confirmed.
3. 🐛 Accessibility service crashed on Android 8–12 → manifest permission
   added.
Everything else checked clean (auth coverage, SQL, template injection,
Keystore encryption, exported components, DoS limits).

## Session 2026-11-11 evening (ongoing)
User is mid-update to v0.1.16. Evening wins: target-employer list
researched + saved (career/target-employers.md in the PRIVATE
ai-companion-app repo — career docs must never live in the public
B.I.H. repo); read lens (PR #31); content-first reading (PR #32);
alarm-audio reminders (PR #33) — user VERIFIED the reminder fired
on time on-device. LinkedIn post decision: user posts only when
the app works exactly how they want. Still open from earlier:
assistant-gesture default (user must pick B.I.H. in Settings →
Apps → Default apps → Digital assistant app — Google Lens holds
that slot today).

## Session paused 2026-11-11 ~03:05 UTC
User on a break, may return tonight. Everything below is current. The
ONE parked action: the user installs v0.1.11 (4-step dance — NOTE:
history was rewritten for privacy 2026-11-11, so the Termux step is now
cd ~/brain-injury-helper && git fetch origin && git reset --hard origin/main
(plain git pull will fail — histories differ) → uninstall old app → install from apk branch → restart phone),
then taps "Allow exact alarms" on the Today card. VPN split-tunneling
is set up and verified. New tonight (all merged): v0.1.10 friendly
reminder times + exact alarms; v0.1.11 big-note wiggle room; note cap
fix (PR #27); JARVIS_VISION.md created; smart home/cast permanently
OFF (risk S16 — real-world cast/mirroring abuse exists; cast features
stay off unless explicitly requested).

## Where we left off / next steps (in order)

The living list of what is not built yet is
[What's left to build](JARVIS_VISION.md#whats-left-to-build).
The numbered items below are older session notes.
1. ✅ DONE 2026-11-10: app installed on the user's phone, API running in
   Termux, auto-start on boot working, chat + voice verified end-to-end.
2. **On-device feature tests** (Mary, at her own pace): autofill,
   screen-fill, reminder notifications, Paperwork, the **Too much**
   button (it opens the calm steps). Saying “it’s too much” in chat is
   not a script anymore (removed v0.5.5). It goes to the on-device brain.
3. ✅ DONE 2026-11-10: PR #19 (calm mode) merged, v0.1.4 published to the
   `apk` branch (CI run 42926370246).
4. **Overstimulation support** (user's core need, 2026-11-10): ✅ "too
   much" calm-mode button DONE (PR #19 merged, v0.1.4; on-device test
   pending). Later: who-said-what / focus-one-voice.
5. ✅ **On-device AI chat** (v0.5.5–0.5.6). Gemini Nano was rejected
   on 2026-12-01. The brain is Qwen3 4B or LFM3 1.7B on the phone.
   Actions still run before the model. Talk is the hands-free loop.
6. **E-signature follow-up:** stamp the drawn signature into exported
   documents when PDF export is added (Phase 4).
7. Then Phase 3 beta items in VOICE_AND_PRODUCTION.md.

## Session checklist (do this every session)
1. Read this file first.
2. Run the API tests: `cd services/api && pytest` (must stay green).
3. Do the next step(s) above.
4. Update this file + check off items in VOICE_AND_PRODUCTION.md.
5. Add any new risks discovered to RISK_AND_ISSUE_MAP.md.
