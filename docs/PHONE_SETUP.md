# Phone-only setup (no computer needed)

> **2026-12-01 — v0.2.0 makes the app SELF-CONTAINED.** Chat, reminders,
> notes, routines and calm mode now run INSIDE the app — no Termux needed
> for daily use. This guide is now only for the OPTIONAL extras: the
> bigger Q&A model (Ollama) and paperwork templates. Already have data in
> the helper? Open the app → Settings → "Copy my helper data into the
> app" — once is enough.

Run B.I.H. entirely on your Android phone: the app + its API ("brain")
both live on the device. Data never leaves the phone.

## Step 1 — Install the B.I.H. app
1. Open the repo's **Actions** tab → newest successful **Android build** →
   download the **bih-debug-apk** artifact (a zip).
2. Open the zip → tap **app-debug.apk** → Install
   (allow "install unknown apps" for your browser if asked).

## Step 2 — Install Termux
1. Get it from https://github.com/termux/termux-app/releases/latest —
   download the file ending in **universal.apk**.
2. ⚠️ Do NOT use the Play Store version — it is outdated and broken.
3. Install it the same way as Step 1.

## Step 3 — Start the API in Termux
Open Termux and paste these **one line at a time**, waiting for each:
```bash
pkg update -y && pkg install -y python git
git clone https://github.com/notmypikle/brain-injury-helper.git
cd brain-injury-helper/services/api
pip install -r requirements.txt
uvicorn app.main:app --host 127.0.0.1 --port 8000
```
When you see `Uvicorn running on http://127.0.0.1:8000`, **leave Termux
open** (Android may stop it if you swipe it away; allow Termux to run in
the background when prompted).

Already cloned? Update instead of cloning:
```bash
cd brain-injury-helper && git pull
```

## Step 4 — Connect the app
1. B.I.H. app → **Settings** tab → API address: `http://127.0.0.1:8000` → **Save**
2. **Chat** tab → type "hello" → Send. A reply means everything works.

## Optional — auto-start the API (never open Termux again)
Install **Termux:Boot** from https://github.com/termux/termux-boot/releases/latest
(the **github-debug.apk** — it must match your GitHub-installed Termux; the
F-Droid build conflicts and won't install. If Play Protect warns, tap
"More details" → "Install anyway").

1. Open the Termux:Boot app once, then close it.
2. In Termux, paste this one line:
   ```bash
   mkdir -p ~/.termux/boot && printf '#!/data/data/com.termux/files/usr/bin/sh\ntermux-wake-lock\ncd ~/brain-injury-helper/services/api && uvicorn app.main:app --host 127.0.0.1 --port 8000\n' > ~/.termux/boot/start-bih.sh && chmod +x ~/.termux/boot/start-bih.sh
   ```
3. Phone Settings → Apps → Termux → Battery → **Unrestricted**.
4. Restart the phone — the API starts by itself ~30 seconds after boot.

## Optional — lock the API down
Set a key before starting uvicorn:
```bash
export BIH_API_KEY="choose-a-long-random-string"
```
then put the same string in the app's Settings → API key.

## Optional — give B.I.H. a bigger brain (local AI model, free)
Out of the box B.I.H. understands commands (reminders, notes, routines).
For free-flowing conversation — more like Claude or Copilot — it can use
a small AI model that runs ON your phone. Nothing is sent to the
internet; the models are free.

1. In Termux, install Ollama (the program that runs local models):
   ```bash
   pkg install ollama
   ```
   (If `pkg` doesn't have it on your Termux version, see
   https://ollama.com/download/linux — the arm64 build works in Termux.)
2. Download a small model (pick ONE — smaller = faster on a phone):
   ```bash
   ollama pull llama3.2:3b
   ```
   Other good phone-sized choices: `qwen2.5:1.5b` (fastest),
   `phi3.5:mini`, `gemma2:2b`.
3. Start the model server (leave it running, like the API):
   ```bash
   ollama serve &
   ```
4. Tell the B.I.H. API to use it, then restart the API:
   ```bash
   export BIH_LLM_MODEL="llama3.2:3b"
   ```
   (Add that line to `~/.termux/boot/start-bih.sh` before the uvicorn
   line so it survives restarts — and add `ollama serve &` there too.)

That's it. Chat now answers open questions in short, calm sentences.
Commands like "remind me to…" still run locally and instantly, crisis
messages still get the emergency reply first, and if the model server
is off, B.I.H. simply answers the old way — nothing breaks.

Note: models use a few GB of storage and are slow on older phones —
a reply may take 10–60 seconds. That's normal for on-device AI.

## Troubleshooting
| Symptom | Fix |
|---|---|
| `pip`/`pkg` command not found | Re-run Step 3 line 1 |
| App says "Can't reach the helper" | Termux closed or uvicorn not running; redo the uvicorn line and check the Settings address is exactly `http://127.0.0.1:8000` |
| Port already in use | An old uvicorn is running — good, just use the app! (Or `pkill -f uvicorn` and restart) |
| Install blocked | Settings → allow "install unknown apps" for the browser you downloaded with |
