# DayGrid — Android

DayGrid is a productivity and habit-building Android app: organize your day,
manage tasks, track habits and streaks, visualize progress on a calendar —
all stored locally on your device, offline-first, no account needed. Every
change saves automatically (Room database is the source of truth).

## Features

- **Dashboard** — greeting/date header, today's summary card with real progress,
  today's habits and tasks with one-tap completion, quick actions
- **Habits** — create/edit/archive habits with categories, daily/weekday/custom
  schedules, colors, optional reminder times; today completion, current/best
  streaks and consistency rates computed from real completion history
- **Tasks** — create/edit tasks with categories, due dates, priorities and
  optional reminders; overdue/today/upcoming/no-date grouping, completed section
- **Calendar** — month grid colored by completions, week-start setting respected,
  tap any day to view/complete that day's habits and due tasks
- **Statistics** — today / last-7-days / last-30-days completion rates, 7-day
  chart, per-habit streaks and rates, task counts — all from stored records
- **Onboarding** — short first-run pager with language selection
  (English / Filipino / Cebuano), remembered locally
- **Settings** — theme (system/light/dark), language (persisted, applied via
  per-app locales), notifications with runtime permission, week start,
  haptics/animations toggles, about/privacy summary, delete-all-data
- **Reminders** — WorkManager periodic worker + boot rescheduling (see
  limitations in QA-REPORT.md; exact alarms planned)
- **Offline-first** — no backend, no sign-in; data survives process death,
  navigation, and reboot

## Tech stack

Kotlin · Jetpack Compose + Material 3 · Room (kapt) · DataStore Preferences ·
Navigation Compose · WorkManager · Coroutines/Flow · AppCompat per-app locales.
AGP 8.5.0, Kotlin 1.9.23, Gradle 8.7, compileSdk/targetSdk 34, minSdk 26.

Architecture: single activity, manual ViewModel factory (no DI framework),
presentation (screens/ViewModels) → repositories → Room DAOs. Pure domain rules
(date math, streaks) live in `util/` and are unit-tested.

## Build

Requirements: Android SDK 34 + a working JDK 17+.

> ⚠️ On this dev machine the `java` on PATH (Eclipse Adoptium under
> `%LOCALAPPDATA%\Programs`) is a broken wrong-architecture binary. Build with
> Android Studio's JBR instead:
>
> ```powershell
> $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
> .\gradlew.bat assembleDebug
> ```

Outputs: `app/build/outputs/apk/debug/app-debug.apk`.

## Tests

```powershell
.\gradlew.bat testDebugUnitTest
```

JVM unit tests cover DateUtils and StreakCalculator (16 tests). No emulator or
device was connected during development (verified with `adb devices`), so
runtime verification is compile + unit tests only — see QA-REPORT.md.

## Documentation

- [DEVELOPMENT.md](./DEVELOPMENT.md) — inspection inventory, architecture, decisions
- [ROADMAP.md](./ROADMAP.md) — phased plan and status
- [QA-REPORT.md](./QA-REPORT.md) — what was verified, how, and known limitations
- [CHANGELOG.md](./CHANGELOG.md)
