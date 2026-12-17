# Changelog — DayGrid Android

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
