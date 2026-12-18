package com.daygrid.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daygrid.app.R

/** Parses a "#RRGGBB" hex string into a Compose Color; falls back safely. */
internal fun parseHexColor(hex: String, fallback: Color): Color =
    try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        fallback
    }

@Composable
fun DayGridCard(
    modifier: Modifier = Modifier,
    elevation: androidx.compose.material3.CardElevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val cardModifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 6.dp)
    val colors = CardDefaults.cardColors(
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    )
    if (onClick != null) {
        Card(
            modifier = cardModifier,
            elevation = elevation,
            shape = shape,
            onClick = onClick,
            colors = colors
        ) { content() }
    } else {
        Card(
            modifier = cardModifier,
            elevation = elevation,
            shape = shape,
            colors = colors
        ) { content() }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = title,
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        actionText?.let {
            androidx.compose.material3.TextButton(
                onClick = onActionClick ?: {},
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Text(text = it, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .background(
                        color = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
                        shape = androidx.compose.foundation.shape.CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = androidx.compose.ui.res.painterResource(icon),
                    contentDescription = null,
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp)
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
            )
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            actionText?.let {
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.Button(onClick = onActionClick ?: {}) {
                    Text(text = it)
                }
            }
        }
    }
}

@Composable
fun HabitCard(
    habit: com.daygrid.app.data.Habit,
    isCompleted: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryColor = parseHexColor(
        habit.colorHex,
        androidx.compose.material3.MaterialTheme.colorScheme.primary
    )
    DayGridCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Completion indicator
            val habitStateDesc = stringResource(
                if (isCompleted) R.string.habit_completed_desc else R.string.habit_pending_desc
            )
            androidx.compose.material3.Checkbox(
                modifier = Modifier.semantics { contentDescription = habitStateDesc },
                checked = isCompleted,
                onCheckedChange = { _ -> onToggle() },
                colors = androidx.compose.material3.CheckboxDefaults.colors(
                    checkedColor = categoryColor,
                    uncheckedColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(12.dp))

            // Habit info
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = habit.name,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (isCompleted) androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant else androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                    )
                    if (isCompleted) {
                        Text(
                            text = stringResource(R.string.habit_completed),
                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                            color = categoryColor
                        )
                    }
                }
                if (habit.description.isNotBlank()) {
                    Text(
                        text = habit.description,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Category indicator
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(categoryColor, RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
fun TaskCard(
    task: com.daygrid.app.data.Task,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtaskProgress: Pair<Int, Int>? = null,
    recurrenceLabel: String? = null
) {
    val priorityColor = when (task.priority) {
        com.daygrid.app.data.Task.Priority.HIGH -> androidx.compose.material3.MaterialTheme.colorScheme.error
        com.daygrid.app.data.Task.Priority.LOW -> androidx.compose.material3.MaterialTheme.colorScheme.primary
        else -> androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    }

    DayGridCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val taskStateDesc = stringResource(
                if (task.isCompleted) R.string.task_completed_desc else R.string.task_pending_desc
            )
            androidx.compose.material3.Checkbox(
                modifier = Modifier.semantics { contentDescription = taskStateDesc },
                checked = task.isCompleted,
                onCheckedChange = { _ -> onToggle() }
            )
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = task.title,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (task.isCompleted) androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant else androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                    )
                    if (!task.isCompleted) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .background(priorityColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = when (task.priority) {
                                    com.daygrid.app.data.Task.Priority.HIGH -> stringResource(R.string.priority_high)
                                    com.daygrid.app.data.Task.Priority.LOW -> stringResource(R.string.priority_low)
                                    else -> stringResource(R.string.priority_normal)
                                },
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                color = priorityColor
                            )
                        }
                    }
                }
                if (task.dueDate != null) {
                    Text(
                        text = "Due: ${com.daygrid.app.util.DateUtils.formatDate(task.dueDate, 2)}",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = if (task.isOverdue()) androidx.compose.material3.MaterialTheme.colorScheme.error else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (subtaskProgress != null || recurrenceLabel != null) {
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        recurrenceLabel?.let { label ->
                            // Text glyph instead of an icon: the extended-icons
                            // artifact in this Compose version has no Refresh/
                            // Repeat glyph under those names.
                            Text(
                                text = "↻",
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = label,
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                            )
                        }
                        subtaskProgress?.let { (done, total) ->
                            Text(
                                text = stringResource(R.string.subtasks_progress, done, total),
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}