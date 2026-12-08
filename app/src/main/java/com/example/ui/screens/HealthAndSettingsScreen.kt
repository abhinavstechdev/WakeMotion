package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.alarm.AlarmHealthStatus
import com.example.alarm.PermissionAuditReport
import com.example.alarm.PermissionCheckStatus
import com.example.alarm.RingtonePreviewController
import com.example.data.local.AlarmEntity
import com.example.data.local.AppPreferences
import com.example.data.local.CustomRingtoneEntity
import com.example.data.repository.WakeMotionRepository
import com.example.domain.model.AlarmBrightnessMode
import com.example.domain.model.AnimationSpeedPreset
import com.example.domain.model.BuiltInRingtone
import com.example.domain.model.ChallengeType
import com.example.domain.model.HardwareVolumeBehavior
import com.example.domain.model.ReminderType
import com.example.domain.model.RingtoneSourceType
import com.example.domain.model.ThemeMode
import com.example.domain.model.VibrationPattern
import com.example.sensor.SensorAvailability
import com.example.ui.components.AutoScrollSelectionRow
import com.example.ui.components.BentoCard
import com.example.ui.components.NothingSelectionChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.AnimatedNothingDialog
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.motionClickable
import com.example.ui.theme.staggeredEntrance
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlarmHealthCenterScreen(
    report: PermissionAuditReport,
    sensorAvailability: SensorAvailability,
    nextAlarm: Pair<AlarmEntity, Long>?,
    customRingtones: List<CustomRingtoneEntity>,
    preferences: AppPreferences,
    onRepairPermissions: () -> Unit,
    onRescheduleAll: () -> Unit,
    onTestAlarm: () -> Unit,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalWakePalette.current
    val context = LocalContext.current
    val (statusColor, statusBg) = when (report.overallHealth) {
        AlarmHealthStatus.READY -> palette.successGreen to palette.successGreen.copy(alpha = 0.14f)
        AlarmHealthStatus.NEEDS_ATTENTION -> palette.warningAmber to palette.warningAmber.copy(alpha = 0.15f)
        AlarmHealthStatus.RESTRICTED -> palette.accentRed to palette.accentRedSoft
    }

    val selectedRingtoneOk = remember(nextAlarm, customRingtones) {
        val alarm = nextAlarm?.first
        if (alarm == null) "Ready (30 built-in tones)"
        else if (alarm.ringtoneSourceType == RingtoneSourceType.CUSTOM_STORAGE || alarm.ringtoneSourceType == RingtoneSourceType.SYSTEM_RINGTONE) {
            val cr = customRingtones.firstOrNull { it.id == alarm.customRingtoneId }
            if (cr != null && RingtonePreviewController(context).isUriAccessible(cr.uriString)) {
                "Accessible (${cr.name})"
            } else {
                "Fallback active (custom URI unavailable)"
            }
        } else {
            "Offline WAV ready (${BuiltInRingtone.fromId(alarm.builtInRingtoneId).title})"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("health_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("Alarm Diagnostics", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    BentoCard(containerColor = palette.heroDarkCard, modifier = Modifier.fillMaxWidth().staggeredEntrance(0)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = statusColor, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Reliability Status", style = MaterialTheme.typography.titleLarge, color = Color.White)
                                }
                                StatusPill(report.overallHealth.label, statusColor, statusBg)
                            }
                            Text(
                                text = "Device: ${report.manufacturerName} · ${report.requiredConfiguredCount}/${report.requiredTotalCount} core permissions granted",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFC8C8D0)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onRepairPermissions,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Fix Access", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onTestAlarm,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Test Alarm", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("System Permissions & Access", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            report.items.forEach { item ->
                                val statusClr = when (item.status) {
                                    PermissionCheckStatus.GRANTED -> palette.successGreen
                                    PermissionCheckStatus.NOT_REQUIRED -> palette.textSecondary
                                    PermissionCheckStatus.RESTRICTED -> palette.warningAmber
                                    else -> palette.accentRed
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                                    Text(item.status.label, style = MaterialTheme.typography.labelMedium, color = statusClr)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = onRescheduleAll,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify & Reschedule All Alarms")
                            }
                            OutlinedButton(
                                onClick = onOpenHistory,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Open Alarm History Log")
                            }
                        }
                    }
                }

                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Scheduling & Audio Diagnostics", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            DiagnosticRow("Sensor fusion health", sensorAvailability.sensorHealthLabel)
                            DiagnosticRow("Available sensors", "${sensorAvailability.totalAvailableCount} / 9 active")
                            DiagnosticRow("Selected ringtone", selectedRingtoneOk)
                            DiagnosticRow(
                                "Next scheduled alarm",
                                nextAlarm?.let { "${it.first.label} (${WakeMotionRepository.formatRemainingTime(it.second)})" } ?: "None active"
                            )
                            DiagnosticRow("Last attempted alarm", formatTimestamp(preferences.lastAlarmAttemptedMillis))
                            DiagnosticRow("Last successful alarm", formatTimestamp(preferences.lastAlarmSuccessMillis))
                            DiagnosticRow("Last delivery delay", "${preferences.lastDeliveryDelaySeconds}s")
                            DiagnosticRow("Last alarm issue", formatTimestamp(preferences.lastAlarmFailureMillis))
                            if (preferences.lastAlarmFailureReason.isNotBlank()) {
                                Text(
                                    text = "Issue detail: ${preferences.lastAlarmFailureReason}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.accentRed
                                )
                            }
                        }
                    }
                }

                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Device & Background Guidance", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "On ${report.manufacturerName} devices, keep Exact Alarms, Full-Screen Notifications, and Unrestricted Battery enabled. Alarms cannot fire if the phone is powered off or force-stopped by the user.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val palette = LocalWakePalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
    }
}

private fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "None recorded"
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    permissionReport: PermissionAuditReport,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenHealthCenter: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenSensorDiagnostics: () -> Unit,
    onTestAlarm: () -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: (String) -> Unit,
    onClearAllData: () -> Unit,
    onBack: () -> Unit,
    isAlarmActive: Boolean = false
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var showExportDialog by remember { mutableStateOf<String?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importInput by remember { mutableStateOf("") }
    var showEraseDialog by remember { mutableStateOf(false) }
    var showFlashWarningDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember(preferences.appLockPin) { mutableStateOf(preferences.appLockPin) }
    var userNameInput by remember(preferences.userName) { mutableStateOf(preferences.userName) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("Settings", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Appearance & Profile
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Appearance & Profile", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            OutlinedTextField(
                                value = userNameInput,
                                onValueChange = {
                                    userNameInput = it
                                    onUpdatePreferences { p -> p.copy(userName = it.ifBlank { "Early Riser" }) }
                                },
                                label = { Text("Display name for greeting") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Theme", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = ThemeMode.entries,
                                selectedIndex = ThemeMode.entries.indexOf(preferences.themeMode).coerceAtLeast(0),
                                key = { _, m -> m.name }
                            ) { _, mode ->
                                NothingSelectionChip(
                                    selected = preferences.themeMode == mode,
                                    onClick = { onUpdatePreferences { it.copy(themeMode = mode) } },
                                    label = mode.label,
                                    unselectedColor = palette.background
                                )
                            }
                            SettingsToggleRow("24-hour clock format", preferences.use24HourClock) {
                                onUpdatePreferences { p -> p.copy(use24HourClock = it) }
                            }
                        }
                    }
                }

                // Motion & Animations System Controls + Live Preview
                item {
                    MotionSettingsCard(
                        preferences = preferences,
                        onUpdatePreferences = onUpdatePreferences
                    )
                }

                // Default Alarm & Reminder Behavior
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Default Alarm & Reminder Settings", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text("Default Reminder Type", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            AutoScrollSelectionRow(
                                items = ReminderType.entries,
                                selectedIndex = ReminderType.entries.indexOf(preferences.defaultReminderType).coerceAtLeast(0),
                                key = { _, rt -> rt.name }
                            ) { _, rt ->
                                NothingSelectionChip(
                                    selected = preferences.defaultReminderType == rt,
                                    onClick = { onUpdatePreferences { it.copy(defaultReminderType = rt) } },
                                    label = rt.label,
                                    unselectedColor = palette.background
                                )
                            }

                            Text("Default Ringtone", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            AutoScrollSelectionRow(
                                items = BuiltInRingtone.entries,
                                selectedIndex = BuiltInRingtone.entries.indexOfFirst { it.id == preferences.defaultBuiltInRingtoneId }.coerceAtLeast(0),
                                key = { _, t -> t.id }
                            ) { _, tone ->
                                NothingSelectionChip(
                                    selected = preferences.defaultBuiltInRingtoneId == tone.id,
                                    onClick = { onUpdatePreferences { it.copy(defaultBuiltInRingtoneId = tone.id) } },
                                    label = tone.title,
                                    unselectedColor = palette.background
                                )
                            }

                            Text("Default Volume: ${preferences.defaultVolumePercent}%", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            Slider(
                                value = preferences.defaultVolumePercent.toFloat(),
                                onValueChange = { onUpdatePreferences { p -> p.copy(defaultVolumePercent = it.toInt()) } },
                                valueRange = 10f..100f,
                                colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
                            )

                            Text("Default Vibration", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            AutoScrollSelectionRow(
                                items = VibrationPattern.entries,
                                selectedIndex = VibrationPattern.entries.indexOf(preferences.defaultVibrationPattern).coerceAtLeast(0),
                                key = { _, p -> p.name }
                            ) { _, pat ->
                                NothingSelectionChip(
                                    selected = preferences.defaultVibrationPattern == pat,
                                    onClick = { onUpdatePreferences { it.copy(defaultVibrationPattern = pat) } },
                                    label = pat.label,
                                    unselectedColor = palette.background
                                )
                            }

                            Text("Default Snooze Duration", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            val snoozeOptions = remember { listOf(1, 3, 5, 10, 15, 30) }
                            AutoScrollSelectionRow(
                                items = snoozeOptions,
                                selectedIndex = snoozeOptions.indexOf(preferences.defaultSnoozeMinutes).coerceAtLeast(0),
                                key = { _, m -> m }
                            ) { _, m ->
                                NothingSelectionChip(
                                    selected = preferences.defaultSnoozeMinutes == m,
                                    onClick = { onUpdatePreferences { it.copy(defaultSnoozeMinutes = m) } },
                                    label = "${m}m",
                                    unselectedColor = palette.background
                                )
                            }

                            Text("Max Ringing Duration", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            val maxRingingOptions = remember { listOf(60 to "1m", 180 to "3m", 300 to "5m", 600 to "10m") }
                            AutoScrollSelectionRow(
                                items = maxRingingOptions,
                                selectedIndex = maxRingingOptions.indexOfFirst { it.first == preferences.defaultMaxRingingSeconds }.coerceAtLeast(0),
                                key = { _, pair -> pair.first }
                            ) { _, (sec, lbl) ->
                                NothingSelectionChip(
                                    selected = preferences.defaultMaxRingingSeconds == sec,
                                    onClick = { onUpdatePreferences { it.copy(defaultMaxRingingSeconds = sec) } },
                                    label = lbl,
                                    unselectedColor = palette.background
                                )
                            }

                            SettingsToggleRow("Gradual volume by default", preferences.defaultGradualVolume) {
                                onUpdatePreferences { p -> p.copy(defaultGradualVolume = it) }
                            }
                            SettingsToggleRow("Full-screen AMOLED alarm preferred", preferences.defaultFullScreenPreferred) {
                                onUpdatePreferences { p -> p.copy(defaultFullScreenPreferred = it) }
                            }
                            SettingsToggleRow("Hide private note content on lock screen", preferences.hideLockedNotesOnLockScreen) {
                                onUpdatePreferences { p -> p.copy(hideLockedNotesOnLockScreen = it) }
                            }
                            SettingsToggleRow("Missed alarm notifications", preferences.missedAlarmNotificationsEnabled) {
                                onUpdatePreferences { p -> p.copy(missedAlarmNotificationsEnabled = it) }
                            }
                        }
                    }
                }

                // Hardware Controls, Screen Brightness & Flash Alerts
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Hardware & Alarm Display", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text("Hardware volume button behavior", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            AutoScrollSelectionRow(
                                items = HardwareVolumeBehavior.entries,
                                selectedIndex = HardwareVolumeBehavior.entries.indexOf(preferences.hardwareVolumeButtonBehavior).coerceAtLeast(0),
                                key = { _, b -> b.name }
                            ) { _, b ->
                                NothingSelectionChip(
                                    selected = preferences.hardwareVolumeButtonBehavior == b,
                                    onClick = { onUpdatePreferences { it.copy(hardwareVolumeButtonBehavior = b) } },
                                    label = b.label,
                                    unselectedColor = palette.background
                                )
                            }

                            Text("Alarm screen brightness", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            AutoScrollSelectionRow(
                                items = AlarmBrightnessMode.entries,
                                selectedIndex = AlarmBrightnessMode.entries.indexOf(preferences.alarmBrightnessMode).coerceAtLeast(0),
                                key = { _, m -> m.name }
                            ) { _, m ->
                                NothingSelectionChip(
                                    selected = preferences.alarmBrightnessMode == m,
                                    onClick = { onUpdatePreferences { it.copy(alarmBrightnessMode = m) } },
                                    label = m.label,
                                    unselectedColor = palette.background
                                )
                            }

                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Camera flash alert (optional)", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                                    Text(
                                        "Off by default. Uses slow <1 Hz rear torch pulse with accessibility caution.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Switch(
                                    checked = preferences.cameraFlashAlertEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable) showFlashWarningDialog = true
                                        else onUpdatePreferences { p -> p.copy(cameraFlashAlertEnabled = false) }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accentRed)
                                )
                            }
                        }
                    }
                }

                // Permissions, Diagnostics, History & Test
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Reliability & History", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            SettingsNavRow(
                                title = "Permission Center",
                                subtitle = "${permissionReport.requiredConfiguredCount}/${permissionReport.requiredTotalCount} required configured",
                                onClick = onOpenPermissions
                            )
                            SettingsNavRow(
                                title = "Alarm Diagnostics",
                                subtitle = "Status: ${permissionReport.overallHealth.label}",
                                onClick = onOpenHealthCenter
                            )
                            SettingsNavRow(
                                title = "Alarm History",
                                subtitle = "Retention: ${preferences.historyRetentionDays} days",
                                onClick = onOpenHistory
                            )
                            Text("History retention window", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            val retentionOptions = remember { listOf(7, 30, 90, 365) }
                            AutoScrollSelectionRow(
                                items = retentionOptions,
                                selectedIndex = retentionOptions.indexOf(preferences.historyRetentionDays).coerceAtLeast(0),
                                key = { _, d -> d }
                            ) { _, days ->
                                NothingSelectionChip(
                                    selected = preferences.historyRetentionDays == days,
                                    onClick = { onUpdatePreferences { it.copy(historyRetentionDays = days) } },
                                    label = "${days}d",
                                    unselectedColor = palette.background
                                )
                            }
                            OutlinedButton(
                                onClick = onTestAlarm,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.accentRed)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Run Live Test Alarm")
                            }
                        }
                    }
                }

                // Challenges, Strict Mode & Wake-Up Verification
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Challenges, Strict Mode & Verification", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            SettingsNavRow(
                                title = "Sensor Calibration & Practice",
                                subtitle = "Guided per-activity calibration and movement practice",
                                onClick = onOpenCalibration
                            )
                            SettingsNavRow(
                                title = "Sensor Diagnostic & Testing Mode",
                                subtitle = "Live raw telemetry, multi-axis graphs, and anti-cheat inspector",
                                onClick = onOpenSensorDiagnostics
                            )
                            if (isAlarmActive) {
                                Text(
                                    "Strict Mode & challenge pool are locked while an alarm is ringing.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.accentRed
                                )
                            }
                            SettingsToggleRow("Default Strict Mode for new alarms", preferences.defaultStrictMode, enabled = !isAlarmActive) {
                                onUpdatePreferences { p -> p.copy(defaultStrictMode = it) }
                            }
                            SettingsToggleRow("Default Wake-Up Verification", preferences.defaultWakeVerification) {
                                onUpdatePreferences { p -> p.copy(defaultWakeVerification = it) }
                            }
                            Text("Approved challenges for Random mode", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChallengeType.selectableSingleChallenges().forEachIndexed { idx, c ->
                                    val approved = preferences.isChallengeApprovedForRandom(c)
                                    NothingSelectionChip(
                                        selected = approved,
                                        onClick = {
                                            onUpdatePreferences { p ->
                                                p.copy(approvedRandomChallengesMask = p.approvedRandomChallengesMask xor (1 shl idx))
                                            }
                                        },
                                        label = c.title,
                                        enabled = !isAlarmActive,
                                        useAccentWhenSelected = true,
                                        unselectedColor = palette.background
                                    )
                                }
                            }
                        }
                    }
                }

                // Accessibility & Haptics
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Accessibility & Feedback", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            SettingsToggleRow("Reduced motion animations", preferences.reducedMotion) {
                                onUpdatePreferences { p -> p.copy(reducedMotion = it) }
                            }
                            SettingsToggleRow("Prefer low-impact alternatives", preferences.lowImpactModePreferred) {
                                onUpdatePreferences { p -> p.copy(lowImpactModePreferred = it) }
                            }
                            Text("Haptic feedback intensity: ${(preferences.hapticIntensity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            Slider(
                                value = preferences.hapticIntensity,
                                onValueChange = { onUpdatePreferences { p -> p.copy(hapticIntensity = it) } },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
                            )
                        }
                    }
                }

                // Data Management & Offline Privacy
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Privacy, App Lock & Offline Data", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "All alarms, notes, checklists, custom ringtone links, and diagnostics stay 100% local on your device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            SettingsNavRow(
                                title = "App & Locked Notes PIN",
                                subtitle = if (preferences.appLockPin.isBlank()) "Not set · Tap to set 4-digit PIN" else "PIN active · Protects app launch & locked notes",
                                onClick = { showPinDialog = true }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val exported = onExportJson()
                                            clipboard.setText(AnnotatedString(exported))
                                            showExportDialog = exported
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { showImportDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Button(
                                onClick = { showEraseDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Delete All Personal Data", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFlashWarningDialog) {
        AnimatedNothingDialog(onDismissRequest = { showFlashWarningDialog = false }) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = palette.accentRed)
                    Text("Photosensitive Warning", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }
                Text(
                    "Camera flash alerts pulse the rear LED slowly (< 1 Hz) when an alarm rings. Flashing lights can affect photosensitive individuals. Enable flash alerts?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showFlashWarningDialog = false }) { Text("Keep Off") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onUpdatePreferences { p -> p.copy(cameraFlashAlertEnabled = true) }
                            showFlashWarningDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                    ) { Text("Enable", color = Color.White) }
                }
            }
        }
    }

    if (showExportDialog != null) {
        AnimatedNothingDialog(onDismissRequest = { showExportDialog = null }) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Backup Exported & Copied", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text(
                    "Your full JSON backup has been copied to the clipboard (${showExportDialog!!.length} chars).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showExportDialog = null }) { Text("Done", color = palette.accentRed) }
                }
            }
        }
    }

    if (showImportDialog) {
        AnimatedNothingDialog(onDismissRequest = { showImportDialog = false }) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Import WakeMotion Backup", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                OutlinedTextField(
                    value = importInput,
                    onValueChange = { importInput = it },
                    label = { Text("Paste exported JSON") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = {
                        onImportJson(importInput)
                        showImportDialog = false
                        importInput = ""
                    }) { Text("Restore", color = palette.accentRed) }
                }
            }
        }
    }

    if (showEraseDialog) {
        AnimatedNothingDialog(onDismissRequest = { showEraseDialog = false }) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Delete All Data?", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text(
                    "This permanently deletes all alarms, notes, custom ringtone entries, history, and settings on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showEraseDialog = false }) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onClearAllData(); showEraseDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                    ) { Text("Erase Everything", color = Color.White) }
                }
            }
        }
    }

    if (showPinDialog) {
        AnimatedNothingDialog(onDismissRequest = { showPinDialog = false }) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.accentRed)
                    Text("App & Notes Lock PIN", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }
                Text(
                    "Enter a 4-digit PIN to lock app entry and protected private notes. Leave blank to remove the PIN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { next -> pinInput = next.filter(Char::isDigit).take(4) },
                    label = { Text("4-digit PIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = pinInput.isEmpty() || pinInput.length == 4,
                        onClick = {
                            onUpdatePreferences { p -> p.copy(appLockPin = pinInput) }
                            showPinDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                    ) { Text(if (pinInput.isEmpty()) "Clear PIN" else "Save PIN", color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun MotionSettingsCard(
    preferences: AppPreferences,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    var previewActive by remember { mutableStateOf(false) }

    val previewBg by animateColorAsState(
        targetValue = if (previewActive) palette.accentRed else Color(0xFF1E1E22),
        animationSpec = motion.uiTween(motion.toggleMs),
        label = "motion_preview_bg"
    )
    val previewScale by animateFloatAsState(
        targetValue = if (previewActive && motion.isAnimated) 1.04f else 1f,
        animationSpec = motion.snappySpring(),
        label = "motion_preview_scale"
    )

    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Animation, contentDescription = null, tint = palette.accentRed)
                Text("Motion & Animations", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }

            SettingsToggleRow("Enable application animations", preferences.animationsEnabled) {
                onUpdatePreferences { p -> p.copy(animationsEnabled = it) }
            }

            // Live Motion Preview Box
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.heroDarkCard,
                border = BorderStroke(1.dp, Color(0xFF28282E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("LIVE MOTION PREVIEW", style = MaterialTheme.typography.labelSmall, color = palette.accentRed)
                        Text(
                            text = "${preferences.animationSpeedPreset.label} · ${(preferences.animationIntensity * 100).toInt()}% intensity",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = previewBg,
                        modifier = Modifier
                            .scale(previewScale)
                            .clip(RoundedCornerShape(50))
                            .motionClickable(performHaptic = true) { previewActive = !previewActive }
                            .testTag("motion_preview_chip")
                    ) {
                        Text(
                            text = if (previewActive) "Active" else "Tap Test",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = preferences.animationsEnabled,
                enter = if (motion.isAnimated) expandVertically() + fadeIn() else fadeIn(tween(0)),
                exit = if (motion.isAnimated) shrinkVertically() + fadeOut() else fadeOut(tween(0))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Animation Speed Preset", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    AutoScrollSelectionRow(
                        items = AnimationSpeedPreset.entries,
                        selectedIndex = AnimationSpeedPreset.entries.indexOf(preferences.animationSpeedPreset).coerceAtLeast(0),
                        key = { _, p -> p.name }
                    ) { _, preset ->
                        NothingSelectionChip(
                            selected = preferences.animationSpeedPreset == preset,
                            onClick = { onUpdatePreferences { p -> p.copy(animationSpeedPreset = preset) } },
                            label = preset.label,
                            unselectedColor = palette.background
                        )
                    }

                    Text("Motion Intensity: ${(preferences.animationIntensity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    Slider(
                        value = preferences.animationIntensity,
                        onValueChange = { onUpdatePreferences { p -> p.copy(animationIntensity = it) } },
                        valueRange = 0.4f..1.2f,
                        colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
                    )

                    SettingsToggleRow("Screen transitions", preferences.screenTransitionsEnabled) {
                        onUpdatePreferences { p -> p.copy(screenTransitionsEnabled = it) }
                    }
                    SettingsToggleRow("Shared element transitions", preferences.sharedElementTransitionsEnabled) {
                        onUpdatePreferences { p -> p.copy(sharedElementTransitionsEnabled = it) }
                    }
                    SettingsToggleRow("Button & card press feedback", preferences.buttonFeedbackEnabled) {
                        onUpdatePreferences { p -> p.copy(buttonFeedbackEnabled = it) }
                    }
                    SettingsToggleRow("Gesture & drag physics", preferences.gestureAnimationsEnabled) {
                        onUpdatePreferences { p -> p.copy(gestureAnimationsEnabled = it) }
                    }
                    SettingsToggleRow("Staggered list entrances", preferences.listAnimationsEnabled) {
                        onUpdatePreferences { p -> p.copy(listAnimationsEnabled = it) }
                    }
                    SettingsToggleRow("Ambient indicator motion", preferences.ambientAnimationsEnabled) {
                        onUpdatePreferences { p -> p.copy(ambientAnimationsEnabled = it) }
                    }
                    SettingsToggleRow("Follow system animator scale", preferences.followSystemAnimationPreferences) {
                        onUpdatePreferences { p -> p.copy(followSystemAnimationPreferences = it) }
                    }
                    SettingsToggleRow("Performance mode (low overhead)", preferences.performanceMode) {
                        onUpdatePreferences { p -> p.copy(performanceMode = it) }
                    }
                    SettingsToggleRow("Haptic motion feedback", preferences.hapticFeedbackEnabled) {
                        onUpdatePreferences { p -> p.copy(hapticFeedbackEnabled = it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalWakePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accentRed)
        )
    }
}

@Composable
private fun SettingsNavRow(title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalWakePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .motionClickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textSecondary)
    }
}

@Composable
fun WakeUpVerificationScreen(
    responseSeconds: Int,
    attempt: Int,
    onConfirmAwake: () -> Unit,
    onTimeoutFollowUp: () -> Unit
) {
    val palette = LocalWakePalette.current
    var remaining by remember(responseSeconds) { mutableIntStateOf(responseSeconds.coerceAtLeast(15)) }

    LaunchedEffect(attempt) {
        while (remaining > 0) {
            delay(1000L)
            remaining--
        }
        onTimeoutFollowUp()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.heroDarkCard)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.accentRed, modifier = Modifier.size(64.dp))
            Text("WAKE-UP VERIFICATION", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
            Text("Are you still awake?", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Text(
                "Tap confirm within ${remaining}s or a follow-up alarm challenge will trigger.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFC8C8D0)
            )
            Button(
                onClick = onConfirmAwake,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) {
                Text("I Am Awake", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
