package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.AlarmEntity
import com.example.data.repository.WakeMotionRepository
import com.example.domain.model.ReminderType
import java.util.Calendar

sealed class ScheduleResult {
    data class Scheduled(val triggerAtMillis: Long, val usedExactClock: Boolean) : ScheduleResult()
    data object DisabledOrPassed : ScheduleResult()
    data class WarningFallback(val triggerAtMillis: Long, val reason: String) : ScheduleResult()
    data class Failed(val reason: String) : ScheduleResult()
}

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAlarm(alarm: AlarmEntity): ScheduleResult {
        cancelAlarm(alarm.id)
        if (!alarm.isEnabled || alarm.isCompleted) return ScheduleResult.DisabledOrPassed

        val triggerMillis = WakeMotionRepository.computeNextTriggerMillis(alarm)
            ?: return ScheduleResult.DisabledOrPassed

        val pendingIntent = buildTriggerPendingIntent(
            alarmId = alarm.id,
            snoozeCount = alarm.snoozeCountUsed,
            scheduledAtMillis = triggerMillis
        )
        val showAppIntent = PendingIntent.getActivity(
            context,
            alarm.id.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else true

            val isFullAlarm = alarm.reminderType == ReminderType.ALARM ||
                alarm.reminderType == ReminderType.STANDALONE_ALARM ||
                alarm.reminderType == ReminderType.COUNTDOWN

            if (canExact) {
                if (isFullAlarm) {
                    val clockInfo = AlarmManager.AlarmClockInfo(triggerMillis, showAppIntent)
                    alarmManager.setAlarmClock(clockInfo, pendingIntent)
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
                }
                ScheduleResult.Scheduled(triggerMillis, usedExactClock = true)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
                ScheduleResult.WarningFallback(
                    triggerAtMillis = triggerMillis,
                    reason = "Exact alarm permission is not granted; scheduled with inexact fallback."
                )
            }
        } catch (se: SecurityException) {
            ScheduleResult.Failed("SecurityException scheduling alarm: ${se.message}")
        } catch (e: Exception) {
            ScheduleResult.Failed("Unable to schedule alarm: ${e.message}")
        }
    }

    fun computeSnoozeTargetMillis(
        alarm: AlarmEntity,
        customMinutes: Int? = null,
        untilTomorrow: Boolean = false,
        specificHourMinute: Pair<Int, Int>? = null
    ): Long {
        val now = System.currentTimeMillis()
        if (untilTomorrow) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, alarm.hour)
                set(Calendar.MINUTE, alarm.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        if (specificHourMinute != null) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, specificHourMinute.first)
                set(Calendar.MINUTE, specificHourMinute.second)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
            return cal.timeInMillis
        }
        val baseMins = customMinutes ?: alarm.snoozeDurationMinutes.coerceAtLeast(1)
        val effectiveMins = if (alarm.escalatingSnooze) {
            baseMins * (1 + alarm.snoozeCountUsed.coerceAtLeast(0))
        } else {
            baseMins
        }
        return now + effectiveMins * 60_000L
    }

    fun scheduleSnoozeAt(alarmId: Long, triggerMillis: Long, nextSnoozeCount: Int) {
        // Cancel existing pending trigger first to prevent duplicate alarms
        cancelAlarm(alarmId)
        val pi = buildTriggerPendingIntent(alarmId, snoozeCount = nextSnoozeCount, scheduledAtMillis = triggerMillis)
        val showAppIntent = PendingIntent.getActivity(
            context,
            (alarmId + 50_000).toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMillis, showAppIntent), pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
        }
    }

    fun scheduleSnooze(alarmId: Long, snoozeMinutes: Int, nextSnoozeCount: Int) {
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        scheduleSnoozeAt(alarmId, triggerMillis, nextSnoozeCount)
    }

    fun scheduleWakeUpVerification(alarmId: Long, delayMinutes: Int, attempt: Int) {
        val triggerMillis = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_WAKE_VERIFICATION
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmReceiver.EXTRA_VERIFY_ATTEMPT, attempt)
            putExtra(AlarmReceiver.EXTRA_SCHEDULED_AT, triggerMillis)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            (alarmId + 90_000 + attempt).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
        }
    }

    fun cancelWakeUpVerification(alarmId: Long) {
        for (attempt in 1..5) {
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_WAKE_VERIFICATION
            }
            val pi = PendingIntent.getBroadcast(
                context,
                (alarmId + 90_000 + attempt).toInt(),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun cancelAlarm(alarmId: Long) {
        val pi = buildTriggerPendingIntent(alarmId, snoozeCount = 0, scheduledAtMillis = 0L)
        alarmManager.cancel(pi)
        pi.cancel()
    }

    suspend fun rescheduleAll(repository: WakeMotionRepository): List<ScheduleResult> {
        val alarms = repository.getAllAlarmsOnce()
        val results = mutableListOf<ScheduleResult>()
        for (alarm in alarms) {
            if (alarm.isEnabled && !alarm.isCompleted) {
                val res = scheduleAlarm(alarm)
                results += res
                if (res is ScheduleResult.WarningFallback) {
                    repository.recordScheduleFailure(res.reason)
                } else if (res is ScheduleResult.Failed) {
                    repository.recordScheduleFailure(res.reason)
                }
            } else {
                cancelAlarm(alarm.id)
            }
        }
        return results
    }

    private fun buildTriggerPendingIntent(
        alarmId: Long,
        snoozeCount: Int,
        scheduledAtMillis: Long
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmReceiver.EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(AlarmReceiver.EXTRA_SCHEDULED_AT, scheduledAtMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
