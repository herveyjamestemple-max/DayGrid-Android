package com.daygrid.app.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.daygrid.app.R
import com.daygrid.app.data.Task
import com.daygrid.app.ui.components.EmptyState
import com.daygrid.app.ui.components.SectionHeader
import com.daygrid.app.ui.components.TaskCard
import com.daygrid.app.util.DateUtils

@Composable
private fun recurrenceLabel(task: Task): String? {
    val base = when (task.recurrenceType) {
        Task.RecurrenceType.NONE -> return null
        Task.RecurrenceType.DAILY -> stringResource(R.string.recurrence_daily)
        Task.RecurrenceType.WEEKLY -> stringResource(R.string.recurrence_weekly)
        Task.RecurrenceType.MONTHLY -> stringResource(R.string.recurrence_monthly)
    }
    return if (task.recurrenceInterval > 1) "$base ×${task.recurrenceInterval}" else base
}

@Composable
fun TasksTabContent(
    items: List<TaskListItem>,
    completedItems: List<TaskListItem>,
    query: String,
    onQueryChange: (String) -> Unit,
    sortMode: TaskSortMode,
    onSortModeChange: (TaskSortMode) -> Unit,
    onToggle: (Task, Boolean) -> Unit,
    onClickTask: (Task) -> Unit,
    onAddFirst: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false
) {
    var showCompleted by remember { mutableStateOf(false) }
    val todayStart = DateUtils.getStartOfDay(System.currentTimeMillis())

    val overdue = items.filter {
        !it.task.isCompleted && it.task.dueDate != null && it.task.dueDate < todayStart
    }
    val dueToday = items.filter {
        !it.task.isCompleted && it.task.dueDate != null &&
            DateUtils.getStartOfDay(it.task.dueDate) == todayStart
    }
    val upcoming = items.filter {
        !it.task.isCompleted && it.task.dueDate != null &&
            DateUtils.getStartOfDay(it.task.dueDate) > todayStart
    }
    val noDate = items.filter { !it.task.isCompleted && it.task.dueDate == null }

    // Resolved here (composable context) — section() runs inside the
    // LazyColumn DSL where @Composable calls are not allowed.
    val overdueTitle = stringResource(R.string.overdue)
    val todayTitle = stringResource(R.string.today)
    val upcomingTitle = stringResource(R.string.upcoming)
    val noDateTitle = stringResource(R.string.no_date)

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.task_search_hint)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = sortMode == TaskSortMode.DUE_DATE,
                onClick = { onSortModeChange(TaskSortMode.DUE_DATE) },
                label = { Text(stringResource(R.string.sort_due_date)) }
            )
            FilterChip(
                selected = sortMode == TaskSortMode.PRIORITY,
                onClick = { onSortModeChange(TaskSortMode.PRIORITY) },
                label = { Text(stringResource(R.string.sort_priority)) }
            )
            FilterChip(
                selected = sortMode == TaskSortMode.NEWEST,
                onClick = { onSortModeChange(TaskSortMode.NEWEST) },
                label = { Text(stringResource(R.string.sort_newest)) }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (isLoading) {
            com.daygrid.app.ui.components.ListSkeleton(
                count = 4,
                modifier = Modifier.weight(1f)
            )
        } else if (items.isEmpty() && completedItems.isEmpty()) {
            EmptyState(
                icon = R.drawable.ic_task,
                title = stringResource(
                    if (query.isBlank()) R.string.empty_tasks else R.string.search_no_results
                ),
                subtitle = stringResource(R.string.empty_tasks_subtitle),
                actionText = if (query.isBlank()) stringResource(R.string.add_task) else null,
                onActionClick = onAddFirst,
                modifier = Modifier.weight(1f)
            )
        } else {

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            fun section(title: String, list: List<TaskListItem>) {
                if (list.isEmpty()) return
                item(key = "header-$title") {
                    SectionHeader(title = title)
                }
                items(list, key = { "task-${it.task.id}" }) { item ->
                    TaskCard(
                        task = item.task,
                        onToggle = { onToggle(item.task, !item.task.isCompleted) },
                        onClick = { onClickTask(item.task) },
                        subtaskProgress = if (item.subtaskTotal > 0) {
                            item.subtaskDone to item.subtaskTotal
                        } else null,
                        recurrenceLabel = recurrenceLabel(item.task)
                    )
                }
            }

            section(overdueTitle, overdue)
            section(todayTitle, dueToday)
            section(upcomingTitle, upcoming)
            section(noDateTitle, noDate)

            if (completedItems.isNotEmpty()) {
                item(key = "completed-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${stringResource(R.string.completed_section)} (${completedItems.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(onClick = { showCompleted = !showCompleted }) {
                            Icon(
                                imageVector = if (showCompleted) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = stringResource(R.string.completed_section)
                            )
                        }
                    }
                }
                if (showCompleted) {
                    items(completedItems, key = { "done-${it.task.id}" }) { item ->
                        TaskCard(
                            task = item.task,
                            onToggle = { onToggle(item.task, !item.task.isCompleted) },
                            onClick = { onClickTask(item.task) },
                            subtaskProgress = if (item.subtaskTotal > 0) {
                                item.subtaskDone to item.subtaskTotal
                            } else null,
                            recurrenceLabel = recurrenceLabel(item.task)
                        )
                    }
                }
            }

            item(key = "bottom-spacer") { Spacer(modifier = Modifier.height(72.dp)) }
        }
        }
    }
}
