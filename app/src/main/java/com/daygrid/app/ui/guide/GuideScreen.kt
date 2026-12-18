package com.daygrid.app.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daygrid.app.R
import com.daygrid.app.ui.components.DayGridCard
import com.daygrid.app.ui.navigation.Routes

private data class GuideTopic(
    val titleRes: Int,
    val bodyRes: Int,
    val iconRes: Int? = null,
    val glyph: String? = null,
    val actionLabelRes: Int? = null,
    val actionRoute: String? = null
)

/**
 * DayGrid Guide (1.1.0): built-in, fully offline guidance. Static localized
 * content with deep links into the real screens — no chat input, no AI
 * service, no network. Preset topics + a getting-started checklist.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedTitle by remember { mutableStateOf<Int?>(null) }

    val topics = listOf(
        GuideTopic(
            R.string.guide_habits_t, R.string.guide_habits_b, iconRes = R.drawable.ic_habit,
            actionLabelRes = R.string.guide_open_habits, actionRoute = Routes.habits("habits")
        ),
        GuideTopic(
            R.string.guide_tasks_t, R.string.guide_tasks_b, iconRes = R.drawable.ic_task,
            actionLabelRes = R.string.guide_open_tasks, actionRoute = Routes.habits("tasks")
        ),
        GuideTopic(
            R.string.guide_recurrence_t, R.string.guide_recurrence_b, glyph = "↻",
            actionLabelRes = R.string.guide_open_tasks, actionRoute = Routes.habits("tasks")
        ),
        GuideTopic(
            R.string.guide_reminders_t, R.string.guide_reminders_b, iconRes = R.drawable.ic_notification,
            actionLabelRes = R.string.guide_open_settings, actionRoute = Routes.SETTINGS
        ),
        GuideTopic(
            R.string.guide_calendar_t, R.string.guide_calendar_b, iconRes = R.drawable.ic_calendar,
            actionLabelRes = R.string.guide_open_calendar, actionRoute = Routes.CALENDAR
        ),
        GuideTopic(
            R.string.guide_stats_t, R.string.guide_stats_b, iconRes = R.drawable.ic_statistics,
            actionLabelRes = R.string.guide_open_statistics, actionRoute = Routes.STATISTICS
        ),
        GuideTopic(
            R.string.guide_backup_t, R.string.guide_backup_b, glyph = "⤓",
            actionLabelRes = R.string.guide_open_settings, actionRoute = Routes.SETTINGS
        )
    )

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.guide_title), fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "intro") {
                DayGridCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = stringResource(R.string.guide_intro),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }

            item(key = "getting-started") {
                DayGridCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = stringResource(R.string.guide_get_started),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        GettingStartedRow(
                            label = stringResource(R.string.guide_gs_habit),
                            onClick = { onNavigate(Routes.habits("habits", create = true)) }
                        )
                        GettingStartedRow(
                            label = stringResource(R.string.guide_gs_task),
                            onClick = { onNavigate(Routes.habits("tasks", create = true)) }
                        )
                        GettingStartedRow(
                            label = stringResource(R.string.guide_gs_reminder),
                            onClick = { onNavigate(Routes.habits("habits")) }
                        )
                    }
                }
            }

            items(topics.size, key = { "topic-$it" }) { index ->
                val topic = topics[index]
                val expanded = expandedTitle == topic.titleRes
                DayGridCard(onClick = {
                    expandedTitle = if (expanded) null else topic.titleRes
                }) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (topic.iconRes != null) {
                                    Icon(
                                        painter = painterResource(topic.iconRes),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Text(
                                        text = topic.glyph ?: "",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = stringResource(topic.titleRes),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                if (expanded) Icons.Default.KeyboardArrowUp
                                else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (expanded) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(topic.bodyRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (topic.actionRoute != null && topic.actionLabelRes != null) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(onClick = { onNavigate(topic.actionRoute) }) {
                                    Text(stringResource(topic.actionLabelRes))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "guide-bottom-spacer") { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun GettingStartedRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
