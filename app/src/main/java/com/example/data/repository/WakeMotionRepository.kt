package com.example.data.repository

import com.example.data.local.AlarmDao
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryDao
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.AppPreferences
import com.example.data.local.CustomRingtoneDao
import com.example.data.local.CustomRingtoneEntity
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.SettingsDataStore
import com.example.domain.model.AlarmOutcome
import com.example.domain.model.AlarmStatsSummary
import com.example.domain.model.RecurrenceType
import com.example.domain.model.StatsPeriod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale

@Serializable
data class WakeMotionBackupPayload(
    val version: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val preferences: AppPreferences,
    val alarms: List<AlarmEntity>,
    val notes: List<NoteEntity> = emptyList(),
    val customRingtones: List<CustomRingtoneEntity> = emptyList(),
    val history: List<AlarmHistoryEntity>
)

class WakeMotionRepository(
    private val alarmDao: AlarmDao,
    private val noteDao: NoteDao,
    private val customRingtoneDao: CustomRingtoneDao,
    private val historyDao: AlarmHistoryDao,
    private val settingsDataStore: SettingsDataStore
) {
    val alarmsFlow: Flow<List<AlarmEntity>> = alarmDao.observeAllAlarms()
    val notesFlow: Flow<List<NoteEntity>> = noteDao.observeAllNotes()
    val customRingtonesFlow: Flow<List<CustomRingtoneEntity>> = customRingtoneDao.observeAllRingtones()
    val historyFlow: Flow<List<AlarmHistoryEntity>> = historyDao.observeAllHistory()
    val preferencesFlow: Flow<AppPreferences> = settingsDataStore.preferencesFlow

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun getAllAlarmsOnce(): List<AlarmEntity> = alarmDao.getAllAlarmsOnce()
    suspend fun getAlarmById(id: Long): AlarmEntity? = alarmDao.getAlarmById(id)

    suspend fun saveAlarm(alarm: AlarmEntity): Long {
        return if (alarm.id == 0L) alarmDao.insertAlarm(alarm)
        else {
            alarmDao.updateAlarm(alarm)
            alarm.id
        }
    }

    suspend fun duplicateAlarm(alarm: AlarmEntity): Long {
        val copy = alarm.copy(
            id = 0L,
            label = "${alarm.label} (Copy)",
            isCompleted = false,
            snoozedUntilMillis = null,
            snoozeCountUsed = 0,
            occurrencesCompleted = 0,
            createdAtMillis = System.currentTimeMillis()
        )
        return alarmDao.insertAlarm(copy)
    }

    suspend fun deleteAlarm(alarm: AlarmEntity) = alarmDao.deleteAlarm(alarm)
    suspend fun setAlarmEnabled(id: Long, enabled: Boolean) = alarmDao.setAlarmEnabled(id, enabled)
    suspend fun setAlarmCompleted(id: Long, completed: Boolean) =
        alarmDao.setAlarmCompleted(id, completed, enabled = !completed)

    // Notes & Checklists
    suspend fun getAllNotesOnce(): List<NoteEntity> = noteDao.getAllNotesOnce()
    suspend fun getNoteById(id: Long): NoteEntity? = noteDao.getNoteById(id)
    suspend fun saveNote(note: NoteEntity): Long {
        val updated = note.copy(updatedAtMillis = System.currentTimeMillis())
        return if (updated.id == 0L) noteDao.insertNote(updated)
        else {
            noteDao.updateNote(updated)
            updated.id
        }
    }
    suspend fun deleteNote(note: NoteEntity) = noteDao.deleteNote(note)

    // Custom Ringtones
    suspend fun getCustomRingtoneById(id: Long): CustomRingtoneEntity? = customRingtoneDao.getRingtoneById(id)
    suspend fun saveCustomRingtone(ringtone: CustomRingtoneEntity): Long {
        return if (ringtone.id == 0L) customRingtoneDao.insertRingtone(ringtone)
        else {
            customRingtoneDao.updateRingtone(ringtone)
            ringtone.id
        }
    }
    suspend fun deleteCustomRingtone(ringtone: CustomRingtoneEntity) = customRingtoneDao.deleteRingtone(ringtone)

    suspend fun recordHistory(entry: AlarmHistoryEntity) {
        historyDao.insertHistory(entry)
        val prefs = settingsDataStore.getSnapshot()
        if (prefs.historyRetentionDays > 0) {
            val cutoff = System.currentTimeMillis() - prefs.historyRetentionDays * 86_400_000L
            historyDao.deleteOlderThan(cutoff)
        }
        when (entry.outcome) {
            AlarmOutcome.COMPLETED, AlarmOutcome.DISMISSED -> {
                settingsDataStore.update {
                    it.copy(
                        lastAlarmSuccessMillis = entry.timestampMillis,
                        lastAlarmAttemptedMillis = entry.actualTriggerMillis,
                        lastDeliveryDelaySeconds = entry.deliveryDelaySeconds
                    )
                }
            }
            AlarmOutcome.MISSED, AlarmOutcome.FAILED -> {
                settingsDataStore.update {
                    it.copy(
                        lastAlarmAttemptedMillis = entry.actualTriggerMillis,
                        lastAlarmFailureMillis = entry.timestampMillis,
                        lastAlarmFailureReason = entry.failureReason.ifBlank { "Alarm missed or failed" }
                    )
                }
            }
            else -> Unit
        }
    }

    suspend fun clearHistory() = historyDao.deleteAllHistory()

    suspend fun recordScheduleFailure(reason: String) {
        settingsDataStore.update {
            it.copy(
                lastAlarmFailureMillis = System.currentTimeMillis(),
                lastAlarmFailureReason = reason
            )
        }
    }

    suspend fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        settingsDataStore.update(transform)
    }

    suspend fun getPreferencesSnapshot(): AppPreferences = settingsDataStore.getSnapshot()

    suspend fun exportBackupJson(): String {
        val payload = WakeMotionBackupPayload(
            preferences = settingsDataStore.getSnapshot(),
            alarms = alarmDao.getAllAlarmsOnce(),
            notes = noteDao.getAllNotesOnce(),
            customRingtones = customRingtoneDao.getAllRingtonesOnce(),
            history = historyDao.getAllHistoryOnce()
        )
        return json.encodeToString(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = runCatching {
        val payload = json.decodeFromString<WakeMotionBackupPayload>(rawJson)
        alarmDao.deleteAllAlarms()
        noteDao.deleteAllNotes()
        customRingtoneDao.deleteAllRingtones()
        historyDao.deleteAllHistory()
        payload.notes.forEach { noteDao.insertNote(it.copy(id = 0L)) }
        payload.customRingtones.forEach { customRingtoneDao.insertRingtone(it.copy(id = 0L)) }
        payload.alarms.forEach { alarmDao.insertAlarm(it.copy(id = 0L)) }
        payload.history.forEach { historyDao.insertHistory(it.copy(id = 0L)) }
        settingsDataStore.update { payload.preferences }
        payload.alarms.size
    }

    suspend fun clearAllPersonalData() {
        alarmDao.deleteAllAlarms()
        noteDao.deleteAllNotes()
        customRingtoneDao.deleteAllRingtones()
        historyDao.deleteAllHistory()
        settingsDataStore.clearAll()
    }

    fun observeStats(period: StatsPeriod): Flow<AlarmStatsSummary> {
        return historyFlow.map { all -> computeStats(all, period) }
    }

    fun computeStats(
        allHistory: List<AlarmHistoryEntity>,
        period: StatsPeriod,
        nowMillis: Long = System.currentTimeMillis()
    ): AlarmStatsSummary = computeStatsSummary(allHistory, period, nowMillis)

    companion object {
        fun computeStatsSummary(
            allHistory: List<AlarmHistoryEntity>,
            period: StatsPeriod,
            nowMillis: Long = System.currentTimeMillis()
        ): AlarmStatsSummary {
            val zone = ZoneId.systemDefault()
            val cutoffMillis = when (period) {
                StatsPeriod.WEEK -> nowMillis - 7L * 86_400_000L
                StatsPeriod.MONTH -> nowMillis - 30L * 86_400_000L
                StatsPeriod.YEAR -> nowMillis - 365L * 86_400_000L
                StatsPeriod.ALL_TIME -> 0L
            }

            val filtered = allHistory.filter { it.timestampMillis >= cutoffMillis }
            val completed = filtered.filter { it.outcome == AlarmOutcome.COMPLETED || it.outcome == AlarmOutcome.DISMISSED }
            val switches = filtered.count { it.outcome == AlarmOutcome.CHALLENGE_SWITCHED }
            val ordinaryBypasses = filtered.count { it.outcome == AlarmOutcome.ORDINARY_BYPASSED }
            val missed = filtered.count { it.outcome == AlarmOutcome.MISSED }
            val snoozed = filtered.count { it.outcome == AlarmOutcome.SNOOZED }
            val emergency = filtered.count { it.outcome == AlarmOutcome.EMERGENCY_DISMISSED }

            val avgDismiss = if (completed.isEmpty()) 0
            else completed.map { it.dismissDurationSeconds }.average().toInt()

            val allCompletedDates = allHistory
                .filter { it.outcome == AlarmOutcome.COMPLETED || it.outcome == AlarmOutcome.DISMISSED }
                .map { Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate() }
                .distinct()
                .sortedDescending()

            val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            var currentStreak = 0
            if (allCompletedDates.isNotEmpty()) {
                var expected = if (allCompletedDates.first() == today || allCompletedDates.first() == today.minusDays(1)) {
                    allCompletedDates.first()
                } else null
                if (expected != null) {
                    for (date in allCompletedDates) {
                        if (date == expected) {
                            currentStreak++
                            expected = expected.minusDays(1)
                        } else if (date.isBefore(expected)) {
                            break
                        }
                    }
                }
            }

            val sortedAsc = allCompletedDates.sorted()
            var longestStreak = 0
            var run = 0
            var prevDate: LocalDate? = null
            for (date in sortedAsc) {
                run = if (prevDate != null && date == prevDate.plusDays(1)) run + 1 else 1
                if (run > longestStreak) longestStreak = run
                prevDate = date
            }

            val totalResolved = completed.size + switches + ordinaryBypasses + missed + emergency
            val periodSuccessRate = if (totalResolved == 0) 0
            else kotlin.math.round((completed.size * 100f) / totalResolved).toInt().coerceIn(0, 100)

            // Weekly wake-up success rate specifically reflects the trailing 7-day window;
            // ordinary bypasses, challenge switches, and emergency dismissals never inflate completions.
            val weekCutoffMillis = nowMillis - 7L * 86_400_000L
            val weekHistory = allHistory.filter { it.timestampMillis >= weekCutoffMillis }
            val weekCompleted = weekHistory.count { it.outcome == AlarmOutcome.COMPLETED || it.outcome == AlarmOutcome.DISMISSED }
            val weekResolved = weekHistory.count {
                it.outcome == AlarmOutcome.COMPLETED ||
                    it.outcome == AlarmOutcome.DISMISSED ||
                    it.outcome == AlarmOutcome.CHALLENGE_SWITCHED ||
                    it.outcome == AlarmOutcome.ORDINARY_BYPASSED ||
                    it.outcome == AlarmOutcome.MISSED ||
                    it.outcome == AlarmOutcome.EMERGENCY_DISMISSED
            }
            val weeklySuccessRate = if (weekResolved == 0) 0
            else kotlin.math.round((weekCompleted * 100f) / weekResolved).toInt().coerceIn(0, 100)

            val bypassCount = ordinaryBypasses + emergency
            val bypassFrequencyPercent = if (totalResolved == 0) 0
            else kotlin.math.round((bypassCount * 100f) / totalResolved).toInt().coerceIn(0, 100)

            val behavioralInsight = when {
                totalResolved == 0 ->
                    "Complete your first alarm challenge to unlock weekly wake-up & bypass insights."
                bypassCount > completed.size ->
                    "High bypass tendency ($bypassFrequencyPercent%). Try lowering target difficulty or switching to a gentler morning challenge."
                ordinaryBypasses > 0 && snoozed > completed.size ->
                    "Snoozing frequently precedes ordinary bypasses ($snoozed snoozes, $ordinaryBypasses bypasses). Consider enabling Wake-Up Verification."
                switches > 0 && switches >= completed.size ->
                    "You switched to accessible cognitive puzzles ${switches}x. Recalibrating sensors or setting a joint-friendly challenge may suit mornings better."
                emergency > 0 ->
                    "$emergency genuine emergency stop${if (emergency == 1) "" else "s"} logged without counting toward completions."
                ordinaryBypasses == 0 && emergency == 0 && completed.isNotEmpty() ->
                    "Zero bypasses recorded across ${completed.size} wake-up completions ($weeklySuccessRate% weekly success)."
                else ->
                    "$weeklySuccessRate% weekly success rate with $bypassFrequencyPercent% bypass frequency across $totalResolved resolved alarms."
            }

            val topChallenge = filtered
                .groupingBy { it.challengeType }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key

            val dailyBars = buildBarSeries(filtered, period, today, zone)

            return AlarmStatsSummary(
                currentStreakDays = currentStreak,
                longestStreakDays = longestStreak,
                totalAlarmsCompleted = completed.size,
                averageDismissSeconds = avgDismiss,
                totalSteps = filtered.sumOf { it.stepsCount },
                totalRunSeconds = filtered.sumOf { it.runDurationSeconds },
                totalJumps = filtered.sumOf { it.jumpCount },
                totalShakes = filtered.sumOf { it.shakeCount },
                totalSquats = filtered.sumOf { it.squatCount },
                totalStairsSteps = filtered.sumOf { it.stairsStepsCount },
                missedAlarms = missed,
                snoozedAlarms = snoozed,
                challengeSwitches = switches,
                ordinaryBypasses = ordinaryBypasses,
                emergencyDismissals = emergency,
                mostSelectedChallenge = topChallenge,
                weeklySuccessRatePercent = weeklySuccessRate,
                periodSuccessRatePercent = periodSuccessRate,
                bypassFrequencyPercent = bypassFrequencyPercent,
                behavioralInsight = behavioralInsight,
                dailyBarValues = dailyBars
            )
        }

        private fun buildBarSeries(
            entries: List<AlarmHistoryEntity>,
            period: StatsPeriod,
            today: LocalDate,
            zone: ZoneId
        ): List<Pair<String, Float>> {
            val completedByDay = entries
                .filter { it.outcome == AlarmOutcome.COMPLETED || it.outcome == AlarmOutcome.DISMISSED }
                .groupBy { Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate() }

            return when (period) {
                StatsPeriod.WEEK -> {
                    (6 downTo 0).map { offset ->
                        val date = today.minusDays(offset.toLong())
                        val label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3)
                        label to (completedByDay[date]?.size ?: 0).toFloat()
                    }
                }
                StatsPeriod.MONTH -> {
                    (3 downTo 0).map { weekOffset ->
                        val end = today.minusDays(weekOffset * 7L)
                        val start = end.minusDays(6L)
                        var count = 0
                        var cursor = start
                        while (!cursor.isAfter(end)) {
                            count += completedByDay[cursor]?.size ?: 0
                            cursor = cursor.plusDays(1)
                        }
                        "W${4 - weekOffset}" to count.toFloat()
                    }
                }
                StatsPeriod.YEAR, StatsPeriod.ALL_TIME -> {
                    (5 downTo 0).map { monthOffset ->
                        val ym = today.minusMonths(monthOffset.toLong())
                        val count = entries.count {
                            (it.outcome == AlarmOutcome.COMPLETED || it.outcome == AlarmOutcome.DISMISSED) &&
                                Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate().let { d ->
                                    d.year == ym.year && d.month == ym.month
                                }
                        }
                        ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3) to count.toFloat()
                    }
                }
            }
        }
        fun computeNextTriggerMillis(alarm: AlarmEntity, nowMillis: Long = System.currentTimeMillis()): Long? {
            if (!alarm.isEnabled || alarm.isCompleted) return null

            // Check recurrence end bounds
            alarm.repeatMaxOccurrences?.let { maxOcc ->
                if (alarm.occurrencesCompleted >= maxOcc) return null
            }

            // Snooze override takes precedence if still in the future
            alarm.snoozedUntilMillis?.let { snoozeAt ->
                if (snoozeAt > nowMillis) return snoozeAt
            }

            // Countdown / explicit epoch override
            alarm.triggerEpochMillisOverride?.let { overrideAt ->
                if (overrideAt > nowMillis) return overrideAt
            }

            val baseTrigger = computeBaseOccurrenceMillis(alarm, nowMillis) ?: return null

            // Check repeat-until date bound
            alarm.repeatUntilEpochDay?.let { endDay ->
                val triggerDate = Instant.ofEpochMilli(baseTrigger).atZone(ZoneId.systemDefault()).toLocalDate()
                if (triggerDate.toEpochDay() > endDay) return null
            }

            // Advance reminder offset (note: only apply advance offset if resulting time is still in the future)
            val advanceMs = alarm.advanceReminderMinutes.coerceAtLeast(0) * 60_000L
            return if (advanceMs > 0L && baseTrigger - advanceMs > nowMillis) {
                baseTrigger - advanceMs
            } else {
                baseTrigger
            }
        }

        private fun computeBaseOccurrenceMillis(alarm: AlarmEntity, nowMillis: Long): Long? {
            val zone = ZoneId.systemDefault()
            val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

            // Specific date override for one-time or base date
            if (alarm.specificDateEpochDay != null && alarm.recurrenceType == RecurrenceType.ONCE) {
                val targetDate = LocalDate.ofEpochDay(alarm.specificDateEpochDay)
                val targetCal = Calendar.getInstance().apply {
                    set(targetDate.year, targetDate.monthValue - 1, targetDate.dayOfMonth, alarm.hour, alarm.minute, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return if (targetCal.timeInMillis > nowMillis) targetCal.timeInMillis else null
            }

            return when (alarm.recurrenceType) {
                RecurrenceType.ONCE -> {
                    if (alarm.repeatDaysMask != 0) {
                        findNextWeekdayMaskMillis(alarm, nowMillis)
                    } else {
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = nowMillis
                            set(Calendar.HOUR_OF_DAY, alarm.hour)
                            set(Calendar.MINUTE, alarm.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
                        cal.timeInMillis
                    }
                }
                RecurrenceType.DAILY -> {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        set(Calendar.HOUR_OF_DAY, alarm.hour)
                        set(Calendar.MINUTE, alarm.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
                    cal.timeInMillis
                }
                RecurrenceType.WEEKDAYS -> {
                    val weekdayMask = 0b0111110 // Mon-Fri
                    findNextWeekdayMaskMillis(alarm.copy(repeatDaysMask = weekdayMask), nowMillis)
                }
                RecurrenceType.WEEKENDS -> {
                    val weekendMask = 0b1000001 // Sun + Sat
                    findNextWeekdayMaskMillis(alarm.copy(repeatDaysMask = weekendMask), nowMillis)
                }
                RecurrenceType.WEEKLY_DAYS -> {
                    if (alarm.repeatDaysMask == 0) null
                    else findNextWeekdayMaskMillis(alarm, nowMillis)
                }
                RecurrenceType.EVERY_WEEK, RecurrenceType.EVERY_2_WEEKS -> {
                    val stepWeeks = if (alarm.recurrenceType == RecurrenceType.EVERY_2_WEEKS) 2 else 1
                    val startDate = alarm.specificDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
                    var candidate = Calendar.getInstance().apply {
                        set(startDate.year, startDate.monthValue - 1, startDate.dayOfMonth, alarm.hour, alarm.minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    while (candidate.timeInMillis <= nowMillis) {
                        candidate.add(Calendar.WEEK_OF_YEAR, stepWeeks)
                    }
                    candidate.timeInMillis
                }
                RecurrenceType.EVERY_MONTH -> {
                    val startDate = alarm.specificDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
                    val candidate = Calendar.getInstance().apply {
                        set(startDate.year, startDate.monthValue - 1, startDate.dayOfMonth, alarm.hour, alarm.minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    while (candidate.timeInMillis <= nowMillis) {
                        candidate.add(Calendar.MONTH, 1)
                    }
                    candidate.timeInMillis
                }
                RecurrenceType.EVERY_YEAR -> {
                    val startDate = alarm.specificDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
                    val candidate = Calendar.getInstance().apply {
                        set(startDate.year, startDate.monthValue - 1, startDate.dayOfMonth, alarm.hour, alarm.minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    while (candidate.timeInMillis <= nowMillis) {
                        candidate.add(Calendar.YEAR, 1)
                    }
                    candidate.timeInMillis
                }
                RecurrenceType.INTERVAL_MINUTES -> {
                    val stepMs = alarm.repeatIntervalValue.coerceAtLeast(1) * 60_000L
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        set(Calendar.HOUR_OF_DAY, alarm.hour)
                        set(Calendar.MINUTE, alarm.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    var t = cal.timeInMillis
                    while (t <= nowMillis) t += stepMs
                    t
                }
                RecurrenceType.INTERVAL_HOURS -> {
                    val stepMs = alarm.repeatIntervalValue.coerceAtLeast(1) * 3_600_000L
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        set(Calendar.HOUR_OF_DAY, alarm.hour)
                        set(Calendar.MINUTE, alarm.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    var t = cal.timeInMillis
                    while (t <= nowMillis) t += stepMs
                    t
                }
                RecurrenceType.INTERVAL_DAYS -> {
                    val stepDays = alarm.repeatIntervalValue.coerceAtLeast(1)
                    val startDate = alarm.specificDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
                    val candidate = Calendar.getInstance().apply {
                        set(startDate.year, startDate.monthValue - 1, startDate.dayOfMonth, alarm.hour, alarm.minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    while (candidate.timeInMillis <= nowMillis) {
                        candidate.add(Calendar.DAY_OF_YEAR, stepDays)
                    }
                    candidate.timeInMillis
                }
            }
        }

        private fun findNextWeekdayMaskMillis(alarm: AlarmEntity, nowMillis: Long): Long? {
            for (dayOffset in 0..7) {
                val candidate = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                    set(Calendar.HOUR_OF_DAY, alarm.hour)
                    set(Calendar.MINUTE, alarm.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val dow = candidate.get(Calendar.DAY_OF_WEEK)
                if (alarm.isDayEnabled(dow) && candidate.timeInMillis > nowMillis) {
                    return candidate.timeInMillis
                }
            }
            return null
        }

        fun formatRemainingTime(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            val diffSeconds = ((triggerMillis - nowMillis).coerceAtLeast(0L) / 1000L).toInt()
            val diffMinutes = diffSeconds / 60
            val hours = diffMinutes / 60
            val mins = diffMinutes % 60
            return when {
                diffSeconds < 60 -> "in ${diffSeconds}s"
                hours >= 24 -> {
                    val days = hours / 24
                    val remH = hours % 24
                    "in ${days}d ${remH}h"
                }
                hours > 0 -> "in ${hours}h ${mins}m"
                else -> "in ${mins}m"
            }
        }

        fun formatDetailedRemainingTime(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            val diffSeconds = ((triggerMillis - nowMillis).coerceAtLeast(0L) / 1000L).toInt()
            if (diffSeconds < 60) return "In less than a minute"
            val totalMinutes = diffSeconds / 60
            val totalHours = totalMinutes / 60
            val remMinutes = totalMinutes % 60
            if (totalHours >= 24) {
                val days = totalHours / 24
                val remHours = totalHours % 24
                val dayUnit = if (days == 1) "day" else "days"
                val hourUnit = if (remHours == 1) "hour" else "hours"
                return if (remHours > 0) "In $days $dayUnit, $remHours $hourUnit" else "In $days $dayUnit"
            }
            if (totalHours > 0) {
                val hourUnit = if (totalHours == 1) "hour" else "hours"
                val minUnit = if (remMinutes == 1) "minute" else "minutes"
                return if (remMinutes > 0) "In $totalHours $hourUnit, $remMinutes $minUnit" else "In $totalHours $hourUnit"
            }
            val minUnit = if (remMinutes == 1) "minute" else "minutes"
            return "In $remMinutes $minUnit"
        }
    }
}
