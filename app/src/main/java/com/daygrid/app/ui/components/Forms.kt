package com.daygrid.app.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.daygrid.app.R
import com.daygrid.app.data.Category
import com.daygrid.app.data.Habit
import com.daygrid.app.data.Subtask
import com.daygrid.app.data.Task
import com.daygrid.app.util.DateUtils
import java.util.Calendar

internal val HABIT_COLORS = listOf(
    "#157347", "#1E88E5", "#E53935", "#FB8C00",
    "#8E24AA", "#00897B", "#5E35B1", "#757575"
)

private fun isValidTime(value: String): Boolean =
    Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(value.trim())

@Composable
fun CategoryPicker(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = categories.firstOrNull { it.id == selectedId }?.name
        ?: stringResource(R.string.category_none)
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.habit_category),
            style = MaterialTheme.typography.labelLarge
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(selectedName)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.category_none)) },
                    onClick = { onSelect(null); expanded = false }
                )
                categories.forEach { category ->
                    DropdownMenuItem(
                        text = { Text(category.name) },
                        onClick = { onSelect(category.id); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    val invalid = value.isNotBlank() && !isValidTime(value)
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            isError = invalid,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (invalid) {
            Text(
                text = stringResource(R.string.error_invalid_time),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HabitFormDialog(
    existing: Habit?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (Habit) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var categoryId by remember {
        mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id)
    }
    var scheduleType by remember {
        mutableStateOf(existing?.scheduleType ?: Habit.ScheduleType.DAILY)
    }
    var customDays by remember {
        mutableStateOf(
            try {
                existing?.customScheduleDays?.takeIf { it.isNotBlank() }
                    ?.let { kotlinx.serialization.json.Json.decodeFromString<List<Int>>(it) }
                    ?.toSet() ?: setOf(1, 2, 3, 4, 5)
            } catch (e: Exception) {
                setOf(1, 2, 3, 4, 5)
            }
        )
    }
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: "#157347") }
    var weeklyGoal by remember { mutableStateOf(existing?.weeklyGoal ?: 0) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: false) }
    var reminderTime by remember { mutableStateOf(existing?.reminderTime ?: "09:00") }

    val timeValid = !reminderEnabled || isValidTime(reminderTime)
    val canSave = name.isNotBlank() && timeValid &&
        (scheduleType != Habit.ScheduleType.CUSTOM || customDays.isNotEmpty())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (existing == null) R.string.create_habit else R.string.edit_habit))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.habit_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.habit_description)) },
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryPicker(categories, categoryId, { categoryId = it })

                Text(
                    text = stringResource(R.string.habit_schedule),
                    style = MaterialTheme.typography.labelLarge
                )
                listOf(
                    Habit.ScheduleType.DAILY to R.string.schedule_daily,
                    Habit.ScheduleType.WEEKDAYS to R.string.schedule_weekdays,
                    Habit.ScheduleType.CUSTOM to R.string.schedule_custom
                ).forEach { (type, labelRes) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { scheduleType = type },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = scheduleType == type,
                            onClick = { scheduleType = type }
                        )
                        Text(stringResource(labelRes))
                    }
                }
                if (scheduleType == Habit.ScheduleType.CUSTOM) {
                    // Order Mon..Sun; internal indices stay 0=Sunday..6=Saturday.
                    // FlowRow wraps on narrow screens instead of overflowing.
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1, 2, 3, 4, 5, 6, 0).forEach { dayIndex ->
                            val selected = dayIndex in customDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    customDays = if (selected) customDays - dayIndex
                                    else customDays + dayIndex
                                },
                                label = { Text(DateUtils.getShortDayName(dayIndex + 1)) }
                            )
                        }
                    }
                }

                // Flexible weekly goal (1.1.0): distinct completion days per week.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.weekly_goal),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { weeklyGoal = (weeklyGoal - 1).coerceAtLeast(0) },
                            enabled = weeklyGoal > 0
                        ) { Text("−") }
                        Text(
                            text = if (weeklyGoal == 0) stringResource(R.string.weekly_goal_off)
                            else weeklyGoal.toString(),
                            style = MaterialTheme.typography.titleSmall
                        )
                        TextButton(
                            onClick = { weeklyGoal = (weeklyGoal + 1).coerceAtMost(7) },
                            enabled = weeklyGoal < 7
                        ) { Text("+") }
                    }
                }

                Text(
                    text = stringResource(R.string.habit_color),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HABIT_COLORS.forEach { hex ->
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex, MaterialTheme.colorScheme.primary))
                                .then(
                                    if (selected) Modifier.border(
                                        3.dp, MaterialTheme.colorScheme.onSurface, CircleShape
                                    ) else Modifier
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.habit_reminder))
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                if (reminderEnabled) {
                    TimeField(reminderTime, { reminderTime = it }, stringResource(R.string.task_due_time))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        Habit(
                            id = existing?.id ?: 0,
                            name = name.trim(),
                            description = description.trim(),
                            categoryId = categoryId,
                            colorHex = colorHex,
                            weeklyGoal = weeklyGoal,
                            scheduleType = scheduleType,
                            customScheduleDays = customDays.sorted().joinToString(prefix = "[", postfix = "]"),
                            startDate = existing?.startDate ?: DateUtils.getStartOfDay(now),
                            reminderEnabled = reminderEnabled,
                            reminderTime = reminderTime.trim(),
                            isActive = existing?.isActive ?: true,
                            isArchived = false,
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now
                        )
                    )
                },
                enabled = canSave
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TaskFormDialog(
    existing: Task?,
    categories: List<Category>,
    existingSubtasks: List<Subtask> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (Task, List<Subtask>) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var categoryId by remember {
        mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id)
    }
    var dueDate by remember { mutableStateOf(existing?.dueDate) }
    var priority by remember { mutableStateOf(existing?.priority ?: Task.Priority.NORMAL) }
    var recurrenceType by remember {
        mutableStateOf(existing?.recurrenceType ?: Task.RecurrenceType.NONE)
    }
    var recurrenceInterval by remember {
        mutableStateOf((existing?.recurrenceInterval ?: 1).coerceIn(1, 30))
    }
    val subtaskDrafts = remember {
        mutableStateListOf<Subtask>().apply { addAll(existingSubtasks) }
    }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: false) }
    var reminderTime by remember { mutableStateOf(existing?.reminderTime ?: "09:00") }

    val timeValid = !reminderEnabled || isValidTime(reminderTime)
    val recurrenceValid = recurrenceType == Task.RecurrenceType.NONE || dueDate != null
    val canSave = title.isNotBlank() && timeValid && recurrenceValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (existing == null) R.string.create_task else R.string.edit_task))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.task_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.task_description)) },
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryPicker(categories, categoryId, { categoryId = it })

                Text(
                    text = stringResource(R.string.task_due_date),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val base = dueDate ?: System.currentTimeMillis()
                            val cal = Calendar.getInstance().apply { timeInMillis = base }
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    val picked = Calendar.getInstance().apply {
                                        set(year, month, day, 0, 0, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    dueDate = picked.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                    ) {
                        Text(
                            dueDate?.let { DateUtils.formatDate(it, 2) }
                                ?: stringResource(R.string.no_due_date)
                        )
                    }
                    if (dueDate != null) {
                        TextButton(onClick = { dueDate = null }) {
                            Text(stringResource(R.string.clear_date))
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.task_priority),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Task.Priority.LOW to R.string.priority_low,
                        Task.Priority.NORMAL to R.string.priority_normal,
                        Task.Priority.HIGH to R.string.priority_high
                    ).forEach { (p, labelRes) ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }

                // Recurrence (1.1.0): NONE/DAILY/WEEKLY/MONTHLY + interval stepper.
                Text(
                    text = stringResource(R.string.task_recurrence),
                    style = MaterialTheme.typography.labelLarge
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Task.RecurrenceType.NONE to R.string.recurrence_none,
                        Task.RecurrenceType.DAILY to R.string.recurrence_daily,
                        Task.RecurrenceType.WEEKLY to R.string.recurrence_weekly,
                        Task.RecurrenceType.MONTHLY to R.string.recurrence_monthly
                    ).forEach { (type, labelRes) ->
                        FilterChip(
                            selected = recurrenceType == type,
                            onClick = { recurrenceType = type },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
                if (recurrenceType != Task.RecurrenceType.NONE) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                recurrenceInterval = (recurrenceInterval - 1).coerceAtLeast(1)
                            },
                            enabled = recurrenceInterval > 1
                        ) { Text("−") }
                        Text(stringResource(R.string.recurrence_every, recurrenceInterval))
                        TextButton(
                            onClick = {
                                recurrenceInterval = (recurrenceInterval + 1).coerceAtMost(30)
                            },
                            enabled = recurrenceInterval < 30
                        ) { Text("+") }
                    }
                    if (dueDate == null) {
                        Text(
                            text = stringResource(R.string.recurrence_needs_due_date),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Subtasks checklist editor (1.1.0).
                Text(
                    text = stringResource(R.string.subtasks),
                    style = MaterialTheme.typography.labelLarge
                )
                subtaskDrafts.forEachIndexed { index, subtask ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Checkbox(
                            checked = subtask.isCompleted,
                            onCheckedChange = { checked ->
                                subtaskDrafts[index] = subtask.copy(isCompleted = checked)
                            }
                        )
                        OutlinedTextField(
                            value = subtask.title,
                            onValueChange = { value ->
                                subtaskDrafts[index] = subtask.copy(title = value)
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { subtaskDrafts.removeAt(index) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.confirm_delete)
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        subtaskDrafts.add(Subtask(taskId = 0, title = ""))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(stringResource(R.string.add_subtask))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.settings_reminders))
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                if (reminderEnabled) {
                    TimeField(reminderTime, { reminderTime = it }, stringResource(R.string.task_due_time))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        Task(
                            id = existing?.id ?: 0,
                            title = title.trim(),
                            description = description.trim(),
                            categoryId = categoryId,
                            dueDate = dueDate,
                            dueTime = null,
                            priority = priority,
                            recurrenceType = recurrenceType,
                            recurrenceInterval = recurrenceInterval,
                            reminderEnabled = reminderEnabled,
                            reminderTime = reminderTime.trim(),
                            isCompleted = existing?.isCompleted ?: false,
                            completedAt = existing?.completedAt,
                            isArchived = false,
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now
                        ),
                        subtaskDrafts
                            .map { it.copy(title = it.title.trim()) }
                            .filter { it.title.isNotBlank() }
                    )
                },
                enabled = canSave
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
