# DayGrid 2.0.0 — Release Handoff

**Final verdict:** READY FOR PLAY STORE SIGNING AND PUBLISHING (engineering complete;
live-AI availability is provider-dependent and was last observed throttled).

## Version

| Field | Value |
|---|---|
| App name | DayGrid |
| Version name | 2.0.0 |
| Version code | 3 |
| Application ID | com.daygrid.app |
| min / target SDK | 26 / 34 |
| Branch | feature/2.0-transformation |
| Final commit | `f1e2debd7d185f89fa78be0dc400360d17bcf46d` |
| Repository | https://github.com/herveyjamestemple-max/DayGrid-Android |

## Production configuration

- Backend: `https://daygrid-android.onrender.com` (Render, HTTPS)
- AI provider: Google Gemini, OpenAI-compatible endpoint
  `https://generativelanguage.googleapis.com/v1beta/openai`
- Model: `gemini-3.8-flash`
- The Gemini API key lives **only** in the Render service environment
  (`DAYGRID_AI_API_KEY`). The app never contains it.

Release builds read the backend URL from the build environment:

```powershell
$env:DAYGRID_AI_PROXY_URL   = "https://daygrid-android.onrender.com"
$env:DAYGRID_AI_BACKEND_TOKEN = "<backend shared secret>"   # never commit
$env:DAYGRID_AI_MODEL       = "gemini-3.8-flash"           # optional
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug assembleRelease bundleRelease lintDebug
```

Without `DAYGRID_AI_PROXY_URL`, a release build honestly reports "not configured"
(no localhost fallback).

## Artifacts (built from the final commit, production-configured)

| Artifact | Path | Size | SHA-256 |
|---|---|---|---|
| Release APK (unsigned) | `app/build/outputs/apk/release/app-release-unsigned.apk` | 2,750,537 B | `06A60E80F2BE20281C013B7FB34129A979A44F89E086B748EEDEDAAA330B0263` |
| Release AAB (unsigned) | `app/build/outputs/bundle/release/app-release.aab` | 5,464,502 B | `DF795C0E148F8CD83CEAA5E8933A002F34920D08C0BA2F43F9AAF98250860D06` |
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | — | `FD0F72C3563504E95C0ADFB7C32E1FE75C64C79827478829F9E8C29149579414` |

The debug-signed QA APK (signing dir in TEMP) is **not** a Play Store artifact.

## Verified results (at final commit)

- Android unit + Robolectric: **94/94 PASS**
- Backend unit: **23/23 PASS**
- `assembleDebug`, `assembleRelease`, `bundleRelease`, `lintDebug`: **BUILD SUCCESSFUL**
- Instrumented on emulator (earlier commit with unchanged DB layer): **10/10 PASS**
- Emulator manual checks: Home, Habits/Tasks, task create/complete, Calendar,
  Statistics, Settings, Help & Tips, Assistant UI, persistence across restart,
  offline error + recovery, cancellation, retry without duplicates, light/dark.
- Security: no Gemini key in APK/AAB (scanned), no credentials in Git
  history, no secrets in Logcat, provider errors sanitized, auth enforced.

## Known limitations

1. **Live AI availability is provider-dependent.** The full chain has returned
   genuine Gemini 200 responses (host probe, and an assistant reply in the app),
   but Gemini intermittently returns 429 rate limits, 503 high-demand and >90 s
   thinking latencies. The app reports these accurately with Retry; it never
   fabricates replies.
2. No streaming: replies appear only when complete.
3. Render Free sleeps after 15 minutes idle; the first request can be slow.
4. The backend shared-secret token is extractable from the APK by design
   (abuse friction, not per-user authentication).
5. Production backend commit cannot be verified from the development machine
   without Render dashboard access.

## Play Store signing (guardian / account holder)

```powershell
keytool -genkeypair -v -keystore upload-key.jks -keyalg RSA -keysize 2048 `
  -validity 10000 -alias daygrid
# keystore.properties (gitignored - never commit):
#   storeFile=C:\path\to\upload-key.jks
#   storePassword=...
#   keyAlias=daygrid
#   keyPassword=...
.\gradlew.bat bundleRelease
```
Output: `app/build/outputs/bundle/release/app-release.aab` (signed once the
keystore exists). Upload key + Play App Signing are managed in Play Console.

## Publishing checklist

- [ ] Guardian creates the upload keystore (above) and keeps it backed up.
- [ ] Play Console account (guardian) + app entry for `com.daygrid.app`.
- [ ] Rebuild signed AAB from the final commit.
- [ ] Data safety form: messages and (optional) context are sent to the AI
      provider when the user chats; no ads/tracking; conversations stored locally.
- [ ] Privacy policy URL (website) + content rating + target audience form.
- [ ] Store listing copy and screenshots (`PLAY-STORE.md`, `store-assets/`).
- [ ] Internal testing track → verify on a physical device → production rollout.

## Release notes (Play Store, concise)

> DayGrid 2.0.0: plan your day and build habits that stick.
> - Fresh 2.0 design with smoother navigation and loading states
> - DayGrid Assistant: an optional AI helper for planning your day and organizing tasks
> - Automatic offline mode - everything local keeps working without internet
> - Calendar, streaks, statistics and gentle reminders
> - Backup & restore, English / Filipino / Cebuano
> Your data stays on your device; the Assistant shares context only if you enable it.
