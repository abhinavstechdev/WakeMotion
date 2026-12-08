package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ActivityCalibrationProfile
import com.example.domain.model.AlarmBrightnessMode
import com.example.domain.model.AnimationSpeedPreset
import com.example.domain.model.BuiltInRingtone
import com.example.domain.model.ChallengeType
import com.example.domain.model.HardwareVolumeBehavior
import com.example.domain.model.ReminderType
import com.example.domain.model.ThemeMode
import com.example.domain.model.VibrationPattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.wakeMotionDataStore: DataStore<Preferences> by preferencesDataStore(name = "wakemotion_prefs")
private val calibrationJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

@Serializable
data class AppPreferences(
    val userName: String = "Early Riser",
    val onboardingCompleted: Boolean = false,
    val permissionsSetupCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val use24HourClock: Boolean = true,
    val reducedMotion: Boolean = false,
    val hapticIntensity: Float = 0.85f,
    // Motion & Animation Customization
    val animationsEnabled: Boolean = true,
    val animationSpeedPreset: AnimationSpeedPreset = AnimationSpeedPreset.BALANCED,
    val animationIntensity: Float = 1.0f,
    val screenTransitionsEnabled: Boolean = true,
    val sharedElementTransitionsEnabled: Boolean = true,
    val buttonFeedbackEnabled: Boolean = true,
    val gestureAnimationsEnabled: Boolean = true,
    val listAnimationsEnabled: Boolean = true,
    val ambientAnimationsEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val followSystemAnimationPreferences: Boolean = true,
    val performanceMode: Boolean = false,
    // Notes UI & Privacy Preferences
    val noteGridView: Boolean = true,
    val recentSearchesCsv: String = "",
    val appLockPin: String = "",
    // Challenge & Calibration
    val defaultStrictMode: Boolean = false,
    val defaultWakeVerification: Boolean = false,
    val verificationDelayMinutes: Int = 5,
    val verificationResponseSeconds: Int = 45,
    val verificationMaxAttempts: Int = 2,
    val shakeSensitivity: Float = 1.0f,
    val walkSensitivity: Float = 1.0f,
    val runSensitivity: Float = 1.0f,
    val jumpSensitivity: Float = 1.0f,
    val squatSensitivity: Float = 1.0f,
    val stairsSensitivity: Float = 1.0f,
    val accelerometerRestOffset: Float = 0f,
    val lastCalibrationMillis: Long = 0L,
    val activityCalibrationsJson: String = "{}",
    val approvedRandomChallengesMask: Int = 0b111111,
    val lastAlarmSuccessMillis: Long = 0L,
    val lastAlarmAttemptedMillis: Long = 0L,
    val lastDeliveryDelaySeconds: Int = 0,
    val lastAlarmFailureMillis: Long = 0L,
    val lastAlarmFailureReason: String = "",
    val lowImpactModePreferred: Boolean = false,
    // Upgraded Alarm & Reminder Defaults
    val defaultReminderType: ReminderType = ReminderType.ALARM,
    val defaultBuiltInRingtoneId: String = BuiltInRingtone.DIGITAL_PULSE.id,
    val defaultVolumePercent: Int = 90,
    val defaultVibrationPattern: VibrationPattern = VibrationPattern.DOUBLE_PULSE,
    val defaultSnoozeMinutes: Int = 5,
    val defaultMaxRingingSeconds: Int = 300,
    val defaultGradualVolume: Boolean = true,
    val defaultFullScreenPreferred: Boolean = true,
    val hideLockedNotesOnLockScreen: Boolean = true,
    val missedAlarmNotificationsEnabled: Boolean = true,
    val historyRetentionDays: Int = 30,
    val hardwareVolumeButtonBehavior: HardwareVolumeBehavior = HardwareVolumeBehavior.SNOOZE,
    val cameraFlashAlertEnabled: Boolean = false,
    val alarmBrightnessMode: AlarmBrightnessMode = AlarmBrightnessMode.MEDIUM,
    val favoriteBuiltInRingtoneIds: String = "",
    val recentRingtoneIds: String = ""
) {
    fun sensitivityFor(type: ChallengeType): Float = when (type) {
        ChallengeType.SHAKE -> shakeSensitivity
        ChallengeType.WALK -> walkSensitivity
        ChallengeType.RUN -> runSensitivity
        ChallengeType.JUMP -> jumpSensitivity
        ChallengeType.SQUAT -> squatSensitivity
        ChallengeType.STAIRS -> stairsSensitivity
        else -> 1.0f
    }

    fun calibrationProfilesMap(): Map<String, ActivityCalibrationProfile> =
        runCatching {
            calibrationJson.decodeFromString<Map<String, ActivityCalibrationProfile>>(activityCalibrationsJson)
        }.getOrDefault(emptyMap())

    fun calibrationFor(type: ChallengeType): ActivityCalibrationProfile? =
        calibrationProfilesMap()[type.name]?.takeIf { it.isCalibrated }

    fun withCalibrationProfile(profile: ActivityCalibrationProfile): AppPreferences {
        val next = calibrationProfilesMap().toMutableMap()
        next[profile.challengeType.name] = profile
        return copy(
            activityCalibrationsJson = calibrationJson.encodeToString(next),
            lastCalibrationMillis = System.currentTimeMillis(),
            accelerometerRestOffset = (profile.restNoiseFloor - 0.25f).coerceIn(0f, 0.8f)
        )
    }

    fun withoutCalibration(type: ChallengeType? = null): AppPreferences {
        if (type == null) return copy(activityCalibrationsJson = "{}", accelerometerRestOffset = 0f)
        val next = calibrationProfilesMap().toMutableMap()
        next.remove(type.name)
        return copy(activityCalibrationsJson = calibrationJson.encodeToString(next))
    }

    fun isChallengeApprovedForRandom(type: ChallengeType): Boolean {
        val idx = ChallengeType.selectableSingleChallenges().indexOf(type)
        if (idx < 0) return false
        return (approvedRandomChallengesMask and (1 shl idx)) != 0
    }

    fun favoriteBuiltInSet(): Set<String> =
        favoriteBuiltInRingtoneIds.split(",").filter { it.isNotBlank() }.toSet()

    fun recentRingtoneList(): List<String> =
        recentRingtoneIds.split(",").filter { it.isNotBlank() }

    fun recentSearchList(): List<String> =
        recentSearchesCsv.split("|").filter { it.isNotBlank() }
}

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val PERMISSIONS_DONE = booleanPreferencesKey("permissions_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_24H = booleanPreferencesKey("use_24h")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val HAPTIC_INTENSITY = floatPreferencesKey("haptic_intensity")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val ANIMATION_SPEED_PRESET = stringPreferencesKey("animation_speed_preset")
        val ANIMATION_INTENSITY = floatPreferencesKey("animation_intensity")
        val SCREEN_TRANSITIONS = booleanPreferencesKey("screen_transitions")
        val SHARED_ELEMENTS = booleanPreferencesKey("shared_elements")
        val BUTTON_FEEDBACK = booleanPreferencesKey("button_feedback")
        val GESTURE_ANIMATIONS = booleanPreferencesKey("gesture_animations")
        val LIST_ANIMATIONS = booleanPreferencesKey("list_animations")
        val AMBIENT_ANIMATIONS = booleanPreferencesKey("ambient_animations")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val FOLLOW_SYSTEM_ANIM = booleanPreferencesKey("follow_system_anim")
        val PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")
        val NOTE_GRID_VIEW = booleanPreferencesKey("note_grid_view")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val STRICT_MODE = booleanPreferencesKey("strict_mode")
        val WAKE_VERIFICATION = booleanPreferencesKey("wake_verification")
        val VERIFY_DELAY_MIN = intPreferencesKey("verify_delay_min")
        val VERIFY_RESP_SEC = intPreferencesKey("verify_resp_sec")
        val VERIFY_MAX_ATTEMPTS = intPreferencesKey("verify_max_attempts")
        val SENS_SHAKE = floatPreferencesKey("sens_shake")
        val SENS_WALK = floatPreferencesKey("sens_walk")
        val SENS_RUN = floatPreferencesKey("sens_run")
        val SENS_JUMP = floatPreferencesKey("sens_jump")
        val SENS_SQUAT = floatPreferencesKey("sens_squat")
        val SENS_STAIRS = floatPreferencesKey("sens_stairs")
        val ACCEL_OFFSET = floatPreferencesKey("accel_offset")
        val LAST_CAL_MILLIS = longPreferencesKey("last_cal_millis")
        val ACTIVITY_CALIBRATIONS_JSON = stringPreferencesKey("activity_calibrations_json")
        val RANDOM_MASK = intPreferencesKey("random_mask")
        val LAST_SUCCESS_MILLIS = longPreferencesKey("last_success_millis")
        val LAST_ATTEMPTED_MILLIS = longPreferencesKey("last_attempted_millis")
        val LAST_DELAY_SEC = intPreferencesKey("last_delay_sec")
        val LAST_FAILURE_MILLIS = longPreferencesKey("last_failure_millis")
        val LAST_FAILURE_REASON = stringPreferencesKey("last_failure_reason")
        val LOW_IMPACT = booleanPreferencesKey("low_impact")
        val DEF_REMINDER_TYPE = stringPreferencesKey("def_reminder_type")
        val DEF_RINGTONE_ID = stringPreferencesKey("def_ringtone_id")
        val DEF_VOLUME = intPreferencesKey("def_volume")
        val DEF_VIBE = stringPreferencesKey("def_vibe")
        val DEF_SNOOZE_MIN = intPreferencesKey("def_snooze_min")
        val DEF_MAX_RING_SEC = intPreferencesKey("def_max_ring_sec")
        val DEF_GRADUAL_VOL = booleanPreferencesKey("def_gradual_vol")
        val DEF_FULLSCREEN = booleanPreferencesKey("def_fullscreen")
        val HIDE_LOCKED_ON_LOCK = booleanPreferencesKey("hide_locked_on_lock")
        val MISSED_NOTIFS = booleanPreferencesKey("missed_notifs")
        val HISTORY_RETENTION = intPreferencesKey("history_retention")
        val HW_VOL_BEHAVIOR = stringPreferencesKey("hw_vol_behavior")
        val FLASH_ALERT = booleanPreferencesKey("flash_alert")
        val BRIGHTNESS_MODE = stringPreferencesKey("brightness_mode")
        val FAV_RINGTONES = stringPreferencesKey("fav_ringtones")
        val RECENT_RINGTONES = stringPreferencesKey("recent_ringtones")
    }

    val preferencesFlow: Flow<AppPreferences> = context.wakeMotionDataStore.data.map { prefs ->
        AppPreferences(
            userName = prefs[Keys.USER_NAME] ?: "Early Riser",
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            permissionsSetupCompleted = prefs[Keys.PERMISSIONS_DONE] ?: false,
            themeMode = prefs[Keys.THEME_MODE]?.let { n -> ThemeMode.entries.firstOrNull { it.name == n } } ?: ThemeMode.SYSTEM,
            use24HourClock = prefs[Keys.USE_24H] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            hapticIntensity = prefs[Keys.HAPTIC_INTENSITY] ?: 0.85f,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            animationSpeedPreset = prefs[Keys.ANIMATION_SPEED_PRESET]?.let { n ->
                AnimationSpeedPreset.entries.firstOrNull { it.name == n }
            } ?: AnimationSpeedPreset.BALANCED,
            animationIntensity = prefs[Keys.ANIMATION_INTENSITY] ?: 1.0f,
            screenTransitionsEnabled = prefs[Keys.SCREEN_TRANSITIONS] ?: true,
            sharedElementTransitionsEnabled = prefs[Keys.SHARED_ELEMENTS] ?: true,
            buttonFeedbackEnabled = prefs[Keys.BUTTON_FEEDBACK] ?: true,
            gestureAnimationsEnabled = prefs[Keys.GESTURE_ANIMATIONS] ?: true,
            listAnimationsEnabled = prefs[Keys.LIST_ANIMATIONS] ?: true,
            ambientAnimationsEnabled = prefs[Keys.AMBIENT_ANIMATIONS] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true,
            followSystemAnimationPreferences = prefs[Keys.FOLLOW_SYSTEM_ANIM] ?: true,
            performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: false,
            noteGridView = prefs[Keys.NOTE_GRID_VIEW] ?: true,
            recentSearchesCsv = prefs[Keys.RECENT_SEARCHES] ?: "",
            appLockPin = prefs[Keys.APP_LOCK_PIN] ?: "",
            defaultStrictMode = prefs[Keys.STRICT_MODE] ?: false,
            defaultWakeVerification = prefs[Keys.WAKE_VERIFICATION] ?: false,
            verificationDelayMinutes = prefs[Keys.VERIFY_DELAY_MIN] ?: 5,
            verificationResponseSeconds = prefs[Keys.VERIFY_RESP_SEC] ?: 45,
            verificationMaxAttempts = prefs[Keys.VERIFY_MAX_ATTEMPTS] ?: 2,
            shakeSensitivity = prefs[Keys.SENS_SHAKE] ?: 1.0f,
            walkSensitivity = prefs[Keys.SENS_WALK] ?: 1.0f,
            runSensitivity = prefs[Keys.SENS_RUN] ?: 1.0f,
            jumpSensitivity = prefs[Keys.SENS_JUMP] ?: 1.0f,
            squatSensitivity = prefs[Keys.SENS_SQUAT] ?: 1.0f,
            stairsSensitivity = prefs[Keys.SENS_STAIRS] ?: 1.0f,
            accelerometerRestOffset = prefs[Keys.ACCEL_OFFSET] ?: 0f,
            lastCalibrationMillis = prefs[Keys.LAST_CAL_MILLIS] ?: 0L,
            activityCalibrationsJson = prefs[Keys.ACTIVITY_CALIBRATIONS_JSON] ?: "{}",
            approvedRandomChallengesMask = prefs[Keys.RANDOM_MASK] ?: 0b111111,
            lastAlarmSuccessMillis = prefs[Keys.LAST_SUCCESS_MILLIS] ?: 0L,
            lastAlarmAttemptedMillis = prefs[Keys.LAST_ATTEMPTED_MILLIS] ?: 0L,
            lastDeliveryDelaySeconds = prefs[Keys.LAST_DELAY_SEC] ?: 0,
            lastAlarmFailureMillis = prefs[Keys.LAST_FAILURE_MILLIS] ?: 0L,
            lastAlarmFailureReason = prefs[Keys.LAST_FAILURE_REASON] ?: "",
            lowImpactModePreferred = prefs[Keys.LOW_IMPACT] ?: false,
            defaultReminderType = prefs[Keys.DEF_REMINDER_TYPE]?.let { n -> ReminderType.entries.firstOrNull { it.name == n } } ?: ReminderType.ALARM,
            defaultBuiltInRingtoneId = prefs[Keys.DEF_RINGTONE_ID] ?: BuiltInRingtone.DIGITAL_PULSE.id,
            defaultVolumePercent = prefs[Keys.DEF_VOLUME] ?: 90,
            defaultVibrationPattern = prefs[Keys.DEF_VIBE]?.let { n -> VibrationPattern.entries.firstOrNull { it.name == n } } ?: VibrationPattern.DOUBLE_PULSE,
            defaultSnoozeMinutes = prefs[Keys.DEF_SNOOZE_MIN] ?: 5,
            defaultMaxRingingSeconds = prefs[Keys.DEF_MAX_RING_SEC] ?: 300,
            defaultGradualVolume = prefs[Keys.DEF_GRADUAL_VOL] ?: true,
            defaultFullScreenPreferred = prefs[Keys.DEF_FULLSCREEN] ?: true,
            hideLockedNotesOnLockScreen = prefs[Keys.HIDE_LOCKED_ON_LOCK] ?: true,
            missedAlarmNotificationsEnabled = prefs[Keys.MISSED_NOTIFS] ?: true,
            historyRetentionDays = prefs[Keys.HISTORY_RETENTION] ?: 30,
            hardwareVolumeButtonBehavior = prefs[Keys.HW_VOL_BEHAVIOR]?.let { n -> HardwareVolumeBehavior.entries.firstOrNull { it.name == n } } ?: HardwareVolumeBehavior.SNOOZE,
            cameraFlashAlertEnabled = prefs[Keys.FLASH_ALERT] ?: false,
            alarmBrightnessMode = prefs[Keys.BRIGHTNESS_MODE]?.let { n -> AlarmBrightnessMode.entries.firstOrNull { it.name == n } } ?: AlarmBrightnessMode.MEDIUM,
            favoriteBuiltInRingtoneIds = prefs[Keys.FAV_RINGTONES] ?: "",
            recentRingtoneIds = prefs[Keys.RECENT_RINGTONES] ?: ""
        )
    }

    suspend fun getSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        val current = getSnapshot()
        val next = transform(current)
        context.wakeMotionDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = next.userName
            prefs[Keys.ONBOARDING_DONE] = next.onboardingCompleted
            prefs[Keys.PERMISSIONS_DONE] = next.permissionsSetupCompleted
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.USE_24H] = next.use24HourClock
            prefs[Keys.REDUCED_MOTION] = next.reducedMotion
            prefs[Keys.HAPTIC_INTENSITY] = next.hapticIntensity
            prefs[Keys.ANIMATIONS_ENABLED] = next.animationsEnabled
            prefs[Keys.ANIMATION_SPEED_PRESET] = next.animationSpeedPreset.name
            prefs[Keys.ANIMATION_INTENSITY] = next.animationIntensity
            prefs[Keys.SCREEN_TRANSITIONS] = next.screenTransitionsEnabled
            prefs[Keys.SHARED_ELEMENTS] = next.sharedElementTransitionsEnabled
            prefs[Keys.BUTTON_FEEDBACK] = next.buttonFeedbackEnabled
            prefs[Keys.GESTURE_ANIMATIONS] = next.gestureAnimationsEnabled
            prefs[Keys.LIST_ANIMATIONS] = next.listAnimationsEnabled
            prefs[Keys.AMBIENT_ANIMATIONS] = next.ambientAnimationsEnabled
            prefs[Keys.HAPTIC_FEEDBACK_ENABLED] = next.hapticFeedbackEnabled
            prefs[Keys.FOLLOW_SYSTEM_ANIM] = next.followSystemAnimationPreferences
            prefs[Keys.PERFORMANCE_MODE] = next.performanceMode
            prefs[Keys.NOTE_GRID_VIEW] = next.noteGridView
            prefs[Keys.RECENT_SEARCHES] = next.recentSearchesCsv
            prefs[Keys.APP_LOCK_PIN] = next.appLockPin
            prefs[Keys.STRICT_MODE] = next.defaultStrictMode
            prefs[Keys.WAKE_VERIFICATION] = next.defaultWakeVerification
            prefs[Keys.VERIFY_DELAY_MIN] = next.verificationDelayMinutes
            prefs[Keys.VERIFY_RESP_SEC] = next.verificationResponseSeconds
            prefs[Keys.VERIFY_MAX_ATTEMPTS] = next.verificationMaxAttempts
            prefs[Keys.SENS_SHAKE] = next.shakeSensitivity
            prefs[Keys.SENS_WALK] = next.walkSensitivity
            prefs[Keys.SENS_RUN] = next.runSensitivity
            prefs[Keys.SENS_JUMP] = next.jumpSensitivity
            prefs[Keys.SENS_SQUAT] = next.squatSensitivity
            prefs[Keys.SENS_STAIRS] = next.stairsSensitivity
            prefs[Keys.ACCEL_OFFSET] = next.accelerometerRestOffset
            prefs[Keys.LAST_CAL_MILLIS] = next.lastCalibrationMillis
            prefs[Keys.ACTIVITY_CALIBRATIONS_JSON] = next.activityCalibrationsJson
            prefs[Keys.RANDOM_MASK] = next.approvedRandomChallengesMask
            prefs[Keys.LAST_SUCCESS_MILLIS] = next.lastAlarmSuccessMillis
            prefs[Keys.LAST_ATTEMPTED_MILLIS] = next.lastAlarmAttemptedMillis
            prefs[Keys.LAST_DELAY_SEC] = next.lastDeliveryDelaySeconds
            prefs[Keys.LAST_FAILURE_MILLIS] = next.lastAlarmFailureMillis
            prefs[Keys.LAST_FAILURE_REASON] = next.lastAlarmFailureReason
            prefs[Keys.LOW_IMPACT] = next.lowImpactModePreferred
            prefs[Keys.DEF_REMINDER_TYPE] = next.defaultReminderType.name
            prefs[Keys.DEF_RINGTONE_ID] = next.defaultBuiltInRingtoneId
            prefs[Keys.DEF_VOLUME] = next.defaultVolumePercent
            prefs[Keys.DEF_VIBE] = next.defaultVibrationPattern.name
            prefs[Keys.DEF_SNOOZE_MIN] = next.defaultSnoozeMinutes
            prefs[Keys.DEF_MAX_RING_SEC] = next.defaultMaxRingingSeconds
            prefs[Keys.DEF_GRADUAL_VOL] = next.defaultGradualVolume
            prefs[Keys.DEF_FULLSCREEN] = next.defaultFullScreenPreferred
            prefs[Keys.HIDE_LOCKED_ON_LOCK] = next.hideLockedNotesOnLockScreen
            prefs[Keys.MISSED_NOTIFS] = next.missedAlarmNotificationsEnabled
            prefs[Keys.HISTORY_RETENTION] = next.historyRetentionDays
            prefs[Keys.HW_VOL_BEHAVIOR] = next.hardwareVolumeButtonBehavior.name
            prefs[Keys.FLASH_ALERT] = next.cameraFlashAlertEnabled
            prefs[Keys.BRIGHTNESS_MODE] = next.alarmBrightnessMode.name
            prefs[Keys.FAV_RINGTONES] = next.favoriteBuiltInRingtoneIds
            prefs[Keys.RECENT_RINGTONES] = next.recentRingtoneIds
        }
    }

    suspend fun clearAll() {
        context.wakeMotionDataStore.edit { it.clear() }
    }
}
