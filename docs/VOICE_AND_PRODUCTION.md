# Voice Architecture & Production Roadmap — B.I.H.

## PART 1: VOICE (talk-to-text & voice operation)

**Decision: voice runs 100% on-device.** Android's built-in `SpeechRecognizer`
(talk-to-text) and `TextToSpeech` (voice output) are free, work offline, and
audio never leaves the phone — matching our privacy-first model.

```
Talk on → SpeechRecognizer on the phone → same chat as typing
                                              ↓
She hears the reply ← TextToSpeech ← reply
                                              ↓
Listen again, until she stops
```

- The mic button still fills the text box so she can check the words.
- **Talk** (v0.5.6) is the hands-free loop. The mic stays off while
  B.I.H. is speaking.
- The old `POST /voice` route still exists on the optional helper.
  The app does not need it.
- No accounts. No new cloud speech service. On Android 12+ the app
  uses on-device recognition when the phone has it.
- **Why not cloud voice (Whisper etc.)?** Costs money per minute, sends audio
  off-device, needs network. Keep as an optional Plus-tier upgrade later for
  users whose speech the on-device engine struggles with (see risk P5 in
  RISK_AND_ISSUE_MAP.md).
- **Accessibility rule:** text input is always equally available. Voice is an
  option, never a requirement.

## PART 2: CONCEPT → PRODUCTION ROADMAP

### ✅ Done (concept → working foundation)
- [x] Product concept, privacy model, implementation plan
- [x] FastAPI backend: chat with crisis detection, notes, reminders, routines, voice endpoint
- [x] Paperwork wizard: profile auto-fill, form templates, finished-document storage, text export (for forms that can only be filed online)
- [x] Local-first SQLite storage, optional API-key protection
- [x] API tests (run `pytest` in `services/api`), pinned dependencies
- [x] Risk & issue map, monetization plan

### ✅ Phase 2: Android app (shipped)
- [x] Kotlin + Jetpack Compose app, built in CI
- [x] Chat, Today, Notes, Routines, Paperwork, and Settings on the phone
- [x] Settings: optional helper address, Ghost Mode, app lock (v0.5.0), brain download
- [x] Mic fills the box for review (risk P5). Talk (v0.5.6) is the conversation loop
- [x] Reminder notifications on the phone

### 🚀 Phase 3: Beta
- [ ] Closed beta via Play Console (10–20 real users from brain-injury communities)
- [ ] Accessibility audit: TalkBack, large text, one-hand use (launch gate — risk O4)
- [ ] Feedback loop: in-app "was this helpful?" + weekly review
- [ ] Fix, simplify, repeat. Low cognitive load beats features.

### 💰 Phase 4: Monetization & polish (see MONETIZATION.md)
- [ ] Encryption at rest (SQLCipher) — security launch gate
- [x] Data export/delete on the helper (`GET /export`, `DELETE /data`)
- [x] Paperwork is free and on the phone (v0.5.3). It is not a Plus feature
- [ ] Play Store public listing (no medical claims — risk O5)

### 🏢 Phase 5: Scale
- [ ] Caregiver tier (shared view with consent)
- [ ] B2B pilot with rehab clinics
- [x] On-device brain (Qwen3 4B or LFM3 1.7B). A bigger cloud model is not the plan

## LAUNCH GATES (must be ✅ before public release)
1. Tests passing. API key auth is available on the optional helper
2. Encryption at rest + export/delete working — export/delete ✅, encryption at rest 📋
3. Accessibility audit passed
4. Legal: disclaimer reviewed, privacy policy published
5. Every 🔴 row in RISK_AND_ISSUE_MAP.md is 🛡️ or ✅
