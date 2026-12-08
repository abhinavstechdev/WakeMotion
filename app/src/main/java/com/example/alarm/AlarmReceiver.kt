package com.example.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.WakeMotionApp
import com.example.data.local.AlarmHistoryEntity
import com.example.domain.model.AlarmOutcome
import com.example.domain.model.ChallengeType
import com.example.domain.model.ReminderType
import com.example.widgets.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        val snoozeCount = intent.getIntExtra(EXTRA_SNOOZE_COUNT, 0)
        val scheduledAt = intent.getLongExtra(EXTRA_SCHEDULED_AT, System.currentTimeMillis())

        when (intent.action) {
            ACTION_WAKE_VERIFICATION -> {
                val verifyAttempt = intent.getIntExtra(EXTRA_VERIFY_ATTEMPT, 1)
                val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                    action = AlarmForegroundService.ACTION_START_WAKE_CHECK
                    putExtra(EXTRA_ALARM_ID, alarmId)
                    putExtra(EXTRA_SCHEDULED_AT, scheduledAt)
                    putExtra(EXTRA_VERIFY_ATTEMPT, verifyAttempt)
                }
                ContextCompat.startForegroundService(context, serviceIntent)
            }

            ACTION_TRIGGER_ALARM, ACTION_TEST_ALARM -> {
                val isTest = intent.action == ACTION_TEST_ALARM
                val verifyAttempt = intent.getIntExtra(EXTRA_VERIFY_ATTEMPT, 1)

                if (isTest) {
                    startForegroundAlarm(context, alarmId, snoozeCount, scheduledAt, true, false, verifyAttempt)
                    return
                }

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as WakeMotionApp
                        val alarm = if (alarmId > 0L) app.repository.getAlarmById(alarmId) else null
                        if (alarm == null) {
                            startForegroundAlarm(context, alarmId, snoozeCount, scheduledAt, false, false, 1)
                            return@launch
                        }

                        // Clear snooze timestamp once fired
                        if (alarm.snoozedUntilMillis != null) {
                            app.repository.saveAlarm(alarm.copy(snoozedUntilMillis = null))
                        }

                        when (alarm.reminderType) {
                            ReminderType.ALARM,
                            ReminderType.STANDALONE_ALARM,
                            ReminderType.COUNTDOWN -> {
                                startForegroundAlarm(context, alarmId, snoozeCount, scheduledAt, false, false, 1)
                            }
                            ReminderType.STANDARD,
                            ReminderType.SILENT,
                            ReminderType.PERSISTENT,
                            ReminderType.CHECKLIST -> {
                                postReminderNotification(context, app, alarm, scheduledAt)
                                handleNextRecurrence(app, alarm)
                                WidgetUpdater.refreshAll(context)
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_NOTIF_DISMISS -> {
                val activeSession = ActiveAlarmSessionHolder.session.value
                if (activeSession.isActive &&
                    (activeSession.strictMode || activeSession.dismissalMethod != com.example.domain.model.DismissalMethod.TAP)
                ) {
                    // Never allow notification action to bypass an active challenge or strict mode
                    val ringIntent = Intent(context, AlarmRingingActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    runCatching { context.startActivity(ringIntent) }
                    return
                }

                AlarmForegroundService.stop(context)
                cancelReminderNotification(context, alarmId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as WakeMotionApp
                        val alarm = app.repository.getAlarmById(alarmId)
                        if (alarm != null) {
                            val note = alarm.noteId?.let { app.repository.getNoteById(it) }
                            app.repository.recordHistory(
                                AlarmHistoryEntity(
                                    alarmId = alarm.id,
                                    alarmLabel = alarm.label,
                                    outcome = AlarmOutcome.DISMISSED,
                                    challengeType = alarm.challengeType,
                                    scheduledTimeMillis = scheduledAt,
                                    actualTriggerMillis = System.currentTimeMillis(),
                                    isPrivateNote = note?.isLocked == true
                                )
                            )
                            WidgetUpdater.refreshAll(context)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_NOTIF_SNOOZE -> {
                AlarmForegroundService.stop(context)
                cancelReminderNotification(context, alarmId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as WakeMotionApp
                        val alarm = app.repository.getAlarmById(alarmId)
                        if (alarm != null && !alarm.snoozeDisabled &&
                            (alarm.unlimitedSnooze || alarm.snoozeCountUsed < alarm.maxSnoozeCount)
                        ) {
                            val target = app.alarmScheduler.computeSnoozeTargetMillis(alarm)
                            val nextUsed = alarm.snoozeCountUsed + 1
                            app.repository.saveAlarm(
                                alarm.copy(
                                    isEnabled = true,
                                    snoozedUntilMillis = target,
                                    snoozeCountUsed = nextUsed
                                )
                            )
                            app.alarmScheduler.scheduleSnoozeAt(alarm.id, target, nextUsed)
                            app.repository.recordHistory(
                                AlarmHistoryEntity(
                                    alarmId = alarm.id,
                                    alarmLabel = alarm.label,
                                    outcome = AlarmOutcome.SNOOZED,
                                    challengeType = alarm.challengeType,
                                    scheduledTimeMillis = scheduledAt,
                                    actualTriggerMillis = System.currentTimeMillis()
                                )
                            )
                            WidgetUpdater.refreshAll(context)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_NOTIF_COMPLETE -> {
                AlarmForegroundService.stop(context)
                cancelReminderNotification(context, alarmId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as WakeMotionApp
                        val alarm = app.repository.getAlarmById(alarmId)
                        if (alarm != null) {
                            app.alarmScheduler.cancelAlarm(alarm.id)
                            app.repository.setAlarmCompleted(alarm.id, completed = true)
                            val note = alarm.noteId?.let { app.repository.getNoteById(it) }
                            app.repository.recordHistory(
                                AlarmHistoryEntity(
                                    alarmId = alarm.id,
                                    alarmLabel = alarm.label,
                                    outcome = AlarmOutcome.COMPLETED,
                                    challengeType = alarm.challengeType,
                                    scheduledTimeMillis = scheduledAt,
                                    actualTriggerMillis = System.currentTimeMillis(),
                                    isPrivateNote = note?.isLocked == true
                                )
                            )
                            WidgetUpdater.refreshAll(context)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_NOTIF_RESCHEDULE -> {
                AlarmForegroundService.stop(context)
                cancelReminderNotification(context, alarmId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as WakeMotionApp
                        val alarm = app.repository.getAlarmById(alarmId)
                        if (alarm != null) {
                            val target = System.currentTimeMillis() + 60 * 60_000L
                            app.repository.saveAlarm(alarm.copy(isEnabled = true, snoozedUntilMillis = target))
                            app.alarmScheduler.scheduleSnoozeAt(alarm.id, target, alarm.snoozeCountUsed)
                            WidgetUpdater.refreshAll(context)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun startForegroundAlarm(
        context: Context,
        alarmId: Long,
        snoozeCount: Int,
        scheduledAt: Long,
        isTest: Boolean,
        isVerify: Boolean,
        verifyAttempt: Int
    ) {
        val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_START_ALARM
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(EXTRA_SCHEDULED_AT, scheduledAt)
            putExtra(EXTRA_IS_TEST, isTest)
            putExtra(EXTRA_IS_VERIFICATION, isVerify)
            putExtra(EXTRA_VERIFY_ATTEMPT, verifyAttempt)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    private suspend fun postReminderNotification(
        context: Context,
        app: WakeMotionApp,
        alarm: com.example.data.local.AlarmEntity,
        scheduledAt: Long
    ) {
        AlarmForegroundService.ensureNotificationChannel(context)
        val note = alarm.noteId?.let { app.repository.getNoteById(it) }
        val isPrivate = note?.isLocked == true && alarm.hidePrivateContentOnLockScreen
        val bodyText = when {
            isPrivate -> "Private reminder · Unlock app to view note"
            alarm.reminderType == ReminderType.CHECKLIST && note != null ->
                "${note.unfinishedCount()} unfinished checklist items in ${note.title}"
            note != null -> "${note.title}${if (alarm.description.isNotBlank()) " — ${alarm.description}" else ""}"
            alarm.description.isNotBlank() -> alarm.description
            else -> "${alarm.category.label} · ${alarm.priority.label} priority"
        }

        val channelId = when (alarm.reminderType) {
            ReminderType.SILENT -> AlarmForegroundService.SILENT_CHANNEL_ID
            ReminderType.PERSISTENT -> AlarmForegroundService.PERSISTENT_CHANNEL_ID
            else -> AlarmForegroundService.REMINDER_CHANNEL_ID
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_WIDGET_ROUTE, MainActivity.WIDGET_ROUTE_NOTES)
            alarm.noteId?.let { putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, it) }
        }
        val openAppPi = PendingIntent.getActivity(
            context, (alarm.id + 1000).toInt(), openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPi = actionPi(context, ACTION_NOTIF_DISMISS, alarm.id, scheduledAt, 2000)
        val snoozePi = actionPi(context, ACTION_NOTIF_SNOOZE, alarm.id, scheduledAt, 3000)
        val completePi = actionPi(context, ACTION_NOTIF_COMPLETE, alarm.id, scheduledAt, 4000)
        val reschedulePi = actionPi(context, ACTION_NOTIF_RESCHEDULE, alarm.id, scheduledAt, 5000)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(alarm.label)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setContentIntent(openAppPi)
            .setAutoCancel(alarm.reminderType != ReminderType.PERSISTENT)
            .setOngoing(alarm.reminderType == ReminderType.PERSISTENT)
            .setVisibility(if (isPrivate) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "Complete", completePi)
            .addAction(0, "Snooze", snoozePi)

        if (alarm.reminderType == ReminderType.CHECKLIST || alarm.noteId != null) {
            builder.addAction(0, if (alarm.reminderType == ReminderType.CHECKLIST) "View Checklist" else "Open Note", openAppPi)
        } else {
            builder.addAction(0, "Reschedule +1h", reschedulePi)
        }
        builder.setDeleteIntent(dismissPi)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify((REMINDER_NOTIF_OFFSET + alarm.id).toInt(), builder.build())

        val delaySec = ((System.currentTimeMillis() - scheduledAt).coerceAtLeast(0L) / 1000L).toInt()
        app.repository.recordHistory(
            AlarmHistoryEntity(
                alarmId = alarm.id,
                alarmLabel = alarm.label,
                outcome = AlarmOutcome.DISMISSED,
                challengeType = ChallengeType.SHAKE,
                scheduledTimeMillis = scheduledAt,
                actualTriggerMillis = System.currentTimeMillis(),
                deliveryDelaySeconds = delaySec,
                isPrivateNote = isPrivate
            )
        )
    }

    private suspend fun handleNextRecurrence(app: WakeMotionApp, alarm: com.example.data.local.AlarmEntity) {
        val nextOcc = alarm.occurrencesCompleted + 1
        if (alarm.isRepeating()) {
            val updated = alarm.copy(occurrencesCompleted = nextOcc, triggerEpochMillisOverride = null)
            app.repository.saveAlarm(updated)
            app.alarmScheduler.scheduleAlarm(updated)
        } else {
            app.repository.setAlarmEnabled(alarm.id, false)
        }
    }

    private fun actionPi(context: Context, action: String, alarmId: Long, scheduledAt: Long, reqBase: Int): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_SCHEDULED_AT, scheduledAt)
        }
        return PendingIntent.getBroadcast(
            context, (reqBase + alarmId).toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancelReminderNotification(context: Context, alarmId: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel((REMINDER_NOTIF_OFFSET + alarmId).toInt())
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.wakemotion.ACTION_TRIGGER_ALARM"
        const val ACTION_TEST_ALARM = "com.example.wakemotion.ACTION_TEST_ALARM"
        const val ACTION_WAKE_VERIFICATION = "com.example.wakemotion.ACTION_WAKE_VERIFICATION"

        const val ACTION_NOTIF_DISMISS = "com.example.wakemotion.ACTION_NOTIF_DISMISS"
        const val ACTION_NOTIF_SNOOZE = "com.example.wakemotion.ACTION_NOTIF_SNOOZE"
        const val ACTION_NOTIF_COMPLETE = "com.example.wakemotion.ACTION_NOTIF_COMPLETE"
        const val ACTION_NOTIF_RESCHEDULE = "com.example.wakemotion.ACTION_NOTIF_RESCHEDULE"

        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
        const val EXTRA_SCHEDULED_AT = "extra_scheduled_at"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val EXTRA_IS_VERIFICATION = "extra_is_verification"
        const val EXTRA_VERIFY_ATTEMPT = "extra_verify_attempt"
        private const val REMINDER_NOTIF_OFFSET = 10_000L
    }
}

class BootAndTimeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val relevant = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == "android.intent.action.QUICKBOOT_POWERON"

        if (!relevant) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as WakeMotionApp
                app.alarmScheduler.rescheduleAll(app.repository)
                WidgetUpdater.refreshAll(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
