# DayGrid Android — QA Report

Last updated: 2026-12-17

## Environment

- JDK: Android Studio JBR OpenJDK 25.0.3 (`JAVA_HOME` set per-build; PATH java is broken — see README)
- SDK: android-34 platform, build-tools 34.0.0, platform-tools present
- Gradle 8.7 (wrapper), AGP 8.5.0, Kotlin 1.9.23
- `adb devices`: **no devices connected**; no emulator package installed in SDK.
  → No runtime/device verification was possible this session. Nothing below
  claims device testing.

## Verification performed

| Check | Command | Result |
|---|---|---|
| Initial build (Kilo handoff state) | `gradlew assembleDebug` | ❌ FAILED (~100 compile errors) |
| After Stage 2 repairs | `gradlew assembleDebug` | ✅ BUILD SUCCESSFUL, `app-debug.apk` produced |
| After Stage 3 (all screens) | `gradlew assembleDebug` | ✅ BUILD SUCCESSFUL (19.9 MB debug APK) |
| Unit tests | `gradlew testDebugUnitTest` | ✅ BUILD SUCCESSFUL — 16/16 tests pass (DateUtilsTest ×7, StreakCalculatorTest ×9) |

Unit-test coverage includes: start-of-day normalization, month-boundary day
addition, Monday/Sunday week starts, day differences, same-day checks,
month start/end; streak rules — daily runs, unfinished-today grace, missed-day
reset, weekday habits across weekends, best-streak gaps.

## Feature verification (compile + code-path level)

- **Automatic persistence**: every mutation writes through Room DAOs from
  ViewModel coroutines (completion toggles, archive states, form saves,
  settings edits via DataStore). No in-memory-only user data paths remain.
- **Dashboard**: combines scheduled-for-today habits + today's completions and
  due-today tasks from Room Flows; summary denominators use today's scheduled
  count (fixed from Kilo's all-active-habits mismatch).
- **Habits/Tasks forms**: insert vs update by id, validation (non-blank name/
  title, HH:mm format, non-empty custom schedule), category FK nullable,
  preserved createdAt/completedAt on edit.
- **Calendar**: 42-cell grid built from completions-in-range, habits and
  due-tasks queries; future-day habit toggles disabled; week-start setting applied.
- **Statistics**: rates computed from scheduled instances vs stored completions
  over today/7d/30d windows; no hardcoded percentages anywhere (grep-verified
  during development: no sample/demo data paths exist).
- **Settings**: theme/language/notifications/week-start/haptics/animations all
  write to DataStore and are read back via Flows; language applies through
  AppCompat per-app locales; delete-all wipes Room + reseeds categories +
  resets onboarding.
- **Onboarding**: gate driven by persisted `onboarding_completed`; skip and
  finish paths both persist.

## Known limitations (honest)

1. **Reminders are imprecise**: WorkManager periodic minimum is 15 minutes and
   the worker fires only within a 60-second window of the reminder time, so
   some reminders will be missed. Correct fix = AlarmManager exact alarms
   (permissions already declared) — scheduled next (ROADMAP Stage 4).
2. **No device/emulator runtime test yet**: navigation back-stack behavior,
   DataStore-on-first-launch flow, permission dialog, rotation, and relaunch
   persistence have not been executed on Android. Compile + unit tests only.
3. **Database migrations**: v1 uses `fallbackToDestructiveMigration()` — fine
   pre-release with zero shipped data; must be replaced with real migrations
   before any public release (reads would lose data on schema bump otherwise).
4. **Calendar task tap** toggles via checkbox only; tapping a calendar task
   card does not open the editor (card click is a no-op in calendar context).
5. **Category management UI** (create/rename custom categories) not built;
   seeded defaults are used and picker-supported.
6. **Animation preference** is persisted and stored; only haptics are visibly
   wired (toggle feedback). No decorative fake behavior implied.
7. Deprecation warnings remain: `-Xopt-in` compiler args, two
   `LinearProgressIndicator(Float)` call sites in HomeScreen (Kilo's code).
8. Unused dependencies carried over from handoff (Coil, kotlinx-serialization
   (used only for habit customDays JSON), material-icons-extended) — audit
   before release; APK size currently ~19.9 MB debug.

## Next QA actions (need device or emulator)

1. Install APK on emulator/device; walk onboarding → create habit/task →
   toggle completions → force-stop/relaunch → verify persistence.
2. Rotation + process-death restore check on each destination.
3. Notification permission grant/deny flow; boot-reschedule check.
4. TalkBack pass on bottom bar, forms, calendar grid.
