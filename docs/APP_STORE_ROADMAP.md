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

## Phase A — On-device brain

1. ✅ **Data layer:** notes, reminders, routines, profile → on-device
   SQLite (mirrors `services/api/app/db.py`).
2. ✅ **Actions:** reminders, notes, routines, folders, and the clock
   still run in the app. v0.5.5 removed the canned topic scripts
   (stretching, pacing, “too much” in chat, greetings, help, weather,
   news). Crisis detection still runs first.
3. ✅ **Scheduler:** reminders via AlarmManager/WorkManager, fed by the
   local database; boot re-arm is local.
4. ✅ **Screens:** Chat, Today, Notes, Routines, Paperwork, and Settings
   read the phone. The API client is only for the optional old helper.
5. ✅ **Free-form Q&A** (shipped v0.5.5, model choice in the same release).
   **Mary’s decision (2026-12-01): no vendor AI.** Gemini Nano was
   rejected — the brain should belong to the person. The file is an
   open model via LiteRT-LM (a library in the app, not a Google
   account). **Qwen3 4B** (about 2.3 GB) when about 3 GB is free.
   **LFM3 1.7B** (about 850 MB) otherwise. Gemma 3 1B and 2B remain in
   the list but need a Hugging Face sign-in. Chat order: crisis →
   real actions → the on-device model. Only the question and recent
   chat go to the model, never the database. Time and date come from
   the phone. Web lookup is Ghost Mode, off until she turns it on.
6. ✅ **Paperwork offline** (v0.5.3, risk P20). Letters, checklists, and
   My details work with no helper. The drawn signature stays. It is not
   stamped into a PDF.
7. 🔶 **Tests as the spec:** launch smoke, chat handling, and brain
   status have Kotlin tests. Not every old pytest case has a twin yet.
   Crisis still wins first.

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
   via GitHub Pages), Play **Data safety** form. Today no chat is sent
   to a cloud model, and Android backup is off. When Plus backup is
   built (Mary, 2026-12-10), the form must say that an optional,
   off-by-default backup exists, that it is encrypted on the phone
   first, and that the brain file is never included.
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
  analytics without opt-in. The brain stays on the phone. A future Plus
  backup is opt-in, off by default, and encrypted before upload
  (Mary, 2026-12-10). The Data safety form must match that when it ships.
- **Crisis detection and calm mode are sacred.** Any port keeps them
  first-in-line, with tests proving it.
- **J.A.R.V.I.S. is the north star** (docs/JARVIS_VISION.md): voice-first,
  works across apps, fills forms, reads and explains anything, remembers
  everything — privately.
