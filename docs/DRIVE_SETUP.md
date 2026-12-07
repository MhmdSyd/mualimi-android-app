# Google Drive setup

Sign-in only proves identity. Drive access is a **separate grant**, requested when the teacher taps
"ربط Google Drive" in Settings, for one scope: `https://www.googleapis.com/auth/drive.appdata`
(a hidden folder private to this app; no access to the teacher's other files).

In your Google Cloud project (see GOOGLE_SETUP.md):
1. **APIs & Services > Library**: enable **Google Drive API**.
2. **Google Auth Platform > Data Access**: add the scope above.
3. **Clients**: an **Android** client for `com.mualimi.app` with the SHA-1 of the signing key
   (see the fixed debug SHA-1 / SHA-256 in GOOGLE_SETUP.md). Add the release and Play signing SHA-1 later.
4. **Audience**: if status is Testing, add test users.

No new secret, API key or client ID goes into the code or CI.
`appDataFolder` needs no creation step: Drive provides it on first upload.
