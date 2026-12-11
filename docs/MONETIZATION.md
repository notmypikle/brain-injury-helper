# Monetization Plan — B.I.H.

*B.I.H. serves people with brain injuries — a vulnerable audience. Rule #1:
monetization must never exploit the user. Ethical pricing is the brand.*

## PRINCIPLES
1. **Core safety and daily-help features stay free** — crisis support, notes, reminders, routines are never paywalled.
2. **No ads, ever** — ads in a cognitive-support tool are harmful and erode trust.
3. **No data selling, ever** — privacy is the product.
4. **Price for sustainability, not extraction** — cover costs + fund development.

## TIERS (draft)

| Tier | Price | What you get |
|---|---|---|
| **Free** | $0 | Chat (text + voice), notes, reminders, routines, crisis support, local storage |
| **Plus** | $4.99/mo or $49/yr | Optional encrypted backup for phones with less storage (Mary, 2026-12-10). Off until the person turns it on. Encrypted on the phone before upload. The AI brain file always stays on the device. Paperwork and the Qwen3 / LFM3 download stay free |
| **Caregiver** | $9.99/mo | Plus features + shared view for a family member/caregiver (with the user's explicit consent), appointment coordination |

## WHY THIS WORKS
- **Free tier is genuinely useful** → trust, word of mouth in brain-injury communities (TBI associations, rehab centers, Reddit/Facebook groups).
- **Plus is cheap vs. alternatives** — human cognitive-assistant tools cost far more; $5/mo is accessible.
- **Caregiver tier** solves a real pain: families coordinating care. People pay for peace of mind.

## B2B PATH (bigger long-term revenue)
- **Rehab clinics & occupational therapists**: license B.I.H. as a take-home support tool ($/seat/month). Pilot with 2–3 clinics before building dashboards.
- **Grant funding**: brain-injury nonprofits and health-innovation grants fund assistive tech. Apply once MVP is live with real users.

## Plus backup (Mary, 2026-12-10)

Plus may offer an encrypted cloud backup for people whose phones have
less storage. It is opt-in and off by default. The phone encrypts the
copy before upload. The AI brain always stays on the device. It is not
built yet. Prices above are unchanged.

Still open: pinning the brain file’s SHA-256 (risk S20). Settings shows
a fingerprint. A changed file is not refused yet.

## COST SIDE
- AI cost is $0 on the phone: LiteRT-LM runs Qwen3 4B or LFM3 1.7B
  from a file she downloads once. No provider bill. A Plus cloud model
  would break the no-cloud promise — do not add one unless Mary asks.
- Voice is free: on-device STT/TTS (see docs/VOICE_AND_PRODUCTION.md).
- Target: Free user ≈ $0/mo on-device; Plus revenue funds development.

## LAUNCH SEQUENCE
1. Free MVP on Play Store → grow users + collect feedback
2. Plus tier once AI quality justifies it
3. Caregiver tier after consent/sharing is built carefully (privacy-sensitive)
4. B2B pilots after consumer traction proves the product
