package com.daygrid.app.ai

import com.daygrid.app.data.AiMessage
import com.daygrid.app.data.AiRole
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread

/**
 * Integration tests for [HttpAiProvider] against a real local HTTP server
 * (raw sockets, so it runs on the Android unit-test classpath): request
 * serialization, response parsing and the full error taxonomy.
 * No API key is involved anywhere (the client never sends one).
 */
class AiProviderTest {

    /** Minimal one-request-at-a-time HTTP server with configurable replies. */
    private class MockHttpServer : Closeable {
        private val serverSocket =
            ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))

        @Volatile var status = 200
        @Volatile var responseBody = ""
        @Volatile var delayMs = 0L
        @Volatile var lastTokenHeader: String = ""
        val receivedBodies = mutableListOf<String>()
        val port: Int get() = serverSocket.localPort

        private val worker = thread(isDaemon = true, name = "mock-http") {
            while (!serverSocket.isClosed) {
                try {
                    serverSocket.accept().use { socket ->
                        val input = socket.getInputStream()
                        val reader = input.bufferedReader(StandardCharsets.UTF_8)
                        reader.readLine() ?: return@use
                        val headers = mutableMapOf<String, String>()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            val idx = line.indexOf(':')
                            if (idx > 0) {
                                headers[line.substring(0, idx).trim().lowercase()] =
                                    line.substring(idx + 1).trim()
                            }
                        }
                        val length = headers["content-length"]?.toInt() ?: 0
                        lastTokenHeader = headers["x-daygrid-token"].orEmpty()
                        val chars = CharArray(length)
                        var read = 0
                        while (read < length) {
                            val n = reader.read(chars, read, length - read)
                            if (n < 0) break
                            read += n
                        }
                        synchronized(receivedBodies) {
                            receivedBodies += String(chars, 0, read)
                        }
                        if (delayMs > 0) Thread.sleep(delayMs)
                        val payload = responseBody.toByteArray(StandardCharsets.UTF_8)
                        val header = "HTTP/1.1 $status X\r\n" +
                            "Content-Type: application/json\r\n" +
                            "Content-Length: ${payload.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        val out = socket.getOutputStream()
                        out.write(header.toByteArray(StandardCharsets.UTF_8))
                        out.write(payload)
                        out.flush()
                    }
                } catch (_: Exception) {
                    // Socket closed on teardown.
                }
            }
        }

        override fun close() {
            serverSocket.close()
        }
    }

    private val server = MockHttpServer()

    @After
    fun tearDown() {
        server.close()
    }

    private fun provider(readTimeoutMs: Int = 5_000): HttpAiProvider =
        HttpAiProvider(
            backendUrl = "http://127.0.0.1:${server.port}",
            model = "test-model",
            connectTimeoutMs = 2_000,
            readTimeoutMs = readTimeoutMs
        )

    private fun messages() = listOf(
        AiMessage(role = AiRole.SYSTEM, content = "be helpful"),
        AiMessage(role = AiRole.USER, content = "hello")
    )

    @Test
    fun success_parsesAssistantContent_andSerializesRequest() = runBlocking {
        server.responseBody = """{"choices":[{"message":{"role":"assistant","content":"Hi there!"}}]}"""

        val result = provider().chat(messages())

        assertEquals("Hi there!", result.getOrNull())
        val sent = server.receivedBodies.single()
        assertTrue(sent.contains("\"model\":\"test-model\""))
        assertTrue(sent.contains("\"role\":\"user\""))
        assertTrue(sent.contains("\"content\":\"hello\""))
        assertTrue(sent.contains("\"role\":\"system\""))
        // The client must never send credentials to the backend.
        assertTrue(!sent.contains("Authorization", ignoreCase = true))
        assertTrue(server.lastTokenHeader.isEmpty())
    }

    @Test
    fun backendToken_whenConfigured_isSentAsHeader() = runBlocking {
        server.responseBody = """{"choices":[{"message":{"content":"ok"}}]}"""
        val provider = HttpAiProvider(
            backendUrl = "http://127.0.0.1:${server.port}",
            model = "test-model",
            backendToken = "local-friction-token",
            connectTimeoutMs = 2_000,
            readTimeoutMs = 5_000
        )
        provider.chat(messages())
        // The raw request body is captured; headers are verified via the
        // server-observed request below.
        assertTrue(server.lastTokenHeader == "local-friction-token")
    }

    @Test
    fun malformedJson_isBadResponse() = runBlocking {
        server.responseBody = "this is not json"
        assertTrue(provider().chat(messages()).exceptionOrNull() is AiException.BadResponse)
    }

    @Test
    fun missingChoices_isBadResponse() = runBlocking {
        server.responseBody = """{"id":"x"}"""
        assertTrue(provider().chat(messages()).exceptionOrNull() is AiException.BadResponse)
    }

    @Test
    fun emptyContent_isBadResponse() = runBlocking {
        server.responseBody = """{"choices":[{"message":{"content":"  "}}]}"""
        assertTrue(provider().chat(messages()).exceptionOrNull() is AiException.BadResponse)
    }

    @Test
    fun http401_isUnauthorized() = runBlocking {
        server.status = 401
        server.responseBody = """{"error":{"message":"bad token"}}"""
        assertTrue(provider().chat(messages()).exceptionOrNull() is AiException.Unauthorized)
    }

    @Test
    fun upstreamAuthError_isProviderError_notBackendUnauthorized() = runBlocking {
        server.status = 401
        server.responseBody =
            """{"error":{"message":"The AI provider rejected the request","upstreamStatus":401}}"""
        val error = provider().chat(messages()).exceptionOrNull()
        assertTrue(error is AiException.ProviderError && error.upstreamStatus == 401)
    }

    @Test
    fun upstream503_isProviderErrorWithUpstreamStatus() = runBlocking {
        server.status = 503
        server.responseBody =
            """{"error":{"message":"The AI provider rejected the request","upstreamStatus":503}}"""
        val error = provider().chat(messages()).exceptionOrNull()
        assertTrue(error is AiException.ProviderError && error.upstreamStatus == 503)
    }

    @Test
    fun http429_isRateLimited() = runBlocking {
        server.status = 429
        server.responseBody = """{"error":{"message":"slow down"}}"""
        assertTrue(provider().chat(messages()).exceptionOrNull() is AiException.RateLimited)
    }

    @Test
    fun http500_isServerError() = runBlocking {
        server.status = 500
        server.responseBody = """{"error":{"message":"boom"}}"""
        assertTrue(provider().chat(messages()).exceptionOrNull() is AiException.ServerError)
    }

    @Test
    fun http418_isGenericHttpError() = runBlocking {
        server.status = 418
        server.responseBody = """{"error":{"message":"teapot"}}"""
        val error = provider().chat(messages()).exceptionOrNull()
        assertTrue(error is AiException.Http && error.code == 418)
    }

    @Test
    fun slowServer_isTimeout() = runBlocking {
        server.delayMs = 1_500
        server.responseBody = """{"choices":[{"message":{"content":"too late"}}]}"""
        assertTrue(provider(readTimeoutMs = 300).chat(messages()).exceptionOrNull() is AiException.Timeout)
    }

    @Test
    fun connectionRefused_isBackendUnavailable() = runBlocking {
        val closedPort = server.port
        server.close()
        val result = HttpAiProvider(
            backendUrl = "http://127.0.0.1:$closedPort",
            model = "test-model",
            connectTimeoutMs = 1_000,
            readTimeoutMs = 1_000
        ).chat(messages())
        assertTrue(result.exceptionOrNull() is AiException.BackendUnavailable)
    }
}
