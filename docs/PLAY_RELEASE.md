# Play closed test — what the owner does by hand

The repo can build a signed Android App Bundle. It does **not** contain a
keystore, and an agent must not create one. You create two keys, store them
as GitHub Actions secrets, and enroll the app in Play App Signing.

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

The secrets below are optional. When they are set, they override the
committed debug keystore.

```bash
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

A computer build cannot run the 850 MB model or the fingerprint prompt.

1. Install 0.5.3. Settings should show **B.I.H. version 0.5.3**.
2. Settings → Download my brain (LFM3, about 850 MB, on Wi-Fi). Note the
   SHA-256 fingerprint it prints.
3. Ask a free-form question that is not a reminder or a search, for example
   "what is a good way to pace a busy day?". The first answer can take
   half a minute. The app must stay open. Later questions should be faster.
4. Turn on airplane mode and ask another question. It should still answer
   from the phone, not from the network.
5. Open Paperwork with no helper running. My details, a letter, and the
   checklists should all work. Save My details, then try autofill or
   screen-fill on a form: the saved name and address should be offered,
   and nothing should fill until you confirm.
6. If the phone is low on free memory, chat should say so in a sentence
   and keep using the simple brain, instead of closing.
