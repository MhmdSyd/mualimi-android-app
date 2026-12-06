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
