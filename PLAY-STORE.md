# DayGrid — Google Play Preparation

Prepared 2026-12-17 (finalization cycle). Everything below describes the
actual implemented app — no feature is claimed before it exists.

## App facts

| Field | Value |
|---|---|
| App name | DayGrid |
| Application ID | `com.daygrid.app` |
| Version | 1.1.0 (code 2) |
| Min SDK / Target SDK | 26 / 34 |
| Pricing model | Free at launch decision is the account holder's; app contains no ads, no IAP, no subscriptions in code |
| Category (recommended) | Productivity |
| Content rating | To be completed in Play Console (expected: Everyone — no objectionable content areas in app) |
| Developer account | Must be registered/verified by the authorized adult account holder (see §7) |

## Short description (≤80 chars)

> Plan your day, build habits, and watch consistency grow — privately, offline.

## Full description (draft — accurate to implemented features)

DayGrid helps you organize your day and build lasting consistency — privately
and fully offline, with no account and no sign-up.

• Plan today: see today's habits and tasks with live progress at a glance.
• Build habits: daily, weekday, or custom schedules with honest streaks
  (unscheduled rest days never break a streak).
• Manage tasks: due dates, priorities, categories, subtask checklists,
  repeating schedules (daily/weekly/monthly), search and sorting,
  overdue/today/upcoming views.
• Learn as you go: the built-in DayGrid Guide explains every feature
  offline and links straight to the right screen.
• See your month: a calendar colored by real completions, tappable day detail.
• Understand progress: today / 7-day / 30-day completion rates and per-habit
  streaks — calculated only from your records.
• Gentle reminders (optional, your permission): per-habit and per-task times;
  exact-alarm permission is explained in-app when needed.
• Make it yours: categories with colors, light/dark/system theme, week-start
  choice, English / Filipino / Cebuano.
• Your data stays yours: everything is stored only on your device and saves
  automatically. Export a backup file anytime and restore it later.

DayGrid makes no network connections, shows no ads, and contains no tracking.
Reminders rely on Android's alarm system and can occasionally be delayed by
battery optimizations despite exact alarms — the app says so openly in Settings.

## Feature summary for listing bullets

- Offline-first habit & task tracker; automatic saving (Room database)
- Subtask checklists and recurring tasks (daily/weekly/monthly)
- Schedule-aware streaks, flexible weekly goals; calendar from real records
- Built-in offline DayGrid Guide with getting-started walkthrough
- Optional habit/task reminders with exact-alarm permission guidance
- JSON backup & restore (user-controlled files via system picker)
- English / Filipino / Cebuano; light + dark themes

## Keywords (for description text, not metadata stuffing)

habit tracker, daily planner, consistency, streaks, task list, calendar,
productivity, routines, offline

## Privacy & Data Safety (draft for Play Console form)

Verified against Manifest + merged dependencies (no INTERNET permission,
no analytics/ads/crash SDKs, no network calls in code):

- **Data collected by the app: none.** No accounts, no servers, no analytics.
- **Data stored on device:** habits, tasks, completions, categories,
  preferences (Room + DataStore). Auto Backup cloud copy is excluded by
  data-extraction rules; device-to-device transfer includes the database.
- **Data shared:** none. The only export path is the user-initiated backup
  file written through the Android system file picker to a location the
  user chooses; DayGrid never transmits it.
- **Permissions:** POST_NOTIFICATIONS (reminders, runtime-requested),
  SCHEDULE_EXACT_ALARM (precise reminder times, user-granted in system
  settings), RECEIVE_BOOT_COMPLETED (reschedule alarms after reboot),
  VIBRATE (notification channel). No location, contacts, camera, or storage
  permissions. SAF needs no storage permission.
- **Data deletion:** Settings → Delete all data removes everything on-device;
  uninstalling removes app data. (In-app backup files the user exported are
  the user's responsibility.)
- Privacy policy URL: a hosted page is required by Play. The in-app About/
  privacy summary text in Settings is accurate source material; publish it
  (e.g. on the DayGrid website repo) and link it before submission.

## Screenshots — captured on emulator (genuine, unedited)

Captured 2026-12-17/18 on the API 34 emulator at 1080×2400, stored in
`store-assets/screenshots/`:

1. `01-home.png` — Home dashboard (empty state)
2. `02-habits.png` — Habits list
3. `03-tasks.png` — Tasks list
4. `04-calendar.png` — Calendar with completed day detail
5. `05-statistics.png` — Statistics (rates + chart)
6. `06-settings-dark.png` — Settings in dark theme

Optional refresh before submission: recapture #1 with data present and add a
Filipino/Cebuano shot if localizing the listing.

Feature graphic and store icon generated from the in-repo vector geometry
(`res/drawable/ic_launcher_foreground.xml` on `#157347`):
`store-assets/feature-graphic-1024x500.png`, `store-assets/icon-512.png`.

## Signing runbook (authorized adult / account holder only)

Signing credentials must never be pasted into chats, committed to git, or
stored anywhere in this repository. Run these steps locally:

1. Generate the upload key (interactive password prompts — type them only
   into your own terminal):
   ```
   keytool -genkeypair -v -keystore upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias daygrid
   ```
   Keep `upload-key.jks` and its passwords somewhere safe **outside** this
   repo (password manager + offline backup). Losing them means losing the
   ability to update this listing.
2. Create `keystore.properties` in the project root (already gitignored):
   ```
   storeFile=C:/path/to/upload-key.jks
   storePassword=<the password you typed>
   keyAlias=daygrid
   keyPassword=<the password you typed>
   ```
   (Alternatively export DAYGRID_KEYSTORE_PATH / DAYGRID_KEYSTORE_PASSWORD /
   DAYGRID_KEY_ALIAS / DAYGRID_KEY_PASSWORD in your shell.)
3. Build signed artifacts:
   ```
   .\gradlew.bat bundleRelease assembleRelease
   ```
   Outputs: `app-release.aab` (signed) + `app-release.apk` (signed) —
   no longer `-unsigned`.
4. Verify: `apksigner verify --print-certs app-release.apk` (from build-tools)
   and install the signed APK on a device for a smoke test before upload.
   Note for this dev machine: standalone `apksigner.bat`/`java -jar` fail on
   the trimmed Android Studio JBR (missing lib/jvm.cfg) — sign and verify
   through Gradle + an install test instead (pipeline verified 2026-12-18).

## Google Play account responsibilities (account holder)

These require the authorized adult account holder — development cannot do them:
- Google Play Console developer registration + identity verification +
  one-time registration fee
- Accepting the Developer Distribution Agreement and policies
- Completing content rating questionnaire, target-audience declaration,
  data-safety form (draft above), ads declaration (app has none), app access
  instructions if reviewers need credentials (app needs none — say so)
- Closed testing track requirements where applicable for new personal accounts
- Uploading the signed AAB, listing assets, and publishing decisions

## Known pre-submission checklist

- [x] Device/emulator QA pass (see QA-REPORT.md; emulator API 34, 2026-12-17/18)
- [ ] Signed AAB built and verified (needs guardian upload key — see runbook;
      debug-signed smoke build verified the signing pipeline end-to-end)
- [ ] Privacy policy URL published
- [x] Screenshots, feature graphic, and 512px icon prepared (`store-assets/`)
- [ ] Data safety form matches §Privacy above
- [ ] versionCode bumped appropriately for each subsequent upload

## Release checklist (status key)

Legend — ✅ Verified · 📋 Prepared, not executed · 📱 Needs physical device ·
👨‍👩‍👧 Needs guardian authorization · ▶️ Needs Play Console account action

### ✅ Verified (evidence in QA-REPORT.md)
- Debug/release builds, R8 minification, bundle generation
- 36/36 JVM unit tests (incl. Robolectric real-SQLite persistence/backup)
- Instrumented tests 6/6 on emulator (API 34), incl. DB migration v1→v2
- Manual emulator QA: onboarding, habit/task flows, force-stop persistence,
  calendar, statistics, dark theme, Filipino locale, reminder delivery
- Release APK (debug-signed test build) install + cold-launch smoke test
- Permissions audit on merged release manifest (aapt2): 4 permissions, no INTERNET
- Env-var signing path (`DAYGRID_*`) produces signed artifacts via Gradle
- Artifact identity: com.daygrid.app, versionCode 1, versionName 1.0.0, minSdk 26, targetSdk 34

### 📋 Prepared, not executed
- Signing runbook above (keytool commands ready for the account holder)
- Physical-device QA sheet: `DEVICE-QA-CHECKLIST.md`
- Store listing copy, data-safety draft, content-rating notes (this file)

### 📱 Requires physical device
- SAF backup export/import through the system picker on hardware
- Reminder delivery after reboot + under battery saver/OEM optimizers
- Cebuano visual pass; permission-dialog UX; rotation/process-death UI state
- Upgrade-in-place over an older install

### 👨‍👩‍👧 Requires guardian authorization
- Generating the production upload keystore (interactive passwords)
- Creating/storing `keystore.properties` or DAYGRID_* env credentials
- Any decision to publish, pricing, or account changes

### ▶️ Requires Google Play account (account holder)
- Developer registration + identity verification + registration fee
- Developer Distribution Agreement acceptance
- Uploading signed AAB, completing listing/content-rating/data-safety forms,
  privacy policy URL, closed-testing track where required, publishing
