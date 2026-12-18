package com.daygrid.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daygrid.app.R
import com.daygrid.app.data.Habit
import com.daygrid.app.data.Task
import com.daygrid.app.ui.components.HabitFormDialog
import com.daygrid.app.ui.components.SectionHeader
import com.daygrid.app.ui.components.TaskCard
import com.daygrid.app.ui.components.TaskFormDialog
import com.daygrid.app.util.DateUtils
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    modifier: Modifier = Modifier
) {
    val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()
    val cells by viewModel.cells.collectAsStateWithLifecycle()
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val monthStart by viewModel.displayedMonth.collectAsStateWithLifecycle()
    val weekStartSetting by viewModel.weekStart.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val todayStart = DateUtils.getStartOfDay(System.currentTimeMillis())

    var editingTask by remember { mutableStateOf<Task?>(null) }
    var showTaskForm by remember { mutableStateOf(false) }
    var editingSubtasks by remember {
        mutableStateOf<List<com.daygrid.app.data.Subtask>>(emptyList())
    }
    androidx.compose.runtime.LaunchedEffect(editingTask?.id) {
        editingTask?.let { editingSubtasks = viewModel.getSubtasksOnce(it.id) }
    }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var showHabitForm by remember { mutableStateOf(false) }

    // Weekday header order follows the persisted week-start setting.
    val firstDay = if (weekStartSetting == 0) Calendar.SUNDAY else Calendar.MONDAY
    val weekdayLabels = (0 until 7).map { offset ->
        val dow = ((firstDay - 1 + offset) % 7) + 1 // Calendar: 1=Sunday..7=Saturday
        DateUtils.getShortDayName(dow)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.calendar_title), fontWeight = FontWeight.Bold)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            if (!isLoaded) {
                com.daygrid.app.ui.components.SkeletonBox(
                    modifier = Modifier.fillMaxWidth().height(360.dp)
                )
            } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { viewModel.previousMonth() }) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.previous_month)
                    )
                }
                Text(
                    text = "${DateUtils.getMonthName(DateUtils.getMonth(monthStart))} ${DateUtils.getYear(monthStart)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { viewModel.goToToday() }) {
                        Text(stringResource(R.string.today))
                    }
                    IconButton(onClick = { viewModel.nextMonth() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.next_month)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            // Legend (1.1.0): completion colors + task-due dot.
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                LegendItem(
                    color = MaterialTheme.colorScheme.primary,
                    label = stringResource(R.string.legend_completed)
                )
                LegendItem(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    label = stringResource(R.string.legend_scheduled)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                    Text(
                        text = stringResource(R.string.legend_task_due),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        val background: Color = when {
                            day.completions >= 3 -> MaterialTheme.colorScheme.primary
                            day.completions == 2 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            day.completions == 1 -> MaterialTheme.colorScheme.primaryContainer
                            day.scheduled > 0 -> MaterialTheme.colorScheme.surfaceVariant
                            else -> Color.Transparent
                        }
                        val contentColor = when {
                            day.completions >= 2 -> MaterialTheme.colorScheme.onPrimary
                            !day.inCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(background)
                                .then(
                                    if (day.isSelected) Modifier.border(
                                        2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)
                                    ) else if (day.isToday) Modifier.border(
                                        2.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(10.dp)
                                    ) else Modifier
                                )
                                .clickable { viewModel.select(day.date) }
                                .semantics {
                                    contentDescription = DateUtils.formatDate(day.date, 1)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day.dayOfMonth.toString(),
                                color = contentColor,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (day.isToday || day.isSelected) FontWeight.Bold
                                else FontWeight.Normal
                            )
                            if (day.dueTasks > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 3.dp)
                                        .size(5.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = DateUtils.formatDate(detail.date, 1),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            SectionHeader(title = stringResource(R.string.today_habits))
            if (detail.habits.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_habits_scheduled),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else {
                detail.habits.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .clickable { editingHabit = item.habit; showHabitForm = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.completed,
                            enabled = detail.date <= todayStart,
                            onCheckedChange = { checked ->
                                viewModel.toggleHabitOnDate(item.habit.id, detail.date, checked)
                            }
                        )
                        Text(
                            text = item.habit.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (item.completed)
                                MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            SectionHeader(title = stringResource(R.string.today_tasks))
            if (detail.tasks.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_tasks_due),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else {
                detail.tasks.forEach { task ->
                    TaskCard(
                        task = task,
                        onToggle = { viewModel.toggleTask(task, !task.isCompleted) },
                        onClick = { editingTask = task; showTaskForm = true }
                    )
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showTaskForm) {
        TaskFormDialog(
            existing = editingTask,
            categories = categories,
            existingSubtasks = editingSubtasks,
            onDismiss = { showTaskForm = false },
            onSave = { task, subtasks ->
                viewModel.saveTask(task, subtasks)
                showTaskForm = false
            }
        )
    }

    if (showHabitForm) {
        HabitFormDialog(
            existing = editingHabit,
            categories = categories,
            onDismiss = { showHabitForm = false },
            onSave = { habit ->
                viewModel.saveHabit(habit)
                showHabitForm = false
            }
        )
    }
}

@Composable
private fun LegendItem(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
