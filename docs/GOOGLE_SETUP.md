# Google Cloud setup (no Firebase)

The app stores everything on the device. Google is used for exactly three things, all configured in one
Google Cloud project (https://console.cloud.google.com): sign-in, Drive backup, and Google Meet links.

## 1. The signing key is fixed
`app/debug.keystore` is committed on purpose (debug keys are not secrets) and used by every local and CI build,
so the fingerprints below never change between commits:

```
SHA-1:   3E:03:B1:3A:F1:0A:05:C0:B8:AB:F1:25:14:6E:44:59:AB:DA:2B:04
SHA-256: 81:EE:89:54:19:5B:97:7C:A1:45:30:EC:E7:EF:D3:BA:20:5D:35:85:1C:C7:1B:7C:60:65:58:13:5E:1D:8C:15
(re-check any time: keytool -list -v -keystore app/debug.keystore -alias androiddebugkey -storepass android)
```
Register them once. A future *release* key is a different key: add its SHA-1 as a second Android client then.

## 2. OAuth clients (Google Auth Platform → Clients)
1. **Android** client: package `com.mualimi.app` + the SHA-1 above (this one is what Drive and Meet authorization use).
2. **Web application** client: no redirect URIs needed. Its *client ID* is what Credential Manager needs for
   "Sign in with Google". Put it in `local.properties` as `GOOGLE_WEB_CLIENT_ID=...apps.googleusercontent.com`,
   or as the GitHub Actions secret `GOOGLE_WEB_CLIENT_ID`. It is not baked into git.

## 3. APIs and scopes
- **Google Drive API** → enable. Scope `https://www.googleapis.com/auth/drive.appdata` (see DRIVE_SETUP.md).
- **Google Calendar API** → enable. Scope `https://www.googleapis.com/auth/calendar.events`
  (used only to generate a Google Meet link; creates an event in the teacher's primary calendar).
- Audience: while the app is in *Testing*, add the teacher's Google account under **Test users**.

## 4. What is stored where
- Teacher, students, lessons, payments: Room database on the device (one database per Google account id).
- Session: only name / e-mail / photo URL + account id (DataStore). The Google ID token is read once and discarded.
- Backup: encrypted file in the hidden Drive app folder, once a day or when the teacher taps "نسخ احتياطي الآن".
