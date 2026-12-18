package com.daygrid.app.ui.habits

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daygrid.app.R
import com.daygrid.app.data.Habit
import com.daygrid.app.data.SettingsRepository
import com.daygrid.app.data.Task
import com.daygrid.app.ui.components.DayGridCard
import com.daygrid.app.ui.components.EmptyState
import com.daygrid.app.ui.components.HabitFormDialog
import com.daygrid.app.ui.components.TaskFormDialog
import com.daygrid.app.ui.components.parseHexColor
import com.daygrid.app.ui.tasks.TaskListItem
import com.daygrid.app.ui.tasks.TasksTabContent
import com.daygrid.app.ui.tasks.TasksViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreen(
    initialTab: String?,
    autoCreate: Boolean = false,
    habitsViewModel: HabitsViewModel,
    tasksViewModel: TasksViewModel,
    modifier: Modifier = Modifier
) {
    var segment by remember(initialTab) {
        mutableStateOf(if (initialTab == "tasks") 1 else 0)
    }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var showHabitForm by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<Task?>(null) }
    var showTaskForm by remember { mutableStateOf(false) }

    // Home "Add Habit/Task" quick actions land here with the form open.
    androidx.compose.runtime.LaunchedEffect(autoCreate, segment) {
        if (autoCreate) {
            if (segment == 0) {
                editingHabit = null
                showHabitForm = true
            } else {
                editingTask = null
                showTaskForm = true
            }
        }
    }
    var habitToArchive by remember { mutableStateOf<Habit?>(null) }
    var detailHabit by remember { mutableStateOf<HabitListItem?>(null) }
    var habitToDelete by remember { mutableStateOf<Habit?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var editingSubtasks by remember { mutableStateOf<List<com.daygrid.app.data.Subtask>>(emptyList()) }

    androidx.compose.runtime.LaunchedEffect(editingTask?.id) {
        editingTask?.let { editingSubtasks = tasksViewModel.getSubtasksOnce(it.id) }
    }

    val habits by habitsViewModel.habits.collectAsStateWithLifecycle()
    val habitsLoaded by habitsViewModel.isLoaded.collectAsStateWithLifecycle()
    val archivedHabits by habitsViewModel.archivedHabits.collectAsStateWithLifecycle()
    val categories by habitsViewModel.categories.collectAsStateWithLifecycle()
    val tasks by tasksViewModel.activeTasks.collectAsStateWithLifecycle()
    val completedTasks by tasksViewModel.completedTasks.collectAsStateWithLifecycle()
    val tasksLoaded by tasksViewModel.isLoaded.collectAsStateWithLifecycle()
    val taskQuery by tasksViewModel.queryState.collectAsStateWithLifecycle()
    val taskSortMode by tasksViewModel.sortModeState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val hapticsEnabled by remember {
        SettingsRepository(context).hapticFeedback
    }.collectAsStateWithLifecycle(initialValue = true)
    val haptics = LocalHapticFeedback.current

    val performToggleHaptic = {
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(
                                if (segment == 0) R.string.nav_habits else R.string.nav_tasks
                            ),
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = segment == 0,
                        onClick = { segment = 0 },
                        label = { Text(stringResource(R.string.habits_tab)) }
                    )
                    FilterChip(
                        selected = segment == 1,
                        onClick = { segment = 1 },
                        label = { Text(stringResource(R.string.tasks_tab)) }
                    )
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (segment == 0) {
                        editingHabit = null
                        showHabitForm = true
                    } else {
                        editingTask = null
                        showTaskForm = true
                    }
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = {
                    Text(stringResource(if (segment == 0) R.string.add_habit else R.string.add_task))
                }
            )
        }
    ) { padding ->
        if (segment == 0) {
            if (!habitsLoaded) {
                Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                    com.daygrid.app.ui.components.ListSkeleton(count = 4)
                }
            } else if (habits.isEmpty()) {
                EmptyState(
                    icon = R.drawable.ic_habit,
                    title = stringResource(R.string.empty_habits),
                    subtitle = stringResource(R.string.empty_habits_subtitle),
                    actionText = stringResource(R.string.add_habit),
                    onActionClick = { editingHabit = null; showHabitForm = true },
                    modifier = Modifier.fillMaxSize().padding(padding)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(habits, key = { it.habit.id }) { item ->
                        val accent = parseHexColor(
                            item.habit.colorHex, MaterialTheme.colorScheme.primary
                        )
                        DayGridCard(onClick = { detailHabit = item }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.completedToday,
                                    onCheckedChange = { checked ->
                                        performToggleHaptic()
                                        habitsViewModel.toggleToday(item.habit.id, checked)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.habit.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (item.completedToday)
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (item.currentStreak > 0) {
                                            Icon(
                                                Icons.Default.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.height(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.streak_days, item.currentStreak),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        item.categoryName?.let { name ->
                                            Text(
                                                text = " • $name",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = accent
                                            )
                                        }
                                    }
                                    if (item.habit.weeklyGoal > 0) {
                                        Text(
                                            text = stringResource(
                                                R.string.weekly_goal_progress,
                                                item.weeklyDoneDays,
                                                item.habit.weeklyGoal
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (item.weeklyDoneDays >= item.habit.weeklyGoal) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                IconButton(onClick = { editingHabit = item.habit; showHabitForm = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { habitToArchive = item.habit }) {
                                    Icon(Icons.Default.Archive, contentDescription = stringResource(R.string.archive))
                                }
                            }
                        }
                    }
                    if (archivedHabits.isNotEmpty()) {
                        item(key = "archived-header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${stringResource(R.string.archived_section)} (${archivedHabits.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                IconButton(onClick = { showArchived = !showArchived }) {
                                    Icon(
                                        if (showArchived) Icons.Default.KeyboardArrowUp
                                        else Icons.Default.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.archived_section)
                                    )
                                }
                            }
                        }
                        if (showArchived) {
                            items(archivedHabits, key = { "archived-${it.id}" }) { habit ->
                                DayGridCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = habit.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        TextButton(onClick = { habitsViewModel.restore(habit) }) {
                                            Text(stringResource(R.string.restore_label))
                                        }
                                        IconButton(onClick = { habitToDelete = habit }) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = stringResource(R.string.confirm_delete),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "habits-bottom-spacer") { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        } else {
            TasksTabContent(
                items = tasks,
                completedItems = completedTasks,
                query = taskQuery,
                onQueryChange = { tasksViewModel.setQuery(it) },
                sortMode = taskSortMode,
                onSortModeChange = { tasksViewModel.setSortMode(it) },
                onToggle = { task, completed ->
                    performToggleHaptic()
                    tasksViewModel.toggle(task, completed)
                },
                onClickTask = { task -> editingTask = task; showTaskForm = true },
                onAddFirst = { editingTask = null; showTaskForm = true },
                modifier = Modifier.fillMaxSize().padding(padding),
                isLoading = !tasksLoaded
            )
        }
    }

    if (showHabitForm) {
        HabitFormDialog(
            existing = editingHabit,
            categories = categories,
            onDismiss = { showHabitForm = false },
            onSave = { habit ->
                habitsViewModel.save(habit)
                showHabitForm = false
            }
        )
    }

    if (showTaskForm) {
        TaskFormDialog(
            existing = editingTask,
            categories = categories,
            existingSubtasks = editingSubtasks,
            onDismiss = { showTaskForm = false },
            onSave = { task, subtasks ->
                tasksViewModel.save(task, subtasks)
                showTaskForm = false
            }
        )
    }

    detailHabit?.let { item ->
        HabitDetailDialog(
            item = item,
            onDismiss = { detailHabit = null },
            onEdit = {
                editingHabit = item.habit
                detailHabit = null
                showHabitForm = true
            },
            onArchive = {
                habitToArchive = item.habit
                detailHabit = null
            },
            onDelete = {
                habitToDelete = item.habit
                detailHabit = null
            }
        )
    }

    habitToDelete?.let { habit ->
        AlertDialog(
            onDismissRequest = { habitToDelete = null },
            title = { Text(stringResource(R.string.confirm_delete)) },
            text = { Text(stringResource(R.string.delete_habit_confirm, habit.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        habitsViewModel.delete(habit)
                        habitToDelete = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.confirm_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { habitToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    habitToArchive?.let { habit ->
        AlertDialog(
            onDismissRequest = { habitToArchive = null },
            title = { Text(stringResource(R.string.archive)) },
            text = { Text(habit.name) },
            confirmButton = {
                TextButton(onClick = {
                    habitsViewModel.archive(habit.id)
                    habitToArchive = null
                }) { Text(stringResource(R.string.archive)) }
            },
            dismissButton = {
                TextButton(onClick = { habitToArchive = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
