package com.daygrid.app.ui.assistant

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.R
import com.daygrid.app.ai.AiContextSummary
import com.daygrid.app.ai.AiException
import com.daygrid.app.ai.AiProvider
import com.daygrid.app.ai.AiProviderFactory
import com.daygrid.app.ai.systemMessage
import com.daygrid.app.data.AiMessage
import com.daygrid.app.data.AiRepository
import com.daygrid.app.data.AiRole
import com.daygrid.app.data.HabitRepository
import com.daygrid.app.data.SettingsRepository
import com.daygrid.app.data.TaskRepository
import com.daygrid.app.network.ConnectivityMonitor
import com.daygrid.app.util.DateUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * DayGrid Assistant (2.0): conversational AI through the DayGrid backend
 * proxy (no credentials on device; see AI-PROVIDERS.md).
 *
 * Honesty rules enforced here:
 * - Nothing is sent anywhere while offline; the user message stays in
 *   local history and Retry re-attempts the same request (no duplicates).
 * - No backend configured -> typed NotConfigured error, never fake text.
 * - Today's context is included only when the user opted in (Settings).
 * - The assistant can only converse: it never writes to tasks/habits.
 * - The unsent draft survives process death (SavedStateHandle).
 */
class AssistantViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val appContext: Context,
    private val aiRepo: AiRepository,
    private val habitRepo: HabitRepository,
    private val taskRepo: TaskRepository,
    private val settingsRepo: SettingsRepository,
    private val provider: AiProvider = AiProviderFactory.create()
) : ViewModel() {

    val messages: StateFlow<List<AiMessage>> = aiRepo.getMessages()
        .map { list -> list.filter { it.role != AiRole.SYSTEM } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val draft: StateFlow<String> = savedStateHandle.getStateFlow(KEY_DRAFT, "")

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** False for a user-cancelled request (Retry would be misleading there). */
    private val _canRetry = MutableStateFlow(false)
    val canRetry: StateFlow<Boolean> = _canRetry

    val isOnline: StateFlow<Boolean> = ConnectivityMonitor.isOnline
    val isConfigured: Boolean = AiProviderFactory.isConfigured()

    private var sendJob: Job? = null

    /** At-most-once guard: stale/cancelled completions are dropped. */
    private val requestGate = RequestGate()

    fun onDraftChange(value: String) {
        savedStateHandle[KEY_DRAFT] = value.take(MAX_INPUT_CHARS)
    }

    fun send() {
        val text = draft.value.trim()
        if (text.isBlank() || _isSending.value) return
        savedStateHandle[KEY_DRAFT] = ""
        val requestId = requestGate.begin()
        sendJob = viewModelScope.launch {
            aiRepo.append(AiRole.USER, text)
            requestAssistantReply(requestId)
        }
    }

    /** Re-attempts the last request without re-inserting the user message. */
    fun retry() {
        if (_isSending.value) return
        // Never leave an older request in flight alongside the new one.
        sendJob?.cancel()
        val requestId = requestGate.begin()
        sendJob = viewModelScope.launch { requestAssistantReply(requestId) }
    }

    fun cancelSending() {
        requestGate.cancel()
        sendJob?.cancel()
        sendJob = null
        _isSending.value = false
        // A cancelled request is not a failure: no Retry action.
        _canRetry.value = false
        _error.value = appContext.getString(R.string.assistant_cancelled)
    }

    /** Starts a fresh conversation (UI confirms first). */
    fun startNewConversation() {
        cancelSending()
        viewModelScope.launch {
            aiRepo.clearHistory()
            _error.value = null
        }
    }

    fun clearHistory() = startNewConversation()

    private suspend fun requestAssistantReply(requestId: Long) {
        _error.value = null
        _canRetry.value = false
        if (!ConnectivityMonitor.isOnline.value) {
            if (requestGate.isCurrent(requestId)) {
                _error.value = appContext.getString(R.string.assistant_offline)
                _canRetry.value = true
            }
            return
        }
        _isSending.value = true
        try {
            val history = aiRepo.getMessages().first().filter { it.role != AiRole.SYSTEM }
            val contextSummary = if (settingsRepo.aiContextEnabled.first()) {
                buildContextSummary()
            } else {
                null
            }
            val requestMessages = buildRequestMessages(history, contextSummary)
            val result = provider.chat(requestMessages)
            // Drop stale/cancelled completions: an older request must never
            // overwrite a newer one or persist a duplicate reply.
            if (!requestGate.isCurrent(requestId) || !currentCoroutineContext().isActive) return
            result.fold(
                onSuccess = { reply -> aiRepo.append(AiRole.ASSISTANT, reply) },
                onFailure = { throwable ->
                    _error.value = throwable.toUserMessage()
                    _canRetry.value = true
                }
            )
        } finally {
            if (requestGate.isCurrent(requestId)) _isSending.value = false
        }
    }

    private fun Throwable.toUserMessage(): String = when (this) {
        is AiException.NotConfigured -> appContext.getString(R.string.assistant_not_configured)
        is AiException.Offline -> appContext.getString(R.string.assistant_offline)
        is AiException.BackendUnavailable ->
            appContext.getString(R.string.assistant_error_backend_unavailable)
        is AiException.Unauthorized ->
            appContext.getString(R.string.assistant_error_unauthorized)
        is AiException.RateLimited ->
            appContext.getString(R.string.assistant_error_rate_limited)
        is AiException.ServerError -> when (code) {
            503 -> appContext.getString(R.string.assistant_error_provider_busy)
            502 -> appContext.getString(R.string.assistant_error_bad_gateway)
            else -> appContext.getString(R.string.assistant_error_server, code)
        }
        is AiException.Http ->
            appContext.getString(R.string.assistant_error_http, code)
        is AiException.ProviderError -> when (upstreamStatus) {
            401, 403 -> appContext.getString(R.string.assistant_error_provider_auth)
            429 -> appContext.getString(R.string.assistant_error_rate_limited)
            503 -> appContext.getString(R.string.assistant_error_provider_busy)
            502, 504 -> appContext.getString(R.string.assistant_error_bad_gateway)
            in 500..599 -> appContext.getString(R.string.assistant_error_server, httpStatus)
            else -> appContext.getString(R.string.assistant_error_http, httpStatus)
        }
        is AiException.Timeout -> appContext.getString(R.string.assistant_error_timeout)
        is AiException.BadResponse -> appContext.getString(R.string.assistant_error_generic)
        else -> appContext.getString(R.string.assistant_error_generic)
    }

    private suspend fun buildContextSummary(): String {
        val today = DateUtils.getStartOfDay(System.currentTimeMillis())
        val todayTasks = taskRepo.getTasksDueOnDate(today).first()
        val overdue = taskRepo.getOverdueTasks(today).first()
        val habits = habitRepo.getHabitsScheduledForDate(today).first()
        val completedIds = habitRepo.getCompletionsForDate(today).first()
            .map { it.habitId }.toSet()
        return AiContextSummary.build(
            todayTasks = todayTasks,
            overdueTasks = overdue,
            todayHabits = habits.map { it to (it.id in completedIds) }
        )
    }

    companion object {
        const val KEY_DRAFT = "ai_draft"
        const val MAX_INPUT_CHARS = 2_000

        /**
         * Context sent per request: only the newest messages (latency scales
         * with prompt size on thinking models). This NEVER deletes anything:
         * the full conversation stays in Room and the UI.
         */
        const val MAX_HISTORY_MESSAGES = 8
    }
}

/**
 * Builds the API request: system prompt first (unchanged), then the newest
 * [maxHistory] non-system messages in their original order.
 *
 * Gemini's OpenAI-compatible layer rejects requests that END with a model
 * turn ("Requests ending with a model turn are not supported", HTTP 400 -
 * verified against the live provider), so the request is trimmed to the
 * newest user message. Trailing assistant turns are never deleted from
 * Room or the UI; they are simply not part of the continuation request.
 * Leading assistant turns and consecutive same-role turns are accepted by
 * the provider and are preserved. Pure and unit-tested.
 */
internal fun buildRequestMessages(
    history: List<AiMessage>,
    contextSummary: String?,
    maxHistory: Int = AssistantViewModel.MAX_HISTORY_MESSAGES
): List<AiMessage> {
    val window = history.filter { it.role != AiRole.SYSTEM }.takeLast(maxHistory)
    val lastUserIndex = window.indexOfLast { it.role == AiRole.USER }
    // No user turn at all: send the window unchanged (no valid trim exists).
    val normalized = if (lastUserIndex >= 0) window.subList(0, lastUserIndex + 1) else window
    return listOf(systemMessage(contextSummary)) + normalized
}
