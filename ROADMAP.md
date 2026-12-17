# DayGrid Android — Roadmap

Last updated: 2026-12-17

## Stage 1 — Inspection and recovery ✅
- [x] Full project inspection (see DEVELOPMENT.md inventory A–H)
- [x] Initial build attempted and failures catalogued (project did not compile)
- [x] Environment verified (SDK 34, JBR JDK; broken PATH java identified;
      no device/emulator connected)

## Stage 2 — Foundation ✅
- [x] Compilation repaired with minimal root-cause fixes (missing imports,
      DataStore coroutines rewrite, lifecycle-compose dependency, manifest
      Worker fix, reactive count queries, DB singleton consolidation)
- [x] Compose DayGridTheme (brand palette, light + dark) wired to persisted theme setting
- [x] Android 12+ splash theme (DayGrid grid mark) + branded loading state
- [x] Navigation Compose shell with bottom bar (Home/Habits/Calendar/Statistics/Settings)

## Stage 3 — Core productivity features ✅
- [x] Onboarding (pager + language selection, persisted completion)
- [x] Dashboard (real today habits/tasks, summary card, quick actions → forms)
- [x] Habit management (create/edit/archive, categories, schedules, colors, reminders fields)
- [x] Task management (create/edit/archive, categories, due dates, priorities)
- [x] Categories (seeded defaults; picker in forms; management UI deferred)
- [x] Automatic saving via Room on every mutation (no Save buttons in flows;
      forms save on confirm)

## Stage 4 — Tracking and organization ✅ (reminders partial)
- [x] Calendar (month grid from real completions/due tasks, day detail, edit-day toggles)
- [x] Streaks (pure StreakCalculator; unfinished today does not break; weekend-aware)
- [x] Statistics (today/7d/30d rates, 7-day chart, per-habit streaks/rates, task counts)
- [~] Reminders: settings toggle + permission flow + WorkManager worker + boot
      reschedule work, but timing is 15-minute polling (known limitation).
      **Next: exact AlarmManager scheduling per habit/task reminder time.**

## Stage 5 — User experience ✅ (mostly)
- [x] Settings screen (theme, language, notifications, week start, haptics,
      animations — haptics wired to toggles; animation preference stored)
- [x] Language selection persisted + applied (values-fil, values-ceb core strings)
- [x] Empty states on all lists; loading splash state
- [ ] Error states beyond validation (invalid time inline error exists)
- [ ] Full TalkBack pass + rotation test (needs device/emulator)

## Stage 6 — Stability and optimization 🔄 in progress
- [x] `assembleDebug` green; `testDebugUnitTest` green (16 tests)
- [x] Streak/date logic unit-tested; DST-safe day stepping
- [ ] Device/emulator runtime pass: navigation, persistence across relaunch,
      rotation, permission flow (blocked: no device connected)
- [ ] Instrumented tests (Room DAO + one UI journey) once emulator available
- [ ] Prune unused dependencies (Coil, serialization-json usage audit,
      material-icons-extended size) — decision needed before release hardening

## Stage 7 — Future expansion
- [ ] Exact-alarm reminders (Stage 4 completion)
- [ ] Backup/restore (export/import JSON) — UI placeholder is honest/disabled
- [ ] Category management screen (create/rename/recolor custom categories)
- [ ] Habit detail screen (history grid) — currently edit-via-form
- [ ] AI features (separate project; modular, opt-in, no paid APIs without approval)
- [ ] iOS preparation (cross-platform evaluation; no code commitment yet)
- [ ] Real Room migrations replacing fallbackToDestructiveMigration before first public release
- [ ] Play Store preparation (signing, screenshots, listing) — Phase 5 of master plan
