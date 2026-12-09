# مُعلّمي — native Android (Kotlin / Jetpack Compose)

Same app as the Capacitor version (same screens, colors, Arabic RTL, rules and data format), rewritten in Kotlin.

## Build
1. Push this folder to GitHub (a new repo or replace the old one).
2. Actions → **Build Android app (Kotlin)** → download artifact `muallimi-android` → `muallimi.apk`.
   The run also prints the signing SHA-1 in the job summary.
Or open the folder in Android Studio (Ladybug or newer) and press Run.

## Moving from the old app
* Same package id and same keystore (`keystore/muallimi.keystore`): the new APK installs over the old one and Google sign-in keeps working (same SHA-1).
* The two apps do not share storage. Before installing: in the OLD app run **الإعدادات → النسخ الاحتياطي → نسخ احتياطي الآن**.
  In the new app sign in with the same Google account: it offers to restore the backup (enter the backup password).
* Local test account: `teacher` / `1234`.

## Structure
* `domain/` pure Kotlin: models, payment rules (`Status`), lectures / cancel / counters / summary / backup (`Repo`), encryption (`Crypto`), reminder rules.
* `data/` storage (`AppStore`), session, Drive backup (`BackupService`, `BackupWorker`), reminder planner.
* `google/` Google sign-in (Authorization API) + Drive / Meet REST calls.
* `reminders/` alarms + notifications that work with the app closed.
* `ui/` Compose screens (one file per screen).
* `app/src/test` + `parity/`: unit tests that replay the OLD JavaScript logic's answers (`parity/gen.js` regenerates them).

Requires Android 8.0+ (API 26).
