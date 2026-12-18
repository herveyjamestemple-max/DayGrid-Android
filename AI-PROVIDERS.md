# DayGrid Assistant — Secure Backend Architecture & Provider Guide

Status: **secure proxy architecture implemented. No live provider connected in
this environment** (no `DAYGRID_AI_API_KEY` is configured), so the assistant
honestly reports its unconfigured state. Nothing has been purchased.

## Architecture (implemented in 2.0)

```
DayGrid Android app
   │  POST http://10.0.2.2:8787/v1/chat/completions   (no credentials on device)
   ▼
DayGrid backend proxy (backend/, Kotlin/JDK HttpServer)
   │  POST {DAYGRID_AI_BASE_URL}/chat/completions
   │  Authorization: Bearer {DAYGRID_AI_API_KEY}      (server-side only)
   ▼
9Router / OpenAI-compatible provider ──► selected model
   │
   ▼
DayGrid backend ──► Android app
```

- **The API key never ships in the APK/AAB.** The Android client only knows a
  backend URL (`AI_BASE_URL`, default `http://10.0.2.2:8787` for the emulator)
  and a model id (non-secret). Verified by inspecting the generated artifacts.
- `AiProvider` remains an interface (`HttpAiProvider`, `UnconfiguredAiProvider`)
  so a different backend or provider can be swapped without changing the chat
  UI.
- Context sharing (today's task/habit titles + states) is **opt-in, default
  OFF** (Settings → AI Assistant). Notes/descriptions are never included.
- The assistant only converses; it never writes to tasks/habits. Any proposed
  action is advisory text the user applies themselves.
- Unsent drafts survive process death (SavedStateHandle); history is stored
  only in the local Room DB (`ai_messages`, DB v4).

## Running the backend locally

Requirements: JDK 17+ on this machine (use Android Studio's JBR:
`C:\Program Files\Android\Android Studio\jbr`).

```powershell
# 1) Provide the key in YOUR shell only (never commit it, never paste it in chat):
$env:DAYGRID_AI_API_KEY="<your 9Router key>"
$env:DAYGRID_AI_BASE_URL="https://api.9router.com/v1"   # 9Router OpenAI-compatible base
$env:DAYGRID_AI_MODEL="<model id from your 9Router dashboard>"

# 2) Start the proxy
cd C:\Users\GEORGE PC\Downloads\DayGrid-Android
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :backend:run
```

Backend listens on port **8787**. From the Android emulator the host machine
is **`10.0.2.2`**, never `localhost` (localhost inside the emulator is the
emulated device itself). The app's default `AI_BASE_URL` already points there.
For a physical device, run the backend on the same Wi-Fi and build with
`DAYGRID_AI_PROXY_URL=http://<pc-lan-ip>:8787`.

### Backend environment variables

| Variable | Purpose |
|---|---|
| `DAYGRID_AI_API_KEY` | Upstream provider key (required for live replies) |
| `DAYGRID_AI_BASE_URL` | Upstream OpenAI-compatible base URL |
| `DAYGRID_AI_MODEL` | Model override: when set, the backend replaces the model id in every forwarded request (the app never needs rebuilding to switch models) |
| `DAYGRID_AI_ALLOWED_MODELS` | Optional CSV allowlist of model ids |
| `DAYGRID_BACKEND_TOKEN` | Optional shared secret (`X-DayGrid-Token`) |
| `DAYGRID_RATE_LIMIT` | Requests/minute per client (default 30) |
| `DAYGRID_MAX_BODY_BYTES` | Request body cap (default 256 KiB) |
| `DAYGRID_PORT` | Listen port (default 8787) |

### Backend security controls (implemented + unit-tested)

- Key stays server-side; client `Authorization` headers are never relayed.
- Input validation: JSON object, `messages` array (1–50 entries), valid
  roles (`system`/`user`/`assistant`), non-null content, optional model
  allowlist.
- Request size limit (declared and actual bytes), upstream connect/read
  timeouts, normalized provider errors, safe access logging (method, path,
  status, duration only — never message contents or credentials).
- Per-client fixed-window rate limiting (HTTP 429 + `Retry-After`).
- Optional shared-secret authentication for non-local deployments.

### Production requirements (NOT done — needs approval)

Local plain HTTP is **not** production-secure. A production deployment needs:
HTTPS termination, backend authentication/abuse protection (shared secret or
platform auth), rate limiting, managed secrets, and monitoring. No hosting is
purchased or deployed; that requires the account holder's approval.

## Example: Gemini Developer API (OpenAI-compatible layer)

Config verified against Google's live docs (December 2026):

- Base URL: `https://generativelanguage.googleapis.com/v1beta/openai`
  (the backend appends `/chat/completions`)
- Auth: `Authorization: Bearer <GEMINI_API_KEY>` (handled server-side)
- Model: use a current GA model id, e.g. `gemini-3.8-flash`. Older ids such as
  `gemini-2.0-flash` are discontinued. List what your key can access with
  `GET https://generativelanguage.googleapis.com/v1beta/openai/models`.
- `DAYGRID_AI_ALLOWED_MODELS`: optional. Leave unset (no allowlist), or if set,
  include the exact model id.

## Reliability, timeouts and latency (2.0 final)

- **Timeout hierarchy** (the backend must fail first so its honest error
  reaches the app): backend connect 15 s / upstream read **90 s**; Android
  connect 15 s / read **105 s**.
- **Bounded retry** (backend only): at most **2 attempts total**, and only for
  clean transient rejections (**503** high demand, **429** rate limit). The
  delay uses attempt-based backoff + jitter, honors `Retry-After` capped at
  5 s. It never retries 400/401/403, and never retries timeouts or ambiguous
  connection failures (the provider may already have generated a response,
  so a retry could double generation and cost).
- **Duplicate protection**: a monotonic `RequestGate` ensures only the newest
  request may persist a reply or update UI state; Retry cancels any previous
  job; cancelled/stale completions are dropped.
- **Latency**: `gemini-3.8-flash` is a thinking model (successful turns have
  taken ~47 s). Reasoning cannot be disabled for Gemini 3/4, but the
  OpenAI-compatible layer supports `reasoning_effort` (e.g. `low`) to reduce
  it — **not enabled yet** (needs a tested decision). A lighter variant
  (`gemini-3.8-flash-lite`) exists in current docs but availability on the
  account must be verified before switching. Streaming is supported upstream
  but not implemented in DayGrid yet (see roadmap).

## Provider comparison (research, prices change — verify)| Option | Quality | Indicative cost | Free tier | Privacy notes |
|---|---|---|---|---|
| 9Router | Routes to many models | Depends on chosen model | Depends on account | Requests transit 9Router + upstream model provider |
| OpenAI API | High | ~$0.15/1M in, ~$0.60/1M out (mini class) | None | API data not used for training by default |
| Google Gemini API | High | Paid beyond limits | Yes (rate-limited) | Free-tier prompts may improve products |
| Local model (Ollama) | Hardware-dependent | $0 | n/a | Nothing leaves the LAN |

## Live verification status

**Gemini integration verified working (December 2026)**: the Android Assistant
received a genuine model-generated reply through the DayGrid backend
(`gemini-3.8-flash`, user-verified on the `daygrid_api34` emulator).

Re-checks during this session confirmed the full request path (app → backend →
Gemini → backend → app) and relayed provider failures honestly:
- Gemini intermittently returned **503** (model overloaded) → the app shows
  "AI service temporarily unavailable (HTTP 503)" with Retry.
- One request exceeded the 60 s read timeout on a thinking-model response →
  shown as a timeout/retry error.
These are provider-side conditions, never replaced with fabricated answers.
If 503s persist, pick a different available model id for `DAYGRID_AI_MODEL`
and restart the backend (the backend override is authoritative; the app does
not need rebuilding).

No API key has ever been present in the APK, AAB, Git history or logs; the
key exists only in the backend process environment.
