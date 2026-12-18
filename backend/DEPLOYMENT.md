# DayGrid AI Backend — Production Deployment Guide

Status: **deployment package ready; NOT deployed.** No hosting account,
credential or billing authorization exists on this machine, and public
deployment requires the account holder's explicit approval. The Android
release build is wired to consume the production URL as soon as one exists.

## Architecture

```
Android app (no credentials)
   │  HTTPS  POST /v1/chat/completions
   ▼
DayGrid AI backend  (cloud host, always-on)
   │  HTTPS  Bearer {DAYGRID_AI_API_KEY}   (server-side secret)
   ▼
Gemini Developer API (OpenAI-compatible layer)
   ▼
Backend normalizes the reply
   ▼
Android app (Room-persisted chat)
```

The backend is stateless: any host, any restart, no database. One small
container (512 MB RAM is plenty) serves many users; the model cost is borne
by the provider account.

## Hosting options (verified by web research, Dec 2026)

| Option | 24/7 without sleep? | Indicative cost | Notes |
|---|---|---|---|
| **Render free** | ❌ sleeps after ~15 min idle | $0 | Cold start 30–50 s; NOT 24/7. Good only for testing. |
| **Koyeb free** | ❌ scales to zero after ~1 h idle | $0 | NOT 24/7. |
| **Render Starter** | ✅ always on | ~$7/mo | Requires billing. |
| **Fly.io** | ✅ always on (config here sets `auto_stop_machines=false`) | few $/mo (no ongoing free tier for new orgs, Dec 2026) | Requires card. |
| **Railway / similar PaaS** | ✅ | credit-based | Requires billing. |
| **Oracle Cloud Always Free VM** | ✅ (always-free compute) | $0 | Card verification typically required; ARM/x86 VM; you run systemd + Caddy. |
| **Any small VPS (Hetzner, etc.)** | ✅ | ~$4–7/mo | Full control; systemd + Caddy files provided. |

**Honest conclusion:** there is no reliable *always-on* free tier among the
mainstream PaaS providers checked. True 24/7 needs either a paid always-on
instance (~$4–7/mo) or an always-free VM (Oracle) with card verification.
Sleeping free tiers do **not** satisfy the 24/7 requirement.

### Recommendation

1. **Oracle Cloud Always Free VM** if the account holder is eligible (genuine
   24/7 at $0; card verification; more setup: systemd + Caddy provided here).
2. **Render Starter (~$7/mo)** as the simplest managed always-on option if a
   paid service is approved (no server maintenance, managed HTTPS).
3. **Fly.io** for a few dollars/month when multi-region matters.

Avoid Render/Koyeb free plans as the final production backend: they sleep.
Do not use keep-alive pings to defeat sleep policies.

### Endpoint and domain

Use the hostname the platform issues (e.g. `https://daygrid-ai.onrender.com`
or `https://daygrid-ai.fly.dev`) as the production `DAYGRID_AI_PROXY_URL`.
That provides valid HTTPS without buying anything. A dedicated API subdomain
(e.g. `ai.<your-domain>`) is optional and only possible with a domain you own;
keeping it separate from the promotional website domain is recommended.
No domain has been purchased.

## Files provided

| File | Purpose |
|---|---|
| `backend/Dockerfile` | Production image (runs backend tests during build, non-root, healthcheck) |
| `render.yaml` | Render Blueprint (`plan: free` sleeps; switch to `starter` for 24/7) |
| `fly.toml` | Fly.io config, always-on machine, HTTPS forced, health checks |
| `backend/deploy/daygrid-ai.service` | systemd unit for a VPS/VM |
| `backend/deploy/Caddyfile` | Automatic HTTPS reverse proxy |

## Required secrets (server-side only)

| Variable | Required | Purpose |
|---|---|---|
| `DAYGRID_AI_API_KEY` | yes | Gemini API key |
| `DAYGRID_AI_BASE_URL` | recommended | `https://generativelanguage.googleapis.com/v1beta/openai` |
| `DAYGRID_AI_MODEL` | recommended | e.g. `gemini-3.8-flash` (authoritative override) |
| `DAYGRID_AI_ALLOWED_MODELS` | optional | CSV allowlist |
| `DAYGRID_BACKEND_TOKEN` | optional | Shared secret (`X-DayGrid-Token`) for private/non-app clients |
| `DAYGRID_RATE_LIMIT` | optional | Requests/min per client (default 30) |
| `DAYGRID_MAX_BODY_BYTES` | optional | Body cap (default 256 KiB) |
| `PORT` / `DAYGRID_PORT` | platform | Listen port (PaaS `PORT` is honored) |

Never commit these values. The Android app contains none of them.

## Local development

```powershell
$env:DAYGRID_AI_API_KEY = $env:GEMINI_API_KEY   # no output, never paste in chat
$env:DAYGRID_AI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai"
$env:DAYGRID_AI_MODEL = "gemini-3.8-flash"
.\gradlew.bat :backend:run
```

The emulator reaches the host at `http://10.0.2.2:8787` (debug build default).
Physical devices need `DAYGRID_AI_PROXY_URL=http://<pc-lan-ip>:8787` at build time.

## Android release wiring

Release builds have **no localhost fallback**. Supply the production URL when
building:

```powershell
$env:DAYGRID_AI_PROXY_URL = "https://<deployed-backend-host>"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleRelease bundleRelease
```

Without it, the release assistant honestly reports "not configured".
Debug builds keep the local emulator default.

## Render Free (zero-cost) deployment path

Verified against Render's documented free-tier limits (Dec 2026):

| Limit | Value | Impact on DayGrid backend |
|---|---|---|
| RAM | 512 MB | Fine. Tiny JVM service (~60–100 MB RSS); `MaxRAMPercentage=75` caps heap safely. |
| CPU | 0.1 | Fine. The proxy is I/O-bound (waiting on Gemini); JSON handling is trivial. JVM startup is slower (~5–15 s). |
| Instance hours | 750 h/month per workspace | One service running all month ≈ 720 h, within the allowance. |
| Spin down | after **15 min** without inbound traffic | **NOT 24/7.** First request after idle triggers a cold start (~30–60 s). |
| HTTP response timeout | up to 100 minutes | Not a blocker (our read timeout is 60 s). |
| HTTPS | automatic `https://<service>.onrender.com` | Satisfies HTTPS without buying a domain. |
| Payment card | **not required** for the free tier | Matches the account holder's constraint. |

Render Free compatibility conclusion: **technically compatible (memory,
CPU, timeout, HTTPS, no card), but it sleeps.** It is acceptable as a
zero-cost shared backend for occasional use, with a cold-start delay on
the first message, and must never be described as 24/7.

### Cold-start UX (honest)
After 15 idle minutes the first Assistant message may fail with a timeout
(the Android client waits up to 60 s) while Render wakes the service.
Tapping **Retry** after the service is warm succeeds. No keep-alive pings
are used, by policy.

### Deploy steps (require the account holder)
1. Push this repository to a GitHub (or GitLab) account (free).
2. Create a Render account (free, no card) and connect the repository.
3. Apply the Blueprint (`render.yaml`); set `DAYGRID_AI_API_KEY` in the dashboard.
4. Optional shared-secret auth: set `DAYGRID_BACKEND_TOKEN` on Render and build
   Android with `DAYGRID_AI_BACKEND_TOKEN` set to the same value.
5. Copy the `https://<service>.onrender.com` URL and build:
   `$env:DAYGRID_AI_PROXY_URL = "https://<service>.onrender.com"`.
6. Test with a genuine Gemini request; then wait 20 minutes idle and observe
   the cold-start behavior (documented above).

## Deploying (only with approval)

### Render
1. Create a Render account and connect the repository (approval required).
2. Blueprint → apply `render.yaml`. Set `DAYGRID_AI_API_KEY` in the dashboard.
3. For 24/7 switch the plan to `starter` (paid) or accept sleep on free.

### Fly.io
```powershell
fly launch --copy-config --no-deploy
fly secrets set DAYGRID_AI_API_KEY=... DAYGRID_AI_BASE_URL=... DAYGRID_AI_MODEL=...
fly deploy
```

### VPS / always-free VM
```bash
# build the distribution locally or in CI, then:
sudo useradd --system daygrid
sudo mkdir -p /opt/daygrid-ai && sudo cp -r backend/build/install/backend/* /opt/daygrid-ai/
sudo install -m 600 /dev/null /etc/daygrid-ai.env   # add the key variables
sudo cp backend/deploy/daygrid-ai.service /etc/systemd/system/
sudo systemctl daemon-reload && sudo systemctl enable --now daygrid-ai
# HTTPS: install Caddy, copy Caddyfile with your domain
```

## Abuse protection and authentication

- The production endpoint is public by design (the app must reach it).
- Built-in: body cap, message-count/role/content validation, per-client rate
  limiting, model allowlist, normalized errors, no secret logging.
- `DAYGRID_BACKEND_TOKEN` is **not** a real secret in an APK: anything shipped
  to clients can be extracted. It is abuse friction for private deployments,
  not authentication of users.
- For real client attestation, add Google Play Integrity verification at the
  backend (requires Play Console configuration; future work, not implemented).

## Monitoring and recovery

- `/health` → `{"status":"ok","configured":true,"model":"...","auth":false}`
- Platform health checks (Render/Fly configs include them) restart unhealthy
  instances; systemd uses `Restart=always`.
- Add an external uptime monitor (e.g. UptimeRobot free) against `/health`.
- Logs contain only method, path, status and duration.
- Recovery: redeploy the last image; the backend is stateless.

## Acceptance checklist (requires a deployment)

- [ ] Backend reachable over HTTPS from a device **with the developer's PC off**
- [ ] `/health` shows `configured:true`
- [ ] Assistant returns a genuine Gemini reply
- [ ] App survives backend restart (retry works)
- [ ] Rate limit returns 429 under load
- [ ] No key in logs, responses, APK or AAB

**Current status: BLOCKED** on a hosting account + billing approval. The local
backend satisfies none of the 24/7 criteria and is development-only.
