# DayGrid Assistant — Provider Architecture & Cost Research

Status: **groundwork implemented, no provider connected.** The app ships
with an honest "not configured" state until the account holder supplies an
endpoint + key at build time (env vars below). Nothing in this document
has been purchased or activated.

## Architecture (implemented in 2.0)

```
AssistantScreen ──► AssistantViewModel ──► AiProvider (interface)
                                              ├─ UnconfiguredAiProvider (default: typed failure)
                                              └─ HttpAiProvider (OpenAI-compatible)
                                                    │  POST {AI_BASE_URL}/chat/completions
                                                    │  Authorization: Bearer {AI_API_KEY}
Connection state ◄── ConnectivityMonitor (validated internet only)
History ◄── ai_messages table (local Room, never uploaded except the
            messages the user sends, to the configured endpoint only)
```

- Endpoint/key/model come from **build-time env vars** (`DAYGRID_AI_API_KEY`,
  `DAYGRID_AI_BASE_URL`, `DAYGRID_AI_MODEL`) baked into BuildConfig.
- **Production warning:** a key baked into a Play APK is extractable by
  anyone. The production architecture should be a small proxy backend
  (account holder's serverless function) holding the key, with the app
  calling the proxy over HTTPS. The app-side contract (OpenAI-compatible
  JSON) is identical either way — only `AI_BASE_URL` changes.
- Context sharing (today's task/habit titles+states) is **opt-in, default
  off** (Settings → AI Assistant). Free-text descriptions/notes are never
  included (see `AiContextSummary`, unit-tested).
- The assistant can only converse. It cannot create/edit/delete/complete
  records — the user stays in control of all data changes in 1.1/2.0 UI.
  Action proposals with explicit confirmation buttons are a possible
  later layer (see Roadmap).

## Provider comparison (research, Dec 2026 list prices — verify before use)

| Option | Quality | Indicative cost | Free tier | Privacy notes | Fit |
|---|---|---|---|---|---|
| OpenAI API (gpt-4o-mini class) | High | ~$0.15/1M in, ~$0.60/1M out tokens (≈ fractions of a cent per chat turn) | None (billing required) | Data sent to OpenAI; API data not used for training by default per their terms | Best quality/cost for paid; needs guardian billing |
| Google Gemini API (Flash class) | High | Free tier available; paid beyond limits | **Yes** (rate-limited) | Free-tier prompts may be used to improve products per Google terms — disclose in Play Data Safety | Best $0 testing option |
| OpenRouter | Varies by model | Pay-per-token via credits; some free models | Partial (free models, limited) | Requests transit OpenRouter + upstream model provider | Flexible model choice, one key |
| Groq | High speed, mid quality | Generous free tier; paid beyond | Yes (rate-limited) | Data sent to Groq | Fast responses, good for testing |
| Local model (Ollama/LM Studio on LAN) | Depends on hardware | $0 | n/a | Nothing leaves the home network | Best privacy; needs always-on PC; endpoint `http://<lan-ip>:11434/v1` works with the built-in client today |

## Rough cost reality check

A typical chat turn (system prompt + ~20 history messages + today's
context) is ≈1–3k input tokens and ≈200–500 output tokens. At
gpt-4o-mini-class prices that's well under a tenth of a cent per turn;
even 10k turns/month for a small user base is single-digit dollars.
The dominant cost risk is **abuse without auth/rate-limiting on a public
proxy** — another reason production needs the account holder's backend
with per-user limits, not a bare baked-in key.

## Privacy handling in-app (implemented)

- History stored only in the local Room DB; clearable in Assistant + Settings.
- Nothing is sent unless: provider configured **and** user presses Send
  **and** device online. Offline sends fail honestly with Retry (message
  preserved locally, never fabricated).
- Context toggle default OFF; when ON, only titles/states of today's and
  overdue items (max 20+10+20 lines) — no descriptions, no history beyond today.
- Play Data Safety must declare: messages + optional context are
  transmitted to the configured provider when the user chats. Update the
  draft in PLAY-STORE.md at submission time if a provider is connected.

## Decision needed from account holder

1. Pick a provider (recommendation: Gemini free tier for testing →
   OpenAI-compatible proxy backend for production).
2. Provide an API key through build env (never chat/git).
3. Approve any recurring cost + Play privacy-policy update wording.

Until then the assistant ships in its honest unconfigured state — the
rest of DayGrid is fully functional offline without it.
