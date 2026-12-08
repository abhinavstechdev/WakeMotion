package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.example.domain.model.ActivityCalibrationProfile
import com.example.domain.model.ChallengeType
import com.example.domain.model.PhonePlacement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

class SensorFusionEngine(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val capabilityManager = SensorCapabilityManager(context)
    val availability: SensorAvailability = capabilityManager.inspectCapabilities()

    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val gravity = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val linearAccel = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val stepDetector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val stepCounter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val barometer = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)
    private val proximity = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    private var classifier: MotionClassifier? = null
    private var isRunning = false
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private val _telemetry = MutableStateFlow(MotionTelemetryState())
    val telemetry: StateFlow<MotionTelemetryState> = _telemetry.asStateFlow()

    fun start(
        challengeType: ChallengeType,
        targetCount: Int,
        sensitivityMultiplier: Float = 1.0f,
        restNoiseOffset: Float = 0f,
        placement: PhonePlacement = challengeType.recommendedPlacement(),
        calibrationProfile: ActivityCalibrationProfile? = null,
        diagnosticMode: Boolean = false
    ) {
        stop()
        val resolvedType = if (!diagnosticMode && (challengeType == ChallengeType.RANDOM || challengeType == ChallengeType.COMBINED)) {
            ChallengeType.SHAKE
        } else {
            challengeType
        }

        val activeClassifier = MotionClassifier(
            targetChallenge = resolvedType,
            targetCount = targetCount.coerceAtLeast(1),
            sensitivityMultiplier = sensitivityMultiplier,
            restNoiseOffset = restNoiseOffset,
            placement = placement,
            hasHardwareStepDetector = stepDetector != null,
            hasGyroscope = gyroscope != null,
            hasBarometer = barometer != null,
            calibrationProfile = calibrationProfile,
            diagnosticMode = diagnosticMode
        )
        classifier = activeClassifier
        _telemetry.value = activeClassifier.snapshot()

        val rate = SensorManager.SENSOR_DELAY_GAME
        accelerometer?.let { sensorManager.registerListener(this, it, rate) }
        gyroscope?.let { sensorManager.registerListener(this, it, rate) }
        gravity?.let { sensorManager.registerListener(this, it, rate) }
        linearAccel?.let { sensorManager.registerListener(this, it, rate) }
        stepDetector?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST) }
        stepCounter?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        rotationVector?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        barometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        proximity?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        isRunning = true
    }

    fun stop() {
        if (isRunning) {
            sensorManager.unregisterListener(this)
            isRunning = false
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val active = classifier ?: return
        val now = SystemClock.elapsedRealtime()

        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY -> {
                active.onGravitySample(event.values[0], event.values[1], event.values[2])
            }
            Sensor.TYPE_ACCELEROMETER -> {
                _telemetry.value = active.onAccelerometerSample(
                    event.values[0], event.values[1], event.values[2], now
                )
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                _telemetry.value = active.onLinearAccelerationSample(
                    event.values[0], event.values[1], event.values[2], now
                )
            }
            Sensor.TYPE_GYROSCOPE -> {
                active.onGyroscopeSample(event.values[0], event.values[1], event.values[2])
            }
            Sensor.TYPE_STEP_DETECTOR -> {
                _telemetry.value = active.onHardwareStepDetected(now)
            }
            Sensor.TYPE_STEP_COUNTER -> {
                _telemetry.value = active.onHardwareStepCounter(event.values[0].toInt(), now)
            }
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val pitchDeg = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                val rollDeg = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                // Upright posture cos across portrait (Y) or sideways pocket (X) axes; flat table stays ~0
                val verticalCos = kotlin.math.max(abs(rotationMatrix[7]), abs(rotationMatrix[6]))
                active.onRotationVectorData(verticalCos, pitchDeg, rollDeg)
            }
            Sensor.TYPE_PRESSURE -> {
                val altitude = SensorManager.getAltitude(
                    SensorManager.PRESSURE_STANDARD_ATMOSPHERE,
                    event.values[0]
                )
                active.onAltitudeSample(altitude, now)
            }
            Sensor.TYPE_PROXIMITY -> {
                val maxRange = event.sensor.maximumRange
                active.onProximitySample(event.values[0] < maxRange)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
