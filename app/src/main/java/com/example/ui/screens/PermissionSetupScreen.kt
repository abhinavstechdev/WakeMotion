package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOff
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.alarm.PermissionActionType
import com.example.alarm.PermissionAuditReport
import com.example.alarm.PermissionCheckStatus
import com.example.alarm.PermissionItem
import com.example.alarm.PermissionStatusManager
import com.example.ui.components.BentoCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.staggeredEntrance

@Composable
fun PermissionSetupScreen(
    report: PermissionAuditReport,
    fromSettings: Boolean,
    reducedMotion: Boolean,
    onRefreshPermissions: () -> Unit,
    onTestAlarm: () -> Unit,
    onCompleteSetup: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalWakePalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionManager = PermissionStatusManager(context)

    // Auto-refresh all permission statuses every time user returns from system settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val activityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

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
            // Top App Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (fromSettings) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("permissions_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(start = if (fromSettings) 4.dp else 8.dp)) {
                    Text(
                        text = if (fromSettings) "Permission Center" else "Alarm Readiness Setup",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${report.requiredConfiguredCount} of ${report.requiredTotalCount} required permissions configured",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentRed
                    )
                }
                if (!fromSettings) {
                    TextButton(
                        onClick = onCompleteSetup,
                        modifier = Modifier.testTag("permissions_exit_button")
                    ) {
                        Text(if (report.allRequiredGranted) "Finish" else "Skip for now", color = palette.textSecondary)
                    }
                }
            }

            val motion = LocalMotionSpec.current
            val progressTarget = if (report.requiredTotalCount == 0) 1f
            else report.requiredConfiguredCount.toFloat() / report.requiredTotalCount.toFloat()
            val animProgress by animateFloatAsState(
                targetValue = progressTarget,
                animationSpec = motion.uiTween(motion.sharedElementMs),
                label = "permission_progress"
            )

            // Progress Bar
            LinearProgressIndicator(
                progress = { animProgress },
                color = palette.accentRed,
                trackColor = palette.cardSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(report.items, key = { _, it -> it.id }) { idx, item ->
                    PermissionCard(
                        item = item,
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .then(if (motion.isAnimated && motion.listAnimationsEnabled) Modifier.animateItem() else Modifier)
                            .staggeredEntrance(idx),
                        onGrantClick = {
                            when (item.actionType) {
                                PermissionActionType.RUNTIME_POST_NOTIFICATIONS -> {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                                PermissionActionType.RUNTIME_ACTIVITY_RECOGNITION -> {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        activityLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                    }
                                }
                                PermissionActionType.NONE -> Unit
                                else -> {
                                    val intent = permissionManager.buildIntentForAction(item.actionType)
                                    if (intent != null) {
                                        runCatching { context.startActivity(intent) }.onFailure {
                                            permissionManager.buildIntentForAction(PermissionActionType.SETTINGS_APP_DETAILS)
                                                ?.let { fallback -> runCatching { context.startActivity(fallback) } }
                                        }
                                    }
                                }
                            }
                        }
                    )
                }

                item {
                    BentoCard(
                        containerColor = palette.heroDarkCard,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "VERIFY ALARM RELIABILITY",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentRed
                            )
                            Text(
                                text = "Run a live Test Alarm to verify sound, vibration, lock-screen display, and sensor detection.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD0D0D6)
                            )
                            Button(
                                onClick = onTestAlarm,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("permissions_test_alarm_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Alarm Now", color = Color.White)
                            }
                        }
                    }
                }
            }

            // Bottom Primary CTA (stays active until user completes or explicitly exits)
            val ctaBg by animateColorAsState(
                targetValue = if (report.allRequiredGranted) palette.heroDarkCard else palette.cardSecondary,
                animationSpec = motion.uiTween(motion.cardInteractionMs),
                label = "perm_cta_bg"
            )
            val ctaFg by animateColorAsState(
                targetValue = if (report.allRequiredGranted) Color.White else palette.textPrimary,
                animationSpec = motion.uiTween(motion.cardInteractionMs),
                label = "perm_cta_fg"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Button(
                    onClick = {
                        if (fromSettings) onBack() else onCompleteSetup()
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ctaBg,
                        contentColor = ctaFg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("permissions_continue_button")
                ) {
                    if (report.allRequiredGranted) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.successGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (fromSettings) "Done" else "Continue to Dashboard")
                    } else {
                        Text(if (fromSettings) "Back to Settings" else "Continue Anyway (${report.requiredConfiguredCount}/${report.requiredTotalCount})")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    item: PermissionItem,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    onGrantClick: () -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val (statusTextColor, statusBgColor) = when (item.status) {
        PermissionCheckStatus.GRANTED -> palette.successGreen to palette.successGreen.copy(alpha = 0.14f)
        PermissionCheckStatus.MISSING, PermissionCheckStatus.ACTION_REQUIRED -> palette.accentRed to palette.accentRedSoft
        PermissionCheckStatus.RESTRICTED -> palette.warningAmber to palette.warningAmber.copy(alpha = 0.16f)
        PermissionCheckStatus.NOT_REQUIRED -> palette.textSecondary to palette.background
    }

    BentoCard(
        containerColor = palette.cardSecondary,
        reducedMotion = reducedMotion,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = permissionIconFor(item.id),
                    contentDescription = item.title,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    text = item.status.label,
                    textColor = statusTextColor,
                    backgroundColor = statusBgColor
                )
            }

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            AnimatedVisibility(
                visible = item.status != PermissionCheckStatus.GRANTED && item.status != PermissionCheckStatus.NOT_REQUIRED,
                enter = if (motion.isAnimated) expandVertically() + fadeIn() else fadeIn(androidx.compose.animation.core.tween(0)),
                exit = if (motion.isAnimated) shrinkVertically() + fadeOut() else fadeOut(androidx.compose.animation.core.tween(0))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "If denied: ${item.impactIfDenied}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accentRed
                    )
                    Text(
                        text = item.manualInstructions,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    if (item.actionType != PermissionActionType.NONE) {
                        OutlinedButton(
                            onClick = onGrantClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("grant_permission_${item.id}")
                        ) {
                            Text("Grant / Configure", color = palette.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

private fun permissionIconFor(id: String): ImageVector = when (id) {
    "exact_alarm" -> Icons.Rounded.AlarmOn
    "notifications" -> Icons.Rounded.NotificationsActive
    "activity_recognition" -> Icons.Rounded.Sensors
    "full_screen_intent" -> Icons.Rounded.Fullscreen
    "battery_optimization" -> Icons.Rounded.BatteryChargingFull
    "boot_wake_lock" -> Icons.Rounded.RestartAlt
    "dnd_access" -> Icons.Rounded.DoNotDisturbOff
    else -> Icons.Rounded.Tune
}
