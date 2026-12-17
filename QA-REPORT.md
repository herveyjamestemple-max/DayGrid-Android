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
| Unit tests (cycle 1) | `gradlew testDebugUnitTest` | ✅ 16/16 pass (DateUtils ×7, StreakCalculator ×9) |
| Exact reminders (cycle 2) | `gradlew assembleDebug testDebugUnitTest` | ✅ BUILD SUCCESSFUL — 27/27 unit tests (incl. ReminderTimeCalculator ×11) |
| DB migration v1→v2 (offline) | Python/sqlite3 replay of schema 1.json + MIGRATION_1_2 vs schema 2.json | ✅ rows preserved; both index DDLs match Room-generated definitions |
| Instrumented tests compile | `gradlew assembleDebugAndroidTest` | ✅ (compiles; NOT executed — no device/emulator) |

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

1. **Reminder delivery is exact-intent, not guaranteed**: exact alarms are
   the most precise Android mechanism, but Doze quotas and OEM battery
   optimizers can still delay them; without SCHEDULE_EXACT_ALARM permission
   the app falls back to inexact alarms (surfaced in Settings). End-to-end
   delivery (incl. after reboot) is code-verified + unit-tested trigger
   math, but has NOT been observed on a device this session.
2. **No device/emulator runtime test yet**: navigation back-stack behavior,
   DataStore-on-first-launch flow, permission dialogs, rotation, relaunch
   persistence, SAF backup/restore pickers, and instrumented tests
   (written + compile-verified in app/src/androidTest) have not been
   executed on Android. Compile + JVM tests + offline SQLite migration
   replay only.
3. **Database migrations**: destructive fallback REMOVED in cycle 2 (v2 +
   MIGRATION_1_2, schemas exported). Future schema changes MUST ship with a
   migration + MigrationTest case — the app now fails loudly instead of
   wiping data if one is missing.
4. ~~Calendar task tap~~ — fixed in cycle 2: day items open edit forms.
5. ~~Category management UI~~ — fixed in cycle 2 (Settings → Manage Categories).
6. **Animation preference** now wires the onboarding pager (instant vs
   animated); there are few other animations in the app to gate.
7. Deprecation warnings fixed in cycle 2 (`-opt-in`, progress lambdas,
   `packaging` DSL). Remaining known warnings: none blocking.
8. Unused dependency candidate: Coil (no image loading in app) — audit
   before release; APK size ~19.9 MB debug. kotlinx-serialization is now
   genuinely used (backup format + customDays JSON) with its compiler plugin.

## Next QA actions (need device or emulator)

1. Install APK on emulator/device; walk onboarding → create habit/task →
   toggle completions → force-stop/relaunch → verify persistence.
2. Rotation + process-death restore check on each destination.
3. Notification permission grant/deny flow; boot-reschedule check.
4. TalkBack pass on bottom bar, forms, calendar grid.
