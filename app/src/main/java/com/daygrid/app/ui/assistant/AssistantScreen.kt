package com.daygrid.app.ui.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daygrid.app.R
import com.daygrid.app.data.AiMessage
import com.daygrid.app.data.AiRole
import com.daygrid.app.ui.components.MarkdownLite
import com.daygrid.app.ui.components.TypingIndicator

/**
 * DayGrid Assistant chat (2.0). Honest states only:
 * offline -> explains + keeps draft; unconfigured -> says so; sending ->
 * typing indicator; failure -> error + Retry (no duplicate user message).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val canRetry by viewModel.canRetry.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    var showClearConfirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Keep the newest message / typing indicator visible.
    LaunchedEffect(messages.size, isSending, error) {
        val target = when {
            isSending -> messages.size + 1
            error != null -> messages.size + 1
            messages.isNotEmpty() -> messages.size
            else -> 0
        }
        if (target > 0) listState.animateScrollToItem((target - 1).coerceAtLeast(0))
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.assistant_title), fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(
                                Icons.Filled.AddComment,
                                contentDescription = stringResource(R.string.assistant_new_chat)
                            )
                        }
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.assistant_clear_history)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            if (!isOnline) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.assistant_offline),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty() && !isSending) {
                    item(key = "empty-hint") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = stringResource(R.string.assistant_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!viewModel.isConfigured) {
                                Text(
                                    text = stringResource(R.string.assistant_not_configured),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            listOf(
                                R.string.ai_prompt_today,
                                R.string.ai_prompt_focus,
                                R.string.ai_prompt_tasks,
                                R.string.ai_prompt_summary,
                                R.string.ai_prompt_week
                            ).forEach { promptRes ->
                                val prompt = stringResource(promptRes)
                                OutlinedButton(
                                    onClick = {
                                        viewModel.onDraftChange(prompt)
                                        viewModel.send()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(prompt)
                                }
                            }
                            Text(
                                text = stringResource(R.string.ai_privacy_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(messages, key = { it.id }) { message ->
                    // Entrance animation: fade + slight rise as each message appears.
                    val visibleState = remember {
                        androidx.compose.animation.core.MutableTransitionState(false)
                            .apply { targetState = true }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visibleState = visibleState,
                        enter = androidx.compose.animation.fadeIn(
                            animationSpec = androidx.compose.animation.core.tween(
                                durationMillis = com.daygrid.app.ui.components.DayGridMotion.ELEMENT_MS
                            )
                        ) + androidx.compose.animation.slideInVertically(
                            initialOffsetY = { it / 3 },
                            animationSpec = androidx.compose.animation.core.tween(
                                durationMillis = com.daygrid.app.ui.components.DayGridMotion.ELEMENT_MS
                            )
                        )
                    ) {
                        MessageBubble(message)
                    }
                }

                if (isSending) {
                    item(key = "typing") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(
                                    topStart = 18.dp, topEnd = 18.dp,
                                    bottomStart = 4.dp, bottomEnd = 18.dp
                                )
                            ) {
                                TypingIndicator(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }

                if (!isSending && error != null) {
                    item(key = "error") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = error!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            if (canRetry) {
                                Button(onClick = { viewModel.retry() }) {
                                    Text(stringResource(R.string.assistant_retry))
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { viewModel.onDraftChange(it) },
                    placeholder = { Text(stringResource(R.string.assistant_placeholder)) },
                    modifier = Modifier.weight(1f),
                    maxLines = 5,
                    supportingText = if (draft.length > 1_800) {
                        { Text("${draft.length} / ${AssistantViewModel.MAX_INPUT_CHARS}") }
                    } else {
                        null
                    }
                )
                if (isSending) {
                    TextButton(onClick = { viewModel.cancelSending() }) {
                        Text(stringResource(R.string.assistant_cancel))
                    }
                } else {
                    IconButton(
                        onClick = { viewModel.send() },
                        enabled = draft.isNotBlank()
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.assistant_send)
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.assistant_clear_history)) },
            text = { Text(stringResource(R.string.assistant_clear_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.startNewConversation()
                        showClearConfirm = false
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.confirm_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun MessageBubble(message: AiMessage) {
    val isUser = message.role == AiRole.USER
    val context = LocalContext.current
    val timeFormat = remember(context) {
        android.text.format.DateFormat.getTimeFormat(context)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainer,
            contentColor = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = 18.dp, topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            if (isUser) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            } else {
                Text(
                    text = MarkdownLite.render(message.content),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
        Text(
            text = timeFormat.format(java.util.Date(message.createdAt)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
