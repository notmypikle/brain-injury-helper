# Play closed test — what the owner does by hand

The repo can build a signed Android App Bundle. It does **not** contain
the Play upload key, and an agent must not create one. You create that
upload key, store it as GitHub Actions secrets, and enroll the app in
Play App Signing.

The debug key is already in the repo. You do not create one for
sideload updates. See section 3.

Never commit the **upload** key. Never paste a password into a chat or a
pull request. The one exception is `apps/android/app/debug.keystore`, a
debug-only key with the well-known `android` / `androiddebugkey`
passwords. It is not a secret and it is never used for a Play upload.

## 1. Upload key (Play)

This key only proves the upload is from you. Google holds the key that
users' phones actually trust, once you enroll in Play App Signing.

```bash
keytool -genkeypair -v \
  -keystore bih-upload.keystore \
  -alias bih-upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Use a password you can keep. Store the file somewhere that is not this
repo (a password manager, an encrypted disk). If you lose it, Play Console
can reset the upload key — that is why it must stay separate from the
debug key below.

```bash
base64 -w0 bih-upload.keystore
```

GitHub → this repository → Settings → Secrets and variables → Actions →
New repository secret. Create all four:

| Secret | Value |
|---|---|
| `BIH_UPLOAD_KEYSTORE` | the base64 string (one line, no quotes) |
| `BIH_UPLOAD_STORE_PASSWORD` | the keystore password |
| `BIH_UPLOAD_KEY_ALIAS` | `bih-upload` |
| `BIH_UPLOAD_KEY_PASSWORD` | the key password (same as the store password if you pressed enter for it) |

The workflow job **Signed release App Bundle** (`release-aab` in
`.github/workflows/android-build.yml`) builds `bundleRelease` only when
`BIH_UPLOAD_KEYSTORE` is set. Download the `.aab` from that job's artifact
`bih-release-aab`. Until the secret exists, the job skips and says so. It
does not fail the debug build.

## 2. Play App Signing

In Play Console, create the app and enroll in **Play App Signing** before
the first upload. Let Google generate the app signing key (recommended).
The keystore above is the **upload** key. Do not opt out of Play App
Signing.

Play will also ask you to declare:

- **Exact alarms** (`SCHEDULE_EXACT_ALARM`). B.I.H. uses them so medication
  and daily reminders fire on time. It is not an alarm-clock app, so it
  does **not** use `USE_EXACT_ALARM` (Play rejects that permission outside
  alarm clocks and calendars). Users grant exact alarms from the Today
  screen. Describe that in the declaration.
- **Notifications.** The app asks at runtime (`POST_NOTIFICATIONS`).
- **Accessibility.** Required disclosure: B.I.H. reads the screen only
  when the user taps the accessibility button, to read it aloud or fill
  empty boxes after a confirmation screen. It is an assistive app.
- **Photos / identity.** Not requested.

`targetSdk` is 36. There is no foreground service.

## 3. Stable debug / sideload key (risk I8)

Debug builds, including CI, sign with the committed
`apps/android/app/debug.keystore` (password `android`, alias
`androiddebugkey`, key password `android`). That key is the same on every
machine, so a later debug APK installs over the previous one. It is
debug-only. Do not upload an APK signed with it to Play.

You do not need to create this key. Debug builds already use the file
above. The secrets below are only if you later want a *different*
debug key. When they are set, they override the committed keystore.
Leave them empty for normal CI and sideload builds.

```bash
# Optional override only. Skip this for normal debug APKs.
keytool -genkeypair -v \
  -keystore bih-debug.keystore \
  -alias bih \
  -keyalg RSA -keysize 2048 -validity 10957
base64 -w0 bih-debug.keystore
```

| Secret | Value |
|---|---|
| `BIH_DEBUG_KEYSTORE` | the base64 string |
| `BIH_DEBUG_STORE_PASSWORD` | the keystore password |
| `BIH_DEBUG_KEY_ALIAS` | `bih` |
| `BIH_DEBUG_KEY_PASSWORD` | the key password |

Do not reuse the upload key as the debug key.

The copy already on a phone that was signed with an older throwaway CI
debug key still needs one uninstall before 0.5.4. After that, debug APKs
signed with `debug.keystore` install over each other.

## 4. What still has to be tried on a phone

A computer build cannot run the brain file or the fingerprint prompt.

1. Install **0.5.6**. Settings should show **B.I.H. version 0.5.6**.
2. Settings should say this phone has room for the smarter brain.
   **Qwen3 4B** is about 2.3 GB. **LFM3 1.7B** is about 850 MB.
   Tap **Download this brain**. Note the short SHA-256 line. It is
   shown, not yet checked against a saved pin (risk S20).
3. Ask “What helps with a headache after reading?” The first answer can
   take a little while. The app should stay open. The reply should be
   a few practical steps, not one canned script.
4. Tap **Talk**. Say a short question. B.I.H. should speak, then listen
   again. Say “stop” and it should end.
5. Turn on airplane mode and ask another question. It should still
   answer from the phone.
6. Open Paperwork with no helper running. My details, a letter, and the
   checklists should work. Save My details, then try autofill or
   screen-fill: the saved name and address should be offered, and
   nothing should fill until you confirm.
7. If free memory is low, the smarter brain should not start. Chat
   should say so, or use the smaller brain if that file is there.
