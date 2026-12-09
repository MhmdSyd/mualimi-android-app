# مُعلّمي — native Kotlin rewrite · progress

Goal: the same app (same screens, colors, Arabic/RTL, behaviour, data format) rewritten in native Android Kotlin (Jetpack Compose).
Source of truth: `teacher-app-v0_14-android.zip` (Capacitor app). Package id and signing key are unchanged, so the new APK installs over the old one.

| # | Point | Status |
|---|-------|--------|
| 1 | Project setup + data layer (models, payment rules, lectures, cancel, lesson counter, monthly summary, backup encrypt/decrypt, storage) | ✅ done, verified against the JS logic |
| 2 | UI kit, animated logo, login + sign-up, profile setup, 5-tab bottom bar with late-payment badge, back button, dialogs, messages | ✅ done (not compiled yet, see note) |
| 3 | الرئيسية (home): today counters, next lecture with meeting link, today's schedule, cancel / restore, cancel whole day | ✅ done (not compiled yet) |
| 4 | الجدول (daily calendar with overlap columns + now line, weekly view, day navigation, cancel day) | ✅ done (not compiled yet) |
| 5 | حصة / وقت مشغول forms (student multi-select with Arabic search, weekly days, saved links, places, date/time pickers, delete scopes) | ✅ done (not compiled yet) |
| 6 | الطلاب (search + status filter, cards, details with payment history, record payment, delete, add/edit form with monthly / lessons modes and the student's repeating lectures) | ✅ done (not compiled yet) |
| 7 | المدفوعات (status counters, month switcher, monthly financial summary with red/orange/green remaining, follow-up list) | ✅ done (not compiled yet) |
| 8 | الإعدادات (menu, notifications default reminder, saved links add/edit/delete, places, profile, account, logout; backup screen placeholder) | ✅ done (not compiled yet) |
| 9 | Google sign-in (on-device Authorization API), Drive encrypted backup / restore, restore offer on a new phone, nightly auto-backup worker + in-app catch-up, Meet link creation | ✅ done (not compiled yet) |
| 10 | Notifications: alarm-based meeting reminders (works with the app closed, live countdown, "Now – الآن"), re-arm after reboot/update, late/due payment alerts, in-app countdown messages, notification permission, exact-alarm setting | ✅ done (not compiled yet) |
| 11 | Final review pass, README, fixes found in review (data-call argument bug, logo float, splash theme) | ✅ done |

## How it is verified (point 1)
`parity/gen.js` runs the ORIGINAL `local-api.js` and records its answers (`parity/vectors.json`); the Kotlin unit tests
(`app/src/test`) replay the same inputs and must give identical results: 2,814 payment-status cases, 60 monthly summaries,
357 lecture occurrences, and a backup file encrypted by the old app must decrypt in the new one.

## Build
Push to GitHub → Actions → "Build Android app (Kotlin)" → artifact `muallimi-android` → `muallimi.apk`.
Or open the folder in Android Studio (Ladybug+) and run.

## Note on point 2
The screens use Jetpack Compose, which could not be compiled in my sandbox (no Android SDK there). The first GitHub Actions run is the first real compile:
if it reports an error, send me the log and I fix it before moving on.

## Note on Google (point 9)
Google sign-in uses the same Android OAuth client as before (package `com.teacherapp.muallimi` + the signing SHA-1 shown in the GitHub Actions summary), so no new Google Cloud setup is needed as long as the same keystore is used.
