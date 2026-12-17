@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.bapanghosh.horizonplanner.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bapanghosh.horizonplanner.BuildConfig
import com.bapanghosh.horizonplanner.ai.AiClient
import com.bapanghosh.horizonplanner.reminders.Notifier
import com.bapanghosh.horizonplanner.reminders.Reminders
import com.bapanghosh.horizonplanner.widget.HorizonWidgetReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: PlannerViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var notifOk by remember { mutableStateOf(Notifier.canNotify(context)) }
    var exactOk by remember { mutableStateOf(Reminders.canExact(context)) }
    var confirmClear by remember { mutableStateOf(false) }
    val widgets = remember { AppWidgetManager.getInstance(context) }
    val provider = remember { ComponentName(context, HorizonWidgetReceiver::class.java) }
    var placed by remember { mutableStateOf(widgets.getAppWidgetIds(provider).isNotEmpty()) }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    LifecycleResumeEffect(Unit) {
        notifOk = Notifier.canNotify(context)
        exactOk = Reminders.canExact(context)
        placed = widgets.getAppWidgetIds(provider).isNotEmpty()
        onPauseOrDispose { }
    }

    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifOk = Notifier.canNotify(context)
        if (!notifOk) {
            context.startActivity(
                Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val json = vm.repo.exportJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } }.isSuccess
            }
            toast(if (ok) "Backup saved" else "Could not save the backup")
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            }
            val n = if (text == null) -1 else runCatching { vm.repo.importJson(text) }.getOrDefault(-1)
            toast(if (n >= 0) "$n tasks restored" else "That file is not a Horizon Planner backup")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item { Group("Widget") }
            item {
                val canPin = widgets.isRequestPinAppWidgetSupported
                SettingRow(
                    "Home screen widget",
                    when {
                        placed -> "On your Home screen"
                        canPin -> "Today, this week and quick add, right on your Home screen"
                        else -> "Touch and hold your Home screen, tap Widgets, then pick Horizon Planner"
                    },
                ) {
                    if (canPin) FilledTonalButton(onClick = {
                        if (runCatching { widgets.requestPinAppWidget(provider, null, null) }.getOrDefault(false) != true) {
                            toast("Touch and hold your Home screen, tap Widgets, then pick Horizon Planner")
                        }
                    }) { Text(if (placed) "Add another" else "Add widget") }
                }
            }
            item { Group("Reminders") }
            item {
                SettingRow("Notifications", if (notifOk) "On" else "Off: reminders cannot show") {
                    if (!notifOk) FilledTonalButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else context.startActivity(
                            Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }) { Text("Turn on") }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    SettingRow("Reminders on the minute", if (exactOk) "On" else "Off: a reminder can come a few minutes late") {
                        if (!exactOk) FilledTonalButton(onClick = {
                            context.startActivity(
                                Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }) { Text("Allow") }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text("Default reminder for timed tasks", style = MaterialTheme.typography.bodyLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Fmt.REMIND_CHOICES.forEach { m ->
                            FilterChip(selected = settings.defaultRemind == m, onClick = { vm.updateSettings { setDefaultRemind(m) } }, label = { Text(Fmt.remindLabel(m)) })
                        }
                    }
                }
            }
            item {
                SettingRow("Morning briefing", "A note each morning with today's tasks") {
                    Switch(checked = settings.briefing, onCheckedChange = { on -> vm.updateSettings { setBriefing(on) } })
                }
            }
            if (settings.briefing) {
                item {
                    FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6 * 60, 7 * 60, 8 * 60, 9 * 60, 10 * 60).forEach { m ->
                            FilterChip(selected = settings.briefingMinute == m, onClick = { vm.updateSettings { setBriefingMinute(m) } }, label = { Text(Fmt.time(context, m)) })
                        }
                    }
                }
            }

            item { Group("Look") }
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    listOf("Phone", "Light", "Dark").forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = settings.theme == i,
                            onClick = { vm.updateSettings { setTheme(i) } },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = 3),
                        ) { Text(label) }
                    }
                }
            }

            item { Group("AI") }
            item {
                SettingRow(
                    "AI help",
                    if (AiClient.enabled) "Reads your words, plans your day and splits goals into steps" else "Not set up in this build. The offline helper still reads dates and times.",
                ) {
                    if (AiClient.enabled) Switch(checked = settings.ai, onCheckedChange = { on -> vm.updateSettings { setAi(on) } })
                }
            }

            item { Group("Your data") }
            item {
                Text(
                    "Tasks stay on this phone. Android's own backup keeps a copy, and you can save one yourself.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            item {
                FlowRow(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { export.launch("horizon-backup-${LocalDate.now()}.json") }) { Text("Save a backup") }
                    OutlinedButton(onClick = { restore.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Restore") }
                    TextButton(onClick = { confirmClear = true }) { Text("Clear done tasks", color = MaterialTheme.colorScheme.error) }
                }
            }

            item { Group("About") }
            item {
                Text(
                    "Horizon Planner ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            item { HorizontalDivider(Modifier.padding(top = 24.dp)) }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear done tasks?") },
            text = { Text("All ticked tasks are deleted for good. Open tasks stay.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearDone()
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Group(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingRow(title: String, subtitle: String, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}
