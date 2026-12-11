# Phone setup

Install the app. Then download the brain if you want open answers.
You do not need Termux for daily use.

## 1. Install the app

1. Open the repo’s **Actions** tab.
2. Open the newest successful **Android build**.
3. Download **bih-debug-apk** (a zip).
4. Open the zip, tap **app-debug.apk**, and install.
   If the phone blocks it, allow “install unknown apps” for the app
   you used to download it.

Settings should show **B.I.H. version 0.5.6**.

## 2. Download the brain

1. Open **Settings**.
2. If the phone has room, **Smarter brain — Qwen3 4B** (about 2.3 GB)
   is already selected. The smaller brain is **LFM3 1.7B** (about 850 MB).
3. Tap **Download this brain**. It stays on the phone.
4. When it finishes, the line should say **Brain: ready**.

You can ask a question before the download. Chat will tell you to
download the brain. Reminders, notes, and routines work either way.

## 3. Talk

On **Ask B.I.H.**, tap **Talk**. The screen shows **Listening**.
Speak. B.I.H. answers out loud, then listens again.

Say “stop”, “goodbye”, or “that’s all” to end it. Or tap **Stop**.
About 12 seconds of quiet also ends it.

The small mic button is different. It only puts words in the box so
you can check them before you send.

## Optional — old helper (Termux)

Only if you used the Python helper before, or you are developing.

1. Settings → **Copy my helper data into the app**. Once is enough.
2. Termux install and the old API steps are legacy. Daily chat does
   not need them.

If you still run the helper:

- Address in Settings: `http://127.0.0.1:8000`
- Start it only on this phone. Do not open that port to the internet.
- `BIH_LLM_MODEL` was the old way to attach a local model server.
  The phone brain is the download in step 2 now.

## If something is wrong

| What you see | What to try |
|---|---|
| Install blocked | Allow “install unknown apps” for the browser or Files app |
| **Brain: not downloaded** | Settings → Download this brain |
| **Brain: failed to load** | Close other apps, or pick the smaller brain |
| Update will not install | Uninstall the old copy once if it was signed with a different debug key, then install again |
