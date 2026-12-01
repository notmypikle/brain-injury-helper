# App Store Roadmap — B.I.H.

*How B.I.H. goes from "runs on my phone with Termux" to "anyone can
install it from Google Play." Written 2026-12-01.*

## The one big blocker — SOLVED 2026-12-01

The app's brain used to live in **Termux**; when it wasn't running, the
app answered "Can't reach the helper" and shut people out. Play Store
users can never be asked to install Termux — so **the brain moved inside
the app** (v0.2.0): on-device SQLite storage (`data/local/LocalDb.kt`)
plus a Kotlin port of the assistant (`data/local/LocalBrain.kt`), with
crisis detection first as always. Chat, reminders, notes, routines and
calm mode now work on a fresh install with zero setup. The helper API is
an optional add-on. A one-tap "Copy my helper data into the app" button
in Settings moves existing data over.

## Phase A — On-device brain (in progress)

1. ✅ **Data layer:** notes, reminders, routines, profile → on-device
   SQLite (mirrors `services/api/app/db.py`).
2. ✅ **Intent engine:** ported (remind-me phrases, notes, routines,
   folders, "it's too much", greetings/help) with the 2026-11-30 bug
   fixes baked in (no double day-roll, "tomorrow 9 am" accepted).
3. ✅ **Scheduler:** reminders via the existing AlarmManager/WorkManager,
   fed by the local database; boot re-arm is now local and instant.
4. ✅ **Screens:** Chat/Today/Notes/Routines/Settings read the local
   layer; the API client stays for optional add-ons.
5. 🔶 **Free-form Q&A like ChatGPT/Copilot** (user request 2026-12-01).
   **USER DECISION (2026-12-01): NO platform/vendor AI (Gemini Nano
   rejected) — "it doesn't actually belong to me… I want to make something
   that belongs to each individual person."** So the bigger brain is an
   **open model the user OWNS**: Gemma 3 (1B default / 2B, .litertlm) via
   LiteRT-LM (`com.google.ai.edge.litertlm` — a bundled open-source
   LIBRARY, not a Google service), downloaded ONCE from Hugging Face's
   litert-community, works offline after, swappable forever. Chat order:
   crisis → tool intents → **on-device model** → optional helper → calm
   fallback. Privacy: only question + recent chat reach the model, never
   database contents (S5/S10). v0.3.0 also adds device-local answers for
   time/date/weather/news questions; a truly-online lookup stays an
   opt-in toggle (OFF by default, never sends personal data).
   Researched: Inkling 2 Mini (Thinking Machines, Nov 2026) — 9–15GB even
   quantized, too heavy for phones → desktop-helper option only.
6. ⚪ **Paperwork offline:** port templates/checklists/profile editor so
   the Forms tab works with no helper; keep the e-signature.
7. ⚪ **Tests as the spec:** port the pytest intent cases (reminder time
   parsing, crisis-priority, blank-field clearing) to Kotlin unit tests
   so the in-app brain can't silently rot. Crisis test is sacred.

Done when: airplane mode, fresh install → chat, Q&A, reminders, notes,
routines, calm AND forms all work.

## Phase B — Play Store requirements

1. **Signing:** generate an upload key (keep it in TWO safe places;
   losing it means never updating the app), enroll in Play App Signing.
2. **App bundle:** switch CI from APK to AAB (`bundleRelease`); Play
   requires AAB.
3. **Permissions declarations:**
   - Autofill service: allowed category, but declare it.
   - AccessibilityService: Google restricts this — B.I.H. qualifies as a
     genuine accessibility tool (built FOR people with brain injuries);
     we must complete the accessibility declaration with a demo video.
   - Exact alarms, boot receiver, notifications: declared in manifest.
4. **Privacy:** privacy policy URL (publish `docs/PRIVACY_AND_SAFETY.md`
   via GitHub Pages), Play **Data safety** form — the honest answer is
   "no data leaves the device," our best selling point.
5. **Content rating** questionnaire (IARC) + target-audience declaration.
6. **Store listing:** name, short/full description (lead with the
   brain-injury mission + privacy), icon, feature graphic, 2+
   screenshots, category: Medical or Productivity.

## Phase C — Testing track, then launch

1. **Internal testing** (just us) → **Closed testing.** New personal
   developer accounts must run a closed test with **12+ testers for 14
   days** before production access. Recruit from brain-injury communities
   (honest "beta" framing) — also our first real feedback loop.
2. Fix what testers hit; keep crash-free sessions high (Play vitals).
3. **Production release.** Celebrate. Then iterate.

## Phase D — iPhone (later)

Apple Developer is $99/year and the app would need a Swift rewrite (or
KMP shared logic — worth considering while Phase A is fresh).
Android-first is right: that's the user's phone and the bigger share of
the people who need this most.

## What stays true the whole way

- **Privacy is the product.** On-device everything, no accounts, no
  analytics without opt-in. The Data safety form should read "no data
  collected" — almost no competitor can say that.
- **Crisis detection and calm mode are sacred.** Any port keeps them
  first-in-line, with tests proving it.
- **J.A.R.V.I.S. is the north star** (docs/JARVIS_VISION.md): voice-first,
  works across apps, fills forms, reads and explains anything, remembers
  everything — privately.
