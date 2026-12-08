package com.example.domain.model

import com.example.R
import kotlinx.serialization.Serializable

@Serializable
enum class ChallengeType(
    val title: String,
    val shortDesc: String,
    val instruction: String,
    val safetyNote: String,
    val isDurationBased: Boolean,
    val unitLabel: String
) {
    RUN(
        title = "Run",
        shortDesc = "Run in place or move around",
        instruction = "Run in place at a steady pace with your phone held securely.",
        safetyNote = "Run in place in a clear area rather than running while looking at your screen.",
        isDurationBased = true,
        unitLabel = "SECONDS"
    ),
    SHAKE(
        title = "Shake",
        shortDesc = "Shake your phone firmly",
        instruction = "Shake your phone firmly back and forth in deliberate cycles.",
        safetyNote = "Grip your device securely with space around you.",
        isDurationBased = false,
        unitLabel = "SHAKES"
    ),
    JUMP(
        title = "Jump",
        shortDesc = "Do vertical jumps",
        instruction = "Perform full vertical jumps with your phone held close to your body.",
        safetyNote = "Check overhead clearance and land softly on a stable surface.",
        isDurationBased = false,
        unitLabel = "JUMPS"
    ),
    SQUAT(
        title = "Squat",
        shortDesc = "Do full squats",
        instruction = "Hold phone vertically against your chest or in pocket, then squat down and stand up.",
        safetyNote = "Keep your knees aligned and move within a comfortable range of motion.",
        isDurationBased = false,
        unitLabel = "SQUATS"
    ),
    WALK(
        title = "Walk",
        shortDesc = "Walk a set number of steps",
        instruction = "Walk steadily around the room until the step target is reached.",
        safetyNote = "Watch your path and obstacles while waking up.",
        isDurationBased = false,
        unitLabel = "STEPS"
    ),
    STAIRS(
        title = "Stairs",
        shortDesc = "Climb stairs (up and down)",
        instruction = "Walk up or down stairs steadily; barometer and step sensors verify elevation.",
        safetyNote = "Use a handrail and turn on lights before climbing stairs.",
        isDurationBased = false,
        unitLabel = "STEPS"
    ),
    RANDOM(
        title = "Random",
        shortDesc = "Surprise approved challenge",
        instruction = "A random approved activity challenge will be selected when the alarm rings.",
        safetyNote = "Only challenges marked as enabled and safe on this device will be picked.",
        isDurationBased = false,
        unitLabel = "RANDOM"
    ),
    COMBINED(
        title = "Combined",
        shortDesc = "Multi-step activity sequence",
        instruction = "Complete each sequential physical challenge in order to dismiss the alarm.",
        safetyNote = "Take a brief breath between sequential activities.",
        isDurationBased = false,
        unitLabel = "STEPS"
    );

    companion object {
        fun selectableSingleChallenges(): List<ChallengeType> =
            listOf(RUN, SHAKE, JUMP, SQUAT, WALK, STAIRS)
    }

    fun recommendedPlacement(): PhonePlacement = when (this) {
        SQUAT -> PhonePlacement.CHEST_ARM
        SHAKE -> PhonePlacement.HAND_HELD
        RUN, WALK, JUMP, STAIRS -> PhonePlacement.POCKET
        RANDOM, COMBINED -> PhonePlacement.ANY
    }
}

@Serializable
data class ActivityCalibrationProfile(
    val challengeType: ChallengeType,
    val isCalibrated: Boolean = false,
    val calibratedAtMillis: Long = 0L,
    val sampleRepsCount: Int = 0,
    val avgCycleDurationMs: Long = 1800L,
    val minCycleDurationMs: Long = 1050L,
    val maxCycleDurationMs: Long = 6200L,
    val typicalPeakVertical: Float = 2.6f,
    val typicalDescentPeak: Float = 2.2f,
    val restNoiseFloor: Float = 0.25f,
    val typicalTiltCos: Float = 0.85f,
    val maxAllowedGyroRms: Float = 2.1f,
    val verticalDominanceRatio: Float = 1.6f,
    val recommendedPlacement: PhonePlacement = challengeType.recommendedPlacement(),
    val calibrationConfidencePercent: Int = 0
)

@Serializable
enum class DifficultyLevel(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
    EXTREME("Extreme"),
    CUSTOM("Custom");

    fun defaultTargetFor(challenge: ChallengeType): Int = when (challenge) {
        ChallengeType.SHAKE -> when (this) {
            EASY -> 15; MEDIUM -> 30; HARD -> 60; EXTREME -> 100; CUSTOM -> 30
        }
        ChallengeType.WALK -> when (this) {
            EASY -> 20; MEDIUM -> 50; HARD -> 100; EXTREME -> 200; CUSTOM -> 50
        }
        ChallengeType.RUN -> when (this) {
            EASY -> 10; MEDIUM -> 20; HARD -> 30; EXTREME -> 60; CUSTOM -> 30
        }
        ChallengeType.JUMP -> when (this) {
            EASY -> 5; MEDIUM -> 10; HARD -> 15; EXTREME -> 25; CUSTOM -> 10
        }
        ChallengeType.SQUAT -> when (this) {
            EASY -> 5; MEDIUM -> 10; HARD -> 15; EXTREME -> 20; CUSTOM -> 10
        }
        ChallengeType.STAIRS -> when (this) {
            EASY -> 15; MEDIUM -> 25; HARD -> 40; EXTREME -> 60; CUSTOM -> 25
        }
        ChallengeType.RANDOM, ChallengeType.COMBINED -> 30
    }
}

@Serializable
enum class ReminderType(val label: String, val subtitle: String) {
    ALARM("Alarm Reminder", "Full-screen ringing alarm with snooze & dismissal"),
    STANDARD("Standard Reminder", "Notification with title and quick actions"),
    SILENT("Silent Reminder", "Quiet notification without sound or vibration"),
    PERSISTENT("Persistent Reminder", "Ongoing notification until completed or dismissed"),
    CHECKLIST("Checklist Reminder", "Linked to unfinished checklist tasks"),
    COUNTDOWN("Countdown Reminder", "Alarm triggered after a countdown timer"),
    STANDALONE_ALARM("Standalone Alarm", "Alarm clock without an associated note")
}

@Serializable
enum class ReminderPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent")
}

@Serializable
enum class AlarmCategory(val label: String) {
    GENERAL("General"),
    WORK("Work"),
    HEALTH("Health"),
    PERSONAL("Personal"),
    CHECKLIST("Checklist"),
    TIMER("Timer"),
    WAKEUP("Wake-Up")
}

@Serializable
enum class RecurrenceType(val label: String) {
    ONCE("Once"),
    DAILY("Every day"),
    WEEKDAYS("Weekdays"),
    WEEKENDS("Weekends"),
    WEEKLY_DAYS("Selected days"),
    EVERY_WEEK("Every week"),
    EVERY_2_WEEKS("Every 2 weeks"),
    EVERY_MONTH("Every month"),
    EVERY_YEAR("Every year"),
    INTERVAL_MINUTES("Every N minutes"),
    INTERVAL_HOURS("Every N hours"),
    INTERVAL_DAYS("Every N days")
}

@Serializable
enum class DismissalMethod(val label: String, val description: String) {
    TAP("Tap to Dismiss", "Single tap on dismiss control"),
    SWIPE("Swipe to Dismiss", "Slide across bar to prevent accidental taps"),
    HOLD_3S("Hold 3 Seconds", "Press and hold for 3 seconds to dismiss"),
    MATH("Math Question", "Solve a simple arithmetic problem"),
    TYPE_PHRASE("Type Phrase", "Type the displayed wake-up phrase"),
    MEMORY_PATTERN("Memory Pattern", "Repeat the highlighted dot sequence"),
    PHYSICAL_CHALLENGE("Activity Sensor", "Complete physical motion verified by device sensors")
}

@Serializable
enum class SoundOutputMode(val label: String) {
    SOUND_AND_VIBRATION("Sound & Vibration"),
    SOUND_ONLY("Sound Only"),
    VIBRATION_ONLY("Vibration Only"),
    SILENT("Silent")
}

@Serializable
enum class RingtoneSourceType(val label: String) {
    BUILT_IN("Built-In"),
    CUSTOM_STORAGE("Imported Audio"),
    SYSTEM_RINGTONE("System Sound"),
    RANDOM_BUILT_IN("Random Built-In")
}

@Serializable
enum class RingtoneCategory(val label: String) {
    MINIMALIST("Minimalist"),
    GENTLE("Gentle"),
    CLASSIC("Classic"),
    LOUD_URGENT("Loud and Urgent"),
    AMBIENT("Ambient")
}

@Serializable
enum class BuiltInRingtone(
    val id: String,
    val title: String,
    val category: RingtoneCategory,
    val rawResId: Int
) {
    // Minimalist
    DIGITAL_PULSE("digital_pulse", "Digital Pulse", RingtoneCategory.MINIMALIST, R.raw.tone_digital_pulse),
    DOT_SIGNAL("dot_signal", "Dot Signal", RingtoneCategory.MINIMALIST, R.raw.tone_dot_signal),
    MONO_BELL("mono_bell", "Mono Bell", RingtoneCategory.MINIMALIST, R.raw.tone_mono_bell),
    SOFT_BEEP("soft_beep", "Soft Beep", RingtoneCategory.MINIMALIST, R.raw.tone_soft_beep),
    BINARY("binary", "Binary", RingtoneCategory.MINIMALIST, R.raw.tone_binary),
    NEON_PULSE("neon_pulse", "Neon Pulse", RingtoneCategory.MINIMALIST, R.raw.tone_neon_pulse),

    // Gentle
    MORNING_BREEZE("morning_breeze", "Morning Breeze", RingtoneCategory.GENTLE, R.raw.tone_morning_breeze),
    SOFT_PIANO("soft_piano", "Soft Piano", RingtoneCategory.GENTLE, R.raw.tone_soft_piano),
    QUIET_DAWN("quiet_dawn", "Quiet Dawn", RingtoneCategory.GENTLE, R.raw.tone_quiet_dawn),
    GENTLE_WAVES("gentle_waves", "Gentle Waves", RingtoneCategory.GENTLE, R.raw.tone_gentle_waves),
    SUNRISE("sunrise", "Sunrise", RingtoneCategory.GENTLE, R.raw.tone_sunrise),
    DREAMSCAPE("dreamscape", "Dreamscape", RingtoneCategory.GENTLE, R.raw.tone_dreamscape),

    // Classic
    DIGITAL_CLOCK("digital_clock", "Digital Clock", RingtoneCategory.CLASSIC, R.raw.tone_digital_clock),
    CLASSIC_BELL("classic_bell", "Classic Bell", RingtoneCategory.CLASSIC, R.raw.tone_classic_bell),
    RETRO_ALARM("retro_alarm", "Retro Alarm", RingtoneCategory.CLASSIC, R.raw.tone_retro_alarm),
    MECHANICAL_CLOCK("mechanical_clock", "Mechanical Clock", RingtoneCategory.CLASSIC, R.raw.tone_mechanical_clock),
    TWIN_BELL("twin_bell", "Twin Bell", RingtoneCategory.CLASSIC, R.raw.tone_twin_bell),
    ELECTRONIC_ALARM("electronic_alarm", "Electronic Alarm", RingtoneCategory.CLASSIC, R.raw.tone_electronic_alarm),

    // Loud and Urgent
    RAPID_PULSE("rapid_pulse", "Rapid Pulse", RingtoneCategory.LOUD_URGENT, R.raw.tone_rapid_pulse),
    HIGH_ALERT("high_alert", "High Alert", RingtoneCategory.LOUD_URGENT, R.raw.tone_high_alert),
    WAKE_UP("wake_up", "Wake Up", RingtoneCategory.LOUD_URGENT, R.raw.tone_wake_up),
    CRITICAL_SIGNAL("critical_signal", "Critical Signal", RingtoneCategory.LOUD_URGENT, R.raw.tone_critical_signal),
    EMERGENCY_BEEP("emergency_beep", "Emergency Beep", RingtoneCategory.LOUD_URGENT, R.raw.tone_emergency_beep),
    RISING_ALARM("rising_alarm", "Rising Alarm", RingtoneCategory.LOUD_URGENT, R.raw.tone_rising_alarm),

    // Ambient
    RAINFALL("rainfall", "Rainfall", RingtoneCategory.AMBIENT, R.raw.tone_rainfall),
    OCEAN_WAVES("ocean_waves", "Ocean Waves", RingtoneCategory.AMBIENT, R.raw.tone_ocean_waves),
    FOREST_MORNING("forest_morning", "Forest Morning", RingtoneCategory.AMBIENT, R.raw.tone_forest_morning),
    WIND_CHIMES("wind_chimes", "Wind Chimes", RingtoneCategory.AMBIENT, R.raw.tone_wind_chimes),
    SPACE_ECHO("space_echo", "Space Echo", RingtoneCategory.AMBIENT, R.raw.tone_space_echo),
    NIGHT_SIGNAL("night_signal", "Night Signal", RingtoneCategory.AMBIENT, R.raw.tone_night_signal);

    companion object {
        fun fromId(id: String): BuiltInRingtone =
            entries.firstOrNull { it.id == id } ?: DIGITAL_PULSE

        fun byCategory(category: RingtoneCategory): List<BuiltInRingtone> =
            entries.filter { it.category == category }
    }
}

@Serializable
enum class VibrationPattern(val label: String, val timings: LongArray) {
    SHORT_PULSE("Short Pulse", longArrayOf(0, 200, 350)),
    DOUBLE_PULSE("Double Pulse", longArrayOf(0, 220, 140, 220, 520)),
    TRIPLE_PULSE("Triple Pulse", longArrayOf(0, 160, 110, 160, 110, 160, 500)),
    HEARTBEAT("Heartbeat", longArrayOf(0, 160, 130, 280, 680)),
    CONTINUOUS("Continuous", longArrayOf(0, 900, 120)),
    GRADUAL("Gradual", longArrayOf(0, 150, 350, 300, 300, 500, 250, 750, 350)),
    RAPID("Rapid", longArrayOf(0, 110, 90, 110, 90)),
    MORSE("Morse-Style", longArrayOf(0, 120, 100, 120, 100, 120, 160, 360, 100, 360, 100, 360, 400)),
    GENTLE("Gentle", longArrayOf(0, 180, 700)),
    STRONG("Strong", longArrayOf(0, 650, 180, 650, 180)),
    CUSTOM("Custom Pattern", longArrayOf(0, 300, 250)),
    OFF("Off", longArrayOf());

    fun buildTimings(customPulseMs: Int = 300, customPauseMs: Int = 250): LongArray {
        return if (this == CUSTOM) {
            longArrayOf(0, customPulseMs.toLong().coerceIn(50L, 2000L), customPauseMs.toLong().coerceIn(50L, 2000L))
        } else timings
    }
}

@Serializable
enum class PhonePlacement(val label: String, val guidance: String) {
    HAND_HELD("In Hand", "Hold the phone firmly in your hand while moving."),
    POCKET("In Pocket", "Place the phone securely in a front trouser pocket."),
    CHEST_ARM("Against Chest", "Hold the phone flat against your chest with both hands."),
    ANY("Flexible", "Hold securely or place in pocket as comfortable.")
}

@Serializable
enum class HardwareVolumeBehavior(val label: String) {
    NONE("No action"),
    SNOOZE("Snooze alarm"),
    SILENCE("Silence audio")
}

@Serializable
enum class AlarmBrightnessMode(val label: String) {
    SYSTEM("System default"),
    MEDIUM("Comfortable (55%)"),
    MAX("Maximum brightness")
}

@Serializable
enum class ReminderSortOption(val label: String) {
    TIME("Next trigger"),
    PRIORITY("Priority"),
    TITLE("Title"),
    CREATED("Created")
}

@Serializable
data class ChallengeStep(
    val challengeType: ChallengeType,
    val targetCount: Int,
    val difficulty: DifficultyLevel = DifficultyLevel.MEDIUM,
    val placement: PhonePlacement = PhonePlacement.ANY
)

@Serializable
data class ChecklistItem(
    val id: String,
    val text: String,
    val isChecked: Boolean = false
)

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class StatsPeriod(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    ALL_TIME("All time")
}

@Serializable
enum class AlarmOutcome {
    COMPLETED,
    DISMISSED,
    CHALLENGE_SWITCHED,
    ORDINARY_BYPASSED,
    SNOOZED,
    MISSED,
    EMERGENCY_DISMISSED,
    FAILED;

    fun displayLabel(): String = when (this) {
        COMPLETED -> "Completed"
        DISMISSED -> "Dismissed"
        CHALLENGE_SWITCHED -> "Challenge Switched"
        ORDINARY_BYPASSED -> "Ordinary Bypass"
        SNOOZED -> "Snoozed"
        MISSED -> "Missed"
        EMERGENCY_DISMISSED -> "Emergency Stop"
        FAILED -> "Failed"
    }
}

@Serializable
data class AlarmStatsSummary(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalAlarmsCompleted: Int = 0,
    val averageDismissSeconds: Int = 0,
    val totalSteps: Int = 0,
    val totalRunSeconds: Int = 0,
    val totalJumps: Int = 0,
    val totalShakes: Int = 0,
    val totalSquats: Int = 0,
    val totalStairsSteps: Int = 0,
    val missedAlarms: Int = 0,
    val snoozedAlarms: Int = 0,
    val challengeSwitches: Int = 0,
    val ordinaryBypasses: Int = 0,
    val emergencyDismissals: Int = 0,
    val mostSelectedChallenge: ChallengeType? = null,
    val weeklySuccessRatePercent: Int = 0,
    val periodSuccessRatePercent: Int = 0,
    val bypassFrequencyPercent: Int = 0,
    val behavioralInsight: String = "",
    val dailyBarValues: List<Pair<String, Float>> = emptyList()
)

@Serializable
enum class AnimationSpeedPreset(val label: String, val scaleMultiplier: Float) {
    INSTANT("Instant", 0f),
    FAST("Fast", 0.65f),
    BALANCED("Balanced", 1.0f),
    RELAXED("Relaxed", 1.45f)
}

@Serializable
enum class NoteSurfaceTint(val label: String) {
    DEFAULT("Default"),
    SLATE("Slate"),
    WARM("Warm Sand"),
    CRIMSON("Crimson Subtle"),
    AMOLED("Deep Onyx")
}

