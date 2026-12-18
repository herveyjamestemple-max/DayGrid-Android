package com.daygrid.app.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daygrid.app.R
import com.daygrid.app.ui.components.DayGridCard
import com.daygrid.app.ui.components.EmptyState
import com.daygrid.app.ui.components.HabitCard
import com.daygrid.app.ui.components.SectionHeader
import com.daygrid.app.ui.components.TaskCard
import com.daygrid.app.util.DateUtils

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onNavigateToHabits: () -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToCalendar: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onAddHabit: () -> Unit,
    onAddTask: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onOpenAssistant: () -> Unit = {}
) {
    val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()
    val todayHabits by viewModel.todayHabits.collectAsStateWithLifecycle(initialValue = emptyList())
    val todayTasks by viewModel.todayTasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val overdueTasks by viewModel.overdueTasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val weekCounts by viewModel.weekCounts.collectAsStateWithLifecycle(initialValue = emptyList())

    val scrollState = rememberLazyListState()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Top
    ) {
        // Top App Bar
        TopAppBar(
            modifier = Modifier.fillMaxWidth(),
            title = {
                Text(
                    text = stringResource(R.string.app_name),
                    style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                )
            },
            actions = {
                // Today's date
                Text(
                    text = DateUtils.formatDate(System.currentTimeMillis(), 2),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
                androidx.compose.material3.TextButton(onClick = onOpenGuide) {
                    Text(
                        text = stringResource(R.string.guide_title),
                        style = androidx.compose.material3.MaterialTheme.typography.labelLarge
                    )
                }
                androidx.compose.material3.TextButton(onClick = onOpenAssistant) {
                    Text(
                        text = "✦ " + stringResource(R.string.assistant_short),
                        style = androidx.compose.material3.MaterialTheme.typography.labelLarge
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                titleContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
            )
        )

        // Scrollable content
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))

        if (!isLoaded) {
            Column(modifier = Modifier.fillMaxSize()) {
                com.daygrid.app.ui.components.ListSkeleton(count = 4)
            }
        } else {
        LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Greeting header (time-of-day aware, localized).
            item {
                val now = System.currentTimeMillis()
                val hour = java.util.Calendar.getInstance().apply { timeInMillis = now }
                    .get(java.util.Calendar.HOUR_OF_DAY)
                val greetingRes = when {
                    hour < 12 -> R.string.greeting_morning
                    hour < 18 -> R.string.greeting_afternoon
                    else -> R.string.greeting_evening
                }
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = stringResource(greetingRes),
                        style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${DateUtils.getDayName(DateUtils.getDayOfWeek(now))}, " +
                            "${DateUtils.getMonthName(DateUtils.getMonth(now))} ${DateUtils.getDayOfMonth(now)}",
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Daily Summary Card — both denominators are TODAY's items, so the
            // card honestly answers "how is today going" (real stored data).
            item {
                DailySummaryCard(
                    activeHabits = todayHabits.size,
                    completedHabits = todayHabits.count { it.isCompleted },
                    activeTasks = todayTasks.size,
                    completedTasks = todayTasks.count { it.isCompleted }
                )
            }

            // Weekly overview strip (completion counts, last 7 days).
            if (weekCounts.isNotEmpty()) {
                item {
                    DayGridCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.this_week),
                                style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.padding(top = 10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                weekCounts.forEach { (day, count) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = count.toString(),
                                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(20.dp)
                                                .height((6 + minOf(count, 10) * 4).dp)
                                                .background(
                                                    androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                                    androidx.compose.foundation.shape.RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                                )
                                        )
                                        Text(
                                            text = DateUtils.getShortDayName(DateUtils.getDayOfWeek(day)),
                                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Overdue tasks need attention first.
            if (overdueTasks.isNotEmpty()) {
                item {
                    SectionHeader(title = stringResource(R.string.overdue))
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        overdueTasks.forEach { task ->
                            TaskCard(
                                task = task,
                                onToggle = { viewModel.toggleTaskCompletion(task.id, !task.isCompleted) },
                                onClick = onNavigateToTasks
                            )
                        }
                    }
                }
            }

            // Today's Habits
            item {
                SectionHeader(
                    title = stringResource(R.string.today_habits),
                    actionText = stringResource(R.string.view_all_habits),
                    onActionClick = onNavigateToHabits
                )
            }
            item {
                if (todayHabits.isEmpty()) {
                    EmptyState(
                        icon = R.drawable.ic_habit,
                        title = stringResource(R.string.no_habits_today),
                        subtitle = stringResource(R.string.empty_habits_subtitle),
                        actionText = stringResource(R.string.add_habit),
                        onActionClick = onAddHabit
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        todayHabits.forEach { habitWithCompletion ->
                            HabitCard(
                                habit = habitWithCompletion.habit,
                                isCompleted = habitWithCompletion.isCompleted,
                                onToggle = { viewModel.toggleHabitCompletion(habitWithCompletion.habit.id, !habitWithCompletion.isCompleted) },
                                onClick = { /* navigate to habit detail */ }
                            )
                        }
                    }
                }
            }

            // Today's Tasks
            item {
                SectionHeader(
                    title = stringResource(R.string.today_tasks),
                    actionText = stringResource(R.string.view_all_tasks),
                    onActionClick = onNavigateToTasks
                )
            }
            item {
                if (todayTasks.isEmpty()) {
                    EmptyState(
                        icon = R.drawable.ic_task,
                        title = stringResource(R.string.no_tasks_today),
                        subtitle = stringResource(R.string.empty_tasks_subtitle),
                        actionText = stringResource(R.string.add_task),
                        onActionClick = onAddTask
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        todayTasks.forEach { task ->
                            TaskCard(
                                task = task,
                                onToggle = { viewModel.toggleTaskCompletion(task.id, !task.isCompleted) },
                                onClick = { /* navigate to task detail */ }
                            )
                        }
                    }
                }
            }

            // Quick Actions
            item {
                SectionHeader(title = "Quick Actions")
            }
            item {
                QuickActionsRow(
                    onAddHabit = onAddHabit,
                    onAddTask = onAddTask,
                    onViewCalendar = onNavigateToCalendar,
                    onViewStatistics = onNavigateToStatistics
                )
            }
        }
        }
    }
}

@Composable
fun DailySummaryCard(
    activeHabits: Int,
    completedHabits: Int,
    activeTasks: Int,
    completedTasks: Int
) {
    val habitProgress = if (activeHabits > 0) completedHabits.toFloat() / activeHabits else 0f
    val taskProgress = if (activeTasks > 0) completedTasks.toFloat() / activeTasks else 0f

    DayGridCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.today_summary),
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${completedHabits + completedTasks} / ${activeHabits + activeTasks}",
                    style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Habits Progress
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.today_habits),
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$completedHabits / $activeHabits",
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            softWrap = false
                        )
                    }
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        progress = { habitProgress },
                        color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                        trackColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer
                    )
                }

                // Tasks Progress
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.today_tasks),
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$completedTasks / $activeTasks",
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            softWrap = false
                        )
                    }
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        progress = { taskProgress },
                        color = androidx.compose.material3.MaterialTheme.colorScheme.secondary,
                        trackColor = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionsRow(
    onAddHabit: () -> Unit,
    onAddTask: () -> Unit,
    onViewCalendar: () -> Unit,
    onViewStatistics: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        QuickActionButton(
            icon = R.drawable.ic_add_habit,
            label = stringResource(R.string.add_habit),
            onClick = onAddHabit
        )
        QuickActionButton(
            icon = R.drawable.ic_add_task,
            label = stringResource(R.string.add_task),
            onClick = onAddTask
        )
        QuickActionButton(
            icon = R.drawable.ic_calendar,
            label = stringResource(R.string.calendar_title),
            onClick = onViewCalendar
        )
        QuickActionButton(
            icon = R.drawable.ic_statistics,
            label = stringResource(R.string.statistics_title),
            onClick = onViewStatistics
        )
    }
}

@Composable
fun RowScope.QuickActionButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        modifier = modifier.weight(1f).height(80.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
            contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = androidx.compose.ui.res.painterResource(icon),
                contentDescription = null,
                tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
            Text(
                text = label,
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}