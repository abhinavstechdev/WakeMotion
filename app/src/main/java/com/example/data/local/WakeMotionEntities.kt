package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.AlarmCategory
import com.example.domain.model.AlarmOutcome
import com.example.domain.model.BuiltInRingtone
import com.example.domain.model.ChallengeStep
import com.example.domain.model.ChallengeType
import com.example.domain.model.ChecklistItem
import com.example.domain.model.DifficultyLevel
import com.example.domain.model.DismissalMethod
import com.example.domain.model.PhonePlacement
import com.example.domain.model.RecurrenceType
import com.example.domain.model.ReminderPriority
import com.example.domain.model.ReminderType
import com.example.domain.model.RingtoneSourceType
import com.example.domain.model.SoundOutputMode
import com.example.domain.model.VibrationPattern
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val body: String = "",
    val category: AlarmCategory = AlarmCategory.GENERAL,
    val isLocked: Boolean = false,
    val isChecklist: Boolean = false,
    val checklistJson: String = "[]",
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val folderName: String = "",
    val tagsCsv: String = "",
    val surfaceTint: com.example.domain.model.NoteSurfaceTint = com.example.domain.model.NoteSurfaceTint.DEFAULT,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun checklistItems(): List<ChecklistItem> = runCatching {
        Json.decodeFromString<List<ChecklistItem>>(checklistJson)
    }.getOrDefault(emptyList())

    fun unfinishedCount(): Int = checklistItems().count { !it.isChecked }

    fun tagsList(): List<String> = tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
}

@Serializable
@Entity(tableName = "custom_ringtones")
data class CustomRingtoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val uriString: String,
    val sourceType: RingtoneSourceType = RingtoneSourceType.CUSTOM_STORAGE,
    val durationMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val loopPlayback: Boolean = true,
    val isFavorite: Boolean = false,
    val lastUsedMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String = "Morning Alarm",
    val description: String = "",
    val noteId: Long? = null,
    val category: AlarmCategory = AlarmCategory.WAKEUP,
    val priority: ReminderPriority = ReminderPriority.HIGH,
    val reminderType: ReminderType = ReminderType.ALARM,
    val hour: Int = 6,
    val minute: Int = 30,
    val isEnabled: Boolean = true,
    val isCompleted: Boolean = false,
    val countdownSeconds: Int = 0,
    val triggerEpochMillisOverride: Long? = null,
    val recurrenceType: RecurrenceType = RecurrenceType.ONCE,
    val repeatDaysMask: Int = 0,
    val repeatIntervalValue: Int = 1,
    val specificDateEpochDay: Long? = null,
    val repeatUntilEpochDay: Long? = null,
    val repeatMaxOccurrences: Int? = null,
    val occurrencesCompleted: Int = 0,
    val advanceReminderMinutes: Int = 0,
    val ringtoneSourceType: RingtoneSourceType = RingtoneSourceType.BUILT_IN,
    val builtInRingtoneId: String = BuiltInRingtone.DIGITAL_PULSE.id,
    val customRingtoneId: Long? = null,
    val soundOutputMode: SoundOutputMode = SoundOutputMode.SOUND_AND_VIBRATION,
    val volumePercent: Int = 90,
    val gradualVolume: Boolean = true,
    val fadeInSeconds: Int = 15,
    val loopPlayback: Boolean = true,
    val maxRingingSeconds: Int = 300,
    val bypassDndIfPermitted: Boolean = false,
    val vibrationPattern: VibrationPattern = VibrationPattern.DOUBLE_PULSE,
    val customVibePulseMs: Int = 300,
    val customVibePauseMs: Int = 250,
    val vibrationIntensity: Float = 0.9f,
    val snoozeDurationMinutes: Int = 5,
    val maxSnoozeCount: Int = 3,
    val unlimitedSnooze: Boolean = false,
    val escalatingSnooze: Boolean = false,
    val snoozeDisabled: Boolean = false,
    val snoozedUntilMillis: Long? = null,
    val snoozeCountUsed: Int = 0,
    val snoozeHistoryJson: String = "[]",
    val dismissalMethod: DismissalMethod = DismissalMethod.PHYSICAL_CHALLENGE,
    val challengeType: ChallengeType = ChallengeType.RUN,
    val difficulty: DifficultyLevel = DifficultyLevel.MEDIUM,
    val customTarget: Int = 30,
    val placement: PhonePlacement = PhonePlacement.ANY,
    val combinedSequenceJson: String = "[]",
    val fullScreenPreferred: Boolean = true,
    val hidePrivateContentOnLockScreen: Boolean = true,
    val wakeUpVerificationEnabled: Boolean = false,
    val verificationDelayMinutes: Int = 5,
    val verificationResponseSeconds: Int = 45,
    val verificationFollowUpChallenge: ChallengeType = ChallengeType.SHAKE,
    val strictMode: Boolean = false,
    val lowImpactAlternative: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun effectiveTarget(): Int =
        if (difficulty == DifficultyLevel.CUSTOM) customTarget.coerceAtLeast(1)
        else if (customTarget > 0) customTarget
        else difficulty.defaultTargetFor(challengeType)

    fun challengeSequence(): List<ChallengeStep> {
        return runCatching {
            if (challengeType == ChallengeType.COMBINED) {
                val decoded = Json.decodeFromString<List<ChallengeStep>>(combinedSequenceJson)
                decoded.ifEmpty {
                    listOf(
                        ChallengeStep(ChallengeType.SHAKE, 20),
                        ChallengeStep(ChallengeType.WALK, 30),
                        ChallengeStep(ChallengeType.JUMP, 10)
                    )
                }
            } else {
                listOf(
                    ChallengeStep(
                        challengeType = challengeType,
                        targetCount = effectiveTarget(),
                        difficulty = difficulty,
                        placement = placement
                    )
                )
            }
        }.getOrDefault(listOf(ChallengeStep(ChallengeType.SHAKE, 20)))
    }

    fun isRepeating(): Boolean = when (recurrenceType) {
        RecurrenceType.ONCE -> repeatDaysMask != 0
        RecurrenceType.WEEKLY_DAYS -> repeatDaysMask != 0
        else -> true
    }

    fun isDayEnabled(calendarDayOfWeek: Int): Boolean {
        val bit = 1 shl (calendarDayOfWeek - 1)
        return (repeatDaysMask and bit) != 0
    }

    fun displayRingtoneName(): String = when (ringtoneSourceType) {
        RingtoneSourceType.RANDOM_BUILT_IN -> "Random Ringtone"
        RingtoneSourceType.CUSTOM_STORAGE, RingtoneSourceType.SYSTEM_RINGTONE -> "Custom Sound"
        RingtoneSourceType.BUILT_IN -> BuiltInRingtone.fromId(builtInRingtoneId).title
    }
}

@Serializable
@Entity(tableName = "alarm_history")
data class AlarmHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val alarmId: Long,
    val alarmLabel: String,
    val outcome: AlarmOutcome,
    val challengeType: ChallengeType,
    val scheduledTimeMillis: Long = System.currentTimeMillis(),
    val actualTriggerMillis: Long = System.currentTimeMillis(),
    val deliveryDelaySeconds: Int = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val dismissDurationSeconds: Int = 0,
    val failureReason: String = "",
    val isPrivateNote: Boolean = false,
    val stepsCount: Int = 0,
    val runDurationSeconds: Int = 0,
    val jumpCount: Int = 0,
    val shakeCount: Int = 0,
    val squatCount: Int = 0,
    val stairsStepsCount: Int = 0
)
