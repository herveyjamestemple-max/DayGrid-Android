package com.daygrid.app.ai

import com.daygrid.app.BuildConfig
import com.daygrid.app.data.AiMessage
import com.daygrid.app.data.AiRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Typed AI failures the UI maps to honest, distinct, user-actionable states:
 * no internet vs backend unreachable vs provider/model/auth errors.
 */
sealed class AiException(message: String) : Exception(message) {
    /** No backend proxy endpoint configured for this build. */
    class NotConfigured : AiException("AI backend proxy is not configured in this build.")

    /** Device has no validated internet connection. */
    class Offline : AiException("You are offline. Live AI needs a connection.")

    /** Backend proxy unreachable (connection refused / DNS failure). */
    class BackendUnavailable(cause: String?) :
        AiException("AI backend is unreachable${cause?.let { ": $it" } ?: ""}.")

    /** Authentication/authorization failure (401/403). */
    class Unauthorized(val code: Int) :
        AiException("The AI backend rejected the request (HTTP $code).")

    /** Provider rate limit (429). */
    class RateLimited : AiException("The AI provider is rate limiting requests. Try again shortly.")

    /** Provider or backend server error (5xx). */
    class ServerError(val code: Int) :
        AiException("The AI service is temporarily unavailable (HTTP $code).")

    /** Any other non-2xx status. */
    class Http(val code: Int) : AiException("AI backend returned HTTP $code.")

    /**
     * The DayGrid backend accepted the request but the UPSTREAM provider
     * rejected it. [upstreamStatus] comes from the backend's sanitized
     * `upstreamStatus` field (no provider text is ever forwarded).
     */
    class ProviderError(val upstreamStatus: Int, val httpStatus: Int) :
        AiException("AI provider returned $upstreamStatus (backend HTTP $httpStatus).")

    /** Request exceeded the configured timeout. */
    class Timeout : AiException("The AI request timed out. Please retry.")

    /** Response was not valid chat-completions JSON. */
    class BadResponse(detail: String) : AiException("Unexpected provider response: $detail")
}

/**
 * Chat provider abstraction (2.0). Implementations must never fabricate
 * responses: either a real model answers, or a typed failure surfaces.
 */
interface AiProvider {
    suspend fun chat(messages: List<AiMessage>): Result<String>
}

/** Default when no backend endpoint was supplied. Honest failure. */
class UnconfiguredAiProvider : AiProvider {
    override suspend fun chat(messages: List<AiMessage>): Result<String> =
        Result.failure(AiException.NotConfigured())
}

/**
 * Client for the DayGrid backend proxy over HttpURLConnection (no extra
 * dependency). It sends NO credentials: the 9Router API key lives only on
 * the backend (see backend/ and AI-PROVIDERS.md). Endpoint and model are
 * non-secret build configuration.
 */
class HttpAiProvider(
    private val backendUrl: String,
    private val model: String,
    /** Optional abuse-friction token; NOT a provider key and not a real secret. */
    private val backendToken: String = "",
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 105_000
) : AiProvider {

    private companion object {
        /** Defensive cap on the response body we are willing to parse. */
        const val MAX_RESPONSE_CHARS = 1_000_000
    }

    override suspend fun chat(messages: List<AiMessage>): Result<String> =
        withContext(Dispatchers.IO) {
            val url = URL(backendUrl.trimEnd('/') + "/v1/chat/completions")
            val payload = buildJsonObject {
                put("model", model)
                put("messages", buildJsonArray {
                    messages.forEach { message ->
                        add(buildJsonObject {
                            put("role", message.role.name.lowercase())
                            put("content", message.content)
                        })
                    }
                })
            }.toString()

            val connection = try {
                (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    // Optional shared-secret header for private deployments.
                    // Abuse friction only: anything shipped to clients is
                    // extractable. The Gemini key never leaves the server.
                    if (backendToken.isNotBlank()) {
                        setRequestProperty("X-DayGrid-Token", backendToken)
                    }
                }
            } catch (e: Exception) {
                return@withContext Result.failure(AiException.BackendUnavailable(e.message))
            }

            try {
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                if (code !in 200..299) {
                    // The backend's sanitized body may carry upstreamStatus,
                    // which lets us distinguish a provider rejection from a
                    // DayGrid backend auth failure. No provider text is read
                    // into the message.
                    val errorBody = connection.errorStream
                        ?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
                    val upstreamStatus = runCatching {
                        Json.parseToJsonElement(errorBody)
                            .jsonObject["error"]?.jsonObject
                            ?.get("upstreamStatus")?.jsonPrimitive?.intOrNull
                    }.getOrNull()
                    return@withContext Result.failure(
                        if (upstreamStatus != null) {
                            AiException.ProviderError(upstreamStatus, code)
                        } else {
                            when (code) {
                                401, 403 -> AiException.Unauthorized(code)
                                429 -> AiException.RateLimited()
                                in 500..599 -> AiException.ServerError(code)
                                else -> AiException.Http(code)
                            }
                        }
                    )
                }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8)
                    .use { reader ->
                        val buffer = CharArray(8192)
                        val out = StringBuilder()
                        var read: Int
                        while (reader.read(buffer).also { read = it } > 0) {
                            out.append(buffer, 0, read)
                            if (out.length > MAX_RESPONSE_CHARS) break
                        }
                        out.toString()
                    }
                val content = runCatching {
                    Json.parseToJsonElement(body)
                        .jsonObject["choices"]?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("message")?.jsonObject?.get("content")
                        ?.jsonPrimitive?.content
                }.getOrNull()
                if (content.isNullOrBlank()) {
                    Result.failure(AiException.BadResponse("missing choices[0].message.content"))
                } else {
                    Result.success(content)
                }
            } catch (e: SocketTimeoutException) {
                Result.failure(AiException.Timeout())
            } catch (e: UnknownHostException) {
                Result.failure(AiException.BackendUnavailable(e.message))
            } catch (e: IOException) {
                Result.failure(AiException.BackendUnavailable(e.message))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                connection.disconnect()
            }
        }
}

object AiProviderFactory {

    /** True when a backend proxy URL is configured (no key needed on device). */
    fun isConfigured(): Boolean = BuildConfig.AI_BASE_URL.isNotBlank()

    fun configuredHost(): String? {
        if (!isConfigured()) return null
        return runCatching { URL(BuildConfig.AI_BASE_URL).host }.getOrNull()
    }

    fun create(): AiProvider =
        if (isConfigured()) {
            HttpAiProvider(
                backendUrl = BuildConfig.AI_BASE_URL,
                model = BuildConfig.AI_MODEL,
                backendToken = BuildConfig.AI_BACKEND_TOKEN
            )
        } else {
            UnconfiguredAiProvider()
        }
}

/** System prompt for the assistant (kept short; context appended separately). */
const val ASSISTANT_SYSTEM_PROMPT =
    "You are DayGrid Assistant, a helpful productivity assistant inside the DayGrid app. " +
        "Help with planning days, organizing tasks, building habits, and understanding progress. " +
        "Be concise and practical unless the user asks for depth. You may use short markdown " +
        "(lists, bold, headings). Never claim you changed app data — you can only converse. " +
        "If asked to make changes, suggest the exact steps or settings the user can tap. " +
        "When device context is provided, treat it as the user's real data and never invent " +
        "tasks or habits that are not listed."

fun systemMessage(contextSummary: String?): AiMessage {
    val content = if (contextSummary.isNullOrBlank()) {
        ASSISTANT_SYSTEM_PROMPT
    } else {
        ASSISTANT_SYSTEM_PROMPT + "\n\nToday's context (from the user's device):\n" + contextSummary
    }
    return AiMessage(role = AiRole.SYSTEM, content = content)
}
