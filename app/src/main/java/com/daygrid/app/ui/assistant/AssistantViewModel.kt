package com.daygrid.app.ui.assistant

import android.content.Context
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
 * DayGrid Assistant (2.0): conversational AI over an OpenAI-compatible
 * endpoint configured by the account holder (see AI-PROVIDERS.md).
 *
 * Honesty rules enforced here:
 * - Nothing is sent anywhere while offline; the user message stays in
 *   local history and Retry re-attempts the same request (no duplicates).
 * - No provider configured -> typed NotConfigured error, never fake text.
 * - Today's context is included only when the user opted in (Settings).
 * - The assistant can only converse: it never writes to tasks/habits.
 */
class AssistantViewModel(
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

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    val isOnline: StateFlow<Boolean> = ConnectivityMonitor.isOnline
    val isConfigured: Boolean = AiProviderFactory.isConfigured()

    private var sendJob: Job? = null

    fun onDraftChange(value: String) {
        _draft.value = value
    }

    fun send() {
        val text = _draft.value.trim()
        if (text.isBlank() || _isSending.value) return
        _draft.value = ""
        sendJob = viewModelScope.launch {
            aiRepo.append(AiRole.USER, text)
            requestAssistantReply()
        }
    }

    fun retry() {
        if (_isSending.value) return
        sendJob = viewModelScope.launch { requestAssistantReply() }
    }

    fun cancelSending() {
        sendJob?.cancel()
        sendJob = null
        _isSending.value = false
    }

    fun clearHistory() {
        cancelSending()
        viewModelScope.launch {
            aiRepo.clearHistory()
            _error.value = null
        }
    }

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
            val requestMessages = listOf(systemMessage(contextSummary)) + history.takeLast(20)
            provider.chat(requestMessages).fold(
                onSuccess = { reply ->
                    aiRepo.append(AiRole.ASSISTANT, reply)
                },
                onFailure = { throwable ->
                    _error.value = when (throwable) {
                        is AiException.NotConfigured ->
                            appContext.getString(R.string.assistant_not_configured)
                        is AiException.Offline ->
                            appContext.getString(R.string.assistant_offline)
                        is AiException.Http ->
                            appContext.getString(R.string.assistant_error_http, throwable.code)
                        else ->
                            appContext.getString(R.string.assistant_error_generic)
                    }
                }
            )
        } finally {
            _isSending.value = false
        }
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
}
