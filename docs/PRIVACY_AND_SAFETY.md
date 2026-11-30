# Privacy and Safety

## Principles
1. Local-first storage
2. Explicit consent before any cloud LLM use — the optional AI brain
   (added 2026-11-30) is a LOCAL model (Ollama) running on the user's own
   device, off by default; no chat text leaves the device, ever, unless
   the user deliberately points BIH_LLM_URL somewhere else
3. Encryption in transit and at rest
4. Least-privilege Android permissions, requested only when needed
5. User can export, delete, and wipe all data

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
