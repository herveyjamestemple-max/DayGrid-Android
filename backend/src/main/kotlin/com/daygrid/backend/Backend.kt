package com.daygrid.backend

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.InetSocketAddress
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Secure DayGrid Backend Proxy (2.0.0).
 *
 * Holds the 9Router / OpenAI-compatible API key server-side. The Android app
 * never receives it: it only knows this proxy's URL.
 *
 * Environment variables (all server-side, never committed):
 *   DAYGRID_AI_API_KEY       required upstream key
 *   DAYGRID_AI_BASE_URL      upstream base, e.g. https://api.9router.com/v1
 *   DAYGRID_AI_MODEL         optional default model (informational)
 *   DAYGRID_AI_ALLOWED_MODELS optional CSV allowlist of model ids
 *   DAYGRID_BACKEND_TOKEN    optional shared secret; when set, clients must
 *                            send X-DayGrid-Token (use for non-local deploys)
 *   DAYGRID_RATE_LIMIT       requests per minute per client (default 30)
 *   DAYGRID_MAX_BODY_BYTES   request body cap (default 262144 = 256 KiB)
 *   DAYGRID_PORT            listen port (default 8787)
 *
 * Security notes: this is a development proxy over plain HTTP for localhost /
 * emulator use only. Production requires HTTPS termination, backend
 * authentication/abuse protection and managed secrets. See AI-PROVIDERS.md.
 */
private const val MAX_MESSAGES = 50
private const val MAX_UPSTREAM_ERROR_CHARS = 300

// --- Upstream network policy (centralized) -------------------------------
// Timeout hierarchy: backend read timeout (90 s) is SHORTER than the Android
// client read timeout (105 s) so the backend's honest error can reach the
// app before it gives up.
internal const val UPSTREAM_CONNECT_TIMEOUT_MS = 15_000
internal const val UPSTREAM_READ_TIMEOUT_MS = 90_000
/** One initial attempt + one retry, only for clean transient rejections. */
internal const val MAX_UPSTREAM_ATTEMPTS = 2
private const val RETRY_BASE_DELAY_MS = 500L
private const val MAX_RETRY_DELAY_MS = 5_000L

private val json = Json { ignoreUnknownKeys = true }

fun main() {
    // DAYGRID_PORT wins; PORT is the convention most PaaS platforms inject.
    val port = System.getenv("DAYGRID_PORT")?.toIntOrNull()
        ?: System.getenv("PORT")?.toIntOrNull()
        ?: 8787
    val apiKey = normalizedApiKey(System.getenv("DAYGRID_AI_API_KEY"))
    val baseUrl = System.getenv("DAYGRID_AI_BASE_URL") ?: "https://api.openai.com/v1"
    val modelOverride = System.getenv("DAYGRID_AI_MODEL")?.takeIf { it.isNotBlank() }
    val allowedModels = System.getenv("DAYGRID_AI_ALLOWED_MODELS")
        .orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val backendToken = normalizedBackendToken(System.getenv("DAYGRID_BACKEND_TOKEN"))
    val rateLimit = System.getenv("DAYGRID_RATE_LIMIT")?.toIntOrNull() ?: 30
    val maxBodyBytes = System.getenv("DAYGRID_MAX_BODY_BYTES")?.toIntOrNull() ?: 262_144

    val server = HttpServer.create(InetSocketAddress("0.0.0.0", port), 0)
    server.executor = Executors.newFixedThreadPool(8)

    println("=== DayGrid Secure Backend Proxy ===")
    println("Port: $port")
    println("Upstream Base URL: $baseUrl")
    println("Model: ${modelOverride ?: "from client request (no override)"}")
    if (allowedModels.isNotEmpty()) println("Model allowlist: $allowedModels")
    println("API Key Present: ${apiKey.isNotBlank()}")
    println("Shared-secret auth: ${if (backendToken.isNotBlank()) "ENABLED" else "disabled (local dev)"}")
    println("Rate limit: $rateLimit req/min per client")

    val rateLimiter = RateLimiter(rateLimit)

    server.createContext("/health") { exchange ->
        if (exchange.requestMethod != "GET") {
            exchange.respondJson(405, """{"error":{"message":"Method not allowed"}}""")
            return@createContext
        }
        exchange.respondJson(
            200,
            """{"status":"ok","configured":${apiKey.isNotBlank()},"model":${jsonString(modelOverride ?: "client")},"auth":${backendToken.isNotBlank()}}"""
        )
    }

    server.createContext("/v1/chat/completions") { exchange ->
        val started = System.currentTimeMillis()
        var status = 500
        try {
            if (exchange.requestMethod != "POST") {
                status = 405
                exchange.respondJson(status, """{"error":{"message":"Method not allowed"}}""")
                return@createContext
            }

            // Optional shared-secret auth (recommended for any non-local deploy).
            if (backendToken.isNotBlank()) {
                val presented = exchange.requestHeaders.getFirst("X-DayGrid-Token").orEmpty()
                if (presented != backendToken) {
                    status = 401
                    exchange.respondJson(status, """{"error":{"message":"Unauthorized"}}""")
                    return@createContext
                }
            }

            val client = exchange.remoteAddress.address?.hostAddress ?: "unknown"
            if (!rateLimiter.allow(client)) {
                status = 429
                exchange.responseHeaders.set("Retry-After", "60")
                exchange.respondJson(status, """{"error":{"message":"Rate limit exceeded"}}""")
                return@createContext
            }

            if (apiKey.isBlank()) {
                status = 503
                exchange.respondJson(
                    status,
                    """{"error":{"message":"Backend is not configured (missing DAYGRID_AI_API_KEY)"}}"""
                )
                return@createContext
            }

            // Request size limit (declared length, then actual bytes).
            val declared = exchange.requestHeaders.getFirst("Content-Length")?.toLongOrNull()
            if (declared != null && declared > maxBodyBytes) {
                status = 413
                exchange.respondJson(status, """{"error":{"message":"Request too large"}}""")
                return@createContext
            }
            val rawBody = exchange.requestBody.readNBytes(maxBodyBytes + 1)
            if (rawBody.size > maxBodyBytes) {
                status = 413
                exchange.respondJson(status, """{"error":{"message":"Request too large"}}""")
                return@createContext
            }

            // Input validation: well-formed JSON with a sane messages array.
            val requestText = String(rawBody, StandardCharsets.UTF_8)
            val validationError = validateChatRequest(requestText, allowedModels)
            if (validationError != null) {
                status = 400
                exchange.respondJson(status, """{"error":{"message":"$validationError"}}""")
                return@createContext
            }

            // DAYGRID_AI_MODEL, when set, is authoritative: the app's
            // non-secret build-time model id never has to be rebuilt.
            val outboundBody = applyModelOverride(requestText, modelOverride)
                .toByteArray(StandardCharsets.UTF_8)

            // Forward upstream (bounded retry on clean transient rejections).
            // Client headers (incl. any Authorization) are never relayed.
            val upstreamUrl = baseUrl.trimEnd('/') + "/chat/completions"
            val result = forwardChatCompletion(upstreamUrl, apiKey, outboundBody)
            status = result.status
            if (status in 200..299) {
                exchange.respondJson(status, result.body)
            } else {
                // Never forward raw provider error bodies: they can echo
                // API key fragments. Clients get a generic message; the
                // redacted detail goes only to the backend console.
                println(
                    "Upstream error $status (attempts=${result.attempts}): " +
                        redactSecrets(result.body).take(MAX_UPSTREAM_ERROR_CHARS)
                )
                exchange.respondJson(status, upstreamErrorForClient(status))
            }
        } catch (e: Exception) {
            status = 502
            println("Backend failure: ${redactSecrets(e.message ?: "unknown error")}")
            runCatching {
                exchange.respondJson(502, """{"error":{"message":"AI backend request failed"}}""")
            }
        } finally {
            // Safe access log: no message contents, no credentials.
            println(
                "${exchange.requestMethod} ${exchange.requestURI.path} -> $status " +
                    "(${System.currentTimeMillis() - started}ms)"
            )
        }
    }

    server.start()
    // Graceful shutdown: stop accepting requests and let in-flight ones finish.
    Runtime.getRuntime().addShutdownHook(Thread { runCatching { server.stop(2) } })
    println("Backend proxy listening on http://0.0.0.0:$port")
}

internal data class UpstreamResult(val status: Int, val body: String, val attempts: Int)

/**
 * Only CLEAN transient rejections are retried. A 503/429 means the provider
 * did not process the request. Timeouts and connection resets are ambiguous
 * (the provider may have generated a response already) and are never retried.
 */
internal fun isRetryableUpstreamStatus(status: Int): Boolean = status == 503 || status == 429

/** Exponential-ish backoff (attempt-based + jitter), honoring Retry-After up to a cap. */
internal fun retryDelayMillis(
    attempt: Int,
    retryAfterSeconds: Long?,
    jitter: () -> Long = { (0..250L).random() }
): Long {
    val backoff = RETRY_BASE_DELAY_MS * attempt + jitter()
    val fromHeader = retryAfterSeconds?.takeIf { it > 0 }?.times(1000)
    return (fromHeader ?: backoff).coerceIn(0, MAX_RETRY_DELAY_MS)
}

/**
 * POSTs [body] to [upstreamUrl] with the server-side key and at most
 * [maxAttempts] attempts. Returns the final status/body; throws on network
 * errors or timeouts (the caller maps those to 502).
 */
internal fun forwardChatCompletion(
    upstreamUrl: String,
    apiKey: String,
    body: ByteArray,
    maxAttempts: Int = MAX_UPSTREAM_ATTEMPTS,
    sleeper: (Long) -> Unit = { Thread.sleep(it) }
): UpstreamResult {
    var last = UpstreamResult(0, "", 0)
    for (attempt in 1..maxAttempts) {
        val started = System.currentTimeMillis()
        val connection = (URL(upstreamUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = UPSTREAM_CONNECT_TIMEOUT_MS
            readTimeout = UPSTREAM_READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        var retryAfterSeconds: Long? = null
        try {
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.readText().orEmpty()
            // Sanitized duration log: status + timing only.
            println(
                "Upstream attempt $attempt/$maxAttempts -> $status " +
                    "(${System.currentTimeMillis() - started}ms)"
            )
            last = UpstreamResult(status, text, attempt)
            if (status in 200..299 ||
                !isRetryableUpstreamStatus(status) ||
                attempt == maxAttempts
            ) {
                return last
            }
            retryAfterSeconds = connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
        } catch (e: java.net.SocketTimeoutException) {
            // Ambiguous: the provider may already have processed the request.
            println(
                "Upstream attempt $attempt/$maxAttempts -> timeout " +
                    "after ${System.currentTimeMillis() - started}ms (not retried)"
            )
            throw e
        } finally {
            // Close the connection BEFORE backing off for a retry.
            connection.disconnect()
        }
        sleeper(retryDelayMillis(attempt, retryAfterSeconds))
    }
    return last
}

/**
 * Normalizes the shared-secret token from the environment: surrounding
 * whitespace (common when pasting into a dashboard) is not part of the token.
 * An all-whitespace value becomes empty, which disables auth as before.
 */
internal fun normalizedBackendToken(raw: String?): String = raw?.trim().orEmpty()

/**
 * Normalizes the upstream provider API key: surrounding whitespace (a common
 * dashboard paste artifact) would otherwise corrupt the Authorization header.
 * Interior characters are preserved exactly; all-whitespace becomes empty.
 */
internal fun normalizedApiKey(raw: String?): String = raw?.trim().orEmpty()

/**
 * The only upstream failure text Android clients ever receive. The raw
 * provider body is never forwarded: providers sometimes echo API key
 * fragments in their error messages.
 */
internal fun upstreamErrorForClient(status: Int): String =
    """{"error":{"message":"The AI provider rejected the request","upstreamStatus":$status}}"""

private val SECRET_PATTERNS = listOf(
    Regex("""\bAIza[0-9A-Za-z_\-]{8,}"""),                 // Google API keys
    Regex("""\bAQ\.[^\s"',]{8,}"""),                      // Gemini API keys
    Regex("""\bsk-[A-Za-z0-9_\-]{8,}"""),                 // OpenAI-style keys
    Regex("""(?i)\bBearer\s+\S+"""),                      // Authorization values
    Regex("""(?i)(api[_\- ]?key|token|secret|password)\s*[:=]\s*[^\s,;"']+""")
)

/** Redacts credential-like fragments (diagnostics/logging only). */
internal fun redactSecrets(text: String): String {
    var out = text
    SECRET_PATTERNS.forEach { pattern -> out = pattern.replace(out, "[REDACTED]") }
    return out
}

/** Validates a chat-completions body; returns an error message or null when OK. */
internal fun validateChatRequest(body: String, allowedModels: Set<String>): String? {
    val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        ?: return "Body must be a JSON object"
    val model = root["model"]?.jsonPrimitive?.contentOrNull
    if (allowedModels.isNotEmpty() && (model == null || model !in allowedModels)) {
        return "Model not allowed"
    }
    val messages = runCatching { root["messages"]?.jsonArray }.getOrNull()
        ?: return "messages array is required"
    if (messages.isEmpty()) return "messages must not be empty"
    if (messages.size > MAX_MESSAGES) return "Too many messages (max $MAX_MESSAGES)"
    for (element in messages) {
        val msg = runCatching { element.jsonObject }.getOrNull() ?: return "Each message must be an object"
        val role = msg["role"]?.jsonPrimitive?.contentOrNull
        if (role !in setOf("system", "user", "assistant")) return "Invalid message role"
        if (msg["content"]?.jsonPrimitive?.contentOrNull == null) return "Message content is required"
    }
    return null
}

/**
 * When a backend model override is configured, it replaces the client's
 * model id in the forwarded body (JSON is re-serialized, everything else is
 * preserved). Returns the original text unchanged when no override is set.
 */
internal fun applyModelOverride(body: String, override: String?): String {
    if (override.isNullOrBlank()) return body
    val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return body
    val updated = kotlinx.serialization.json.JsonObject(
        root.toMutableMap().apply {
            put("model", kotlinx.serialization.json.JsonPrimitive(override))
        }
    )
    return updated.toString()
}

private fun HttpExchange.respondJson(status: Int, body: String) {
    val bytes = body.toByteArray(StandardCharsets.UTF_8)
    responseHeaders.set("Content-Type", "application/json; charset=utf-8")
    sendResponseHeaders(status, bytes.size.toLong())
    responseBody.use { it.write(bytes) }
}

internal fun jsonString(value: String): String = buildString {
    append('"')
    value.forEach { c ->
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
    }
    append('"')
}

/** Fixed-window per-client rate limiter (in-memory; restart resets it). */
internal class RateLimiter(private val limitPerMinute: Int) {
    private data class Window(val minute: Long, var count: Int)

    private val windows = ConcurrentHashMap<String, Window>()

    fun allow(client: String): Boolean {
        if (limitPerMinute <= 0) return true
        val minute = System.currentTimeMillis() / 60_000
        val window = windows.compute(client) { _, existing ->
            if (existing == null || existing.minute != minute) Window(minute, 0) else existing
        }!!
        synchronized(window) {
            window.count += 1
            return window.count <= limitPerMinute
        }
    }
}
