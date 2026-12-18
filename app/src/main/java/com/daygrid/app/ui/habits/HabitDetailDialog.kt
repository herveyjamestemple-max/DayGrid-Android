package com.daygrid.app.ui.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daygrid.app.R
import com.daygrid.app.data.Habit
import com.daygrid.app.util.DateUtils
import java.util.Locale

/**
 * Habit detail (1.1.0): schedule summary, streaks, 30-day rate, weekly goal,
 * and a last-35-days completion grid computed from real records.
 */
@Composable
fun HabitDetailDialog(
    item: HabitListItem,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val habit = item.habit
    val today = DateUtils.getStartOfDay(System.currentTimeMillis())
    val scheduleText = when (habit.scheduleType) {
        Habit.ScheduleType.DAILY -> stringResource(R.string.schedule_daily)
        Habit.ScheduleType.WEEKDAYS -> stringResource(R.string.schedule_weekdays)
        Habit.ScheduleType.CUSTOM -> {
            val days = try {
                kotlinx.serialization.json.Json.decodeFromString<List<Int>>(
                    habit.customScheduleDays.takeIf { it.isNotBlank() } ?: "[]"
                )
            } catch (e: Exception) {
                emptyList()
            }
            days.sorted().joinToString(", ") { DateUtils.getShortDayName(it + 1) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(habit.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val metaParts = listOfNotNull(item.categoryName, scheduleText.takeIf { it.isNotBlank() })
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (habit.description.isNotBlank()) {
                    Text(habit.description, style = MaterialTheme.typography.bodyMedium)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    StatText(stringResource(R.string.habit_streak), item.currentStreak.toString())
                    StatText(stringResource(R.string.habit_best_streak), item.bestStreak.toString())
                    StatText(
                        stringResource(R.string.habit_completion_rate),
                        item.rateLast30Days?.let { String.format(Locale.US, "%.0f%%", it * 100) } ?: "—"
                    )
                }

                if (habit.weeklyGoal > 0) {
                    Column {
                        Text(
                            text = stringResource(
                                R.string.weekly_goal_progress, item.weeklyDoneDays, habit.weeklyGoal
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = {
                                (item.weeklyDoneDays.toFloat() / habit.weeklyGoal.toFloat())
                                    .coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Last 35 days grid (5 weeks ending today).
                val startDay = DateUtils.addDays(today, -34)
                (0 until 5).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (0 until 7).forEach { col ->
                            val date = DateUtils.addDays(startDay, week * 7 + col)
                            val completed = date in item.completionDates
                            val scheduled = date >= DateUtils.getStartOfDay(habit.startDate) &&
                                habit.isScheduledForDate(date)
                            val bg = when {
                                completed -> MaterialTheme.colorScheme.primary
                                scheduled -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .then(
                                        if (date == today) Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.secondary,
                                            RoundedCornerShape(8.dp)
                                        ) else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (completed) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(4.dp)
                                    )
                                } else {
                                    Text(
                                        text = DateUtils.getDayOfMonth(date).toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onEdit) { Text(stringResource(R.string.edit)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onArchive) { Text(stringResource(R.string.archive)) }
                TextButton(
                    onClick = onDelete,
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.confirm_delete)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
            }
        }
    )
}

@Composable
private fun StatText(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
