# Android app (Kotlin + Jetpack Compose)

This is the B.I.H. app, version **0.5.6**. It runs on the phone by
itself. Chat, Today, Notes, Routines, Paperwork, and Settings do not
need the Python helper.

The awareness green is the brand color. Evening Calm is the dark theme.

## Everyday use

Install the debug APK from GitHub Actions. Then:

1. **Settings → Download this brain.** Qwen3 4B is about 2.3 GB.
   LFM3 1.7B is about 850 MB.
2. **Ask B.I.H.** to type, dictate, or tap **Talk**.
3. **Paperwork** for letters and checklists. They stay on the phone.

## For developers

1. Install Android Studio.
2. Open the `apps/android` folder.
3. Wait for Gradle sync. Versions are pinned in the Gradle files.
4. Run the app. You do not need to start the Python API for chat,
   reminders, notes, routines, or paperwork.

The Python API is optional. Settings still has an address and key for
people who already run that helper.

## What is in the code

- `MainActivity.kt` — tabs, edge-to-edge, app lock
- `data/local/` — on-device database, chat actions, paperwork
- `data/llm/` — brain download and on-device answers (LiteRT-LM)
- `voice/TalkLoop.kt` — hands-free listen / think / speak
- `ui/screens/` — one file per screen

## Filling other apps

1. Save details in **Paperwork → My details**.
2. On Android 13+, allow restricted settings for B.I.H. if the phone asks.
3. Turn on the accessibility service and the accessibility button.
4. On a form, tap the button → B.I.H. → review → **Fill**.

Nothing is filled in silence. Password boxes are never filled.

**My signature** stores a drawing on the phone. Website signature boxes
get your typed full name. The drawing is not stamped into a PDF yet.

## Not built yet

- Stamping the drawn signature into a PDF
- An “explain this screen” button on the reader
- Voice that fills a form by itself
