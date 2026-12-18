# DayGrid Android — Development Document

Last updated: 2026-12-18 (2.0.0 AI completion) · Branch `feature/2.0-transformation`. Secure AI architecture: the Android app holds **no** provider credentials and talks only to the `backend/` proxy (Kotlin/JVM, port 8787), which keeps `DAYGRID_AI_API_KEY` server-side. Assistant has markdown rendering, timestamps, draft survival via SavedStateHandle, and an honest error taxonomy (offline / backend down / auth / rate limit / server / timeout / bad response). App unit tests 71/71, backend 9/9, lint clean, debug + unsigned release APK/AAB built. **Live AI is BLOCKED** until a real 9Router key is set locally (see AI-PROVIDERS.md) — no genuine model response has been observed yet. Production signing still pending guardian keystore (see PLAY-STORE.md). See ROADMAP.md and QA-REPORT.md.

## Build environment (verified 2026-12-17)

- Android SDK: `C:\Users\GEORGE PC\AppData\Local\Android\Sdk` (platform android-34, build-tools 34.0.0)
- Working JDK: Android Studio JBR (OpenJDK 25.0.3) at `C:\Program Files\Android\Android Studio\jbr`
  - ⚠️ The `java` on PATH (Eclipse Adoptium JDK 21 under `%LOCALAPPDATA%\Programs`) is a
    wrong-architecture binary and fails with "not a valid application for this OS platform".
    Always build with: `$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`
- Gradle wrapper 8.7, AGP 8.5.0, Kotlin 1.9.23, Compose BOM 2024.04.01, compileSdk/targetSdk 34, minSdk 26
- Build command: `.\gradlew.bat assembleDebug` (with JAVA_HOME above)
- Devices: `adb devices` = none connected; no emulator installed in SDK → compile + JVM unit tests only until a device/emulator is available.

## Stage 1 inspection inventory (Kilo Code handoff state)

### A. Existing architecture
Kotlin + Jetpack Compose + Material 3, single-activity. Manual repository construction
(no DI framework). Room (kapt) database `daygrid.db` v1 with entities Category, Habit,
HabitCompletion (composite PK habitId+date, FK CASCADE), Task. DAOs expose Flow queries.
Repositories wrap DAOs + streak/rate calculations. DataStore Preferences intended for
settings (broken, see below). WorkManager `NotificationWorker` (CoroutineWorker, 1-minute
periodic — below the 15-min platform minimum) + `BootReceiver`. No navigation graph:
MainActivity renders only HomeScreen with TODO navigation callbacks. No tests exist.
No git repository. No documentation existed before this file.

### B. Completed (designed, in source)
- Room schema: habits (schedule types DAILY/WEEKDAYS/CUSTOM, reminder fields, category FK SET_NULL),
  tasks (priority, due date/time, completion/archive flags), categories seeded with 8 defaults
  via DatabaseCallback.onCreate, habit completions.
- DAOs: CRUD + Flow list queries (active/archived/paused/by-category/due-on-date/overdue), completions by date/range.
- Repositories: completion toggle/set, streak + best-streak + completion-rate calculations
  (schedule-aware), task completion/archive state.
- Brand palette in res/values (green #157347 matching the website, amber accent), nav/string
  resources for all planned screens, vector drawables for nav/add/notification icons.
- Home UI: summary card + today's habits/tasks lists (non-compiling, see E).

### C. Partially completed
- HomeScreen/HomeViewModel: UI exists but does not compile (missing lifecycle-compose dep,
  suspend calls from UI, type-inference cascades, missing `today_summary` string).
- Settings: SettingsKeys defined; SettingsRepository written against RxJava DataStore APIs
  that are not dependencies — does not compile, no Settings screen exists.
- Notifications: worker logic written (checks settings + habit/task reminder times);
  manifest wrongly declares the Worker as a `<service>`; boot receiver uses `.await()`
  in a non-coroutine context; 1-minute periodic interval is invalid (< 15 min minimum).
- MainActivity: default MaterialTheme (XML palette unused in Compose), manual ViewModel
  factory written with an invalid `by viewModels { ViewModelProvider.Factory { } }` pattern,
  duplicate DB singleton vs DayGridApplication, unused settingsRepo field/imports.
- DayGridDatabase seeds categories onCreate; DayGridApplication duplicates the singleton
  without the seeding callback (two instances of same file if both used).

### D. Missing features
- Navigation (all callbacks TODO), Habits/Tasks/Calendar/Statistics/Settings/Onboarding screens
- Create/edit forms for habits and tasks; category management UI
- Compose theme (light/dark), branded splash content
- Language resources: no values-fil / values-ceb; DateUtils R references to missing strings
  (just_now, in/out minutes/hours/days)
- Tests (unit/instrumented), CI, git history, README/ROADMAP/QA docs
- Backup/restore, export/import (Stage 7), AI (future phase)

### E. Build problems (initial `assembleDebug` FAILED at :app:compileDebugKotlin)
Missing imports (`Flow.first`, `Calendar`, `Task`, `R`, `TextAlign`, `TextOverflow`, `width`),
RxJava DataStore imports in SettingsRepository (`preferencesDataStore` delegate, `asFlow`),
Settings.kt bogus `PreferencesKeys` import, MainActivity factory/delegate errors,
`FilledButton`/`PainterRes` non-existent APIs in DayGridComponents/HomeScreen,
`Color(String)` misuse, nullable Card onClick, suspend toggles called from composables,
`collectAsStateWithLifecycle` without lifecycle-runtime-compose dependency,
NotificationWorker missing CategoryRepository import + illegal `return` in withContext,
BootReceiver `.await()` misuse, CategoryRepository `insertAll().size` on Unit,
HomeViewModel `.asFlow()` on Flow/suspend counts. Schema warning: HabitDao
getActiveHabitsWithCategory missing @Transaction.

### F. Technical debt
- `fallbackToDestructiveMigration()` on Room v1 (acceptable pre-release; must plan real
  migrations before any shipped data exists) — documented, intentionally kept for now.
- expandosive dependencies (material-icons-extended, Coil, serialization-json) currently
  unused — kept (Kilo's choices), flagged for later pruning decision.
- Streak math uses fixed 24h millisecond steps (DST-imperfect) and lives in the repository
  tied to DAOs — to be extracted to a pure, unit-tested calculator.
- Reminder polling via periodic WorkManager is imprecise; exact alarms (permissions already
  declared) are the correct Stage 4 design.
- Default `System.currentTimeMillis()` defaults in entity constructors (testability).

### G. Recommended next steps
1. Repair compilation with minimal, root-cause fixes (Stage 2) — SettingsRepository rewrite
   to coroutines DataStore, import/API fixes, DAO Flow-count queries, manifest worker fix.
2. Compose DayGridTheme (brand palette, light+dark) + splash, Navigation Compose shell with
   bottom bar (Home/Habits/Calendar/Statistics/Settings), onboarding gate via DataStore.
3. Habits + Tasks screens with create/edit forms wired to repositories (automatic saving).
4. Calendar (month grid from real records) + Statistics (real rates/streaks).
5. Settings screen (theme/language/notifications/week-start/haptics/data wipe), fil/ceb strings.
6. Extract pure StreakCalculator + DateUtils unit tests; run `testDebugUnitTest`.
7. Docs (README/ROADMAP/QA-REPORT/CHANGELOG) + git init with Android .gitignore.

### H. First implementation task (started immediately after this inventory)
Stage 2 foundation repair: make `assembleDebug` pass without changing Kilo's architecture,
then add theme + navigation shell.

## Decisions log
- 2026-12-17: Keep Kilo's Kotlin/Compose/Room architecture and package structure; repair, don't rewrite.
- 2026-12-17: Settings via coroutines DataStore (top-level delegate = single instance);
  RxJava dependency deliberately NOT added.
- 2026-12-17: Counts for Home become reactive Flow DAO queries (no suspend snapshots).
- 2026-12-17: Reminder period corrected to the legal 15-minute WorkManager minimum;
  exact-alarm scheduling deferred to the reminders stage and documented as a limitation.
- 2026-12-17: Consolidate DB access on DayGridDatabase.getDatabase (the callback-seeding
  singleton); DayGridApplication.getDatabase delegates to it.
- 2026-12-17 (cycle 2): Exact reminders via AlarmManager (per-entity PendingIntents,
  setExactAndAllowWhileIdle + inexact fallback). `USE_EXACT_ALARM` deliberately NOT
  requested (reserved for alarm-clock apps; misleading). WorkManager removed entirely —
  receiver re-validates from DB before notifying, so stale alarms after edit/delete/
  archive are harmless no-ops that self-clean.
- 2026-12-17 (cycle 2): DB v2 via hand-written MIGRATION_1_2 (two indexes);
  `fallbackToDestructiveMigration` removed; schemas exported to app/schemas and
  copied to androidTest assets for MigrationTestHelper.
- 2026-12-17 (cycle 2): Backup format = versioned JSON (BackupData v1) using
  kotlinx.serialization (compiler plugin added — it was missing); restore validates
  fully before clearing tables, runs inserts in a Room transaction, nulls orphan
  category FKs, reseeds defaults only if the table ends up empty.
- 2026-12-17 (cycle 2): Streak rule confirmed — unfinished today does not break a
  streak (StreakCalculator), replacing Kilo's harsher repo logic.
