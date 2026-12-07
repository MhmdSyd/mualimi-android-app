# مُعلّمي — Mualimi (Teacher Management App)

Android app for teachers (Arabic only, full RTL): Google sign-in, students, schedule (حصص),
payments, locations, Google Meet links and encrypted backup.

## Features (v0.2)
- **الجدول:** daily Google-Calendar-style timeline + weekly list; add/edit/delete حصة and busy slots; one-to-one and group.
  Duration dropdown 15/30/45/60 + any custom value (default 30). Title defaults to the student's name (editable).
  Location (العنوان) dropdown — طنبشا، أونلاين، بركة السبع — with add/rename/delete screen.
- **Google Meet:** reuse a saved link or generate a unique one (Google Calendar API); links are saved for reuse.
- **الطلاب:** name, age, qualification, address, mobile, amount; طريقة الحساب (شهري / عدد حصص); نوع الدفع (مقدم / مؤخر); search & filters; details + payment history.
- **المدفوعات:** statuses تم الدفع / مستحق الدفع / متأخر / غير مستحق الدفع, computed automatically (see below).
- **Backup:** AES-256-GCM encryption with a password-derived key; restore requires the key.

## Payment rules (implemented in `domain/academy/PaymentCalculator.kt`, unit-tested)
**شهري** — a cycle starts at the student's anchor date (first lesson date, or last payment date + one month /
+1 day for مقدم / مؤخر) and repeats monthly. مقدم: days 1–5 of the cycle are "مستحق الدفع", after that "متأخر".
مؤخر: day 25 until the end of the cycle is "مستحق الدفع", after that "متأخر". Before the window: "تم الدفع"
(previous cycle settled) or "غير مستحق الدفع". Confirming a payment covers the earliest unpaid cycle.

**عدد حصص** — cycle size defaults to 8 (editable). Every finished حصة in the schedule adds 1 to the counter of each
lesson-based student in it (counted once, when the app is open/started). At the target → "مستحق الدفع".
Confirming payment subtracts the paid lessons: extra lessons carry forward (10 → 2); early payment leaves
a prepaid balance (5 → −3); the next cycle starts automatically.

| Area | Choice |
|---|---|
| Language / UI | Kotlin 2.0, Jetpack Compose, Material 3 (light, RTL forced, Cairo font) |
| Architecture | MVVM + Clean layers (`core`, `domain`, `data`, `presentation`), single Gradle module |
| Async | Coroutines + Flow |
| DI | Hilt 2.52 (KSP) |
| Navigation | Navigation Compose 2.8 |
| Auth | Credential Manager (Google ID token) → Firebase Authentication |
| Local profile store | Jetpack DataStore (non-sensitive data only) |
| SDK | minSdk 26, target/compile 35, JDK 17, Gradle 8.9, AGP 8.7.3 |

## Quick start

1. Install Android Studio (Ladybug or newer) with JDK 17.
2. Complete **[docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md)** (Firebase project, SHA-1, `google-services.json`, web client ID).
3. Open the project folder in Android Studio and let Gradle sync, or from a terminal:

```bash
./gradlew assembleDebug          # build the debug APK  → app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # unit tests (no device needed)
./gradlew connectedDebugAndroidTest   # UI tests (emulator/device required)
```

The project **compiles without credentials** (so CI works on a fresh clone); running the sign-in
flow requires `app/google-services.json` and `GOOGLE_WEB_CLIENT_ID` (see the setup guide).

## CI & secrets (GitHub Actions)

`.github/workflows/android.yml` runs unit tests and builds a debug APK on every push/PR, then uploads it
as a downloadable artifact. **No secret is needed to push code or to get a green build.**

To get an APK where Google sign-in works, add these in the repo's *Settings → Secrets and variables → Actions*
(encrypted, never in git, you type them in yourself):

| Secret | Value |
|---|---|
| `GOOGLE_SERVICES_JSON` | full contents of `google-services.json` |
| `GOOGLE_WEB_CLIENT_ID` | the OAuth web client ID |
| `DEBUG_KEYSTORE_BASE64` | `base64 -w0 debug.keystore` of a keystore you generate once; register its SHA-1 in Firebase |

Without `GOOGLE_SERVICES_JSON` the CI APK installs but cannot sign in (and may crash at launch).
Secrets are not exposed to pull requests from forks.

## Project structure

```
app/src/main/java/com/mualimi/app/
├── core/
│   ├── result/   AppResult, AppError (shared error handling)
│   ├── ui/       Shared Compose components (AppButton, AppCard, StatusBadge, EmptyState,
│   │             ConfirmDialog, AppHeader, PlaceholderScreen) + error → Arabic message mapping
│   └── di/       Hilt modules (bindings live here)
├── domain/
│   ├── model/        AuthUser, Teacher, SessionState
│   ├── repository/   AuthenticationRepository, TeacherRepository   ← contracts
│   ├── auth/         GoogleIdTokenProvider
│   └── usecase/      SignInWithGoogle, SignOut, ObserveSession, SaveTeacherProfile
├── data/
│   ├── auth/     FirebaseAuthenticationRepository, CredentialManagerTokenProvider
│   └── teacher/  DataStoreTeacherRepository
└── presentation/
    ├── theme/        Approved palette, Cairo typography, RTL theme
    ├── navigation/   Routes + AppNavHost (session-driven)
    ├── login/        Login screen + ViewModel
    ├── profile/      First-time profile setup + ViewModel
    ├── main/         MainShell (bottom navigation) + MainNavGraph
    └── features/     home · schedule · students · payments · settings  (placeholders)
```

## How authentication flows

`SessionViewModel` exposes one `SessionState` (Loading / SignedOut / NeedsProfile / SignedIn),
derived from Firebase's auth state + the stored teacher profile. `AppNavHost` navigates purely from it:

- **SignedOut** → Login. Tapping *المتابعة بحساب Google* opens Credential Manager, the Google ID token
  is exchanged with Firebase, and the state changes by itself.
- **NeedsProfile** (first sign-in) → Profile setup, pre-filled with Google name/email/photo → save → dashboard.
- **SignedIn** (returning teacher, also after app restart) → dashboard directly.
- Logout (الإعدادات → تسجيل الخروج, with confirmation) signs out of Firebase and clears credential state.

The student tab is visible but disabled. Student login is intentionally not implemented.

## Security notes

- No passwords are handled. Firebase stores and refreshes the session token in its own protected storage;
  the app never persists tokens (DataStore holds only the non-sensitive teacher profile).
- Nothing secret is committed: `google-services.json`, `local.properties`, keystores are git-ignored.
  The web client ID is injected at build time (`-PGOOGLE_WEB_CLIENT_ID`, `local.properties`, or env var).
- `allowBackup=false`.

## For the next agents

See **[docs/INTEGRATION.md](docs/INTEGRATION.md)** (extension points, contracts, CI notes).

## Status

Unit tests cover auth/session, payment calculation, lesson counting, reducers, JSON codec, backup crypto.
See "Verification status" in docs/INTEGRATION.md for what has actually been executed.
