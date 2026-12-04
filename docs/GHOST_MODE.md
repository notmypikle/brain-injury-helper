# Ghost Mode — private web search for B.I.H.

*Shipped v0.4.0 (2026-12-04). Answers web questions without any company
learning anything about the user.*

## The design rule

To search the web, SOME server must receive the query words — no
cryptography can change that. So Ghost Mode's goal is not "nobody sees
the query" (impossible) but:

> **Companies may see words. They must never be able to tie those words
> to a person.**

## How it works (three protections, in order)

1. **The Scrambler** (`data/ghost/GhostQuery.kt`) — before anything
   leaves the phone, the query is scrubbed: every value from the user's
   local profile (names, DOB, address, conditions…) is stripped, plus
   emails, phone numbers, long ID/case numbers and URLs. The scrubber is
   deliberately aggressive about anything personal.

2. **Confirm-before-send** — chat shows the EXACT outbound words and
   waits for the user to say "yes". The scrubber is the first wall; the
   user's own eyes are the second. Anything but "yes" cancels, and
   nothing is sent. (Same principle as the autofill confirmation
   screen — the user always sees what goes where.)

3. **The Middleman** (`data/ghost/GhostSearch.kt`) — the confirmed,
   scrubbed query goes to privacy-respecting sources over https:
   DuckDuckGo's Instant Answer API first (no account, no tracking),
   then Wikipedia (nonprofit, no account) when DDG has nothing —
   instant answers alone covered too little (user report 2026-12-04).
   No cookies are stored, no session IDs, every request is fresh, and
   the query text is never logged or written to disk anywhere in the app.

## Always-on rules

- Ghost Mode is **opt-in, OFF by default** (Settings → Private web
  search). Normal chat never touches the network.
- Only explicit requests trigger it ("search for …", "look up …",
  "google …"). Everything else stays on-device as before.
- Crisis detection still runs FIRST, before any search (sacred rule).
- Medical/legal/benefits answers keep the "check with a professional"
  framing — search results are pointers, never advice (risk S14).
- Everything in B.I.H. keeps working with Ghost Mode off — it is an
  add-on, never a dependency (risk P9 principle).

## Honest limits

- This hides WHO is asking, not WHAT is asked. A query about a rare
  condition is still a query about that condition — that's why the
  confirmation step shows the exact words.
- The Instant Answer API answers fact-style questions (definitions,
  summaries). It's not a full Google replacement — deeper browsing stays
  in the user's browser.
- PQC: transport encryption against future quantum computers arrives via
  the Android network stack as providers deploy hybrid ML-KEM — nothing
  for the app to build; keep the OS updated (risk S22).

## Roadmap

- **Info packs** (the "Library Card" layer): vetted offline packs for
  brain-injury info, benefits and rights — downloaded once, answered
  offline forever, zero third parties. Needs curated, verified sources
  (project rule: verify every download before shipping).
- Additional providers (Brave Search API) behind the same scrubber.
- Optional Tor/relay routing for advanced users.
