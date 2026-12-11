# The J.A.R.V.I.S. Map — B.I.H.'s North Star

*"My phone is my suit of armor and helper in all ways." — the user, 2026-11-11*

*The user's founding vision (2026-11-11): "I said to myself, if I had
something like J.A.R.V.I.S. on my phone, things would be a whole lot
easier to fill out forms and everything else. Keep in mind the high
functionality of J.A.R.V.I.S. from the Iron Man movies."*

This file maps what J.A.R.V.I.S. does in the films to B.I.H. — what's
shipped, what's planned, and what we deliberately do differently (our
J.A.R.V.I.S. is **private and on-device**: Tony's data never leaves the
suit; the user's data never leaves the phone).

Sources: the films themselves + a capabilities overview the user found
and pasted (2026-11-11) — home management, suit operations, tactical
support, combat/strategy advice, system diagnostics, remote control of
multiple suits, and vast data management.

Status: ✅ shipped · 🔨 built, testing · 🗺️ planned · ⛔ blocked/conflicts

| J.A.R.V.I.S. can… | Movie moment | B.I.H. today | Path |
|---|---|---|---|
| Talk naturally, free-form | Every scene | ✅ On-device model (v0.5.5–0.5.6): Qwen3 4B when the phone has room, LFM3 1.7B when it does not. **Talk** listens, answers, speaks, then listens again. Actions (reminders, notes, routines) still run before the model. No model file: one line that points at Settings | Tune answers on a real phone. Wake word stays off |
| Wake on his name | "J.A.R.V.I.S.?" | ⛔ True wake words are phone-maker only; always-on mic breaks our privacy model | ✅ Built instead: default-assistant gesture + Quick Settings tile. Revisit if Android opens wake words |
| Remind proactively | "Sir, your 3 o'clock…" | ✅ Reminders with exact on-time alarms (v0.1.10) | Done |
| Read & explain anything on screen | Tony browses holo-files | 🔨 The reader can read a screen aloud and save a section. There is no “explain this” button, and the reader does not send the screen to the brain | Explain-in-plain-words is still to build |
| Fill out forms | Lab automation | ✅ Paperwork letters and checklists run on the phone (v0.5.3). Autofill and the accessibility fill use saved details, after you confirm. Voice does not fill a form by itself — Forms has no speech, and SpeakFill is not in the app | Phone test of autofill is still worth doing |
| Sign documents | — | 🔨 You can draw a signature. It stays on the phone. Web boxes get your typed name. There is no PDF stamp | PDF stamp is still to build |
| Know Tony — memory that sticks | "You always forget…" | ✅ Notes with folders, chat memory, profile | Keep growing recall intents ("what did I…") |
| Walk through protocols step-by-step | "House Party Protocol" | ✅ Routines walk one step at a time. You can ask for a routine in chat or in Talk | Done |
| Monitor vitals / wellbeing | Suit telemetry | 🗺️ | Gentle check-ins ("How's your head today?"), symptom notes — on-device only |
| Call/message people | "Get me Pepper." | 🗺️ | Assistant intent → opens the phone/message app with confirmation first |
| Warn of danger | Threat detection | ✅ Crisis detection (always runs first) + calm mode for overload | Keep sharpening |
| Run diagnostics on himself | Suit status reports | 🔨 Settings shows **Brain: ready / not downloaded / failed to load**, plus a safety check. There is no “check everything” command | A single self-check phrase is still open |
| Look anything up | Instant knowledge | ✅ The on-device brain answers from the file on the phone. Ghost Mode can look words up on the web after you say yes. It is off until you turn it on | Done, with that limit |
| Translate languages | — | 🗺️ | On-device ML Kit translation fits the privacy model |
| Tell voices apart | Party scenes | 🗺️ Phase 5+ | On-device diarization (Pyannote) — who-said-what conversation notes |
| Dry humor & personality | "Sir, I'm going to have to ask you to exit the donut." | 🗺️ | Warmth yes, sass carefully — calm and clarity first for our users |
| Control the house/suit | Lab, suit deployment | 🗺️ | Phone-level: open apps, start calls, toggle flashlight — via intents, always confirmed |
| Manage the smart home | Mansion lighting, security | ⛔ OFF by project decision: cast/mirroring abuse is a real-world vector (risk S16) — no smart-home or cast features unless explicitly requested | n/a |
| Real-time tactical support | Live data mid-mission | 🗺️ | In-the-moment help during appointments/forms: the overload helper + "what does this mean?" while it's on screen |
| Strategic advice | Battle scenario analysis | 🔨 Ask the on-device brain in chat or Talk. There is no separate “think this through” script | A calmer prompt for hard choices is still open |
| Remote-control many suits at once | Coordinated suit fleets | 🗺️ | Multi-device (phone + tablet) — would need end-to-end-encrypted sync; big privacy decision, user decides |
| Self-diagnostics with alerts | Suit status warnings | 🗺️ | Self-check command + gentle alerts ("my brain stopped — tap here to restart") |

## What's left to build

Shipped pieces stay as they are: Talk, reminders, routines, paperwork
on the phone, Ghost Mode, app lock, and the green. This list is only
what is missing or only partly there. Suggested order is top to bottom.
Each step should stay on the phone, and she should say yes before
anything is sent or changed.

1. **Clearer answers.** Talk works. The wording can still be clumsy.
   Missing: more phone tests, then small prompt tweaks.
   Files: `LocalLlm.kt` (the prompt), `ChatScreen.kt`.
2. **Explain this screen.** The reader can read aloud. It cannot explain
   in plain words.
   Missing: an “explain this” action that sends only the text on screen
   to the on-device brain.
   Files: `ReadScreenActivity.kt`, `LensController.kt`, `LocalLlm.kt`.
3. **Talk through a form.** Paperwork has no speech. SpeakFill is not
   in the app.
   Missing: Talk or a mic on the paperwork screen, one question at a
   time, still confirming before save.
   Files: `FormsScreen.kt`, `TalkLoop.kt`, `LocalPaperwork.kt`.
4. **One self-check phrase.** Settings already shows Brain: ready / not
   downloaded / failed to load, plus a safety check. There is no single
   “check yourself” reply in chat.
   Missing: a chat action that reads that status and says it in one
   short line.
   Files: `LocalBrain.kt`, `SettingsScreen.kt`, `SecurityCheck.kt`.
5. **Remember more.** Notes and My details are saved. Chat does not yet
   answer “what did I save about my doctor?” from those notes.
   Missing: a careful lookup that reads her notes only when she asks,
   and does not send them off the phone.
   Files: `LocalBrain.kt`, `NotesScreen.kt`, `LocalDb.kt`.
6. **Help me decide.** She can ask the brain anything. There is no calm
   “pros, then one next step” shape for a hard choice.
   Missing: a short prompt used only when she asks for help deciding.
   Files: `LocalLlm.kt`, `ChatScreen.kt`.
7. **Stamp the signature.** She can draw a signature. Letters do not
   place that drawing on a page.
   Missing: a PDF (or page) export that includes the drawing.
   Files: `SignatureScreen.kt`, `SignatureStore.kt`, `LocalPaperwork.kt`.
8. **Call or open an app, after yes.** Not built.
   Missing: chat understands “call my doctor” or “open the calendar”,
   shows a confirm screen, then opens the phone’s own app.
   Files: `LocalBrain.kt`, a small confirm screen next to `MainActivity.kt`.
9. **A gentle check-in.** Not built.
   Missing: an optional reminder she turns on, such as “How is your
   head today?”, saved as a note on the phone.
   Files: `TodayScreen.kt`, `ReminderScheduler.kt`, `NotesScreen.kt`.
10. **Translate on the phone.** Not built.
    Missing: an on-device translator, not a website.
    Files: a new helper next to `LocalLlm.kt`, plus a button on
    `ReadScreenActivity.kt` or Chat.
11. **A warmer voice, still calm.** Not a separate mode yet.
    Missing: only if she asks. Keep sentences short. No teasing.
    Files: `LocalLlm.kt`.
12. **Tell voices apart.** Not built. Later.
    Missing: on-device “who said that” for a recording she chooses.
    Files: new code beside `TalkLoop.kt`. Do not leave the mic on.
13. **Phone and tablet together.** Not built.
    Missing: live sync between two devices. Do not start until she asks.
    This is separate from Plus backup (Mary, 2026-12-10): that backup is
    opt-in, off by default, encrypted on the phone first, and the brain
    file stays on the device. It is not built yet.
    Files: would be new. Do not start in `LocalDb.kt` until she decides.

**Leave off unless she asks, or Android changes:**

- **Wake word** (“hey B.I.H.”). An always-on mic breaks the privacy
  model. The hold-home assistant gesture and the Quick Settings tile
  (`BihTileService.kt`, `MainActivity.kt`) are the stand-in.
- **Smart home and cast.** Off on purpose (risk S16).

## Rules that make it OUR J.A.R.V.I.S.
1. **Private like the suit** — on-device first; no cloud brain.
2. **Calm like a good assistant** — one step at a time, low cognitive load.
3. **The user is Tony** — B.I.H. advises and prepares; the user decides
   (confirmation screens before anything irreversible).
4. **Every capability gets a risk-map entry** before it ships.
