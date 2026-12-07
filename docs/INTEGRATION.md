# Integration notes for the next agents

## Contracts (do not break)
- `domain/repository/AuthenticationRepository` — `currentUser: Flow<AuthUser?>`, sign-in with Google ID token, sign-out.
- `domain/repository/TeacherRepository` — `observeTeacher(uid)`, `getTeacher(uid)`, `saveTeacher(teacher)`.
  Currently bound to `DataStoreTeacherRepository` (local). To move to cloud storage, add a new implementation and
  change the single `@Binds` in `core/di/Modules.kt` — no caller changes needed.
- `domain/model/Teacher` — uid, name, email, photoUrl, subject, phone, defaultMeetingLink. Add fields with defaults only.
- `domain/model/SessionState` — the single source of truth for auth/onboarding state.

## Getting the signed-in teacher
`MainShell(teacher, onSignOut)` already receives the current `Teacher`; pass it down to your screen
(see `HomeScreen(teacher)`), or inject `ObserveSessionUseCase` / `AuthenticationRepository` in your ViewModel.
`teacher.uid` is the key to scope every feature's data per teacher.

## Adding a feature screen
Each bottom-tab destination has its own package under `presentation/features/<name>/` containing a placeholder.
1. Replace the placeholder in that package (keep the file/function name or update `MainNavGraph` in `presentation/main/MainShell.kt`).
2. Need sub-screens (e.g. add-lecture, student details)? Add routes inside `MainNavGraph` (or a nested graph) and hide the
   bottom bar for full-screen flows by moving them to a top-level route in `presentation/navigation/Navigation.kt`.
3. Create ViewModels with `@HiltViewModel`; add repositories as interface (domain) + implementation (data) + `@Binds` (core/di).

## Shared UI (core/ui)
`AppButton`, `AppOutlinedButton`, `AppTextField`, `AppHeader`, `AppCard`, `StatusBadge`,
`PaymentStatusBadge` + `PaymentStatusStyle` (Paid/Due/Late/Awaiting — the approved colors), `EmptyState`,
`ConfirmDialog`, `ErrorBanner`, `LoadingContent`, `PlaceholderScreen`.
Colors/typography: `presentation/theme` (`AppColors`, Cairo). **Strings:** Arabic only in `res/values/strings.xml`
(never add other `values-xx` folders; the build filters to `ar`).
Layout rule: screens never pad the status bar (the root paints it teal); bottom insets are handled by the nav bar.

## Errors
Domain code returns `AppResult<T>` with an `AppError`; map to Arabic text in `core/ui/ErrorMessages.kt`.

## Data layer (v0.2)
`AcademyData` (students, lessons, payments, locations, meet links) is stored as one versioned JSON document per teacher in DataStore
(`data/academy`). Screens read it through `AcademyViewModel`; all changes are pure functions in `domain/academy/Reducers.kt` applied atomically
via `UpdateAcademyUseCase`. JSON decoding is tolerant (defaults for missing fields, legacy payment labels mapped) so older data is not lost.
Edge behaviours worth knowing: lesson completion is evaluated while the app is open (catch-up on next start); editing a completed lesson keeps its
counted state; deleting a completed lesson does not reduce the counter.

## Not implemented
Student login, notifications (settings row not present), direct Google Drive API sync (backups go through the system file picker), last-backup timestamp.

## CI (GitHub Actions)
Workflow: `.github/workflows/android.yml` (tests + debug APK artifact). Secrets setup: see "CI & secrets" in README.

### Notes
- Build works without secrets: `./gradlew assembleDebug testDebugUnitTest` on JDK 17 (`actions/setup-java`, `gradle/actions/setup-gradle`).
- To test real sign-in builds, provide the `GOOGLE_WEB_CLIENT_ID` env var and write `app/google-services.json` from a secret
  (`echo "$GOOGLE_SERVICES_JSON" > app/google-services.json`).
- Gradle wrapper (8.9) is committed; `./gradlew` is executable.

## Verification status (honest)
Written in an environment **without access to Google Maven / Gradle / Android SDK**, so `./gradlew` could not be
executed there: the Android code has **not been compiled**. What *was* executed (Kotlin 2.0.21 on JVM, real test sources, minimal JUnit stub):
`PaymentCalculatorTest`, `ReducersTest`, `BackupCryptoTest` — 22/22 passed. Not executed: everything depending on Android/Compose/Hilt/Firebase/org.json
(UI, ViewModels, JSON codec test, Meet service, instrumented tests). Everything is written against
the pinned stable versions in `gradle/libs.versions.toml`. First step for the next person: run
`./gradlew assembleDebug testDebugUnitTest` and fix any compile nit before building on top.
