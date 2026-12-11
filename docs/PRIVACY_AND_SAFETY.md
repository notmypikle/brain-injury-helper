# Privacy and Safety

## Principles
1. Local-first storage
2. The brain is a file on the phone (LiteRT-LM: Qwen3 4B or LFM3 1.7B).
   Chat text is not sent to a cloud model. The brain file is never
   uploaded. Ghost Mode is off until she turns it on, and a search is
   sent only after she says yes, with personal details stripped.
   Plus may later add an optional backup for phones with less storage
   (Mary, 2026-12-10): off by default, encrypted on the phone before
   upload, and it does not include the brain. That backup is not in the
   app yet. Today the app still sets `allowBackup=false`, so Android
   does not copy notes into a Google account. The old helper can still
   point `BIH_LLM_URL` at a model server; that is optional and not how
   the app answers today
3. Downloaded files are checked before use. A brain file, an update,
   or a pack is kept only when its SHA-256 matches the pin stored in
   the app. If it does not match, the file is removed. The pins for
   Qwen3 4B and LFM3 1.7B are added in the v0.5.7 code change.
4. Encryption in transit and at rest
5. Least-privilege Android permissions, requested only when needed
6. User can export, delete, and wipe all data

## Safety boundaries
- Not a clinician, lawyer, or emergency service
- Gives supportive guidance and checklists only
- If the user may be in danger, show emergency contacts and crisis guidance

## Threats to address
- Lost or stolen phone (app lock, encrypted storage)
- API key leakage (Android Keystore)
- Prompt injection from web content (domain allowlist)
- Shoulder-surfing via the lock screen — reminder notifications show only
  "Open B.I.H. to view" until the phone is unlocked (added 2026-11-30)
- Plain HTTP off-device — the app only allows cleartext to this-device
  addresses (127.0.0.1 / 10.0.2.2); anything remote must use https
  (added 2026-11-30)
- Keyless server — the Settings screen "Check server safety" button warns
  if the API has no key, since any app on the phone could then reach it
  (added 2026-11-30)
