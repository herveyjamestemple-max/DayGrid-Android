# Changelog — DayGrid Android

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
