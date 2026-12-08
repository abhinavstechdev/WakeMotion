package com.example.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

enum class PermissionCheckStatus(val label: String) {
    GRANTED("Granted"),
    MISSING("Missing"),
    RESTRICTED("Restricted"),
    NOT_REQUIRED("Not required"),
    ACTION_REQUIRED("Action required")
}

enum class AlarmHealthStatus(val label: String) {
    READY("Ready"),
    NEEDS_ATTENTION("Needs attention"),
    RESTRICTED("Restricted")
}

enum class PermissionActionType {
    RUNTIME_POST_NOTIFICATIONS,
    RUNTIME_ACTIVITY_RECOGNITION,
    SETTINGS_EXACT_ALARM,
    SETTINGS_FULL_SCREEN_INTENT,
    SETTINGS_BATTERY_OPTIMIZATION,
    SETTINGS_DND_POLICY,
    SETTINGS_APP_DETAILS,
    NONE
}

data class PermissionItem(
    val id: String,
    val title: String,
    val description: String,
    val manualInstructions: String,
    val impactIfDenied: String,
    val isRequired: Boolean,
    val status: PermissionCheckStatus,
    val actionType: PermissionActionType
)

data class PermissionAuditReport(
    val items: List<PermissionItem>,
    val requiredConfiguredCount: Int,
    val requiredTotalCount: Int,
    val overallHealth: AlarmHealthStatus,
    val manufacturerName: String
) {
    val allRequiredGranted: Boolean
        get() = requiredConfiguredCount >= requiredTotalCount
}

class PermissionStatusManager(private val context: Context) {

    fun audit(hasBypassDndAlarm: Boolean = false): PermissionAuditReport {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Android" }

        val items = mutableListOf<PermissionItem>()

        // 1. Exact Alarm Scheduling
        val exactGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true
        items += PermissionItem(
            id = "exact_alarm",
            title = "Exact Alarm Scheduling",
            description = "Allows alarms and reminders to fire at the exact scheduled second even when idle.",
            manualInstructions = "Open Alarms & reminders in system settings and enable 'Allow setting alarms and reminders'.",
            impactIfDenied = "Alarms may fire late or be batched by Android Doze.",
            isRequired = true,
            status = if (exactGranted) PermissionCheckStatus.GRANTED else PermissionCheckStatus.ACTION_REQUIRED,
            actionType = PermissionActionType.SETTINGS_EXACT_ALARM
        )

        // 2. Notifications
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        items += PermissionItem(
            id = "notifications",
            title = "Notifications",
            description = "Required to display active alarm controls, reminder actions, and snooze controls.",
            manualInstructions = "Allow notifications in System Settings > Apps > Notifications.",
            impactIfDenied = "Reminder alerts and lock-screen notifications cannot appear.",
            isRequired = true,
            status = if (notifGranted) PermissionCheckStatus.GRANTED else PermissionCheckStatus.MISSING,
            actionType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) PermissionActionType.RUNTIME_POST_NOTIFICATIONS else PermissionActionType.SETTINGS_APP_DETAILS
        )

        // 3. Full-Screen Alarm Access
        val fullScreenStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (notificationManager.canUseFullScreenIntent()) PermissionCheckStatus.GRANTED
            else PermissionCheckStatus.ACTION_REQUIRED
        } else {
            PermissionCheckStatus.GRANTED
        }
        items += PermissionItem(
            id = "full_screen_intent",
            title = "Full-Screen Alarm Access",
            description = "Displays the full-screen AMOLED alarm interface over the lock screen.",
            manualInstructions = "Enable 'Full screen notifications' under Special app access.",
            impactIfDenied = "Alarms fall back to high-priority notifications instead of opening full screen.",
            isRequired = true,
            status = fullScreenStatus,
            actionType = PermissionActionType.SETTINGS_FULL_SCREEN_INTENT
        )

        // 4. Physical Activity Recognition
        val activityGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        items += PermissionItem(
            id = "activity_recognition",
            title = "Physical Activity Recognition",
            description = "Enables hardware step verification for Walk, Run, and Stairs challenges.",
            manualInstructions = "Allow Physical activity permission in App Permissions.",
            impactIfDenied = "Hardware step counter is unavailable; motion challenges fall back to accelerometer.",
            isRequired = true,
            status = if (activityGranted) PermissionCheckStatus.GRANTED else PermissionCheckStatus.MISSING,
            actionType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                PermissionActionType.RUNTIME_ACTIVITY_RECOGNITION
            } else PermissionActionType.NONE
        )

        // 5. Battery Optimization & Background Restrictions
        val ignoringBattery = powerManager.isIgnoringBatteryOptimizations(context.packageName)
        items += PermissionItem(
            id = "battery_optimization",
            title = "Battery & Background Access",
            description = "Prevents Android Doze and background restrictions from delaying alarm playback.",
            manualInstructions = "Select 'Unrestricted' under Battery usage in App Info.",
            impactIfDenied = "Background execution may be throttled when screen is off.",
            isRequired = true,
            status = if (ignoringBattery) PermissionCheckStatus.GRANTED else PermissionCheckStatus.RESTRICTED,
            actionType = PermissionActionType.SETTINGS_BATTERY_OPTIMIZATION
        )

        // 6. Audio Playback & Vibration Hardware
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        items += PermissionItem(
            id = "audio_vibration",
            title = "Audio Playback & Vibration",
            description = "Hardware alarm audio stream and vibrator availability check.",
            manualInstructions = "Ensure media/alarm volume is audible when using sound alarms.",
            impactIfDenied = "Vibration hardware not present on this device.",
            isRequired = false,
            status = if (vib.hasVibrator()) PermissionCheckStatus.GRANTED else PermissionCheckStatus.NOT_REQUIRED,
            actionType = PermissionActionType.NONE
        )

        // 7. Do Not Disturb Access
        val dndGranted = notificationManager.isNotificationPolicyAccessGranted
        items += PermissionItem(
            id = "dnd_access",
            title = "Do Not Disturb Access",
            description = if (hasBypassDndAlarm) {
                "Needed because one or more alarms have 'Bypass Do Not Disturb' enabled."
            } else {
                "Allows alarms with DND bypass enabled to break through silent or Do Not Disturb mode."
            },
            manualInstructions = "Open System Settings > Do Not Disturb access and enable WakeMotion.",
            impactIfDenied = "Alarms with Bypass DND enabled may be muted or suppressed while Do Not Disturb is active.",
            isRequired = hasBypassDndAlarm,
            status = when {
                dndGranted -> PermissionCheckStatus.GRANTED
                hasBypassDndAlarm -> PermissionCheckStatus.ACTION_REQUIRED
                else -> PermissionCheckStatus.MISSING
            },
            actionType = PermissionActionType.SETTINGS_DND_POLICY
        )

        // 8. Device-specific OEM Background Restrictions
        val isAggressiveOem = manufacturer.lowercase().let { m ->
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ||
                m.contains("oppo") || m.contains("realme") || m.contains("vivo") ||
                m.contains("huawei") || m.contains("honor") || m.contains("oneplus") ||
                m.contains("samsung")
        }
        items += PermissionItem(
            id = "oem_background",
            title = "$manufacturer Background Rules",
            description = if (isAggressiveOem) {
                "$manufacturer devices may pause background apps overnight unless Auto-Start / Unrestricted Battery is set."
            } else {
                "Standard Android background execution policy."
            },
            manualInstructions = "Open App Info > Battery / Auto-start and enable unrestricted background execution.",
            impactIfDenied = "OEM task killers may delay alarms if swiped from recents.",
            isRequired = false,
            status = if (isAggressiveOem) PermissionCheckStatus.ACTION_REQUIRED else PermissionCheckStatus.NOT_REQUIRED,
            actionType = if (isAggressiveOem) PermissionActionType.SETTINGS_APP_DETAILS else PermissionActionType.NONE
        )

        val requiredItems = items.filter { it.isRequired }
        val configuredCount = requiredItems.count { it.status == PermissionCheckStatus.GRANTED }
        val health = when {
            !exactGranted || !notifGranted -> AlarmHealthStatus.RESTRICTED
            configuredCount < requiredItems.size -> AlarmHealthStatus.NEEDS_ATTENTION
            else -> AlarmHealthStatus.READY
        }

        return PermissionAuditReport(
            items = items,
            requiredConfiguredCount = configuredCount,
            requiredTotalCount = requiredItems.size,
            overallHealth = health,
            manufacturerName = manufacturer
        )
    }

    fun buildIntentForAction(actionType: PermissionActionType): Intent? {
        val pkgUri = Uri.parse("package:${context.packageName}")
        return when (actionType) {
            PermissionActionType.SETTINGS_EXACT_ALARM -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri)
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
                }
            }
            PermissionActionType.SETTINGS_FULL_SCREEN_INTENT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkgUri)
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
                }
            }
            PermissionActionType.SETTINGS_BATTERY_OPTIMIZATION -> {
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri)
            }
            PermissionActionType.SETTINGS_DND_POLICY -> {
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            }
            PermissionActionType.SETTINGS_APP_DETAILS -> {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
            }
            else -> null
        }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
