# Integration notes for the next agents

## Contracts (do not break)
- `domain/repository/AuthenticationRepository` — `currentUser: Flow<AuthUser?>`, sign-in with Google ID token, sign-out.
- `domain/repository/TeacherRepository` — `observeTeacher(uid)`, `getTeacher(uid)`, `saveTeacher(teacher)`.
  Bound to `RoomTeacherRepository` (imports the old DataStore profile once). To change storage, add an implementation and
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

## Not implemented here (by design)
Student login, student/calendar screens, notifications. (Payments: implemented, see [PAYMENTS.md](PAYMENTS.md).)

Data layer and Drive backup: see [DATABASE.md](DATABASE.md), [BACKUP.md](BACKUP.md), [DRIVE_SETUP.md](DRIVE_SETUP.md).
The Settings screen has only the account card and logout; notification/meeting-link rows belong to later agents.

## CI (GitHub Actions)
Workflow: `.github/workflows/android.yml` (tests + debug APK artifact). Secrets setup: see "CI & secrets" in README.

### Notes
- Build works without secrets: `./gradlew assembleDebug testDebugUnitTest` on JDK 17 (`actions/setup-java`, `gradle/actions/setup-gradle`).
- To test real sign-in builds, provide the `GOOGLE_WEB_CLIENT_ID` env var and write `app/google-services.json` from a secret
  (`echo "$GOOGLE_SERVICES_JSON" > app/google-services.json`).
- Gradle wrapper (8.9) is committed; `./gradlew` is executable.

## Verification status (honest)
Written in an environment **without access to Google Maven / Gradle distributions**, so `./gradlew` could not be
executed there: the project has **not been compiled and the tests have not been run**. Everything is written against
the pinned stable versions in `gradle/libs.versions.toml`. First step for the next person: run
`./gradlew assembleDebug testDebugUnitTest` and fix any compile nit before building on top.
