# Changelog — DayGrid Android

## 2026-12-18 (2.0.0, request normalization) — fix Gemini HTTP 400 "ending with a model turn"

- **Root cause (reproduced against the live provider):** the 8-message request
  window can end with an assistant turn (e.g. Retry after a stored reply), and
  Gemini's OpenAI-compatible layer rejects that with HTTP 400
  `INVALID_ARGUMENT: Requests ending with a model turn are not supported.`
- **Fix:** `buildRequestMessages` now trims the API request to the newest user
  message. Trailing assistant turns are excluded **only from the request** -
  Room storage, the UI conversation and ordering are untouched.
- Verified against the provider: leading-assistant and consecutive same-role
  turns are accepted (200), so they are preserved rather than over-normalized.
- **+9 regression tests** (assistant-ending history, user-ending, interrupted/
  cancelled/retried, consecutive roles, cap-then-trim, only-assistant fallback,
  ordering, non-mutation, context summary). App unit **94/94**, backend 23/23.
- `reasoning_effort: low` experiment: **INCONCLUSIVE** (provider returned
  503/429 during all attempts) - not adopted, production unchanged.

## 2026-12-18 (2.0.0, finalization) — code-review follow-ups

- **Backend**: the upstream connection is now disconnected *before* the retry
  backoff (previously held open up to 5 s). Retry policy unchanged: max 2
  attempts, only 503/429, never 401/403/400/500/502 or timeouts.
- **Android**: upstream provider failures are now distinguished from DayGrid
  backend auth errors using the backend's sanitized `upstreamStatus` field
  (`AiException.ProviderError`), with accurate messages for provider 401/403,
  429, 503, 502/504 and other 5xx. No provider text or credentials shown.
- **Assistant UX**: the Retry action is hidden after a user cancellation
  ("Request canceled"); cancellation and request gating behavior unchanged.
- **Tests**: app unit **77/77**, backend **23/23**. The new provider-error
  tests caught a real defect (upstreamStatus was parsed from the wrong JSON
  level), which is fixed. Builds: `assembleDebug`, `assembleRelease`,
  `bundleRelease`, `lintDebug` all pass.

## 2026-12-18 (2.0.0, AI reliability phase) — timeout hierarchy, bounded retry, duplicate protection, clearer errors

- **Timeout hierarchy**: backend upstream read timeout 60 s → **90 s**;
  Android read timeout 60 s → **105 s** (connect stays 15 s), so the
  backend's honest 502 can reach the app before it gives up.
- **Bounded retry in the backend**: max 2 attempts, only for clean 503/429
  rejections, backoff + jitter honoring `Retry-After` (capped 5 s). Never for
  401/403/400 or ambiguous timeouts (prevents duplicate generation).
- **Duplicate prevention**: `RequestGate` (monotonic request ids) drops
  stale/cancelled completions before persisting; Retry cancels the previous
  job; Cancel invalidates in-flight work and shows "Request canceled".
- **Clearer, safe error messages**: provider high demand (503), provider did
  not respond in time (502), rate limit (429), timeout, cancellation.
- **Observability**: per-attempt sanitized upstream status + duration logs.
- **Tests**: app unit **75/75**, backend **23/23** (retry policy, retry-after
  cap, mock-upstream retry/no-retry/timeout, gate stale-completion, existing
  auth/redaction/validation suites).
- **Not changed**: Gemini endpoint, model, Render configuration, auth protocol.
  Streaming assessed but not implemented.

## 2026-12-18 (2.0.0, AI completion phase) — Secure backend, assistant polish, real error taxonomy

### Security architecture (breaking change from the earlier groundwork)
- **No AI credentials in the Android app.** Removed `AI_API_KEY` from
  `BuildConfig`; the app now talks only to a backend proxy URL
  (`DAYGRID_AI_PROXY_URL`, default `http://10.0.2.2:8787`).
- **New `backend/` module** (Kotlin/JVM): holds `DAYGRID_AI_API_KEY`
  server-side, validates requests, enforces a 256 KiB body cap, per-client
  rate limits, upstream timeouts, optional model allowlist and optional
  shared-secret auth, normalizes provider errors and logs only method/path/
  status/duration. 9 unit tests.
- **Network policy**: added the `INTERNET` permission (AI-only usage; all
  local features stay offline) and a network-security config that permits
  cleartext **only** for local development hosts (`10.0.2.2`, localhost,
  127.0.0.1) — production endpoints must be HTTPS.

### Assistant UX
- Markdown-lite rendering (headings/lists/bold/italic/inline code/code
  blocks) via a dependency-free parser (8 unit tests).
- Per-message timestamps, entrance animations, auto-scroll, IME-aware
  layout, new-conversation action, clear-with-confirmation.
- Draft survives process death (`SavedStateHandle`); 2,000-char input cap;
  duplicate-send guard; retry re-attempts the request without re-inserting
  the user message; cancel while sending.

### Error taxonomy (honest states)
- Distinct typed failures: offline, backend unreachable, unauthorized,
  rate limited, server error, generic HTTP, timeout, invalid response.
- 10 provider integration tests against a real local HTTP server cover
  success parsing, request serialization, malformed/empty responses, 401,
  429, 500, generic status, timeout and connection refused.

### Verification
- App unit tests **71/71**, backend **9/9**, `lintDebug` clean, debug +
  unsigned release APK + AAB built.
- Instrumented suite **10/10** on the API 34 emulator (DAO + all migrations).
- Backend proxy verified end-to-end with a mock upstream (Android-free):
  health, forwarding with server-side Bearer key, 400 validation, 405, 413
  cap. **Live AI remains BLOCKED** (no `DAYGRID_AI_API_KEY` in this
  environment) and is not claimed as verified.

### Final visual pass (emulator, light + dark)
- Fixed: summary-card rows collided (missing `fillMaxWidth`), flat gray
  empty-state icons (now brand-tinted in a primary-container circle),
  white status bar in dark mode when the in-app theme differed from the
  system theme (bar appearance now follows the actual theme; night themes
  corrected), misleading "Provider connected" label (now "Backend endpoint
  configured").
- Screens inspected: Home, Habits, Tasks, task form, Calendar, Statistics,
  Settings, Assistant, Help & Tips, in both themes.

## 2026-12-18 (2.0.0) — Premium transformation: brand identity, motion/loading, offline mode, AI groundwork

Branch `feature/2.0-transformation`. Version **2.0.0** (code 3).

### Priority 1 — Brand Identity & Design System
- **Brand mark redesign**: ascending-days grid mark (adaptive foreground + monochrome layer + high-res store PNGs regenerated).
- **Design system tokens**: unified typography scale, shape scale, surface-container tiers (surfaceLow/surface/surfaceHigh/surfaceHighest), and consistent 8dp spacing scale.
- **Splash & Onboarding polish**: enlarged brand tile sizing on splash and onboarding screens for a premium feel.

### Priority 2 — Loading & Motion Systems
- **Skeleton / shimmer loading components**: smooth placeholder views during data load across Home, Habits, Tasks, Calendar, and Statistics.
- **Typing indicator**: genuine animated dots component for AI assistant interaction.
- **Transition animations**: custom screen transitions (fade/slide) respecting the global system/app animation preference.

### Priority 3 — Automatic Offline Mode
- **Validated connectivity monitor**: `ConnectivityMonitor` using `NetworkCallback` (StateFlow of internet availability without polling).
- **Polite offline banner**: subtle notification bar in MainActivity indicating when the device is offline, with automatic dismissal when connection returns. Local database remains fully functional as the source of truth.

### Priority 4 — Real Conversational AI Assistant (Option A)
- **Modular provider architecture**: `AiProvider` interface with `UnconfiguredAiProvider` (honest default showing "not configured") and `HttpAiProvider` (OpenAI-compatible `HttpURLConnection` client utilizing build-time `DAYGRID_AI_*` env vars).
- **Database v4**: `ai_messages` table and `MIGRATION_3_4` (offline-verified against schema 4.json).
- **Context-sharing opt-in**: Settings preference defaulting to OFF for privacy.
- **Assistant UI**: dedicated chat screen with history, typing indicator, error/retry states, suggested prompts, and Home entry pill.

### Priority 5 — Documentation & Release
- Renamed static Guide to **"Help & Tips"** (kept separate from AI assistant).
- Complete emulator QA verification (API 34), unit tests (**52/52 passing**), and unsigned release APK/AAB builds (`app-release-unsigned.apk`, `app-release.aab`).

## 2026-12-18 (1.1.0) — Experience expansion: subtasks, recurrence, weekly goals, Guide, dashboard

Branch `feature/1.1.0` off the verified 1.0.0 baseline (`7f77d8a`, `master`
untouched). Version **1.1.0** (code 2).

### Priority 1 — Onboarding & language (fixed)
- Language selection now appears **only on the last onboarding page**
  (previously repeated on every page — the reported annoyance).
- Locale race fixed: placeholder `"en"` first-emission no longer overrides a
  stored Filipino/Cebuano choice on recreate (verified on emulator).
- Regression test: SettingsRepository language/onboarding persistence (Robolectric).

### Priority 2 — Entry experience
- Branded tiles on onboarding pages (grid mark on brand green for page 1,
  soft tiles after); redesigned BrandSplash (grid-mark tile + DayGrid
  wordmark + tagline, gentle fade/scale, respects the animations setting).
  System splash unchanged (API 31+ theme attrs); no added startup delay.

### Priority 3 — Tasks
- **Subtasks**: checklist editor in task form, persisted per task, progress
  shown on cards (`x/y subtasks`).
- **Recurring tasks**: NONE/DAILY/WEEKLY/MONTHLY + interval stepper (due date
  required). Completing an occurrence generates the next exactly once
  (transactional, subtasks copied unchecked, reminder rescheduled).
- **Search + sort** (due date / priority / newest) on the Tasks tab.

### Priority 4 — Habits
- **Flexible weekly goal** (0–7 distinct days/week) with progress on cards
  and in detail; **habit detail dialog** (schedule, streaks, 30-day rate,
  weekly goal bar, last-35-days grid); **archived section** with restore
  and permanent delete (confirmed).

### Priority 5 — Dashboard
- Time-aware greeting + full date, overdue-tasks section, last-7-days
  completion strip. Summary counters no longer wrap in long translations.

### Priority 6 — DayGrid Guide
- New offline Guide screen: intro, getting-started deep links (create
  habit/task/reminder flows), expandable topics (habits, tasks, recurrence,
  reminders, calendar, statistics, backup) each with a button into the real
  screen. No chat input, no network, no AI service — static localized
  content (en/fil/ceb). Entry points: Home top bar + Settings.

### Priority 7 — Calendar & statistics
- Calendar legend (completed/scheduled/task-due) + amber due-task dots.
- Statistics month summary card (habit completions + tasks completed this
  month, from real records).

### Priority 8 — Settings
- DayGrid Guide access, **onboarding replay**, version now from BuildConfig.

### Database (v3)
- `tasks.recurrenceType/recurrenceInterval`, `habits.weeklyGoal`, new
  `subtasks` table (FK cascade). `MIGRATION_2_3` verified offline against
  exported schema 3.json (SQLite replay: rows preserved, defaults, index
  match, cascade). Backup format v2 (subtasks included; v1 files still import).

### Bugs found by device QA (fixed)
- **Tasks segment crash** (`ArrayIndexOutOfBoundsException` in Compose slot
  table from labelled `return@Column`; same pattern in Statistics) —
  restructured to if/else, retested on emulator (0 FATALs).
- Monthly recurrence chip wrapped letter-by-letter → FlowRow.
- Settings radio rows tappable only on the 48dp circle → whole rows clickable.
- Onboarding Skip unreachable under status bar (fixed in 1.0 cycle, retained).

### Tests
- Unit: **48/48** (added RecurrenceCalculator 7, SettingsRepository 1,
  Robolectric subtask/recurrence/backup-v2 4 → suite grew 36 → 48).
- Instrumented on emulator: **8/8** (DAO 5 + migrations 1→2, 2→3, 1→3).
- Manual emulator QA: onboarding fix, Guide + deep link, dashboard
  greeting/week strip, tasks search/sort rendering, task form sections,
  calendar/statistics rendering incl. restructured empty states.
- Full recurring-task creation via UI automation was flaky on SwiftShader
  dumps (harness), recurrence generation itself is Robolectric-verified.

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
