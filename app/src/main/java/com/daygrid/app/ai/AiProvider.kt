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
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

/** Typed AI failures the UI maps to honest, user-actionable states. */
sealed class AiException(message: String) : Exception(message) {
    /** No provider configured in this build (no key/base URL supplied). */
    class NotConfigured : AiException("AI provider is not configured in this build.")
    class Offline : AiException("You are offline. Live AI needs a connection.")
    class Http(val code: Int) : AiException("Provider returned HTTP $code.")
    class BadResponse(detail: String) : AiException("Unexpected provider response: $detail")
}

/**
 * Chat provider abstraction (2.0). Implementations must never fabricate
 * responses: either a real model answers, or a typed failure surfaces.
 */
interface AiProvider {
    suspend fun chat(messages: List<AiMessage>): Result<String>
}

/** Default when no endpoint/key was supplied at build time. Honest failure. */
class UnconfiguredAiProvider : AiProvider {
    override suspend fun chat(messages: List<AiMessage>): Result<String> =
        Result.failure(AiException.NotConfigured())
}

/**
 * OpenAI-compatible chat-completions client over HttpURLConnection
 * (no extra dependency). Endpoint/key/model come from BuildConfig fields
 * populated from DAYGRID_AI_* environment variables at build time —
 * credentials are never committed to the repository. A production Play
 * build should proxy through an account-holder backend instead; this
 * direct mode exists for owner-configured testing/personal builds.
 */
class HttpAiProvider(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String
) : AiProvider {

    override suspend fun chat(messages: List<AiMessage>): Result<String> =
        withContext(Dispatchers.IO) {
            val url = URL(baseUrl.trimEnd('/') + "/chat/completions")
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

            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
            try {
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(AiException.Http(code))
                }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).readText()
                val content = Json.parseToJsonElement(body)
                    .jsonObject["choices"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("message")?.jsonObject?.get("content")
                    ?.jsonPrimitive?.content
                if (content.isNullOrBlank()) {
                    Result.failure(AiException.BadResponse("missing choices[0].message.content"))
                } else {
                    Result.success(content)
                }
            } catch (e: AiException) {
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                connection.disconnect()
            }
        }
}

object AiProviderFactory {

    fun isConfigured(): Boolean = BuildConfig.AI_API_KEY.isNotBlank()

    fun configuredHost(): String? {
        if (!isConfigured()) return null
        return runCatching { URL(BuildConfig.AI_BASE_URL).host }.getOrNull()
    }

    fun create(): AiProvider =
        if (isConfigured()) {
            HttpAiProvider(
                baseUrl = BuildConfig.AI_BASE_URL,
                apiKey = BuildConfig.AI_API_KEY,
                model = BuildConfig.AI_MODEL
            )
        } else {
            UnconfiguredAiProvider()
        }
}

/** System prompt for the assistant (kept short; context appended separately). */
const val ASSISTANT_SYSTEM_PROMPT =
    "You are DayGrid Assistant, a helpful productivity assistant inside the DayGrid app. " +
        "Help with planning days, organizing tasks, building habits, and understanding progress. " +
        "Be concise and practical. Never claim you changed app data — you can only converse. " +
        "If asked to make changes, suggest the exact steps or settings the user can tap."

fun systemMessage(contextSummary: String?): AiMessage {
    val content = if (contextSummary.isNullOrBlank()) {
        ASSISTANT_SYSTEM_PROMPT
    } else {
        ASSISTANT_SYSTEM_PROMPT + "\n\nToday's context (from the user's device):\n" + contextSummary
    }
    return AiMessage(role = AiRole.SYSTEM, content = content)
}
