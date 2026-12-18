# DayGrid — Android

DayGrid is a productivity and habit-building Android app: organize your day,
manage tasks, track habits and streaks, visualize progress on a calendar —
all stored locally on your device, offline-first, no account needed. Every
change saves automatically (Room database is the source of truth).

## Features

- **Dashboard** — time-aware greeting, today's summary with real progress,
  overdue section, 7-day strip, today's habits/tasks with one-tap completion
- **Habits** — create/edit/archive habits with categories, daily/weekday/custom
  schedules, weekly goals, colors, optional reminders; detail dialog with a
  35-day grid; archived restore/delete; streaks from real history
- **Tasks** — categories, due dates/times, priorities, subtasks, recurrence
  (daily/weekly/monthly), reminders, search & sort, overdue/today/upcoming groups
- **Calendar** — month grid from real completions and due tasks, legend,
  week-start setting, tap a day to view/complete/edit that day's items
- **Statistics** — today / 7-day / 30-day rates, 7-day chart, month summary,
  per-habit streaks and rates, task counts — all from stored records
- **Assistant** — conversational AI through the DayGrid backend proxy
  (no API key on device); honest offline/unconfigured errors, retry,
  persisted history, optional context sharing (OFF by default)
- **Help & Tips** — static, offline guidance separate from the Assistant
- **Offline mode** — validated connectivity detection with a polite banner;
  every local feature keeps working without internet
- **Onboarding** — first-run pager with language selection (English / Filipino /
  Cebuano), remembered locally
- **Settings** — theme, language, notifications + exact-alarm status, week start,
  haptics/animations, AI section (status, context sharing, clear history),
  categories, backup/restore, delete-all
- **Reminders** — exact `AlarmManager` alarms with boot/timezone recovery and
  inexact fallback (see QA-REPORT.md for honest limitations)
- **Backup/restore** — versioned JSON via the system file picker, validated
  before restore, transactional

## Tech stack

Kotlin · Jetpack Compose + Material 3 · Room (kapt) · DataStore Preferences ·
Navigation Compose · Coroutines/Flow · AppCompat per-app locales · AlarmManager.
AGP 8.5.0, Kotlin 1.9.23, Gradle 8.7, compileSdk/targetSdk 34, minSdk 26.
A small Kotlin/JVM backend proxy (`backend/`) holds AI provider credentials.

Architecture: single activity, manual ViewModel factory (no DI framework),
presentation (screens/ViewModels) → repositories → Room DAOs. Pure domain rules
(date math, streaks, recurrence, markdown) live in `util/` or plain objects and
are unit-tested.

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

Outputs: `app/build/outputs/apk/debug/app-debug.apk` (release APK/AAB are
unsigned until a keystore is provided — see PLAY-STORE.md).

## Assistant backend (optional)

The AI assistant needs the local backend proxy to reach a provider:

```powershell
$env:DAYGRID_AI_API_KEY = "<your key>"          # never commit this
$env:DAYGRID_AI_BASE_URL = "https://api.9router.com/v1"
.\gradlew.bat :backend:run                     # listens on :8787
```

The emulator reaches it at `http://10.0.2.2:8787` (debug default). Release
builds have **no localhost fallback**: pass the production HTTPS endpoint with
`DAYGRID_AI_PROXY_URL` when building, or the assistant honestly reports
"not configured". Full details: AI-PROVIDERS.md and backend/DEPLOYMENT.md.

## Tests

```powershell
.\gradlew.bat testDebugUnitTest :backend:test
```

JVM unit tests cover date math, streaks, recurrence, reminder times, backup
format, markdown rendering, AI provider parsing/error taxonomy, backend
validation/rate limiting, settings privacy defaults and Robolectric real-SQLite
persistence. Instrumented DAO + migration tests run on an emulator. See
QA-REPORT.md for the current counts and what was verified on device.

## Documentation

- [DEVELOPMENT.md](./DEVELOPMENT.md) — inspection inventory, architecture, decisions
- [ROADMAP.md](./ROADMAP.md) — phased plan and status
- [QA-REPORT.md](./QA-REPORT.md) — what was verified, how, and known limitations
- [AI-PROVIDERS.md](./AI-PROVIDERS.md) / [backend/DEPLOYMENT.md](./backend/DEPLOYMENT.md) — assistant architecture, backend setup, cloud deployment
- [CHANGELOG.md](./CHANGELOG.md)
