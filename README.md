# B.I.H. — Brain Injury Helper

A private helper for daily life, made for people with brain injuries.
It lives on an Android phone. Chat, reminders, notes, routines, and
paperwork work with no account and no extra app.

The awareness green stays. It is the brain-injury color, the way pink
is used for breast cancer.

> **Important:** B.I.H. is not a doctor, a lawyer, or an emergency
> service. It does not replace professional care.

## The app (v0.5.6)

Install the Android app. That is the product.

- **Ask B.I.H.** — type, or tap the mic to dictate into the box.
  **Talk** is a hands-free loop: it listens, answers, speaks, then
  listens again. Say “stop”, “goodbye”, or “that’s all” to end it.
- **Today** — reminders and the day’s routine.
- **Notes** and **Routines** — saved on the phone.
- **Paperwork** — letters and checklists on the phone. No helper app.
  Letters say they are not legal advice.
- **Ghost Mode** — optional private web search. Off until you turn it
  on. Nothing is sent until you say yes.
- **App lock** — optional fingerprint or phone passcode when B.I.H. opens.

### The on-device brain

Open questions are answered by a model file that stays on the phone.
Settings → **Download this brain**.

- **Qwen3 4B** — about 2.3 GB. Offered when the phone has about 3 GB free.
- **LFM3 1.7B** — about 850 MB. The smaller fallback.

After the download, answers stay on the phone. If no brain file is
there, chat says so and points at Settings. Reminders, notes, and
routines still work.

The app’s color is the awareness green. Evening Calm is the dark look.

## Optional / legacy

The Python API (`services/api`) and the command-line client
(`apps/cli`) are the old helper. Daily use does not need them. They
are there if you already ran the helper, or if you are developing.

```bash
cd services/api
pip install -r requirements.txt
uvicorn app.main:app --port 8000
```

```bash
cd apps/cli
pip install -r requirements.txt
python main.py
```

`BIH_API_URL` points the CLI at another address. `BIH_API_KEY` asks
for an `X-API-Key` header on every route except `/health`.
`BIH_LLM_MODEL` is an old optional hook for a local model server on
that helper. The phone app does not use it.

## Docs

- `docs/PHONE_SETUP.md` — install the app on a phone
- `docs/PLAY_RELEASE.md` — Play closed test, keys, what to try on a phone
- `docs/APP_STORE_ROADMAP.md` — path to Google Play
- `docs/PROJECT_STATUS.md` — where the project stands
- `docs/JARVIS_VISION.md` — the long-term map
- `docs/GHOST_MODE.md` — private web search
- `docs/VOICE_AND_PRODUCTION.md` — voice and the production list
- `docs/MONETIZATION.md` — pricing ideas
- `docs/PRIVACY_AND_SAFETY.md` — privacy rules
- `docs/RISK_AND_ISSUE_MAP.md` — known issues
- `docs/RISK_MAP_TEMPLATE.md` — blank risk template
- `docs/IMPLEMENTATION_PLAN.md` — the original phase list

## Tests

```bash
cd services/api
pip install -r requirements-dev.txt
pytest
```

The Android checks run in GitHub Actions (`Android build`).
