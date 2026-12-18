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

## Stage 4 — Tracking and organization ✅
- [x] Calendar (month grid from real completions/due tasks, day detail, edit-day toggles)
- [x] Streaks (pure StreakCalculator; unfinished today does not break; weekend-aware)
- [x] Statistics (today/7d/30d rates, 7-day chart, per-habit streaks/rates, task counts)
- [x] Reminders: **exact AlarmManager alarms** replace WorkManager polling —
      per-habit/per-task triggers via pure ReminderTimeCalculator, reschedule on
      save/archive/settings-toggle, cancel on archive/wipe, receiver re-validates
      from DB before notifying, boot/package-replace/timezone recovery,
      SCHEDULE_EXACT_ALARM status surfaced in Settings with guided opt-in,
      inexact fallback when permission denied (WorkManager dep removed).
      Honest caveat: Doze/OEM optimizers can still delay delivery.

## Stage 5 — User experience ✅ (device pass pending)
- [x] Settings screen (theme, language, notifications + exact-alarm status,
      week start, haptics wired, animations wired to onboarding pager)
- [x] Language selection persisted + applied (values-fil, values-ceb core strings)
- [x] Empty states on all lists; loading splash state; inline time validation
- [x] Calendar accessibility: localized prev/next-month descriptions, day-cell
      semantics with formatted dates
- [ ] Full TalkBack pass + rotation test (needs device/emulator)

## Stage 6 — Stability and optimization ✅ (device pass pending)
- [x] `assembleDebug` green; `testDebugUnitTest` green (**36 tests**: DateUtils 7,
      StreakCalculator 9, ReminderTimeCalculator 11, BackupData 5, Robolectric 4)
- [x] **Robolectric real-SQLite tests**: file-backed DB close/reopen persistence,
      backup export→wipe→import round trip, malformed/future-version import
      atomicity (DB intact), orphan-FK cleanup — all passing on JVM
- [x] Streak/date/reminder logic unit-tested; DST-safe day stepping
- [x] **Database v2**: schema export enabled, `fallbackToDestructiveMigration`
      removed, MIGRATION_1_2 (two indexes) verified offline against exported
      schemas with SQLite row-preservation check; schemas committed
- [x] Instrumented tests written (DAO persistence ×5, MigrationTest×1) +
      schemas in androidTest assets; compile-verified via assembleDebugAndroidTest
- [x] Lint: initial run found 46 errors — all fixed (NewApi → values-v27 themes,
      MissingTranslation → dead strings removed + used strings translated fil/ceb,
      backup-rule DataStore paths corrected, unused colors/strings pruned)
- [x] Dependencies audited: **Coil removed** (unused), WorkManager removed (cycle 2);
      release APK 2.6 MB (R8 minify+shrink on)
- [x] Instrumented tests executed on emulator (API 34): **6/6 PASS**
      (DAO persistence ×5 + MigrationTest v1→v2 on-device)
- [x] Manual emulator QA pass: onboarding, habit create/complete, force-stop
      persistence, task create, calendar, statistics, dark theme, Filipino
      locale, exact-reminder delivery (dumpsys + shade verified)
- [x] Release APK (R8) smoke-tested on emulator via debug-key signing:
      cold launch → onboarding → Home, zero crashes
- [ ] Remaining device checks: SAF backup/restore picker flow, reboot alarm
      recovery, rotation/process-death, permission-dialog UX, Cebuano visual,
      non-emulator OEM device + other API levels
- [ ] Release signing (upload keystore) before Play upload — unsigned artifacts
      in app/build/outputs (apk 2.6 MB, aab 5.2 MB); guardian runbook in PLAY-STORE.md

## Stage 7 — Future expansion ✅
- [x] Backup/restore: versioned JSON export/import via SAF (validated before
      wipe, transactional restore, orphan-FK cleanup, reminder reschedule;
      last-backup timestamp shown). See data/BackupRepository.kt
- [x] Store assets: genuine emulator screenshots captured to
      `store-assets/screenshots/` (home, habits, tasks, calendar, statistics,
      settings-dark); listing copy + data-safety draft in PLAY-STORE.md
- [x] Category management (Settings → Manage Categories: add/rename/recolor/
      delete custom; defaults locked)
- [x] Calendar task/habit editing (tap day item → edit form)
- [x] Habit detail dialog with 35-day grid (1.1.0 Cycle D)
- [x] AI features (modular, opt-in, unconfigured default + OpenAI-compatible HttpURLConnection provider, DB v4, context-sharing opt-in)
- [ ] iOS preparation (cross-platform evaluation; no code commitment yet)
- [ ] Play Store preparation (signing, screenshots, listing) — Phase 5 of master plan

## Stage 8 — 2.0.0 Product Transformation (`feature/2.0-transformation`) ✅
- [x] Brand Identity & Design System: ascending-days brand mark (adaptive + monochrome + store PNGs), design tokens (typography scale, shape scale, surface tiers, spacing tokens)
- [x] Loading & Motion Systems: shimmer skeleton components, typing indicator, first-emission `isLoaded` wiring, navigation fade/slide transitions
- [x] Automatic Offline Mode: `ConnectivityMonitor` (validated internet via NetworkCallback), polite offline banner in MainActivity, fully functional offline Room DB
- [x] Real Conversational AI Assistant (Option A): `AiProvider` abstraction, `HttpAiProvider` (OpenAI-compatible), `UnconfiguredAiProvider`, database v4 (`ai_messages`), context-sharing opt-in setting, Assistant chat UI
- [x] Help & Tips rename: static Guide renamed to "Help & Tips" and kept separate from AI
- [x] Verification & Release: version 2.0.0 (code 3), unit tests **52/52 passing**, instrumented tests passed on emulator, unsigned release APK (2.7 MB) and AAB (5.4 MB) regenerated
- [x] Secure AI backend completion: `backend/` proxy holds `DAYGRID_AI_API_KEY` server-side (zero credentials in APK/AAB), input validation, body cap, rate limiting, timeouts, safe logs; assistant markdown/timestamps/draft survival/error taxonomy; app unit **71/71**, backend **9/9**, instrumented **10/10**
- [x] Final visual pass (light + dark): fixed summary-card spacing, branded empty-state icons, dark-mode system-bar appearance, honest backend status wording
- [x] **Live AI acceptance test** — Gemini (`gemini-3.8-flash`) via secure backend, genuine model reply verified on the emulator by the user; provider 503/timeout conditions relayed honestly (see AI-PROVIDERS.md)

## 1.1.0 cycle (branch `feature/1.1.0`, off `9e005ba`) ✅
- [x] A: language chips only on last onboarding page; locale race fixed;
      branded splash + onboarding tiles; SettingsRepository persistence test
- [x] B: DB v3 — subtasks table, task recurrence, habit weeklyGoal;
      MIGRATION_2_3 offline-verified; backup format v2; RecurrenceCalculator
- [x] C: task form recurrence + subtask editor; search/sort; recurrence-aware
      completion in Tasks/Home/Calendar; card progress badges
- [x] D: habit weekly-goal progress, detail dialog (35-day grid), archived
      section with restore/delete
- [x] E: dashboard greeting/date, overdue section, weekly strip
- [x] F: DayGrid Guide (offline, deep links), Settings Guide + onboarding
      replay, calendar legend + due dots, statistics month card, v1.1.0 (code 2)
- [x] Device QA: instrumented 8/8 on emulator; manual pass found+fixed a
      Compose slot-table crash (labelled returns) in Tasks/Statistics
- [ ] Physical-device pass (DEVICE-QA-CHECKLIST.md) + guardian signing — see PLAY-STORE.md
