# Changelog — DayGrid Android

## 2026-12-18 (cycle 4) — Device verification on emulator, release hardening, 1.0.0

### Environment
- Installed Android emulator + API 34 google_apis x86_64 image (105 GB disk,
  16 GB RAM, hypervisor present); hand-written AVD `daygrid_api34`
  (avdmanager unusable on trimmed Studio JBR — config files created directly)

### Verified on device (emulator-5554, Android 14)
- **Instrumented tests: 6/6 PASS** (`connectedDebugAndroidTest`) — DAO
  persistence ×5 (incl. cascade delete, duplicate-replace) + MigrationTest
  v1→v2 row preservation. Fixed schema asset path (assets root) after first run.
- **Manual QA pass** (adb-driven, screenshots in store-assets/): cold launch,
  onboarding Skip + persistence, habit create/complete, **force-stop →
  relaunch persistence (checked state intact)**, task create, calendar with
  real completion on 2026-12-17, statistics (100% today/week/month from real
  records, correct 7-day chart), dark theme, Filipino locale end-to-end.
- **Reminder delivery**: habit reminder set +2 min → exact alarm visible in
  `dumpsys alarm` (RTC_WAKEUP → ReminderReceiver) → notification delivered
  on time ("Time for: ReminderTest" in shade + dumpsys notification).
- **Release smoke test**: R8 release APK signed with debug key via Gradle
  conditional signing, installed on emulator — cold launch, onboarding, Home,
  zero crashes. Temp signing file deleted; unsigned artifacts regenerated.

### Bugs found & fixed by device QA
- **Onboarding Skip unreachable**: content drew under the status bar
  (edge-to-edge without insets) — taps eaten by SystemUI, button invisible.
  Fixed with `statusBarsPadding()`/`navigationBarsPadding()`.
- **Locale race**: `collectAsStateWithLifecycle(initialValue="en")` fired a
  spurious `setApplicationLocales(en)` on recreate, undoing Filipino/Cebuano
  choices (selection persisted, UI stayed English). Fixed with nullable
  collect + null-guarded effect.
- **Settings radio rows**: only the 48dp circle was tappable — whole rows now
  clickable (theme, language, week-start, habit schedule).
- Filipino summary count wrapped mid-number — `softWrap=false` on counters.
- Backup/data-extraction rules pointed at non-existent SharedPref paths —
  corrected to real DataStore file + DB WAL sidecars (cycle 3).

### Release preparation
- Version `1.0.0-rc1` → **`1.0.0`** (code 1); adaptive launcher icons
  (foreground grid mark w/ amber center + monochrome themed layer), legacy
  round drawable removed.
- **Conditional signing config**: release signing activates only when
  `keystore.properties` (gitignored) or DAYGRID_* env vars exist; no
  credentials in repo. Guardian runbook in PLAY-STORE.md. Unsigned
  production-pending artifacts: APK 2.6 MB, AAB 5.2 MB.
- PLAY-STORE.md: accurate listing copy, data-safety draft (verified: no
  INTERNET permission in merged manifest via aapt2), privacy explanation,
  guardian/account responsibilities, screenshot plan.
- Genuine store screenshots captured on emulator → `store-assets/screenshots/`.
- Note: standalone `java -jar apksigner.jar` fails on this machine's trimmed
  Studio JBR (missing lib/jvm.cfg) — sign via Gradle instead (verified).

## 2026-12-17 (cycle 3) — Final QA, lint cleanup, Robolectric verification, release candidate

### Audit fixes
- **Backup restore atomicity**: import now deletes + inserts inside ONE Room
  transaction (previously `clearAllTables()` committed the wipe before the
  transaction, so a failed insert could leave an empty database). Added
  `deleteAll()` DAO queries (Category/Habit/HabitCompletion/Task).
- **Auto Backup paths**: backup_rules/data_extraction_rules pointed at
  non-existent SharedPreferences paths; corrected to the real DataStore file
  (`file/datastore/daygrid_settings.preferences_pb`) + DB WAL sidecars.
  Cloud backup remains excluded (local-first privacy); device-transfer included.
- **Home summary semantics**: "Today's Summary" task progress now uses today's
  due tasks (was mixing all-time completed/active counts).
- **Lint (46 errors → 0)**: `windowLightNavigationBar` moved to values-v27 /
  values-night-v27 themes; 30 dead strings deleted; used strings translated
  (fil/ceb: weekly/monthly completion, consistency, backup/restore, tabs,
  delete-all confirm, permission text, week-start days); 25 unused colors
  pruned from light+night; `@SuppressLint(InlinedApi)` on the exact-alarm
  settings intent (unreachable pre-31); obsolete SDK guard removed.
- **Accessibility**: habit/task checkbox state descriptions (localized via
  string resources), calendar day-cell semantics, localized prev/next month.
- **Overflow fix**: habit custom-days chips now in a FlowRow (wrap on narrow screens).
- **Onboarding pager**: indicator dots rebuilt as real dp circles (was a
  fractional-width hack with text glyphs).

### Dependencies
- **Coil removed** (zero usages), WorkManager already removed (cycle 2).

### Verification (cycle 3)
- **Robolectric JVM tests (real SQLite)** ×4: file DB close/reopen persistence,
  backup export→wipe→import round trip, malformed + future-version import
  leaves DB intact, orphan-FK import cleanup + default reseed.
- BackupData wire-format tests ×5 (round trip, unknown-field tolerance,
  empty object, malformed/wrong-type rejection).
- Total unit tests: **36/36 passing**. `lintDebug` clean of errors.
- **Release candidate**: `versionName 1.0.0-rc1`, R8 minify + shrink on with
  updated proguard rules → `app-release-unsigned.apk` (2.6 MB) and
  `app-release.aab` (5.2 MB). Unsigned: a signing keystore is required
  before Play upload (none exists in the project, by design).
- Still no device/emulator: instrumented tests compile-verified only.

## 2026-12-17 (cycle 2) — Exact reminders, DB v2 migration, backup/restore, categories, calendar editing

### Priority 1 — Exact reminders (AlarmManager replaces WorkManager polling)
- New `util/ReminderTimeCalculator` (pure, 11 unit tests): next habit trigger
  (schedule-aware, 8-day scan) and one-shot task trigger from HH:mm times
- New `notification/ReminderScheduler` (per-entity PendingIntents,
  FLAG_IMMUTABLE; setExactAndAllowWhileIdle when SCHEDULE_EXACT_ALARM granted,
  inexact fallback otherwise; USE_EXACT_ALARM deliberately not requested),
  `ReminderReceiver` (re-validates from DB before notifying, habit chain
  reschedule, task one-shot), shared `Notifications` poster
- BootReceiver now recovers alarms after boot / package replace / timezone /
  time changes; Application.onCreate also reschedules (heals missed days)
- Scheduling wired into save/archive paths (Habits, Tasks, Home, Calendar VMs)
  and Settings notification toggle (on → rescheduleAll, off → cancelAll);
  data wipe cancels alarms before clearing
- Settings shows exact-alarm permission status with guided opt-in to the
  system setting (refreshes on resume)
- NotificationWorker deleted; WorkManager dependency removed

### Priority 2 — Database reliability
- Schema export enabled (app/schemas committed); DB v1→v2 adds indexes
  `habit_completions(habitId)` + `tasks(completedAt)`
- `MIGRATION_1_2` hand-written; `fallbackToDestructiveMigration()` REMOVED
- Migration verified offline: v1 schema replayed in SQLite, sample rows
  inserted, migration applied — rows preserved and index DDL matches
  Room-generated 2.json exactly. Instrumented MigrationTest added for
  device/emulator runs (schema JSONs in androidTest assets)

### Priority 3 — Missing functionality
- Backup/restore: versioned JSON (BackupData/BackupRepository) exported and
  imported via SAF in Settings; validation before wipe, transactional
  restore, orphan category refs nulled, empty-category reseed guard,
  reminders recomputed after import, last-backup timestamp persisted/shown
- Category management UI (Settings): add/rename/recolor/delete custom
  categories; defaults locked (FK SET_NULL protects existing rows)
- Calendar: tapping a day's task or habit opens its edit form
- Fixed missing kotlinx.serialization compiler plugin (BackupData.serializer
  unresolved) — the plugin is now applied in root + app build files

### Priority 4/5 — Verification prep + polish
- Instrumented DAO tests (5) + migration test (1) written; `testDebugUnitTest`
  27/27 green (added ReminderTimeCalculatorTest ×11)
- Animations setting wired (onboarding pager instant vs animated);
  calendar a11y semantics + localized prev/next descriptions;
  LinearProgressIndicator/progress lambda deprecations fixed, `-opt-in`
  compiler args cleaned, `packaging` DSL renamed
- Still NO device/emulator: instrumented tests compile-verified only
  (`assembleDebugAndroidTest`), not executed — see QA-REPORT.md

## 2026-12-17 — Handoff takeover: Stage 1–6 foundation + core features

Adopted the existing Kilo Code project at `DayGrid-Android` (Kotlin/Compose/Room)
without replacing its architecture. The project did not compile on arrival.

### Fixed (Stage 2 — build repair)
- SettingsRepository rewritten from broken RxJava DataStore code to coroutines
  DataStore (single top-level instance); Settings.kt bogus import removed
- Missing imports across HabitRepository (Flow.first, Calendar), DateUtils (R),
  HomeViewModel (Task), NotificationWorker (CategoryRepository)
- MainActivity invalid `by viewModels { Factory { } }` pattern replaced;
  Modifier.fillMaxSize fixed
- DayGridComponents: FilledButton→Button, PainterRes→@DrawableRes, Color(String)
  replaced with safe hex parsing, nullable Card onClick handled
- HomeScreen: lifecycle-runtime-compose dependency added, rememberLazyListState
  misuse fixed, suspend toggles moved into ViewModel scope, RowScope quick actions
- Reactive Flow count queries for task counts (replacing suspend snapshots)
- Calendar `weight` import, TasksScreen composable-in-LazyColumn string calls
- Manifest: NotificationWorker wrongly declared as a service — removed
  (it is a WorkManager CoroutineWorker); unused FOREGROUND_SERVICE removed
- BootReceiver: removed illegal `.await()` in onReceive; reminder period corrected
  to the legal 15-minute WorkManager minimum; scheduling centralized and also
  enqueued from Application.onCreate
- Duplicate Room singletons consolidated onto DayGridDatabase (seeding callback)
- Missing strings added (today_summary, relative-time, form validation, sections)

### Added (Stage 3–5 — features)
- DayGridTheme (brand palette matching website #157347, light + dark), wired to
  persisted theme setting; Android 12+ splash theme with grid-mark icon
- Navigation Compose shell: Home / Habits / Calendar / Statistics / Settings
  bottom bar; Home quick actions open create forms directly
- Onboarding pager with language selection (EN/Filipino/Cebuano), persisted
- Habits screen (segmented Habits/Tasks): list with today toggle, streak flame,
  category, edit/archive; create/edit dialog (schedule types incl. custom days,
  color swatches, reminder time with validation)
- Tasks screen: overdue/today/upcoming/no-date sections, completed collapsible,
  create/edit dialog (due date picker, priority, category, reminder)
- Calendar: 42-cell month grid from real completions/due tasks, week-start
  setting, day detail with habits/tasks, prev/next/today navigation
- Statistics: today/7-day/30-day real completion rates, 7-day bar chart,
  per-habit streaks + 30-day rates, task counts
- Settings screen: theme, language (applied via AppCompat locales), notification
  permission flow, week start, haptics (wired) / animations toggles, honest
  disabled backup placeholder, delete-all-data with confirm (wipes + reseeds)
- Filipino (values-fil) and Cebuano (values-ceb) translations for core strings

### Changed (Stage 6 — correctness)
- Streak math extracted to pure `StreakCalculator` (DST-safe Calendar day
  stepping instead of fixed 24h offsets; unfinished today does not break a
  streak; unscheduled days skipped) — HabitRepository delegates to it
- Home summary denominator corrected to today's scheduled habit count

### Tests
- 16 JVM unit tests (DateUtils ×7, StreakCalculator ×9) — all passing
- `assembleDebug` green; no device/emulator available for runtime testing
  (see QA-REPORT.md limitations: reminder precision, migrations, audit items)

### Docs
- README.md, DEVELOPMENT.md (Stage 1 inventory A–H + decisions), ROADMAP.md,
  QA-REPORT.md created for this handoff
