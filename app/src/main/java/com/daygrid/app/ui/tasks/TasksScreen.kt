package com.daygrid.app.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
fun TasksTabContent(
    items: List<TaskListItem>,
    completedItems: List<TaskListItem>,
    onToggle: (Task, Boolean) -> Unit,
    onClickTask: (Task) -> Unit,
    onAddFirst: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCompleted by remember { mutableStateOf(false) }
    val todayStart = DateUtils.getStartOfDay(System.currentTimeMillis())

    val overdue = items.filter {
        !it.task.isCompleted && it.task.dueDate != null && it.task.dueDate!! < todayStart
    }
    val dueToday = items.filter {
        !it.task.isCompleted && it.task.dueDate != null &&
            DateUtils.getStartOfDay(it.task.dueDate!!) == todayStart
    }
    val upcoming = items.filter {
        !it.task.isCompleted && it.task.dueDate != null &&
            DateUtils.getStartOfDay(it.task.dueDate!!) > todayStart
    }
    val noDate = items.filter { !it.task.isCompleted && it.task.dueDate == null }

    // Resolved here (composable context) — section() runs inside the
    // LazyColumn DSL where @Composable calls are not allowed.
    val overdueTitle = stringResource(R.string.overdue)
    val todayTitle = stringResource(R.string.today)
    val upcomingTitle = stringResource(R.string.upcoming)
    val noDateTitle = stringResource(R.string.no_date)

    if (items.isEmpty() && completedItems.isEmpty()) {
        EmptyState(
            icon = R.drawable.ic_task,
            title = stringResource(R.string.empty_tasks),
            subtitle = stringResource(R.string.empty_tasks_subtitle),
            actionText = stringResource(R.string.add_task),
            onActionClick = onAddFirst,
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier,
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
                    onClick = { onClickTask(item.task) }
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
                        onClick = { onClickTask(item.task) }
                    )
                }
            }
        }

        item(key = "bottom-spacer") { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
