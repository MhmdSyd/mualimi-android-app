# مُعلّمي — Mualimi (Teacher Management App)

Android app for teachers (Arabic only, full RTL). **This phase delivers the foundation:**
architecture, Google authentication (teacher), first-time profile setup, and the main navigation
with placeholders for features that other agents will implement.

| Area | Choice |
|---|---|
| Language / UI | Kotlin 2.0, Jetpack Compose, Material 3 (light, RTL forced, Cairo font) |
| Architecture | MVVM + Clean layers (`core`, `domain`, `data`, `presentation`), single Gradle module |
| Async | Coroutines + Flow |
| DI | Hilt 2.52 (KSP) |
| Navigation | Navigation Compose 2.8 |
| Auth | Credential Manager (Google sign-in) → local session; no Firebase |
| Local profile store | Jetpack DataStore (non-sensitive data only) |
| SDK | minSdk 26, target/compile 35, JDK 17, Gradle 8.9, AGP 8.7.3 |

## Quick start

1. Install Android Studio (Ladybug or newer) with JDK 17.
2. Complete **[docs/GOOGLE_SETUP.md](docs/GOOGLE_SETUP.md)** (Google Cloud OAuth clients and the fixed signing SHA-1; no Firebase).
3. Open the project folder in Android Studio and let Gradle sync, or from a terminal:

```bash
./gradlew assembleDebug          # build the debug APK  → app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # unit tests (no device needed)
./gradlew connectedDebugAndroidTest   # UI tests (emulator/device required)
```

The project **compiles without credentials** (so CI works on a fresh clone); running the sign-in
flow requires `GOOGLE_WEB_CLIENT_ID` (see the setup guide).

## CI & secrets (GitHub Actions)

`.github/workflows/android.yml` runs unit tests and builds a debug APK on every push/PR, then uploads it
as a downloadable artifact. **No secret is needed to push code or to get a green build.**

To get an APK where Google sign-in works, add these in the repo's *Settings → Secrets and variables → Actions*
(encrypted, never in git, you type them in yourself):

| Secret | Value |
|---|---|
| `GOOGLE_WEB_CLIENT_ID` | the OAuth web client ID |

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
│   ├── auth/     LocalAuthenticationRepository, CredentialManagerTokenProvider
│   └── teacher/  DataStoreTeacherRepository
└── presentation/
    ├── theme/        Approved palette, Cairo typography, RTL theme
    ├── navigation/   Routes + AppNavHost (session-driven)
    ├── login/        Login screen + ViewModel
    ├── profile/      First-time profile setup + ViewModel
    ├── main/         MainShell (bottom navigation) + MainNavGraph
    └── features/     home · schedule · students · settings (placeholders) · payments (implemented, see docs/PAYMENTS.md)
```

## How authentication flows

`SessionViewModel` exposes one `SessionState` (Loading / SignedOut / NeedsProfile / SignedIn),
derived from the local session + the stored teacher profile. `AppNavHost` navigates purely from it:

- **SignedOut** → Login. Tapping *المتابعة بحساب Google* opens Credential Manager, the Google ID token
  is read for the account id/name/e-mail/photo, and the state changes by itself.
- **NeedsProfile** (first sign-in) → Profile setup, pre-filled with Google name/email/photo → save → dashboard.
- **SignedIn** (returning teacher, also after app restart) → dashboard directly.
- Logout (الإعدادات → تسجيل الخروج, with confirmation) clears the local session and credential state (local data stays on the device).

The student tab is visible but disabled. Student login is intentionally not implemented.

## Security notes

- No passwords are handled. The Google ID token is read once and discarded;
  the app never persists tokens (DataStore holds only the non-sensitive teacher profile).
- Nothing secret is committed: `local.properties` and release keystores are git-ignored (the debug keystore is committed on purpose).
  The web client ID is injected at build time (`-PGOOGLE_WEB_CLIENT_ID`, `local.properties`, or env var).
- `allowBackup=false`.

## For the next agents

See **[docs/INTEGRATION.md](docs/INTEGRATION.md)** (extension points, contracts, CI notes).

## Status

Tests (unit: session/registration/login/logout/navigation routes; UI: login screen, bottom navigation,
logout confirmation) are written. See "Verification status" in INTEGRATION.md for what has and has not
been executed.



##EoT

