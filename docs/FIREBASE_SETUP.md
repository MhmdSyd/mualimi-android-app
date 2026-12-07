# Firebase & Google Cloud setup (required to run sign-in)

You need to do this once; no credentials are stored in the repository.

## 1. Firebase project
1. Go to <https://console.firebase.google.com> → **Add project**.
2. **Add app → Android**. Package name: `com.mualimi.app`.
3. Add your debug **SHA-1** (and SHA-256) fingerprint:
   ```bash
   ./gradlew signingReport        # copy SHA-1 / SHA-256 of the "debug" variant
   ```
   Add the release keystore's fingerprints later too (and the Play App Signing key if you publish).
4. Download **`google-services.json`** and place it at `app/google-services.json`.
   It is git-ignored — never commit it. A shape example is in `app/google-services.json.example`.

## 2. Enable Google as a sign-in provider
Firebase console → **Authentication → Sign-in method → Google → Enable** (set a support email → Save).

## 3. Get the OAuth *web* client ID
Credential Manager needs the **Web client** ID (type "Web application"), not the Android one.
- Firebase console → Authentication → Sign-in method → Google → **Web SDK configuration → Web client ID**, or
- Google Cloud Console → APIs & Services → Credentials → the client named "Web client (auto created by Google Service)".

Provide it to the build (any one of these; it is read at build time, never hardcoded):
```properties
# local.properties  (git-ignored)
GOOGLE_WEB_CLIENT_ID=1234567890-abcdef.apps.googleusercontent.com
```
or `./gradlew assembleDebug -PGOOGLE_WEB_CLIENT_ID=...` or the `GOOGLE_WEB_CLIENT_ID` environment variable
(handy for CI secrets).

## 4. Google Cloud — OAuth consent screen
Google Cloud Console (same project) → **APIs & Services → OAuth consent screen**:
configure app name and support email; while in *Testing*, add your Google accounts under **Test users**.

## 5. Run
Use a device/emulator image **with Google Play services** and a Google account added. Build & run `app`.

## Troubleshooting
| Symptom | Cause |
|---|---|
| App crashes at launch, log "Firebase is not configured" | `app/google-services.json` is missing |
| "تسجيل الدخول غير مهيأ بعد" | `GOOGLE_WEB_CLIENT_ID` is empty |
| "لا يوجد حساب Google على هذا الجهاز" | No Google account on the device/emulator |
| Sign-in error "تعذّر التحقق من حساب Google" | SHA-1 not registered, or wrong (non-web) client ID |

## Google Meet links (optional feature)
"إنشاء رابط Google Meet" creates a Google Calendar event with a Meet room in the teacher's primary calendar and saves the link.
1. Google Cloud Console (same project) → **APIs & Services → Library → Google Calendar API → Enable**.
2. **OAuth consent screen → Scopes → add** `https://www.googleapis.com/auth/calendar.events` (a sensitive scope: while the app is in
   *Testing*, add the teacher's Google account as a test user; for public release Google verification is required).
3. The Android OAuth client (package `com.mualimi.app` + SHA-1) must exist — adding the fingerprint in Firebase creates it.
The first time, the app shows Google's permission screen. The access token is kept in memory only. Without this setup the app shows
"تعذّر إنشاء رابط Google Meet" and lessons can still be saved with a pasted/saved link.

## Backup
Backups are encrypted on the device and saved through Android's file picker (choose Google Drive there) — no Drive API credentials are needed.
