package com.daygrid.app.ui.assistant

import com.daygrid.app.ai.ASSISTANT_SYSTEM_PROMPT
import com.daygrid.app.data.AiMessage
import com.daygrid.app.data.AiRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Context-window optimization: only the newest messages go to the API. */
class AssistantRequestBuilderTest {

    private fun message(index: Int, role: AiRole) =
        AiMessage(id = index.toLong(), role = role, content = "m$index", createdAt = index.toLong())

    /** 21 alternating messages ending with a USER message (index 20). */
    private fun longHistory(count: Int): List<AiMessage> =
        (0 until count).map { i ->
            message(i, if (i % 2 == 0) AiRole.USER else AiRole.ASSISTANT)
        }

    @Test
    fun emptyHistory_keepsOnlyTheSystemPrompt() {
        val out = buildRequestMessages(emptyList(), null)
        assertEquals(1, out.size)
        assertEquals(AiRole.SYSTEM, out[0].role)
        assertTrue(out[0].content.startsWith(ASSISTANT_SYSTEM_PROMPT))
    }

    @Test
    fun oneMessage_isIncluded() {
        val history = longHistory(1)
        val out = buildRequestMessages(history, null)
        assertEquals(listOf("m0"), out.drop(1).map { it.content })
    }

    @Test
    fun exactlyEight_keepsAll() {
        val out = buildRequestMessages(longHistory(8), null)
        assertEquals((0 until 8).map { "m$it" }, out.drop(1).map { it.content })
    }

    @Test
    fun nine_keepsNewestEight_oldestExcluded() {
        val out = buildRequestMessages(longHistory(9), null)
        assertEquals((1 until 9).map { "m$it" }, out.drop(1).map { it.content })
    }

    @Test
    fun twentyOne_keepsNewestEight_inOriginalOrderAndAlwaysTheNewestUserMessage() {
        val history = longHistory(21)
        val out = buildRequestMessages(history, null)
        val contents = out.drop(1).map { it.content }
        assertEquals((13 until 21).map { "m$it" }, contents)
        // Newest user message is last and always present.
        assertEquals("m20", contents.last())
        assertEquals(AiRole.USER, out.last().role)
        // Exactly one system message, first.
        assertEquals(1, out.count { it.role == AiRole.SYSTEM })
        assertEquals(AiRole.SYSTEM, out.first().role)
    }

    @Test
    fun contextSummary_isAppendedToTheSystemPrompt() {
        val out = buildRequestMessages(longHistory(2), "Today's tasks: [ ] write report")
        assertTrue(out.first().content.startsWith(ASSISTANT_SYSTEM_PROMPT))
        assertTrue(out.first().content.contains("Today's tasks: [ ] write report"))
    }

    @Test
    fun inputHistory_isNotMutated() {
        val history = longHistory(20)
        buildRequestMessages(history, null)
        assertEquals(20, history.size)
        assertEquals("m19", history.last().content)
    }
}
