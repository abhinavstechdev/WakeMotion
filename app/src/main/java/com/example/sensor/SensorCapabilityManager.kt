package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import com.example.domain.model.ChallengeType

data class SensorAvailability(
    val hasAccelerometer: Boolean,
    val hasGyroscope: Boolean,
    val hasGravity: Boolean,
    val hasLinearAcceleration: Boolean,
    val hasStepDetector: Boolean,
    val hasStepCounter: Boolean,
    val hasRotationVector: Boolean,
    val hasBarometer: Boolean,
    val hasProximity: Boolean
) {
    val totalAvailableCount: Int
        get() = listOf(
            hasAccelerometer, hasGyroscope, hasGravity, hasLinearAcceleration,
            hasStepDetector, hasStepCounter, hasRotationVector, hasBarometer, hasProximity
        ).count { it }

    val isStairsSupported: Boolean
        get() = hasBarometer && (hasStepDetector || hasStepCounter || hasAccelerometer || hasLinearAcceleration)

    val isSquatSupported: Boolean
        get() = (hasAccelerometer || hasLinearAcceleration) &&
            (hasGyroscope || hasGravity || hasRotationVector || hasLinearAcceleration)

    val sensorHealthLabel: String
        get() = when {
            !hasAccelerometer && !hasLinearAcceleration -> "Restricted (No Accelerometer)"
            hasGyroscope && (hasLinearAcceleration || hasGravity) && hasRotationVector && hasStepDetector ->
                "Optimal (Full Multi-Sensor Fusion)"
            hasAccelerometer && (hasGyroscope || hasLinearAcceleration || hasRotationVector) ->
                "Good (Multi-Sensor Active)"
            else -> "Limited (Basic Accelerometer Only)"
        }

    fun isChallengeSupported(type: ChallengeType): Boolean = when (type) {
        ChallengeType.STAIRS -> isStairsSupported
        ChallengeType.SQUAT -> isSquatSupported
        ChallengeType.WALK -> hasStepDetector || hasStepCounter || hasAccelerometer || hasLinearAcceleration
        ChallengeType.RUN,
        ChallengeType.SHAKE,
        ChallengeType.JUMP -> hasAccelerometer || hasLinearAcceleration
        ChallengeType.RANDOM,
        ChallengeType.COMBINED -> hasAccelerometer || hasLinearAcceleration
    }

    fun alternativeChallengesFor(unsupportedType: ChallengeType): List<ChallengeType> =
        ChallengeType.selectableSingleChallenges().filter { it != unsupportedType && isChallengeSupported(it) }

    fun missingReasonFor(type: ChallengeType): String? = when {
        type == ChallengeType.STAIRS && !hasBarometer ->
            "Barometer sensor unavailable on this device. Stairs challenge disabled for accuracy."
        type == ChallengeType.SQUAT && !isSquatSupported ->
            "Squat challenge requires Accelerometer with Gyroscope, Gravity, or Rotation Vector to prevent false counts."
        !hasAccelerometer && !hasLinearAcceleration ->
            "Motion accelerometer is unavailable on this device."
        else -> null
    }
}

class SensorCapabilityManager(context: Context) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun inspectCapabilities(): SensorAvailability {
        return SensorAvailability(
            hasAccelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null,
            hasGyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null,
            hasGravity = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY) != null,
            hasLinearAcceleration = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) != null,
            hasStepDetector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null,
            hasStepCounter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null,
            hasRotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null,
            hasBarometer = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE) != null,
            hasProximity = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
        )
    }
}
