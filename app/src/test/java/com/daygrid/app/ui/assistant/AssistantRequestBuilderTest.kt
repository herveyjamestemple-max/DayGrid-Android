package com.daygrid.app.ui.assistant

import com.daygrid.app.ai.ASSISTANT_SYSTEM_PROMPT
import com.daygrid.app.data.AiMessage
import com.daygrid.app.data.AiRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Context-window + request-normalization tests.
 *
 * Regression basis: Gemini's OpenAI-compatible endpoint rejects requests that
 * end with a model turn ("Requests ending with a model turn are not
 * supported.", HTTP 400), while it accepts leading-assistant and consecutive
 * same-role turns (verified against the live provider).
 */
class AssistantRequestBuilderTest {

    private fun message(index: Int, role: AiRole, content: String = "m$index") =
        AiMessage(id = index.toLong(), role = role, content = content, createdAt = index.toLong())

    private val user = AiRole.USER
    private val assistant = AiRole.ASSISTANT

    private fun contents(messages: List<AiMessage>) = messages.drop(1).map { it.content }

    @Test
    fun emptyConversation_keepsOnlyTheSystemPrompt() {
        val out = buildRequestMessages(emptyList(), null)
        assertEquals(1, out.size)
        assertEquals(AiRole.SYSTEM, out[0].role)
        assertTrue(out[0].content.startsWith(ASSISTANT_SYSTEM_PROMPT))
    }

    @Test
    fun singleUserMessage_isKept() {
        val out = buildRequestMessages(listOf(message(0, user)), null)
        assertEquals(listOf("m0"), contents(out))
        assertEquals(user, out.last().role)
    }

    /** The confirmed 400 case: history ends with the assistant's reply. */
    @Test
    fun userThenAssistant_isTrimmedToTheUserTurn() {
        val history = listOf(message(0, user), message(1, assistant))
        val out = buildRequestMessages(history, null)
        assertEquals(listOf("m0"), contents(out))
        assertEquals(user, out.last().role)
        // The assistant reply stays in the stored conversation.
        assertEquals(2, history.size)
    }

    @Test
    fun userAssistantUser_isUnchanged() {
        val history = listOf(message(0, user), message(1, assistant), message(2, user))
        val out = buildRequestMessages(history, null)
        assertEquals(listOf("m0", "m1", "m2"), contents(out))
        assertEquals(user, out.last().role)
    }

    @Test
    fun assistantEndingHistory_endsWithTheNewestUserMessage() {
        val history = listOf(
            message(0, user), message(1, assistant), message(2, user), message(3, assistant)
        )
        val out = buildRequestMessages(history, null)
        assertEquals(listOf("m0", "m1", "m2"), contents(out))
        assertEquals(user, out.last().role)
    }

    @Test
    fun userEndingHistory_isUnchanged() {
        val history = listOf(message(0, user), message(1, assistant), message(2, user))
        assertEquals(listOf("m0", "m1", "m2"), contents(buildRequestMessages(history, null)))
    }

    @Test
    fun consecutiveUserMessages_arePreserved() {
        val history = listOf(message(0, user), message(1, user), message(2, user))
        assertEquals(listOf("m0", "m1", "m2"), contents(buildRequestMessages(history, null)))
    }

    @Test
    fun consecutiveAssistantMessages_inTheMiddle_arePreserved() {
        val history = listOf(
            message(0, user), message(1, assistant), message(2, assistant), message(3, user)
        )
        assertEquals(listOf("m0", "m1", "m2", "m3"), contents(buildRequestMessages(history, null)))
    }

    @Test
    fun interruptedOrCancelledRequest_endingWithUser_isUnchanged() {
        // A cancelled/failed turn only ever stored the user message.
        val history = listOf(message(0, user), message(1, assistant), message(2, user))
        val out = buildRequestMessages(history, null)
        assertEquals(listOf("m0", "m1", "m2"), contents(out))
    }

    @Test
    fun retriedRequest_doesNotDuplicateTheUserMessage() {
        // Retry reuses the stored history; the user message exists once.
        val history = listOf(message(0, user), message(1, assistant), message(2, user))
        val first = buildRequestMessages(history, null)
        val second = buildRequestMessages(history, null)
        assertEquals(first.map { it.content }, second.map { it.content })
        assertEquals(1, second.count { it.content == "m2" })
    }

    @Test
    fun contextSummary_isAppendedToTheSystemPrompt() {
        val out = buildRequestMessages(listOf(message(0, user)), "Today's tasks: [ ] write report")
        assertTrue(out.first().content.startsWith(ASSISTANT_SYSTEM_PROMPT))
        assertTrue(out.first().content.contains("Today's tasks: [ ] write report"))
        assertEquals(1, out.count { it.role == AiRole.SYSTEM })
    }

    @Test
    fun moreThanEightStored_sendsOnlyTheNewestEight() {
        val history = (0 until 21).map { message(it, if (it % 2 == 0) user else assistant) }
        val out = buildRequestMessages(history, null)
        assertEquals((13 until 21).map { "m$it" }, contents(out))
        assertEquals(user, out.last().role) // index 20 is a user turn
    }

    @Test
    fun eightMessageWindowEndingWithAssistant_isTrimmedAfterCapping() {
        // 10 stored, window = indices 2..9 (index 9 is an assistant turn).
        val history = (0 until 10).map { message(it, if (it % 2 == 0) user else assistant) }
        val out = buildRequestMessages(history, null)
        assertEquals((2 until 9).map { "m$it" }, contents(out))
        assertEquals(user, out.last().role)
        assertEquals("m8", out.last().content)
    }

    @Test
    fun onlyAssistantHistory_doesNotCrash_andKeepsTheWindow() {
        val history = listOf(message(0, assistant), message(1, assistant))
        val out = buildRequestMessages(history, null)
        assertEquals(listOf("m0", "m1"), contents(out))
    }

    @Test
    fun orderingIsPreserved() {
        val history = listOf(
            message(0, user), message(1, assistant), message(2, user), message(3, assistant),
            message(4, user)
        )
        assertEquals(listOf("m0", "m1", "m2", "m3", "m4"), contents(buildRequestMessages(history, null)))
    }

    @Test
    fun inputHistory_isNotMutated() {
        val history = (0 until 20).map { message(it, if (it % 2 == 0) user else assistant) }
        val before = history.map { it.content }
        buildRequestMessages(history, null)
        assertEquals(before, history.map { it.content })
        assertEquals(20, history.size)
    }
}
