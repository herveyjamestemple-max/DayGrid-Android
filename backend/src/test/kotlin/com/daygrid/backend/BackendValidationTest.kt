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
}
