# DayGrid Android — QA Report

Last updated: 2026-12-17

## Environment

- JDK: Android Studio JBR OpenJDK 25.0.3 (`JAVA_HOME` set per-build; PATH java is broken — see README)
- SDK: android-34 platform, build-tools 34.0.0, platform-tools present
- Gradle 8.7 (wrapper), AGP 8.5.0, Kotlin 1.9.23
- `adb devices`: **no devices connected**; no emulator package installed in SDK.
  → No runtime/device verification was possible this session. Nothing below
  claims device testing.

## 2.0.0 Product Transformation Verification (`feature/2.0-transformation`)

- **AI assistant completion (secure backend phase)**:
  - **Backend proxy** (`backend/`): key stays server-side; input validation (1–50 messages, roles, content, optional model allowlist), 256 KiB body cap, 15s/60s upstream timeouts, per-client rate limit (429 + Retry-After), optional shared-secret auth, normalized provider errors, safe access logs (no contents/credentials). **9/9 backend unit tests**.
  - **Android client**: no credentials anywhere in the app; typed error taxonomy (offline / backend unavailable / unauthorized / rate limited / server / timeout / invalid response) mapped to distinct honest messages; 1 MB response cap; 2,000-char input limit; unsent draft survives process death (SavedStateHandle); duplicate-send guard; retry without re-inserting the user message. **10/10 provider integration tests** against a real local HTTP server (parsing + every error class), **8/8 markdown renderer tests**.
  - **Assistant UI**: markdown-lite rendering, per-message timestamps, entrance animations, auto-scroll, IME-aware layout, suggested prompts only before the conversation starts, new-conversation + clear with confirmation, typing indicator, cancel while sending.
  - **Privacy**: context sharing defaults OFF and is re-asserted by a Robolectric test; only today's titles/states are shared when enabled.
  - **Unit tests (app)**: **71/71 PASS** (previous 52 + provider 10 + markdown 8 + privacy 1). Backend: **9/9**. `lintDebug` clean; debug APK, unsigned release APK and AAB all built.
  - **Live AI**: **BLOCKED** — no `DAYGRID_AI_API_KEY` is configured in this environment, so no genuine model response has been observed in the app. Setup: see AI-PROVIDERS.md ("Running the backend locally"). The proxy chain itself is verified end-to-end against a mock upstream (no real provider contacted).
- **Final visual QA sweep (emulator, light + dark)**:
  - Screens inspected: Home, Habits, Tasks, task form, Calendar, Statistics, Settings, Assistant, Help & Tips.
  - Defects found and fixed: summary-card rows lacked `fillMaxWidth` (label and counter collided), empty-state icons were flat gray blobs (now brand-tinted icon in a primary-container circle), dark-mode status bar stayed white with dark icons when the in-app theme differed from the system theme (runtime bar appearance now follows the actual theme; night themes corrected), Settings said "Provider connected" when only a backend URL exists (now "Backend endpoint configured").
  - Regression on emulator: task created via the form, completed, and moved to the Completed section; conversation history survived cold restart; offline error + retry after reconnect produced exactly one reply.
  - Instrumented tests on the emulator: **10/10 PASS** (DAO persistence ×5 + migrations 1→2, 2→3, 1→3, 3→4, 1→4).
  - **Live AI (Gemini)**: user-verified on the emulator (`gemini-3.8-flash` via backend, genuine model reply). During agent re-checks the provider returned transient 503/timeout responses, which the app surfaced honestly with Retry. Model override, context-sharing default OFF and credential isolation remain automated-tested.
- **Unit tests**: **52/52 PASS** (DateUtils 7, StreakCalculator 9, ReminderTimeCalculator 11, BackupData 5, Robolectric persistence/subtask/recurrence 9, SettingsRepository 1, AiContextSummary 3).
- **Instrumented tests on emulator (API 34)**: DAO persistence + MigrationTest 1→2, 2→3, 1→3, 3→4, 1→4.
- **Brand Identity & Design System**: Ascending-days brand mark (adaptive foreground + monochrome layer + store PNGs), design tokens (typography scale, shape scale, surface tiers, spacing tokens), enlarged brand tile sizing on splash and onboarding.
- **Loading & Motion Systems**: Shimmer skeleton placeholder components, typing indicator, genuine first-emission `isLoaded` wiring across Home/Habits/Tasks/Calendar/Statistics, fade/slide NavHost transitions respecting animation preference.
- **Automatic Offline Mode**: `ConnectivityMonitor` (validated internet via NetworkCallback), polite offline banner in MainActivity, fully functional offline-first Room DB.
- **Real Conversational AI Assistant (Option A)**: `AiProvider` abstraction, `HttpAiProvider` (OpenAI-compatible `HttpURLConnection`), `UnconfiguredAiProvider` (honest unconfigured state), DB v4 (`ai_messages` + MIGRATION_3_4 offline-verified against schema 4.json), context-sharing opt-in setting, Assistant chat UI.
- **Help & Tips**: Static Guide renamed to "Help & Tips" and kept separate from AI.
- **Release artifacts**: Version 2.0.0 (code 3), unsigned release APK (2.7 MB) and AAB (5.4 MB) regenerated via `assembleRelease bundleRelease`.

| Check | Command | Result |
|---|---|---|
| Initial build (Kilo handoff state) | `gradlew assembleDebug` | ❌ FAILED (~100 compile errors) |
| After Stage 2 repairs | `gradlew assembleDebug` | ✅ BUILD SUCCESSFUL, `app-debug.apk` produced |
| After Stage 3 (all screens) | `gradlew assembleDebug` | ✅ BUILD SUCCESSFUL (19.9 MB debug APK) |
| Unit tests (cycle 1) | `gradlew testDebugUnitTest` | ✅ 16/16 pass (DateUtils ×7, StreakCalculator ×9) |
| Exact reminders (cycle 2) | `gradlew assembleDebug testDebugUnitTest` | ✅ BUILD SUCCESSFUL — 27/27 unit tests (incl. ReminderTimeCalculator ×11) |
| DB migration v1→v2 (offline) | Python/sqlite3 replay of schema 1.json + MIGRATION_1_2 vs schema 2.json | ✅ rows preserved; both index DDLs match Room-generated definitions |
| Instrumented tests compile | `gradlew assembleDebugAndroidTest` | ✅ (compiles; NOT executed — no device/emulator) |
| Lint (cycle 3, first run) | `gradlew lintDebug` | ❌ 46 errors found (NewApi ×2, MissingTranslation ×44) — all fixed |
| Lint (cycle 3, final) | `gradlew lintDebug` (in full suite) | ✅ no errors (warnings: version-available notices, ModifierParameter style) |
| Robolectric persistence (cycle 3) | `testDebugUnitTest` RobolectricPersistenceTest | ✅ 4/4 — file DB close/reopen, backup round trip, failed-import atomicity, orphan-FK cleanup (real SQLite on JVM) |
| Backup wire format (cycle 3) | BackupDataTest | ✅ 5/5 — round trip, unknown-field tolerance, empty object, malformed rejection |
| **Full suite (cycle 3)** | `assembleDebug assembleRelease bundleRelease testDebugUnitTest lintDebug` | ✅ BUILD SUCCESSFUL — **36/36 unit tests**, release APK 2.6 MB (unsigned), AAB 5.2 MB (unsigned) |
| **Instrumented tests on emulator (cycle 4)** | `connectedDebugAndroidTest` on daygrid_api34 (Android 14, emulator-5554) | ✅ **6/6 PASS** (DAO persistence ×5 + MigrationTest v1→v2) — first run failed only on schema asset path, fixed and re-ran green |
| **1.1.0 cycle (2026-12-18)** | DB v3 (subtasks+recurrence+weeklyGoal, MIGRATION_2_3 offline-verified vs schema 3.json); unit tests **48/48** (Recurrence 7, Robolectric subtask/recurrence/backup-v2 8, Settings persistence 1); instrumented **8/8 on emulator** (incl. migrate 2→3 and 1→3 chain) | ✅ |
| **1.1.0 device QA crash found+fixed** | Opening Tasks segment crashed: `ArrayIndexOutOfBoundsException` in Compose slot table from labelled `return@Column` (also `return@Scaffold` in Statistics). Restructured to if/else, retested on emulator: segment renders, search/sort visible, **0 FATALs** in cleared logcat. Monthly recurrence chip overflow also fixed (FlowRow). Full recurring-task creation via UI automation was flaky (dump lag on SwiftShader) — recurrence generation itself is Robolectric-verified; form sections visually verified. | ✅ fixed+retested |
| **Manual device QA (cycle 4)** | adb-driven emulator pass with screenshots | ✅ onboarding + Skip, habit create/complete, force-stop persistence, task create, calendar (real completion on day 17), statistics (real rates/chart), dark theme, Filipino locale switch (fixed race bug), exact-alarm reminder **delivered** ("Time for: ReminderTest" in shade + dumpsys) |
| **Release APK smoke test (cycle 4)** | R8 release signed with debug key (test-only) via Gradle signing config, installed on emulator | ✅ cold launch → onboarding → Home, zero FATAL in logcat; temp `keystore.properties` deleted, unsigned artifacts regenerated |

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
2. **Device coverage (cycle 4, emulator API 34)**: instrumented tests 6/6
   pass on-device; manual QA verified onboarding, habit/task flows, force-stop
   persistence, calendar/statistics from real data, dark theme, Filipino
   locale, and exact-reminder delivery (alarm registered in dumpsys,
   notification visible in shade). Still NOT device-verified: SAF
   backup/restore picker flow on device (logic covered by Robolectric),
   reboot recovery of alarms, rotation/process-death UI state, permission
   *dialog* UX (granted via pm in tests), Cebuano visual pass, other API
   levels/OEM skins. Emulator: hand-written AVD `daygrid_api34`
   (pixel_6 profile, 2 GB, google_apis x86_64); boot with
   `ANDROID_AVD_HOME=$USERPROFILE\.android\avd emulator -avd daygrid_api34
   -no-window -no-audio -gpu swiftshader_indirect -cores 2`.
   Note: standalone `java -jar apksigner.jar` fails on this machine's
   trimmed Android Studio JBR (missing lib/jvm.cfg) — sign via Gradle's
   signing config instead (verified working).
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
8. ~~Unused dependency candidate: Coil~~ — **removed in cycle 3** (zero
   usages; release APK now 2.6 MB with R8). kotlinx-serialization is
   genuinely used (backup format + customDays JSON) with its compiler plugin.
9. **Release artifacts are unsigned** (production): no upload keystore
   exists yet (by design — credentials must never be committed; see
   PLAY-STORE.md runbook for the account holder). Cycle 4 smoke-tested the
   R8 release build on the emulator signed with the *debug* key via
   Gradle's conditional signing config (cold launch, onboarding, Home,
   zero crashes) — production signing adds only the signature, but the
   signed Play AAB should still get one device install + launch check
   after the real key is configured.

## Next QA actions (need device or emulator)

1. Install APK on emulator/device; walk onboarding → create habit/task →
   toggle completions → force-stop/relaunch → verify persistence.
2. Rotation + process-death restore check on each destination.
3. Notification permission grant/deny flow; boot-reschedule check.
4. TalkBack pass on bottom bar, forms, calendar grid.
