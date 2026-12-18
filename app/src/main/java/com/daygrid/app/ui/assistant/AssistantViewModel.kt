package com.daygrid.app.ui.assistant

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daygrid.app.R
import com.daygrid.app.ai.AiContextSummary
import com.daygrid.app.ai.AiException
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
    private val settingsRepo: SettingsRepository
) : ViewModel() {

    private val provider by lazy { AiProviderFactory.create() }

    val messages: StateFlow<List<AiMessage>> = aiRepo.getMessages()
        .map { list -> list.filter { it.role != AiRole.SYSTEM } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val draft: StateFlow<String> = savedStateHandle.getStateFlow(KEY_DRAFT, "")

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    val isOnline: StateFlow<Boolean> = ConnectivityMonitor.isOnline
    val isConfigured: Boolean = AiProviderFactory.isConfigured()

    private var sendJob: Job? = null

    fun onDraftChange(value: String) {
        savedStateHandle[KEY_DRAFT] = value.take(MAX_INPUT_CHARS)
    }

    fun send() {
        val text = draft.value.trim()
        if (text.isBlank() || _isSending.value) return
        savedStateHandle[KEY_DRAFT] = ""
        sendJob = viewModelScope.launch {
            aiRepo.append(AiRole.USER, text)
            requestAssistantReply()
        }
    }

    /** Re-attempts the last request without re-inserting the user message. */
    fun retry() {
        if (_isSending.value) return
        sendJob = viewModelScope.launch { requestAssistantReply() }
    }

    fun cancelSending() {
        sendJob?.cancel()
        sendJob = null
        _isSending.value = false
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

    private suspend fun requestAssistantReply() {
        _error.value = null
        if (!ConnectivityMonitor.isOnline.value) {
            _error.value = appContext.getString(R.string.assistant_offline)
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
            val requestMessages = listOf(systemMessage(contextSummary)) + history.takeLast(MAX_HISTORY_MESSAGES)
            provider.chat(requestMessages).fold(
                onSuccess = { reply -> aiRepo.append(AiRole.ASSISTANT, reply) },
                onFailure = { throwable -> _error.value = throwable.toUserMessage() }
            )
        } finally {
            _isSending.value = false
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
        is AiException.ServerError ->
            appContext.getString(R.string.assistant_error_server, code)
        is AiException.Http ->
            appContext.getString(R.string.assistant_error_http, code)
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
        const val MAX_HISTORY_MESSAGES = 20
    }
}
