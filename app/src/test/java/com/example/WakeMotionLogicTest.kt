package com.example

import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.AppPreferences
import com.example.data.local.NoteEntity
import com.example.data.repository.WakeMotionRepository
import com.example.domain.model.AlarmOutcome
import com.example.domain.model.AnimationSpeedPreset
import com.example.domain.model.BuiltInRingtone
import com.example.domain.model.ChallengeType
import com.example.domain.model.ChecklistItem
import com.example.domain.model.DifficultyLevel
import com.example.domain.model.NoteSurfaceTint
import com.example.domain.model.RecurrenceType
import com.example.domain.model.RingtoneCategory
import com.example.domain.model.StatsPeriod
import com.example.domain.model.VibrationPattern
import com.example.ui.screens.hour12ToHour24
import com.example.ui.screens.hour24ToHour12
import com.example.ui.screens.normalizeWheelModulo
import com.example.ui.theme.MotionSpec
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WakeMotionLogicTest {

    @Test
    fun `next trigger time rolls over to next day if earlier today`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntity(id = 1L, hour = 6, minute = 30, isEnabled = true)
        val trigger = WakeMotionRepository.computeNextTriggerMillis(alarm, nowCal.timeInMillis)
        assertNotNull(trigger)

        val triggerCal = Calendar.getInstance().apply { timeInMillis = trigger!! }
        assertEquals(7, triggerCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(6, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, triggerCal.get(Calendar.MINUTE))
    }

    @Test
    fun `disabled or completed alarm returns null next trigger time`() {
        val disabled = AlarmEntity(id = 2L, hour = 7, minute = 0, isEnabled = false)
        val completed = AlarmEntity(id = 3L, hour = 7, minute = 0, isEnabled = true, isCompleted = true)
        assertNull(WakeMotionRepository.computeNextTriggerMillis(disabled))
        assertNull(WakeMotionRepository.computeNextTriggerMillis(completed))
    }

    @Test
    fun `repeating alarm finds next enabled weekday`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntity(
            id = 3L,
            hour = 6,
            minute = 30,
            isEnabled = true,
            recurrenceType = RecurrenceType.WEEKLY_DAYS,
            repeatDaysMask = 1 shl 3
        )
        val trigger = WakeMotionRepository.computeNextTriggerMillis(alarm, nowCal.timeInMillis)
        assertNotNull(trigger)

        val triggerCal = Calendar.getInstance().apply { timeInMillis = trigger!! }
        assertEquals(Calendar.WEDNESDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(9, triggerCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `weekdays recurrence skips Sunday to Monday`() {
        // 2026-12-06 is Sunday
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntity(
            id = 4L,
            hour = 7,
            minute = 15,
            isEnabled = true,
            recurrenceType = RecurrenceType.WEEKDAYS
        )
        val trigger = WakeMotionRepository.computeNextTriggerMillis(alarm, nowCal.timeInMillis)
        assertNotNull(trigger)
        val triggerCal = Calendar.getInstance().apply { timeInMillis = trigger!! }
        assertEquals(Calendar.MONDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(7, triggerCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `interval hours and advance reminder compute exact offset`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 6, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntity(
            id = 5L,
            hour = 14,
            minute = 0,
            isEnabled = true,
            recurrenceType = RecurrenceType.DAILY,
            advanceReminderMinutes = 15
        )
        val trigger = WakeMotionRepository.computeNextTriggerMillis(alarm, nowCal.timeInMillis)
        assertNotNull(trigger)
        val triggerCal = Calendar.getInstance().apply { timeInMillis = trigger!! }
        assertEquals(13, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, triggerCal.get(Calendar.MINUTE))
    }

    @Test
    fun `built-in ringtone library has 30 distinct entries across 5 categories`() {
        assertEquals(30, BuiltInRingtone.entries.size)
        assertEquals(30, BuiltInRingtone.entries.map { it.rawResId }.distinct().size)
        RingtoneCategory.entries.forEach { cat ->
            assertEquals(6, BuiltInRingtone.byCategory(cat).size)
        }
    }

    @Test
    fun `vibration patterns include 11 styles plus off and build custom timings`() {
        assertTrue(VibrationPattern.entries.size >= 12)
        val custom = VibrationPattern.CUSTOM.buildTimings(customPulseMs = 450, customPauseMs = 180)
        assertArrayEquals(longArrayOf(0, 450, 180), custom)
    }

    @Test
    fun `note checklist counts unfinished tasks accurately`() {
        val items = listOf(
            ChecklistItem("1", "Drink water", isChecked = true),
            ChecklistItem("2", "Stretch 5m", isChecked = false),
            ChecklistItem("3", "Pack lunch", isChecked = false)
        )
        val note = NoteEntity(
            title = "Morning",
            isChecklist = true,
            checklistJson = Json.encodeToString(items)
        )
        assertEquals(2, note.unfinishedCount())
    }

    @Test
    fun `difficulty presets match specification table`() {
        assertEquals(15, DifficultyLevel.EASY.defaultTargetFor(ChallengeType.SHAKE))
        assertEquals(100, DifficultyLevel.EXTREME.defaultTargetFor(ChallengeType.SHAKE))
        assertEquals(50, DifficultyLevel.MEDIUM.defaultTargetFor(ChallengeType.WALK))
        assertEquals(30, DifficultyLevel.HARD.defaultTargetFor(ChallengeType.RUN))
        assertEquals(25, DifficultyLevel.EXTREME.defaultTargetFor(ChallengeType.JUMP))
        assertEquals(20, DifficultyLevel.EXTREME.defaultTargetFor(ChallengeType.SQUAT))
        assertTrue(WakeMotionRepository.formatRemainingTime(120_000L, 0L) == "in 2m")
    }

    @Test
    fun `motion spec respects instant disable, speed presets, reduced motion, and performance mode`() {
        val disabledSpec = MotionSpec.fromPreferences(AppPreferences(animationsEnabled = false))
        assertFalse(disabledSpec.isAnimated)
        assertEquals(0, disabledSpec.buttonFeedbackMs)
        assertEquals(0, disabledSpec.screenTransitionMs)

        val instantSpec = MotionSpec.fromPreferences(AppPreferences(animationSpeedPreset = AnimationSpeedPreset.INSTANT))
        assertFalse(instantSpec.isAnimated)
        assertEquals(0, instantSpec.sharedElementMs)

        val fastSpec = MotionSpec.fromPreferences(AppPreferences(animationSpeedPreset = AnimationSpeedPreset.FAST))
        val balancedSpec = MotionSpec.fromPreferences(AppPreferences(animationSpeedPreset = AnimationSpeedPreset.BALANCED))
        val relaxedSpec = MotionSpec.fromPreferences(AppPreferences(animationSpeedPreset = AnimationSpeedPreset.RELAXED))
        assertTrue(fastSpec.screenTransitionMs < balancedSpec.screenTransitionMs)
        assertTrue(balancedSpec.screenTransitionMs < relaxedSpec.screenTransitionMs)

        val reducedSpec = MotionSpec.fromPreferences(AppPreferences(reducedMotion = true))
        assertTrue(reducedSpec.isAnimated)
        assertFalse(reducedSpec.allowComplexMotion)
        assertFalse(reducedSpec.allowAmbient)
        assertFalse(reducedSpec.allowSharedElements)

        val perfSpec = MotionSpec.fromPreferences(AppPreferences(performanceMode = true))
        assertTrue(perfSpec.isAnimated)
        assertFalse(perfSpec.allowAmbient)

        val ignoreSysSpec = MotionSpec.fromPreferences(
            AppPreferences(followSystemAnimationPreferences = false),
            systemScale = 0f
        )
        assertTrue(ignoreSysSpec.isAnimated)

        val followSysOffSpec = MotionSpec.fromPreferences(
            AppPreferences(followSystemAnimationPreferences = true),
            systemScale = 0f
        )
        assertFalse(followSysOffSpec.isAnimated)
    }

    @Test
    fun `note entity parses tags folder pin archive trash and tint`() {
        val note = NoteEntity(
            title = "Routine",
            isPinned = true,
            isArchived = false,
            isTrashed = false,
            folderName = "Morning",
            tagsCsv = "health, focus, , routine",
            surfaceTint = NoteSurfaceTint.CRIMSON
        )
        assertEquals(listOf("health", "focus", "routine"), note.tagsList())
        assertTrue(note.isPinned)
        assertFalse(note.isArchived)
        assertFalse(note.isTrashed)
        assertEquals("Morning", note.folderName)
        assertEquals(NoteSurfaceTint.CRIMSON, note.surfaceTint)
    }

    @Test
    fun `detailed remaining time formats seconds minutes hours and days cleanly`() {
        assertEquals("In less than a minute", WakeMotionRepository.formatDetailedRemainingTime(45_000L, 0L))
        assertEquals("In 1 minute", WakeMotionRepository.formatDetailedRemainingTime(60_000L, 0L))
        assertEquals("In 12 minutes", WakeMotionRepository.formatDetailedRemainingTime(12 * 60_000L, 0L))
        assertEquals("In 1 hour", WakeMotionRepository.formatDetailedRemainingTime(60 * 60_000L, 0L))
        assertEquals("In 1 hour, 1 minute", WakeMotionRepository.formatDetailedRemainingTime(61 * 60_000L, 0L))
        assertEquals("In 13 hours, 4 minutes", WakeMotionRepository.formatDetailedRemainingTime((13 * 60 + 4) * 60_000L, 0L))
        assertEquals("In 1 day", WakeMotionRepository.formatDetailedRemainingTime(24 * 60 * 60_000L, 0L))
        assertEquals("In 2 days, 3 hours", WakeMotionRepository.formatDetailedRemainingTime((2 * 24 + 3) * 60 * 60_000L, 0L))
    }

    @Test
    fun `wheel time picker 12h and 24h conversions preserve hour across all 24 hours`() {
        assertEquals(12, hour24ToHour12(0))
        assertEquals(1, hour24ToHour12(1))
        assertEquals(11, hour24ToHour12(11))
        assertEquals(12, hour24ToHour12(12))
        assertEquals(1, hour24ToHour12(13))
        assertEquals(11, hour24ToHour12(23))

        for (h24 in 0..23) {
            val isAm = h24 < 12
            val h12 = hour24ToHour12(h24)
            assertEquals(h24, hour12ToHour24(h12, isAm))
        }
    }

    @Test
    fun `wheel modulo normalization wraps positive and negative indices cleanly`() {
        assertEquals(0, normalizeWheelModulo(0, 24))
        assertEquals(23, normalizeWheelModulo(-1, 24))
        assertEquals(0, normalizeWheelModulo(24, 24))
        assertEquals(59, normalizeWheelModulo(-1, 60))
        assertEquals(5, normalizeWheelModulo(125, 60))
    }

    @Test
    fun `stats exclude emergency and ordinary bypasses from completions and track bypass metrics separately`() {
        val now = 1_796_580_000_000L // Fixed timestamp
        val day = 86_400_000L
        val entries = listOf(
            AlarmHistoryEntity(
                alarmId = 1L,
                alarmLabel = "Wake 1",
                challengeType = ChallengeType.SQUAT,
                squatCount = 15,
                outcome = AlarmOutcome.COMPLETED,
                timestampMillis = now
            ),
            AlarmHistoryEntity(
                alarmId = 2L,
                alarmLabel = "Wake 2",
                challengeType = ChallengeType.SQUAT,
                outcome = AlarmOutcome.ORDINARY_BYPASSED,
                timestampMillis = now - day,
                failureReason = "15s hold + cognitive equation bypass"
            ),
            AlarmHistoryEntity(
                alarmId = 3L,
                alarmLabel = "Wake 3",
                challengeType = ChallengeType.RUN,
                outcome = AlarmOutcome.EMERGENCY_DISMISSED,
                timestampMillis = now - 2 * day,
                failureReason = "Genuine emergency immediate stop"
            ),
            AlarmHistoryEntity(
                alarmId = 4L,
                alarmLabel = "Wake 4",
                challengeType = ChallengeType.JUMP,
                jumpCount = 5,
                outcome = AlarmOutcome.CHALLENGE_SWITCHED,
                timestampMillis = now - 3 * day,
                failureReason = "Switched Jump -> Math"
            ),
            AlarmHistoryEntity(
                alarmId = 5L,
                alarmLabel = "Wake 5",
                challengeType = ChallengeType.WALK,
                stepsCount = 10,
                outcome = AlarmOutcome.SNOOZED,
                timestampMillis = now
            )
        )

        val summary = WakeMotionRepository.computeStatsSummary(entries, StatsPeriod.WEEK, now)

        assertEquals(1, summary.totalAlarmsCompleted)
        assertEquals(1, summary.currentStreakDays)
        assertEquals(1, summary.longestStreakDays)
        assertEquals(1, summary.ordinaryBypasses)
        assertEquals(1, summary.emergencyDismissals)
        assertEquals(1, summary.challengeSwitches)
        assertEquals(1, summary.snoozedAlarms)
        assertEquals(0, summary.missedAlarms)
        // 1 completion out of 4 resolved (completed + ordinary bypass + emergency + switched) = 25%
        assertEquals(25, summary.weeklySuccessRatePercent)
        // 2 bypasses (1 ordinary + 1 emergency) out of 4 resolved = 50%
        assertEquals(50, summary.bypassFrequencyPercent)
        assertEquals(1.0, summary.dailyBarValues.sumOf { it.second.toDouble() }, 0.01)
        assertTrue(summary.behavioralInsight.contains("50%"))
    }
}
