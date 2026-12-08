package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.WakeMotionApp
import com.example.alarm.AlarmHealthStatus
import com.example.data.local.AlarmEntity
import com.example.data.local.NoteEntity
import com.example.data.repository.WakeMotionRepository
import com.example.domain.model.AlarmStatsSummary
import com.example.domain.model.ReminderType
import com.example.domain.model.StatsPeriod
import com.example.ui.screens.formatAlarmTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object WidgetUpdater {

    private val BITMAP_GLYPHS: Map<Char, List<String>> = mapOf(
        '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
        '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
        '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
        '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
        '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
        '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
        '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
        '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
        ':' to listOf("00", "00", "11", "00", "11", "00", "00"),
        '-' to listOf("000", "000", "000", "111", "000", "000", "000")
    )

    fun refreshAll(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val app = context.applicationContext as? WakeMotionApp ?: return@launch
            val manager = AppWidgetManager.getInstance(context)
            val alarms = app.repository.getAllAlarmsOnce()
            val notes = app.repository.getAllNotesOnce()
            val notesById = notes.associateBy { it.id }
            val prefs = app.repository.getPreferencesSnapshot()
            val history = app.database.alarmHistoryDao().getAllHistoryOnce()
            val stats = app.repository.computeStats(history, StatsPeriod.WEEK)
            val allTimeStats = app.repository.computeStats(history, StatsPeriod.ALL_TIME)
            val audit = app.permissionStatusManager.audit()

            val now = System.currentTimeMillis()
            val scheduledPairs = alarms.mapNotNull { alarm ->
                WakeMotionRepository.computeNextTriggerMillis(alarm, now)?.let { alarm to it }
            }.sortedBy { it.second }

            val nextPair = scheduledPairs.firstOrNull()

            updateNextAlarmWidgets(context, manager, nextPair, notesById, prefs.use24HourClock)
            updateCountdownWidgets(context, manager, nextPair, notesById, prefs.use24HourClock)
            updateTodayRemindersWidgets(context, manager, scheduledPairs, notesById, prefs.use24HourClock)
            updateUpcomingRemindersWidgets(context, manager, scheduledPairs, notesById, prefs.use24HourClock)
            updateQuickAlarmWidgets(context, manager, alarms.count { it.isEnabled && !it.isCompleted })
            updateQuickTimerWidgets(context, manager, scheduledPairs)
            updateChecklistWidgets(context, manager, notes)
            updateStreakWidgets(context, manager, allTimeStats)
            updateWeeklyWidgets(context, manager, stats)
            updateStatusWidgets(context, manager, audit.overallHealth, app.sensorAvailability.totalAvailableCount)
        }
    }

    private fun renderDotMatrixBitmap(text: String, color: Int): Bitmap {
        val dotR = 5f
        val step = 13f
        val charGap = 12f
        val glyphs = text.map { ch -> BITMAP_GLYPHS[ch] ?: BITMAP_GLYPHS['-']!! }
        val totalCols = glyphs.sumOf { it[0].length }
        val width = (totalCols * step + (glyphs.size - 1).coerceAtLeast(0) * charGap + 8f).toInt().coerceAtLeast(100)
        val height = (7 * step + 8f).toInt()
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        var xOff = 4f
        glyphs.forEach { rows ->
            val cols = rows[0].length
            for (r in 0 until 7) {
                for (c in 0 until cols) {
                    if (rows[r][c] == '1') {
                        canvas.drawCircle(xOff + c * step + dotR, 4f + r * step + dotR, dotR, paint)
                    }
                }
            }
            xOff += cols * step + charGap
        }
        return bmp
    }

    private fun launchIntent(
        context: Context,
        routeExtra: String? = null,
        noteId: Long? = null,
        reqCode: Int = 0
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (routeExtra != null) putExtra(MainActivity.EXTRA_WIDGET_ROUTE, routeExtra)
            if (noteId != null) putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, noteId)
        }
        return PendingIntent.getActivity(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun safeLabelForWidget(alarm: AlarmEntity, notesById: Map<Long, NoteEntity>): String {
        val note = alarm.noteId?.let { notesById[it] }
        return if (note?.isLocked == true && alarm.hidePrivateContentOnLockScreen) {
            "Private Reminder"
        } else {
            alarm.label
        }
    }

    private fun updateNextAlarmWidgets(
        context: Context,
        manager: AppWidgetManager,
        nextPair: Pair<AlarmEntity, Long>?,
        notesById: Map<Long, NoteEntity>,
        use24Hour: Boolean
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, NextAlarmWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val timeText = nextPair?.let { formatAlarmTime(it.first.hour, it.first.minute, use24Hour) } ?: "--:--"
        val subtitle = nextPair?.let { (alarm, trigger) ->
            val rem = WakeMotionRepository.formatRemainingTime(trigger)
            "$rem · ${safeLabelForWidget(alarm, notesById)}"
        } ?: "No active alarms"
        val bmp = renderDotMatrixBitmap(timeText, Color.WHITE)

        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_next_alarm).apply {
                setImageViewBitmap(R.id.widget_next_dot_clock, bmp)
                setTextViewText(R.id.widget_next_subtitle, subtitle)
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context, MainActivity.WIDGET_ROUTE_REMINDERS, reqCode = 11))
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateCountdownWidgets(
        context: Context,
        manager: AppWidgetManager,
        nextPair: Pair<AlarmEntity, Long>?,
        notesById: Map<Long, NoteEntity>,
        use24Hour: Boolean
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, CountdownWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val countdown = nextPair?.let { WakeMotionRepository.formatRemainingTime(it.second) } ?: "No alarm"
        val label = nextPair?.let {
            "${safeLabelForWidget(it.first, notesById)} · ${formatAlarmTime(it.first.hour, it.first.minute, use24Hour)}"
        } ?: "Tap to schedule"

        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_countdown).apply {
                setTextViewText(R.id.widget_countdown_value, countdown)
                setTextViewText(R.id.widget_countdown_label, label)
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context, MainActivity.WIDGET_ROUTE_REMINDERS, reqCode = 12))
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateTodayRemindersWidgets(
        context: Context,
        manager: AppWidgetManager,
        scheduledPairs: List<Pair<AlarmEntity, Long>>,
        notesById: Map<Long, NoteEntity>,
        use24Hour: Boolean
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, TodayRemindersWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayList = scheduledPairs.filter {
            Instant.ofEpochMilli(it.second).atZone(zone).toLocalDate() == today
        }
        val headline = "${todayList.size} today"
        val summary = if (todayList.isEmpty()) {
            "No reminders left today"
        } else {
            todayList.take(3).joinToString("\n") { (alarm, _) ->
                "${formatAlarmTime(alarm.hour, alarm.minute, use24Hour)}  ${safeLabelForWidget(alarm, notesById)}"
            }
        }
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_today_reminders).apply {
                setTextViewText(R.id.widget_today_count, headline)
                setTextViewText(R.id.widget_today_list, summary)
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context, MainActivity.WIDGET_ROUTE_REMINDERS, reqCode = 18))
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateUpcomingRemindersWidgets(
        context: Context,
        manager: AppWidgetManager,
        scheduledPairs: List<Pair<AlarmEntity, Long>>,
        notesById: Map<Long, NoteEntity>,
        use24Hour: Boolean
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, UpcomingRemindersWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val zone = ZoneId.systemDefault()
        val dayFmt = DateTimeFormatter.ofPattern("EEE")
        val headline = if (scheduledPairs.isEmpty()) "No upcoming" else "${scheduledPairs.size} scheduled"
        val summary = if (scheduledPairs.isEmpty()) {
            "Tap to add a reminder or alarm"
        } else {
            scheduledPairs.take(3).joinToString("\n") { (alarm, trig) ->
                val day = Instant.ofEpochMilli(trig).atZone(zone).toLocalDate().format(dayFmt)
                "$day ${formatAlarmTime(alarm.hour, alarm.minute, use24Hour)}  ${safeLabelForWidget(alarm, notesById)}"
            }
        }
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_upcoming_reminders).apply {
                setTextViewText(R.id.widget_upcoming_headline, headline)
                setTextViewText(R.id.widget_upcoming_list, summary)
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context, MainActivity.WIDGET_ROUTE_REMINDERS, reqCode = 19))
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateQuickTimerWidgets(
        context: Context,
        manager: AppWidgetManager,
        scheduledPairs: List<Pair<AlarmEntity, Long>>
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, QuickTimerWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val activeTimer = scheduledPairs.firstOrNull { it.first.reminderType == ReminderType.COUNTDOWN }
        val statusText = activeTimer?.let {
            "${it.first.label} · ${WakeMotionRepository.formatRemainingTime(it.second)}"
        } ?: "No active timer"
        val timerPi = launchIntent(context, MainActivity.WIDGET_ROUTE_QUICK_TIMER, reqCode = 20)
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_quick_timer).apply {
                setTextViewText(R.id.widget_timer_status, statusText)
                setOnClickPendingIntent(R.id.widget_timer_button, timerPi)
                setOnClickPendingIntent(R.id.widget_root, timerPi)
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateChecklistWidgets(
        context: Context,
        manager: AppWidgetManager,
        notes: List<NoteEntity>
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, ChecklistWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val publicChecklists = notes.filter { it.isChecklist && !it.isLocked }
        val lockedChecklistsCount = notes.count { it.isChecklist && it.isLocked }
        val topNote = publicChecklists.firstOrNull()

        val title = when {
            topNote != null -> topNote.title
            lockedChecklistsCount > 0 -> "Private Checklist"
            else -> "No public checklists"
        }
        val body = when {
            topNote != null -> {
                val items = topNote.checklistItems()
                if (items.isEmpty()) "No tasks in checklist"
                else items.take(3).joinToString("\n") { item ->
                    "${if (item.isChecked) "[x]" else "[ ]"} ${item.text}"
                }
            }
            lockedChecklistsCount > 0 -> "Locked checklist hidden on home screen"
            else -> "Tap to create a checklist note"
        }

        val pi = launchIntent(
            context = context,
            routeExtra = MainActivity.WIDGET_ROUTE_NOTES,
            noteId = topNote?.id,
            reqCode = 21
        )
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_checklist).apply {
                setTextViewText(R.id.widget_checklist_title, title)
                setTextViewText(R.id.widget_checklist_items, body)
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateStreakWidgets(context: Context, manager: AppWidgetManager, stats: AlarmStatsSummary) {
        val ids = manager.getAppWidgetIds(ComponentName(context, StreakWidgetProvider::class.java))
        if (ids.isEmpty()) return
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_streak).apply {
                setTextViewText(R.id.widget_streak_days, "${stats.currentStreakDays} days")
                setTextViewText(
                    R.id.widget_streak_sub,
                    "${stats.totalAlarmsCompleted} completed · ${stats.weeklySuccessRatePercent}% rate"
                )
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context, MainActivity.WIDGET_ROUTE_STATS, reqCode = 13))
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateWeeklyWidgets(context: Context, manager: AppWidgetManager, stats: AlarmStatsSummary) {
        val ids = manager.getAppWidgetIds(ComponentName(context, WeeklyActivityWidgetProvider::class.java))
        if (ids.isEmpty()) return
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_weekly).apply {
                setTextViewText(R.id.widget_weekly_summary, "${stats.totalAlarmsCompleted} alarms dismissed")
                setTextViewText(
                    R.id.widget_weekly_metrics,
                    "Steps: ${stats.totalSteps} · Run: ${stats.totalRunSeconds}s · Avg: ${stats.averageDismissSeconds}s"
                )
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context, MainActivity.WIDGET_ROUTE_STATS, reqCode = 14))
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateQuickAlarmWidgets(context: Context, manager: AppWidgetManager, activeCount: Int) {
        val ids = manager.getAppWidgetIds(ComponentName(context, QuickAlarmWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val addPi = launchIntent(context, MainActivity.WIDGET_ROUTE_ADD_ALARM, reqCode = 15)
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_quick_alarm).apply {
                setTextViewText(R.id.widget_quick_active, "$activeCount active")
                setOnClickPendingIntent(R.id.widget_quick_button, addPi)
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context, MainActivity.WIDGET_ROUTE_REMINDERS, reqCode = 16))
            }
            manager.updateAppWidget(id, rv)
        }
    }

    private fun updateStatusWidgets(context: Context, manager: AppWidgetManager, health: AlarmHealthStatus, sensorCount: Int) {
        val ids = manager.getAppWidgetIds(ComponentName(context, AlarmStatusWidgetProvider::class.java))
        if (ids.isEmpty()) return
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_status).apply {
                setTextViewText(R.id.widget_status_badge, health.label)
                setTextViewText(R.id.widget_status_detail, "$sensorCount/9 sensors · Tap for Diagnostics")
                setOnClickPendingIntent(R.id.widget_root, launchIntent(context, MainActivity.WIDGET_ROUTE_HEALTH, reqCode = 17))
            }
            manager.updateAppWidget(id, rv)
        }
    }
}

class NextAlarmWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class CountdownWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class TodayRemindersWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class UpcomingRemindersWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class QuickAlarmWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class QuickTimerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class ChecklistWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class StreakWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class WeeklyActivityWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class AlarmStatusWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}
