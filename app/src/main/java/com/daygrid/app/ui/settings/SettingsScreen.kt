package com.daygrid.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daygrid.app.R
import com.daygrid.app.notification.ReminderScheduler
import com.daygrid.app.ui.components.SectionHeader
import com.daygrid.app.util.DateUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenGuide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val weekStart by viewModel.weekStart.collectAsStateWithLifecycle()
    val hapticFeedback by viewModel.hapticFeedback.collectAsStateWithLifecycle()
    val animationEnabled by viewModel.animationEnabled.collectAsStateWithLifecycle()
    val aiContextEnabled by viewModel.aiContextEnabled.collectAsStateWithLifecycle()

    val lastBackup by viewModel.lastBackupTimestamp.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showWipeConfirm by remember { mutableStateOf(false) }
    var showAiClearConfirm by remember { mutableStateOf(false) }
    var permissionDeniedMessage by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }
    var backupMessage by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupMessage = try {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open output stream")
                    context.getString(R.string.backup_export_success)
                } catch (e: Exception) {
                    context.getString(R.string.backup_failed)
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val success = try {
                    val bytes = context.contentResolver.openInputStream(uri)
                        ?.readBytes()
                        ?: throw IllegalStateException("Could not read file")
                    val text = String(bytes, Charsets.UTF_8)
                    viewModel.importBackup(text)
                } catch (e: Exception) {
                    false
                }
                backupMessage = context.getString(
                    if (success) R.string.backup_import_success else R.string.backup_import_failed
                )
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setNotificationsEnabled(true)
        } else {
            permissionDeniedMessage = true
        }
    }

    // Exact-alarm permission state (refreshes when returning from system settings).
    var exactAlarmsAllowed by remember {
        mutableStateOf(ReminderScheduler.canScheduleExactAlarms(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmsAllowed = ReminderScheduler.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun onNotificationsToggle(enabled: Boolean) {
        if (!enabled) {
            viewModel.setNotificationsEnabled(false)
            return
        }
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setNotificationsEnabled(true)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "theme-header") { SectionHeader(title = stringResource(R.string.settings_theme)) }
            item(key = "theme-options") {
                Column {
                    listOf(
                        0 to R.string.theme_system,
                        1 to R.string.theme_light,
                        2 to R.string.theme_dark
                    ).forEach { (value, labelRes) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setTheme(value) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = theme == value,
                                onClick = { viewModel.setTheme(value) }
                            )
                            Text(stringResource(labelRes))
                        }
                    }
                }
            }

            item(key = "language-header") { SectionHeader(title = stringResource(R.string.settings_language)) }
            item(key = "language-options") {
                Column {
                    listOf(
                        "en" to R.string.language_english,
                        "fil" to R.string.language_filipino,
                        "ceb" to R.string.language_cebuano
                    ).forEach { (tag, labelRes) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setLanguage(tag) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = language == tag,
                                onClick = { viewModel.setLanguage(tag) }
                            )
                            Text(stringResource(labelRes))
                        }
                    }
                }
            }

            item(key = "notifications") {
                Column {
                    SectionHeader(title = stringResource(R.string.settings_notifications))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.settings_reminders))
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { onNotificationsToggle(it) }
                        )
                    }
                    if (permissionDeniedMessage) {
                        Text(
                            text = stringResource(R.string.settings_notifications_permission),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_exact_alarms),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = stringResource(
                                    if (exactAlarmsAllowed) R.string.settings_exact_alarms_on
                                    else R.string.settings_exact_alarms_off
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (exactAlarmsAllowed) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.error
                            )
                        }
                        if (!exactAlarmsAllowed) {
                            TextButton(onClick = {
                                context.startActivity(ReminderScheduler.exactAlarmSettingsIntent(context))
                            }) {
                                Text(stringResource(R.string.settings_exact_alarms_allow))
                            }
                        }
                    }
                }
            }

            item(key = "week-start") {
                Column {
                    SectionHeader(title = stringResource(R.string.settings_week_start))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.clickable { viewModel.setWeekStart(1) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = weekStart == 1,
                                onClick = { viewModel.setWeekStart(1) }
                            )
                            Text(stringResource(R.string.week_start_monday))
                        }
                        Row(
                            modifier = Modifier.clickable { viewModel.setWeekStart(0) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = weekStart == 0,
                                onClick = { viewModel.setWeekStart(0) }
                            )
                            Text(stringResource(R.string.week_start_sunday))
                        }
                    }
                }
            }

            item(key = "feedback") {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.settings_haptics))
                        Switch(
                            checked = hapticFeedback,
                            onCheckedChange = { viewModel.setHapticFeedback(it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.settings_animations))
                        Switch(
                            checked = animationEnabled,
                            onCheckedChange = { viewModel.setAnimationEnabled(it) }
                        )
                    }
                }
            }

            item(key = "categories-header") {
                SectionHeader(title = stringResource(R.string.manage_categories))
            }
            item(key = "categories") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    OutlinedButton(
                        onClick = { showCategories = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.manage_categories))
                    }
                }
            }

            item(key = "data-header") {
                SectionHeader(title = stringResource(R.string.settings_backup_restore))
            }
            item(key = "backup") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = {
                                val fileName = "daygrid-backup-" +
                                    DateUtils.formatDate(System.currentTimeMillis(), 2) + ".json"
                                exportLauncher.launch(fileName)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.backup_export))
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.backup_import))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (lastBackup > 0L) {
                            stringResource(
                                R.string.backup_last,
                                DateUtils.formatDateTime(lastBackup, 2, true)
                            )
                        } else {
                            stringResource(R.string.backup_never)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    backupMessage?.let { message ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            item(key = "wipe") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { showWipeConfirm = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_delete_all))
                    }
                }
            }

            item(key = "ai-settings") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionHeader(title = stringResource(R.string.ai_settings_title))
                    Text(
                        text = if (viewModel.aiConfigured) {
                            stringResource(R.string.ai_status_configured) +
                                (viewModel.aiProviderHost?.let { " · $it" } ?: "")
                        } else {
                            stringResource(R.string.ai_status_not_configured)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (viewModel.aiConfigured) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.ai_context_label))
                        Switch(
                            checked = aiContextEnabled,
                            onCheckedChange = { viewModel.setAiContextEnabled(it) }
                        )
                    }
                    Text(
                        text = stringResource(R.string.ai_context_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showAiClearConfirm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.assistant_clear_history))
                    }
                }
            }

            item(key = "guide-replay") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenGuide,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.guide_title))
                    }
                    OutlinedButton(
                        onClick = { viewModel.replayOnboarding() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.replay_welcome))
                    }
                }
            }

            item(key = "about") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(title = stringResource(R.string.settings_about))
                    Text(
                        text = stringResource(
                            R.string.settings_version,
                            com.daygrid.app.BuildConfig.VERSION_NAME
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.settings_privacy_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showCategories) {
        CategoriesDialog(
            categories = categories,
            onDismiss = { showCategories = false },
            onAdd = { name, colorHex -> viewModel.addCategory(name, colorHex) },
            onUpdate = { category -> viewModel.updateCategory(category) },
            onDelete = { category -> viewModel.deleteCategory(category) }
        )
    }

    if (showAiClearConfirm) {
        AlertDialog(
            onDismissRequest = { showAiClearConfirm = false },
            title = { Text(stringResource(R.string.assistant_clear_history)) },
            text = { Text(stringResource(R.string.assistant_clear_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAiHistory()
                        showAiClearConfirm = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.assistant_clear_history)) }
            },
            dismissButton = {
                TextButton(onClick = { showAiClearConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text(stringResource(R.string.settings_delete_all)) },
            text = { Text(stringResource(R.string.settings_delete_all_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.wipeAllData()
                        showWipeConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.settings_delete_all)) }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
