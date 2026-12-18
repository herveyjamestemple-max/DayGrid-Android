package com.daygrid.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Security-control tests for the DayGrid backend proxy (no network). */
class BackendValidationTest {

    private val validBody = """
        {"model":"gpt-4o-mini","messages":[
          {"role":"system","content":"be helpful"},
          {"role":"user","content":"hello"}
        ]}
    """.trimIndent()

    @Test
    fun validRequest_passes() {
        assertNull(validateChatRequest(validBody, emptySet()))
    }

    @Test
    fun invalidJson_rejected() {
        assertNotNull(validateChatRequest("not json", emptySet()))
    }

    @Test
    fun missingMessages_rejected() {
        assertNotNull(validateChatRequest("""{"model":"m"}""", emptySet()))
    }

    @Test
    fun emptyMessages_rejected() {
        assertNotNull(validateChatRequest("""{"messages":[]}""", emptySet()))
    }

    @Test
    fun invalidRole_rejected() {
        val body = """{"messages":[{"role":"hacker","content":"x"}]}"""
        assertNotNull(validateChatRequest(body, emptySet()))
    }

    @Test
    fun missingContent_rejected() {
        val body = """{"messages":[{"role":"user"}]}"""
        assertNotNull(validateChatRequest(body, emptySet()))
    }

    @Test
    fun modelNotInAllowlist_rejected() {
        assertNotNull(validateChatRequest(validBody, setOf("allowed-model")))
        assertNull(validateChatRequest(validBody, setOf("gpt-4o-mini")))
    }

    @Test
    fun rateLimiter_blocksAfterLimit_andResetsByClient() {
        val limiter = RateLimiter(limitPerMinute = 2)
        assertTrue(limiter.allow("client-a"))
        assertTrue(limiter.allow("client-a"))
        assertTrue(!limiter.allow("client-a"))
        // Separate clients have separate windows.
        assertTrue(limiter.allow("client-b"))
    }

    @Test
    fun jsonString_escapesControlCharacters() {
        assertEquals("\"a\\\"b\\\\c\\nd\"", jsonString("a\"b\\c\nd"))
    }

    @Test
    fun modelOverride_replacesModelAndKeepsMessages() {
        val out = applyModelOverride(validBody, "gemini-3.8-flash")
        assertTrue(out.contains("\"model\":\"gemini-3.8-flash\""))
        assertTrue(out.contains("hello"))
        assertTrue(!out.contains("gpt-4o-mini"))
    }

    @Test
    fun modelOverride_absent_leavesBodyUntouched() {
        assertEquals(validBody, applyModelOverride(validBody, null))
        assertEquals(validBody, applyModelOverride(validBody, " "))
    }

    @Test
    fun backendToken_isTrimmedOfSurroundingWhitespace() {
        assertEquals("abc123", normalizedBackendToken("  abc123\n"))
        assertEquals("abc123", normalizedBackendToken("\tabc123 "))
        // Interior characters are preserved exactly.
        assertEquals("a-b_c.1", normalizedBackendToken(" a-b_c.1 "))
        // Missing or all-whitespace values mean "no auth", as before.
        assertEquals("", normalizedBackendToken(null))
        assertEquals("", normalizedBackendToken("   \n"))
    }

    @Test
    fun apiKey_isTrimmedBeforeAuthorizationHeader() {
        // Leading/trailing whitespace never reaches the upstream header.
        assertEquals(
            "Bearer AQ.TEST_fake_gemini_key",
            "Bearer " + normalizedApiKey("  AQ.TEST_fake_gemini_key\n")
        )
        assertEquals(
            "Bearer AQ.TEST_fake_gemini_key",
            "Bearer " + normalizedApiKey("\tAQ.TEST_fake_gemini_key ")
        )
        // Interior characters are preserved exactly.
        assertEquals("a-b_c.1", normalizedApiKey(" a-b_c.1 "))
        // Missing or all-whitespace values remain empty (no bogus Bearer header).
        assertEquals("", normalizedApiKey(null))
        assertEquals("", normalizedApiKey("  \n\t"))
    }

    // --- Error sanitization -------------------------------------------------

    private val geminiKey = "AQ.TEST_fake_gemini_key"
    private val googleKey = "AIzaTEST_fake_google_key"
    private val openAiKey = "sk-TEST_fake_openai_key"

    @Test
    fun redactSecrets_removesGeminiKeyFragment() {
        val raw = "Incorrect API key provided: $geminiKey. " +
            "You can find your API key at https://platform.openai.com/account/api-keys."
        val safe = redactSecrets(raw)
        assertTrue(!safe.contains("AQ.TEST"))
        assertTrue(!safe.contains(geminiKey.take(12)))
        assertTrue(safe.contains("[REDACTED]"))
    }

    @Test
    fun redactSecrets_removesGoogleAndOpenAiKeys() {
        val safe = redactSecrets("bad key $googleKey and $openAiKey")
        assertTrue(!safe.contains(googleKey))
        assertTrue(!safe.contains(openAiKey))
        assertTrue(!safe.contains("AIza"))
        assertTrue(!safe.contains("sk-"))
    }

    @Test
    fun redactSecrets_removesBearerAndKeyValueForms() {
        val safe = redactSecrets("Authorization: Bearer abc.def-123456 api_key=supersecret123")
        assertTrue(!safe.contains("abc.def-123456"))
        assertTrue(!safe.contains("supersecret123"))
    }

    @Test
    fun redactSecrets_keepsHarmlessText() {
        val text = "Rate limit exceeded, retry after 60 seconds (status 429)."
        assertEquals(text, redactSecrets(text))
    }

    @Test
    fun upstreamErrorForClient_neverContainsProviderTextOrKeyFragments() {
        // The client-facing body is independent of whatever the provider sent.
        val clientBody = upstreamErrorForClient(401)
        for (fragment in listOf("AQ.", "AIza", "sk-", "Bearer", geminiKey.take(8))) {
            assertTrue(!clientBody.contains(fragment))
        }
        assertTrue(clientBody.contains("\"upstreamStatus\":401"))
        assertTrue(clientBody.contains("The AI provider rejected the request"))
    }
}
