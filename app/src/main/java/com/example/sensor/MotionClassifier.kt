package com.example.sensor

import com.example.domain.model.ActivityCalibrationProfile
import com.example.domain.model.ChallengeType
import com.example.domain.model.PhonePlacement
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class DetectedActivity(val label: String) {
    STATIONARY("Stationary"),
    WALKING("Walking"),
    RUNNING("Running"),
    JUMPING("Jumping"),
    SQUATTING("Squatting"),
    SHAKING("Shaking"),
    ROTATING("Rotating"),
    HANDLING("Handling"),
    STAIR_CLIMBING("Climbing stairs"),
    UNKNOWN("Unknown"),
    SUSPICIOUS("Suspicious motion")
}

data class CalibrationRepMetrics(
    val cycleDurationMs: Long,
    val peakVerticalAscent: Float,
    val peakVerticalDescent: Float,
    val verticalDominanceRatio: Float,
    val gyroRms: Float,
    val tiltCos: Float,
    val confidencePercent: Int
)

data class MotionTelemetryState(
    val targetChallenge: ChallengeType = ChallengeType.RUN,
    val progressCount: Int = 0,
    val targetCount: Int = 30,
    val isCompleted: Boolean = false,
    val isPaused: Boolean = true,
    val detectedActivity: DetectedActivity = DetectedActivity.STATIONARY,
    val currentPhase: String = "Waiting for movement",
    val confidencePercent: Int = 0,
    val feedbackMessage: String = "Waiting for movement",
    val linearMagnitude: Float = 0f,
    val verticalAccel: Float = 0f,
    val horizontalMagnitude: Float = 0f,
    val gyroMagnitude: Float = 0f,
    val altitudeDeltaMeters: Float = 0f,
    val cadenceSpm: Int = 0,
    val isNearProximity: Boolean = false,
    val recentWaveSamples: List<Float> = emptyList(),
    val recentVerticalWave: List<Float> = emptyList(),
    val recentHorizontalWave: List<Float> = emptyList(),
    val recentGyroWave: List<Float> = emptyList(),
    val calibrationNoiseFloor: Float = 0.25f,
    val antiCheatFlagged: Boolean = false,
    val acceptedReps: Int = 0,
    val rejectedReps: Int = 0,
    val lastRejectionReason: String = "",
    val diagnosticMode: Boolean = false,
    val accelX: Float = 0f,
    val accelY: Float = 0f,
    val accelZ: Float = 0f,
    val gyroX: Float = 0f,
    val gyroY: Float = 0f,
    val gyroZ: Float = 0f,
    val gravityX: Float = 0f,
    val gravityY: Float = 0f,
    val gravityZ: Float = 9.81f,
    val linearX: Float = 0f,
    val linearY: Float = 0f,
    val linearZ: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val tiltAlignmentCos: Float = 1f,
    val stepCounterDelta: Int = 0,
    val recordedRepMetrics: List<CalibrationRepMetrics> = emptyList()
) {
    val progressFraction: Float
        get() = if (targetCount <= 0) 1f else (progressCount.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f)
}

/**
 * Pure Kotlin multi-sensor fusion, classification-first activity recognition,
 * and anti-cheat validation engine.
 */
class MotionClassifier(
    private val targetChallenge: ChallengeType,
    private val targetCount: Int,
    sensitivityMultiplier: Float = 1.0f,
    restNoiseOffset: Float = 0f,
    private val placement: PhonePlacement = targetChallenge.recommendedPlacement(),
    private val hasHardwareStepDetector: Boolean = false,
    private val hasGyroscope: Boolean = true,
    private val hasBarometer: Boolean = false,
    private val calibrationProfile: ActivityCalibrationProfile? = null,
    private val diagnosticMode: Boolean = false
) {
    private val sens = sensitivityMultiplier.coerceIn(0.55f, 1.65f)

    // Raw sensor telemetry values
    private val rawAccel = floatArrayOf(0f, 0f, 9.81f)
    private val rawGyro = floatArrayOf(0f, 0f, 0f)
    private val gravity = floatArrayOf(0f, 0f, 9.81f)
    private val linear = floatArrayOf(0f, 0f, 0f)
    private var hasExplicitGravity = false
    private var hasExplicitLinear = false

    private var smoothedLinearMag = 0f
    private var smoothedVertical = 0f
    private var smoothedHorizontal = 0f
    private var gyroMag = 0f
    private var smoothedGyroMag = 0f
    private var pitchCosTilt = 1f
    private var pitchDeg = 0f
    private var rollDeg = 0f
    private var isNear = false

    // Baseline noise floor calibration
    private var baselineAccum = 0f
    private var baselineSamples = 0
    private var dynamicNoiseFloor = (
        calibrationProfile?.restNoiseFloor ?: (0.24f + restNoiseOffset)
        ).coerceIn(0.12f, 1.0f)

    // Rolling sample window for frequency, energy ratio, jerk & oscillation detection
    private data class MotionSample(
        val timeMs: Long,
        val vertical: Float,
        val horizontal: Float,
        val linMag: Float,
        val gyroMag: Float,
        val domAxisVal: Float
    )
    private val sampleWindow = ArrayDeque<MotionSample>(96)
    private var prevSampleTimeMs = 0L
    private var prevLinMag = 0f
    private var lastJerk = 0f

    // Wave buffers (48 samples)
    private val waveHistory = ArrayDeque<Float>(48)
    private val verticalWave = ArrayDeque<Float>(48)
    private val horizontalWave = ArrayDeque<Float>(48)
    private val gyroWave = ArrayDeque<Float>(48)

    // Timing & step counters
    private var lastMotionMillis = 0L
    private var lastRepMillis = 0L
    private var lastStepPulseMillis = 0L
    private val stepTimestamps = ArrayDeque<Long>(20)
    private var initialStepCounterValue: Int? = null
    private var stepCounterDelta = 0
    private var lastStepCounterEventMillis = 0L

    // Shake state
    private var shakePositiveHalf = false
    private var lastShakeAxisSign = 0
    private var lastShakeFlipMillis = 0L

    // Run state
    private var runActiveAccumMillis = 0L
    private var lastRunTickMillis = 0L
    private var lastRunPeakMillis = 0L
    private val runPeaksWindow = ArrayDeque<Long>(16)

    // Walk state
    private var lastWalkPeakMillis = 0L
    private val walkPeaksWindow = ArrayDeque<Long>(16)

    // Jump state machine
    private enum class JumpPhase { IDLE, TAKEOFF, AIRBORNE, LANDING_SETTLE }
    private var jumpPhase = JumpPhase.IDLE
    private var jumpPhaseStartMillis = 0L
    private var jumpPeakTakeoff = 0f

    // Squat 5-phase state machine
    private enum class SquatPhase(val label: String) {
        STANDING_STABLE("Standing ready"),
        DESCENDING("Descending"),
        BOTTOM_TRANSITION("Bottom transition"),
        ASCENDING("Ascending"),
        STABILIZING("Stabilizing standing")
    }
    private var squatPhase = SquatPhase.STANDING_STABLE
    private var squatPhaseStartMillis = 0L
    private var squatCycleStartMillis = 0L
    private var standingCalmStartMillis = 0L
    private var standingCalmSamples = 0
    private var stabilizingStartMillis = 0L
    private var stabilizingCalmSamples = 0
    private var descentImpulse = 0f
    private var ascentImpulse = 0f
    private var peakDescentAccel = 0f
    private var peakAscentAccel = 0f
    private var cycleVerticalEnergy = 0f
    private var cycleHorizontalEnergy = 0f
    private var cycleGyroSumSq = 0f
    private var cycleSamplesCount = 0
    private var cycleAnchorTiltCos = 1f
    private var cycleAnchorPitchDeg = 0f

    // Stairs & barometer state
    private var baselineAltitudeMeters: Float? = null
    private var currentAltitudeMeters = 0f
    private var smoothedAltitudeMeters = 0f
    private var lastAltitudeSampleMillis = 0L
    private var lastStairStepAltitude = 0f
    private var stairStepsSinceAltitudeGain = 0
    private var elevatorWindowStartAltitude: Float? = null
    private var elevatorWindowStartMillis = 0L

    // Telemetry & counters
    private var progressCount = 0
    private var completed = false
    private var acceptedReps = 0
    private var rejectedReps = 0
    private var lastRejectionReason = ""
    private var currentPhaseLabel = "Waiting for movement"
    private var feedback = "Waiting for movement"
    private var currentActivity = DetectedActivity.STATIONARY
    private var currentConfidence = 0
    private var antiCheatFlagged = false
    private var lastSensorUpdateMillis = 0L
    private val recordedRepMetrics = mutableListOf<CalibrationRepMetrics>()

    fun snapshot(): MotionTelemetryState {
        return MotionTelemetryState(
            targetChallenge = targetChallenge,
            progressCount = progressCount.coerceAtMost(targetCount),
            targetCount = targetCount,
            isCompleted = completed,
            isPaused = currentActivity == DetectedActivity.STATIONARY ||
                currentActivity == DetectedActivity.HANDLING ||
                currentActivity == DetectedActivity.ROTATING ||
                currentActivity == DetectedActivity.UNKNOWN ||
                currentActivity == DetectedActivity.SUSPICIOUS ||
                antiCheatFlagged,
            detectedActivity = currentActivity,
            currentPhase = currentPhaseLabel,
            confidencePercent = currentConfidence,
            feedbackMessage = feedback,
            linearMagnitude = smoothedLinearMag,
            verticalAccel = smoothedVertical,
            horizontalMagnitude = smoothedHorizontal,
            gyroMagnitude = smoothedGyroMag,
            altitudeDeltaMeters = baselineAltitudeMeters?.let { smoothedAltitudeMeters - it } ?: 0f,
            cadenceSpm = computeCadenceSpm(lastSensorUpdateMillis),
            isNearProximity = isNear,
            recentWaveSamples = waveHistory.toList(),
            recentVerticalWave = verticalWave.toList(),
            recentHorizontalWave = horizontalWave.toList(),
            recentGyroWave = gyroWave.toList(),
            calibrationNoiseFloor = dynamicNoiseFloor,
            antiCheatFlagged = antiCheatFlagged,
            acceptedReps = acceptedReps,
            rejectedReps = rejectedReps,
            lastRejectionReason = lastRejectionReason,
            diagnosticMode = diagnosticMode,
            accelX = rawAccel[0],
            accelY = rawAccel[1],
            accelZ = rawAccel[2],
            gyroX = rawGyro[0],
            gyroY = rawGyro[1],
            gyroZ = rawGyro[2],
            gravityX = gravity[0],
            gravityY = gravity[1],
            gravityZ = gravity[2],
            linearX = linear[0],
            linearY = linear[1],
            linearZ = linear[2],
            pitchDeg = pitchDeg,
            rollDeg = rollDeg,
            tiltAlignmentCos = pitchCosTilt,
            stepCounterDelta = stepCounterDelta,
            recordedRepMetrics = recordedRepMetrics.toList()
        )
    }

    fun onGravitySample(gx: Float, gy: Float, gz: Float) {
        hasExplicitGravity = true
        gravity[0] = gx
        gravity[1] = gy
        gravity[2] = gz
    }

    fun onAccelerometerSample(ax: Float, ay: Float, az: Float, timestampMillis: Long): MotionTelemetryState {
        rawAccel[0] = ax
        rawAccel[1] = ay
        rawAccel[2] = az
        if (!hasExplicitGravity) {
            val alpha = 0.8f
            gravity[0] = alpha * gravity[0] + (1f - alpha) * ax
            gravity[1] = alpha * gravity[1] + (1f - alpha) * ay
            gravity[2] = alpha * gravity[2] + (1f - alpha) * az
        }
        if (!hasExplicitLinear) {
            val lx = ax - gravity[0]
            val ly = ay - gravity[1]
            val lz = az - gravity[2]
            processLinearMotion(lx, ly, lz, ax, ay, az, timestampMillis)
        }
        return snapshot()
    }

    fun onLinearAccelerationSample(lx: Float, ly: Float, lz: Float, timestampMillis: Long): MotionTelemetryState {
        hasExplicitLinear = true
        val ax = lx + gravity[0]
        val ay = ly + gravity[1]
        val az = lz + gravity[2]
        rawAccel[0] = ax
        rawAccel[1] = ay
        rawAccel[2] = az
        processLinearMotion(lx, ly, lz, ax, ay, az, timestampMillis)
        return snapshot()
    }

    fun onGyroscopeSample(rx: Float, ry: Float, rz: Float) {
        rawGyro[0] = rx
        rawGyro[1] = ry
        rawGyro[2] = rz
        gyroMag = sqrt(rx * rx + ry * ry + rz * rz)
        smoothedGyroMag = smoothedGyroMag * 0.65f + gyroMag * 0.35f
    }

    fun onRotationVectorTiltCos(verticalAlignmentCos: Float) {
        pitchCosTilt = abs(verticalAlignmentCos).coerceIn(0f, 1f)
    }

    fun onRotationVectorData(verticalAlignmentCos: Float, pitchDegrees: Float, rollDegrees: Float) {
        pitchCosTilt = abs(verticalAlignmentCos).coerceIn(0f, 1f)
        pitchDeg = pitchDegrees
        rollDeg = rollDegrees
    }

    fun onProximitySample(isNearObject: Boolean) {
        isNear = isNearObject
    }

    fun onAltitudeSample(altitudeMeters: Float, timestampMillis: Long = lastSensorUpdateMillis.coerceAtLeast(1L)) {
        if (baselineAltitudeMeters == null) {
            baselineAltitudeMeters = altitudeMeters
            smoothedAltitudeMeters = altitudeMeters
            lastStairStepAltitude = altitudeMeters
            elevatorWindowStartAltitude = altitudeMeters
            elevatorWindowStartMillis = timestampMillis
        } else {
            smoothedAltitudeMeters = smoothedAltitudeMeters * 0.72f + altitudeMeters * 0.28f
        }
        currentAltitudeMeters = altitudeMeters
        lastAltitudeSampleMillis = timestampMillis

        // Elevator check: steady altitude shift without physical steps
        if (targetChallenge == ChallengeType.STAIRS && !completed) {
            val anchor = elevatorWindowStartAltitude ?: altitudeMeters
            val spanMs = timestampMillis - elevatorWindowStartMillis
            val altShift = abs(smoothedAltitudeMeters - anchor)
            val recentStepExists = (timestampMillis - lastStepPulseMillis) < 2800L ||
                (timestampMillis - lastWalkPeakMillis) < 2800L ||
                (timestampMillis - lastStepCounterEventMillis) < 3500L
            if (altShift >= 0.75f && !recentStepExists && smoothedLinearMag < 1.35f && spanMs >= 1600L) {
                rejectMotion("Elevator movement detected — climb stairs", DetectedActivity.SUSPICIOUS)
                elevatorWindowStartAltitude = smoothedAltitudeMeters
                elevatorWindowStartMillis = timestampMillis
                lastStairStepAltitude = smoothedAltitudeMeters
                stairStepsSinceAltitudeGain = 0
            } else if (spanMs > 5000L && altShift < 0.2f) {
                elevatorWindowStartAltitude = smoothedAltitudeMeters
                elevatorWindowStartMillis = timestampMillis
            }
        }
    }

    fun onHardwareStepCounter(totalSteps: Int, timestampMillis: Long): MotionTelemetryState {
        val initial = initialStepCounterValue
        if (initial == null) {
            initialStepCounterValue = totalSteps
        } else {
            val delta = (totalSteps - initial).coerceAtLeast(0)
            if (delta > stepCounterDelta) {
                stepCounterDelta = delta
                lastStepCounterEventMillis = timestampMillis
            }
        }
        return snapshot()
    }

    fun onHardwareStepDetected(timestampMillis: Long): MotionTelemetryState {
        stepTimestamps.addLast(timestampMillis)
        while (stepTimestamps.size > 20) stepTimestamps.removeFirst()

        val dtPrev = timestampMillis - lastStepPulseMillis
        lastStepPulseMillis = timestampMillis

        if (dtPrev in 180L..2500L || stepTimestamps.size == 1) {
            val features = extractWindowFeatures(timestampMillis)
            val classified = classifyMotion(features, timestampMillis)
            if (classified == DetectedActivity.SHAKING || classified == DetectedActivity.ROTATING) {
                rejectMotion(
                    if (classified == DetectedActivity.SHAKING) "Phone shaking detected" else "Hold your phone securely",
                    classified
                )
                return snapshot()
            }

            when (targetChallenge) {
                ChallengeType.WALK -> {
                    val isCheat = (hasGyroscope && features.gyroRms > 3.8f) ||
                        features.dominantAxisReversals >= 4 ||
                        smoothedLinearMag > 11.8f
                    if (!isCheat && smoothedLinearMag > (0.65f / sens)) {
                        val conf = computeWalkConfidence(features, hardwareStep = true)
                        currentPhaseLabel = "Walking step"
                        incrementProgress(1, timestampMillis, DetectedActivity.WALKING, conf, "Correct movement detected")
                    } else if (isCheat) {
                        rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
                    }
                }
                ChallengeType.STAIRS -> {
                    stairStepsSinceAltitudeGain++
                    val altGain = abs(smoothedAltitudeMeters - lastStairStepAltitude)
                    val verifiedElevation = !hasBarometer || altGain >= 0.14f
                    if (verifiedElevation || stairStepsSinceAltitudeGain <= 3) {
                        if (altGain >= 0.14f) {
                            lastStairStepAltitude = smoothedAltitudeMeters
                            stairStepsSinceAltitudeGain = 0
                            elevatorWindowStartAltitude = smoothedAltitudeMeters
                            elevatorWindowStartMillis = timestampMillis
                        }
                        val conf = computeStairsConfidence(features, altGain)
                        currentPhaseLabel = if (verifiedElevation) "Elevation step verified" else "Climbing step"
                        incrementProgress(1, timestampMillis, DetectedActivity.STAIR_CLIMBING, conf, "Correct movement detected")
                    } else {
                        currentActivity = DetectedActivity.WALKING
                        currentPhaseLabel = "Flat walking"
                        currentConfidence = 42
                        feedback = "Incorrect activity detected — climb stairs"
                    }
                }
                ChallengeType.RUN -> {
                    lastRunPeakMillis = timestampMillis
                    runPeaksWindow.addLast(timestampMillis)
                    while (runPeaksWindow.size > 12) runPeaksWindow.removeFirst()
                }
                else -> Unit
            }
        }
        return snapshot()
    }

    private data class WindowFeatures(
        val verticalRms: Float,
        val horizontalRms: Float,
        val verticalEnergyRatio: Float,
        val verticalReversals: Int,
        val dominantAxisReversals: Int,
        val gyroRms: Float,
        val gyroPeak: Float,
        val maxLinMag: Float
    )

    private fun processLinearMotion(
        lx: Float,
        ly: Float,
        lz: Float,
        rawAx: Float,
        rawAy: Float,
        rawAz: Float,
        now: Long
    ) {
        val dtMs = if (prevSampleTimeMs == 0L) 20L else (now - prevSampleTimeMs).coerceIn(5L, 250L)
        val dtSec = dtMs / 1000f
        prevSampleTimeMs = now
        lastSensorUpdateMillis = now

        linear[0] = lx
        linear[1] = ly
        linear[2] = lz

        val linMag = sqrt(lx * lx + ly * ly + lz * lz)
        val rawMag = sqrt(rawAx * rawAx + rawAy * rawAy + rawAz * rawAz)
        val gravNorm = sqrt(gravity[0] * gravity[0] + gravity[1] * gravity[1] + gravity[2] * gravity[2]).coerceAtLeast(1f)

        // World vertical component projected onto gravity unit vector
        val ugx = gravity[0] / gravNorm
        val ugy = gravity[1] / gravNorm
        val ugz = gravity[2] / gravNorm
        val verticalProj = lx * ugx + ly * ugy + lz * ugz

        // Perpendicular horizontal component in world horizontal plane
        val hx = lx - verticalProj * ugx
        val hy = ly - verticalProj * ugy
        val hz = lz - verticalProj * ugz
        val horizMag = sqrt(hx * hx + hy * hy + hz * hz)

        lastJerk = abs(linMag - prevLinMag) / dtSec
        prevLinMag = linMag

        // Auto-calibrate rest noise floor during initial calm samples
        if (baselineSamples < 25 && linMag < 1.1f) {
            baselineAccum += linMag
            baselineSamples++
            if (baselineSamples == 25) {
                val measured = (baselineAccum / 25f + 0.14f).coerceIn(0.14f, 0.9f)
                dynamicNoiseFloor = if (calibrationProfile == null) measured
                else ((dynamicNoiseFloor + measured) * 0.5f).coerceIn(0.14f, 0.9f)
            }
        }

        smoothedLinearMag = if (linMag > smoothedLinearMag) {
            smoothedLinearMag * 0.45f + linMag * 0.55f
        } else {
            smoothedLinearMag * 0.85f + linMag * 0.15f
        }
        smoothedVertical = smoothedVertical * 0.45f + verticalProj * 0.55f
        smoothedHorizontal = smoothedHorizontal * 0.50f + horizMag * 0.50f

        val domAxisVal = when {
            abs(lx) >= abs(ly) && abs(lx) >= abs(lz) -> lx
            abs(ly) >= abs(lz) -> ly
            else -> lz
        }

        sampleWindow.addLast(
            MotionSample(
                timeMs = now,
                vertical = verticalProj,
                horizontal = horizMag,
                linMag = linMag,
                gyroMag = gyroMag,
                domAxisVal = domAxisVal
            )
        )
        while (sampleWindow.isNotEmpty() && now - sampleWindow.first().timeMs > 1500L) {
            sampleWindow.removeFirst()
        }

        if (waveHistory.size >= 48) waveHistory.removeFirst()
        waveHistory.addLast((smoothedLinearMag / 20f).coerceIn(0f, 1f))
        if (verticalWave.size >= 48) verticalWave.removeFirst()
        verticalWave.addLast(((verticalProj + 10f) / 20f).coerceIn(0f, 1f))
        if (horizontalWave.size >= 48) horizontalWave.removeFirst()
        horizontalWave.addLast((horizMag / 14f).coerceIn(0f, 1f))
        if (gyroWave.size >= 48) gyroWave.removeFirst()
        gyroWave.addLast((smoothedGyroMag / 8f).coerceIn(0f, 1f))

        if (linMag > dynamicNoiseFloor * 2f || gyroMag > 0.65f) {
            lastMotionMillis = now
        }

        if (completed && !diagnosticMode) return

        val features = extractWindowFeatures(now)

        // Check stationary pause (allow active squat phase timeouts in evaluateSquat to reject incomplete reps)
        val inActiveSquat = targetChallenge == ChallengeType.SQUAT && squatPhase != SquatPhase.STANDING_STABLE
        if (!inActiveSquat && now - lastMotionMillis > 1400L && linMag < dynamicNoiseFloor * 2.1f && smoothedGyroMag < 0.35f) {
            currentActivity = DetectedActivity.STATIONARY
            currentConfidence = 0
            antiCheatFlagged = false
            lastRunTickMillis = 0L
            if (squatPhase != SquatPhase.STANDING_STABLE) {
                resetSquatState()
            } else {
                if (standingCalmStartMillis == 0L) standingCalmStartMillis = now - 200L
                standingCalmSamples = max(standingCalmSamples, 3)
            }
            if (jumpPhase != JumpPhase.IDLE) {
                jumpPhase = JumpPhase.IDLE
            }
            currentPhaseLabel = "Waiting for movement"
            feedback = if (progressCount > 0) "Waiting for movement" else "Waiting for movement"
            return
        }

        // Classification-First step
        val classified = classifyMotion(features, now)

        if (diagnosticMode && targetChallenge == ChallengeType.RANDOM) {
            // Free classification diagnostic preview
            currentActivity = classified
            currentConfidence = computeGeneralConfidence(classified, features)
            currentPhaseLabel = classified.label
            feedback = if (classified == DetectedActivity.SHAKING) "Phone shaking detected" else classified.label
            return
        }

        // Execute target-specific validator ONLY after classification-first checks
        when (targetChallenge) {
            ChallengeType.SQUAT -> evaluateSquat(classified, features, verticalProj, horizMag, linMag, dtSec, now)
            ChallengeType.SHAKE -> evaluateShake(classified, features, lx, ly, lz, linMag, now)
            ChallengeType.RUN -> evaluateRun(classified, features, linMag, verticalProj, now)
            ChallengeType.WALK -> evaluateWalk(classified, features, linMag, verticalProj, now)
            ChallengeType.JUMP -> evaluateJump(classified, features, rawMag, verticalProj, linMag, now)
            ChallengeType.STAIRS -> evaluateStairs(classified, features, linMag, verticalProj, now)
            ChallengeType.RANDOM, ChallengeType.COMBINED -> Unit
        }
    }

    private fun extractWindowFeatures(now: Long): WindowFeatures {
        val samples = sampleWindow.filter { now - it.timeMs <= 1250L }
        if (samples.isEmpty()) {
            return WindowFeatures(0f, 0f, 0f, 0, 0, gyroMag, gyroMag, smoothedLinearMag)
        }
        var sumVertSq = 0f
        var sumHorizSq = 0f
        var sumGyroSq = 0f
        var peakGyro = 0f
        var maxLin = 0f

        var vReversals = 0
        var lastVSign = 0
        var dReversals = 0
        var lastDSign = 0

        for (s in samples) {
            sumVertSq += s.vertical * s.vertical
            sumHorizSq += s.horizontal * s.horizontal
            sumGyroSq += s.gyroMag * s.gyroMag
            if (s.gyroMag > peakGyro) peakGyro = s.gyroMag
            if (s.linMag > maxLin) maxLin = s.linMag

            if (now - s.timeMs <= 820L) {
                val vs = when {
                    s.vertical > 1.35f -> 1
                    s.vertical < -1.35f -> -1
                    else -> 0
                }
                if (vs != 0 && vs != lastVSign) {
                    if (lastVSign != 0) vReversals++
                    lastVSign = vs
                }

                val ds = when {
                    s.domAxisVal > 2.8f -> 1
                    s.domAxisVal < -2.8f -> -1
                    else -> 0
                }
                if (ds != 0 && ds != lastDSign) {
                    if (lastDSign != 0) dReversals++
                    lastDSign = ds
                }
            }
        }
        val n = samples.size.toFloat()
        val vRms = sqrt(sumVertSq / n)
        val hRms = sqrt(sumHorizSq / n)
        val gRms = sqrt(sumGyroSq / n)
        val ratio = vRms / (hRms + 0.35f)
        return WindowFeatures(
            verticalRms = vRms,
            horizontalRms = hRms,
            verticalEnergyRatio = ratio,
            verticalReversals = vReversals,
            dominantAxisReversals = dReversals,
            gyroRms = gRms,
            gyroPeak = peakGyro,
            maxLinMag = maxLin
        )
    }

    private fun classifyMotion(f: WindowFeatures, now: Long): DetectedActivity {
        if (now - lastMotionMillis > 1400L && f.maxLinMag < dynamicNoiseFloor * 2f) {
            return DetectedActivity.STATIONARY
        }

        // 1. Rapid oscillation or horizontal shaking -> SHAKING
        val rapidVerticalShake = f.verticalReversals >= 3 && f.verticalRms > 1.8f
        val horizontalShake = f.horizontalRms > 2.2f && f.horizontalRms > f.verticalRms * 1.15f && f.dominantAxisReversals >= 2
        val strongOscillationShake = f.dominantAxisReversals >= 3 && f.maxLinMag > 6.0f
        if (rapidVerticalShake || horizontalShake || strongOscillationShake) {
            return DetectedActivity.SHAKING
        }

        // 2. Pure rotation / wrist twisting without linear shaking
        if (hasGyroscope && ((f.gyroRms > 2.65f && f.dominantAxisReversals < 3) || (f.gyroPeak > 4.2f && f.verticalRms < 3.0f))) {
            return DetectedActivity.ROTATING
        }

        // 3. Active Jump cycle
        if (jumpPhase != JumpPhase.IDLE || (f.maxLinMag > 6.5f && lastJerk > 45f && f.verticalEnergyRatio > 1.1f)) {
            if (targetChallenge == ChallengeType.JUMP) return DetectedActivity.JUMPING
        }

        // 4. Active Squat cycle
        if (squatPhase != SquatPhase.STANDING_STABLE && targetChallenge == ChallengeType.SQUAT) {
            return DetectedActivity.SQUATTING
        }

        // 5. Running cadence
        val runCadence = computeRunCadenceSpm(now)
        if (runCadence in 130..275 && runPeaksWindow.size >= 3 && f.verticalEnergyRatio >= 0.72f) {
            return DetectedActivity.RUNNING
        }

        // 6. Stair climbing vs Walking
        val recentStep = (now - lastStepPulseMillis < 1700L) || (now - lastWalkPeakMillis < 1700L)
        if (recentStep) {
            val altDelta = abs(smoothedAltitudeMeters - lastStairStepAltitude)
            return if (hasBarometer && targetChallenge == ChallengeType.STAIRS && altDelta >= 0.14f) {
                DetectedActivity.STAIR_CLIMBING
            } else {
                DetectedActivity.WALKING
            }
        }

        // 7. Mild unclassified movement
        return if (f.maxLinMag < 1.8f && smoothedGyroMag < 1.2f) {
            DetectedActivity.HANDLING
        } else {
            DetectedActivity.UNKNOWN
        }
    }

    private fun evaluateSquat(
        classified: DetectedActivity,
        f: WindowFeatures,
        verticalProj: Float,
        horizMag: Float,
        linMag: Float,
        dtSec: Float,
        now: Long
    ) {
        // Orientation / posture requirements
        val minRequiredTilt = when (placement) {
            PhonePlacement.CHEST_ARM -> 0.45f
            PhonePlacement.POCKET -> 0.28f
            else -> 0.30f
        }
        if (pitchCosTilt < minRequiredTilt) {
            if (squatPhase != SquatPhase.STANDING_STABLE) {
                resetSquatState()
            }
            antiCheatFlagged = true
            currentActivity = DetectedActivity.HANDLING
            currentPhaseLabel = "Wrong phone orientation"
            currentConfidence = 18
            feedback = "Adjust phone position"
            return
        }

        // Anti-cheat: reject rapid shaking, horizontal shaking, wrist rotation, sudden spikes
        if (classified == DetectedActivity.SHAKING || f.verticalReversals >= 3 ||
            (f.horizontalRms > 2.3f && f.horizontalRms > f.verticalRms * 1.1f)
        ) {
            resetSquatState()
            rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
            return
        }

        val maxSquatGyroRms = calibrationProfile?.let { (it.maxAllowedGyroRms * 1.45f).coerceIn(1.6f, 2.8f) } ?: 2.4f
        if (classified == DetectedActivity.ROTATING || (hasGyroscope && (f.gyroRms > maxSquatGyroRms || gyroMag > 3.4f))) {
            resetSquatState()
            rejectMotion("Hold your phone securely", DetectedActivity.ROTATING)
            return
        }

        if (classified == DetectedActivity.WALKING && (now - lastStepPulseMillis) < 550L) {
            resetSquatState()
            rejectMotion("Incorrect activity detected", DetectedActivity.WALKING)
            return
        }

        // Sudden impact / drop spike guard
        if (linMag > 14.5f || abs(verticalProj) > 12.5f || lastJerk > 160f) {
            resetSquatState()
            rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
            return
        }

        // Posture drift check mid-squat
        if (squatPhase != SquatPhase.STANDING_STABLE) {
            val tiltDrop = abs(pitchCosTilt - cycleAnchorTiltCos)
            val maxDrift = if (placement == PhonePlacement.CHEST_ARM) 0.42f else 0.55f
            if (tiltDrop > maxDrift) {
                resetSquatState()
                rejectMotion("Adjust phone position", DetectedActivity.HANDLING)
                return
            }
            cycleVerticalEnergy += verticalProj * verticalProj * dtSec
            cycleHorizontalEnergy += horizMag * horizMag * dtSec
            cycleGyroSumSq += gyroMag * gyroMag
            cycleSamplesCount++
        }

        val downStartThresh = (-0.80f / sens).coerceIn(-1.55f, -0.52f)
        val upStartThresh = (0.80f / sens).coerceIn(0.52f, 1.55f)
        val minDescentImpulse = (0.28f / sens).coerceIn(0.18f, 0.55f)
        val minAscentImpulse = (0.28f / sens).coerceIn(0.18f, 0.55f)
        val minCycleMs = calibrationProfile?.let { max(900L, (it.minCycleDurationMs * 0.72f).toLong()) } ?: 950L
        val maxCycleMs = calibrationProfile?.let { min(7200L, (it.maxCycleDurationMs * 1.35f).toLong()) } ?: 6600L

        when (squatPhase) {
            SquatPhase.STANDING_STABLE -> {
                val stableBeforeMotion = standingCalmSamples >= 2 &&
                    standingCalmStartMillis > 0L &&
                    (now - standingCalmStartMillis) >= 120L
                val isCalmStanding = abs(verticalProj) < 1.05f && horizMag < 1.35f && smoothedGyroMag < 1.5f
                if (isCalmStanding) {
                    if (standingCalmStartMillis == 0L) standingCalmStartMillis = now
                    standingCalmSamples++
                } else {
                    standingCalmStartMillis = 0L
                    standingCalmSamples = 0
                }

                val stableEnough = stableBeforeMotion ||
                    (standingCalmSamples >= 2 && standingCalmStartMillis > 0L && (now - standingCalmStartMillis) >= 120L)
                val cooldownOk = (now - lastRepMillis) >= 420L

                if (verticalProj < downStartThresh && cooldownOk && stableEnough && abs(verticalProj) >= horizMag * 0.8f) {
                    squatPhase = SquatPhase.DESCENDING
                    squatCycleStartMillis = now
                    squatPhaseStartMillis = now
                    descentImpulse = (-verticalProj) * dtSec
                    ascentImpulse = 0f
                    peakDescentAccel = -verticalProj
                    peakAscentAccel = 0f
                    cycleVerticalEnergy = verticalProj * verticalProj * dtSec
                    cycleHorizontalEnergy = horizMag * horizMag * dtSec
                    cycleGyroSumSq = gyroMag * gyroMag
                    cycleSamplesCount = 1
                    cycleAnchorTiltCos = pitchCosTilt
                    cycleAnchorPitchDeg = pitchDeg

                    antiCheatFlagged = false
                    currentActivity = DetectedActivity.SQUATTING
                    currentPhaseLabel = SquatPhase.DESCENDING.label
                    currentConfidence = 58
                    feedback = "Lower your body"
                } else if (!stableEnough && abs(verticalProj) > 1.2f) {
                    currentActivity = DetectedActivity.HANDLING
                    currentPhaseLabel = "Stabilizing posture"
                    currentConfidence = 30
                    feedback = "Hold your phone securely"
                } else {
                    currentActivity = if (linMag < dynamicNoiseFloor * 2f) DetectedActivity.STATIONARY else DetectedActivity.HANDLING
                    currentPhaseLabel = SquatPhase.STANDING_STABLE.label
                    currentConfidence = 0
                    feedback = "Waiting for movement"
                }
            }

            SquatPhase.DESCENDING -> {
                if (verticalProj < 0f) {
                    descentImpulse += (-verticalProj) * dtSec
                    if (-verticalProj > peakDescentAccel) peakDescentAccel = -verticalProj
                }
                val descElapsed = now - squatPhaseStartMillis
                currentActivity = DetectedActivity.SQUATTING
                currentPhaseLabel = SquatPhase.DESCENDING.label
                currentConfidence = (52 + (descentImpulse / minDescentImpulse * 18f)).toInt().coerceIn(50, 74)
                feedback = "Lower your body"

                // Transition to bottom deceleration / turnaround once descent depth impulse is sufficient
                if (descElapsed >= 170L && descentImpulse >= minDescentImpulse && verticalProj >= -0.35f) {
                    squatPhase = SquatPhase.BOTTOM_TRANSITION
                    squatPhaseStartMillis = now
                    currentPhaseLabel = SquatPhase.BOTTOM_TRANSITION.label
                    feedback = "Return to standing position"
                    if (verticalProj > upStartThresh) {
                        squatPhase = SquatPhase.ASCENDING
                        squatPhaseStartMillis = now
                        ascentImpulse += verticalProj * dtSec
                        peakAscentAccel = max(peakAscentAccel, verticalProj)
                    }
                } else if (verticalProj > upStartThresh * 1.4f && (descElapsed < 170L || descentImpulse < minDescentImpulse)) {
                    // Abrupt snap-back without real squat depth
                    resetSquatState()
                    rejectMotion("Complete the repetition", DetectedActivity.HANDLING)
                } else if (descElapsed > 2600L) {
                    resetSquatState()
                    rejectMotion("Complete the repetition", DetectedActivity.HANDLING)
                }
            }

            SquatPhase.BOTTOM_TRANSITION -> {
                val bottomElapsed = now - squatPhaseStartMillis
                currentActivity = DetectedActivity.SQUATTING
                currentPhaseLabel = SquatPhase.BOTTOM_TRANSITION.label
                currentConfidence = 74
                feedback = "Return to standing position"

                if (verticalProj > upStartThresh) {
                    squatPhase = SquatPhase.ASCENDING
                    squatPhaseStartMillis = now
                    ascentImpulse += verticalProj * dtSec
                    if (verticalProj > peakAscentAccel) peakAscentAccel = verticalProj
                } else if (bottomElapsed > 2500L) {
                    resetSquatState()
                    rejectMotion("Return to standing position", DetectedActivity.HANDLING)
                }
            }

            SquatPhase.ASCENDING -> {
                if (verticalProj > 0f) {
                    ascentImpulse += verticalProj * dtSec
                    if (verticalProj > peakAscentAccel) peakAscentAccel = verticalProj
                }
                val ascElapsed = now - squatPhaseStartMillis
                currentActivity = DetectedActivity.SQUATTING
                currentPhaseLabel = SquatPhase.ASCENDING.label
                currentConfidence = (68 + (ascentImpulse / minAscentImpulse * 16f)).toInt().coerceIn(64, 88)
                feedback = "Return to standing position"

                val enoughAscent = ascElapsed >= 170L &&
                    ascentImpulse >= minAscentImpulse &&
                    ascentImpulse >= descentImpulse * 0.42f
                val enteringSettle = abs(verticalProj) < 1.25f || (verticalProj in -3.2f..0f)

                if (enoughAscent && enteringSettle) {
                    squatPhase = SquatPhase.STABILIZING
                    squatPhaseStartMillis = now
                    stabilizingStartMillis = 0L
                    stabilizingCalmSamples = 0
                    currentPhaseLabel = SquatPhase.STABILIZING.label
                } else if (ascElapsed > 2600L) {
                    resetSquatState()
                    rejectMotion("Complete the repetition", DetectedActivity.HANDLING)
                }
            }

            SquatPhase.STABILIZING -> {
                val totalCycleMs = now - squatCycleStartMillis
                val isCalm = abs(verticalProj) < 1.25f && horizMag < 1.5f && smoothedGyroMag < 1.7f
                if (isCalm) {
                    if (stabilizingStartMillis == 0L) stabilizingStartMillis = now
                    stabilizingCalmSamples++
                } else if (verticalProj < -3.6f || horizMag > 2.8f) {
                    // Immediate reversal into violent oscillation instead of stabilizing
                    resetSquatState()
                    rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
                    return
                }

                currentActivity = DetectedActivity.SQUATTING
                currentPhaseLabel = SquatPhase.STABILIZING.label

                val stabilized = stabilizingCalmSamples >= 2 && (now - stabilizingStartMillis) >= 120L
                if (stabilized) {
                    val vertRatio = sqrt(cycleVerticalEnergy / (cycleHorizontalEnergy + 0.01f))
                    val avgGyroRms = sqrt(cycleGyroSumSq / cycleSamplesCount.coerceAtLeast(1))
                    if (totalCycleMs < minCycleMs) {
                        resetSquatState()
                        rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
                    } else if (totalCycleMs > maxCycleMs) {
                        resetSquatState()
                        rejectMotion("Complete the repetition", DetectedActivity.HANDLING)
                    } else if (vertRatio < 1.15f) {
                        resetSquatState()
                        rejectMotion("Incorrect activity detected", DetectedActivity.SHAKING)
                    } else {
                        val conf = computeSquatConfidence(
                            cycleDurationMs = totalCycleMs,
                            descentImp = descentImpulse,
                            ascentImp = ascentImpulse,
                            vertRatio = vertRatio,
                            gyroRms = avgGyroRms
                        )
                        recordedRepMetrics.add(
                            CalibrationRepMetrics(
                                cycleDurationMs = totalCycleMs,
                                peakVerticalAscent = peakAscentAccel,
                                peakVerticalDescent = peakDescentAccel,
                                verticalDominanceRatio = vertRatio,
                                gyroRms = avgGyroRms,
                                tiltCos = cycleAnchorTiltCos,
                                confidencePercent = conf
                            )
                        )
                        resetSquatState()
                        standingCalmStartMillis = now
                        standingCalmSamples = 2
                        incrementProgress(1, now, DetectedActivity.SQUATTING, conf, "Repetition verified")
                    }
                } else if (now - squatPhaseStartMillis > 1600L) {
                    resetSquatState()
                    rejectMotion("Return to standing position", DetectedActivity.HANDLING)
                }
            }
        }
    }

    private fun resetSquatState() {
        squatPhase = SquatPhase.STANDING_STABLE
        squatPhaseStartMillis = 0L
        squatCycleStartMillis = 0L
        stabilizingStartMillis = 0L
        stabilizingCalmSamples = 0
        descentImpulse = 0f
        ascentImpulse = 0f
        peakDescentAccel = 0f
        peakAscentAccel = 0f
        cycleVerticalEnergy = 0f
        cycleHorizontalEnergy = 0f
        cycleGyroSumSq = 0f
        cycleSamplesCount = 0
    }

    private fun evaluateShake(
        classified: DetectedActivity,
        f: WindowFeatures,
        lx: Float,
        ly: Float,
        lz: Float,
        linMag: Float,
        now: Long
    ) {
        val threshold = (7.0f / sens).coerceIn(4.2f, 11.5f)
        val dominant = if (abs(lx) >= abs(ly) && abs(lx) >= abs(lz)) lx
        else if (abs(ly) >= abs(lz)) ly else lz
        val sign = if (dominant > threshold * 0.45f) 1 else if (dominant < -threshold * 0.45f) -1 else 0

        if (linMag > threshold && sign != 0) {
            if (sign != lastShakeAxisSign && (now - lastShakeFlipMillis) >= 90L) {
                lastShakeAxisSign = sign
                lastShakeFlipMillis = now
                if (!shakePositiveHalf) {
                    shakePositiveHalf = true
                    currentActivity = if (classified == DetectedActivity.SHAKING) DetectedActivity.SHAKING else DetectedActivity.HANDLING
                    currentPhaseLabel = "Half shake"
                    currentConfidence = 54
                    feedback = "Complete the repetition"
                } else if (now - lastRepMillis >= 180L) {
                    shakePositiveHalf = false
                    val conf = computeShakeConfidence(linMag, threshold, f)
                    currentPhaseLabel = "Shake cycle verified"
                    incrementProgress(1, now, DetectedActivity.SHAKING, conf, "Repetition verified")
                }
            }
        } else if (linMag > dynamicNoiseFloor * 3f) {
            currentActivity = DetectedActivity.HANDLING
            currentPhaseLabel = "Gentle handling"
            currentConfidence = ((linMag / threshold) * 45f).toInt().coerceIn(15, 48)
            feedback = "Incorrect activity detected — shake firmly"
        }
    }

    private fun evaluateRun(
        classified: DetectedActivity,
        f: WindowFeatures,
        linMag: Float,
        verticalProj: Float,
        now: Long
    ) {
        val peakThreshold = (4.6f / sens).coerceIn(3.0f, 7.2f)
        if (verticalProj > peakThreshold && (now - lastRunPeakMillis) >= 210L) {
            lastRunPeakMillis = now
            runPeaksWindow.addLast(now)
            while (runPeaksWindow.size > 10) runPeaksWindow.removeFirst()
        }
        while (runPeaksWindow.isNotEmpty() && now - runPeaksWindow.first() > 2200L) {
            runPeaksWindow.removeFirst()
        }

        val cadence = computeRunCadenceSpm(now)
        val verticalRatio = if (linMag > 0.5f) abs(verticalProj) / linMag else 0f
        val isWristShakeCheat = (cadence > 290) ||
            (classified == DetectedActivity.SHAKING && f.horizontalRms > f.verticalRms * 0.85f) ||
            (hasGyroscope && f.gyroRms > 4.8f && verticalRatio < 0.45f)

        if (isWristShakeCheat) {
            lastRunTickMillis = 0L
            rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
            return
        }

        val isRunningCadence = cadence in 132..275 && runPeaksWindow.size >= 3 &&
            smoothedLinearMag > (3.0f / sens) && f.verticalEnergyRatio >= 0.72f
        val isWalkingOnly = cadence in 55..131 && runPeaksWindow.size >= 2

        when {
            isRunningCadence -> {
                antiCheatFlagged = false
                currentActivity = DetectedActivity.RUNNING
                currentPhaseLabel = "Running stride ($cadence spm)"
                currentConfidence = computeRunConfidence(cadence, f)
                feedback = "Correct movement detected"
                if (lastRunTickMillis != 0L) {
                    val delta = (now - lastRunTickMillis).coerceIn(0L, 400L)
                    runActiveAccumMillis += delta
                    val secondsEarned = (runActiveAccumMillis / 1000L).toInt()
                    if (secondsEarned > progressCount) {
                        acceptedReps += (secondsEarned - progressCount)
                        progressCount = secondsEarned.coerceAtMost(targetCount)
                        if (progressCount >= targetCount) {
                            completed = true
                            feedback = "Repetition verified"
                        }
                    }
                }
                lastRunTickMillis = now
            }
            isWalkingOnly -> {
                lastRunTickMillis = 0L
                currentActivity = DetectedActivity.WALKING
                currentPhaseLabel = "Walking ($cadence spm)"
                currentConfidence = 48
                feedback = "Incorrect activity detected — run faster"
            }
            else -> {
                lastRunTickMillis = 0L
                currentActivity = DetectedActivity.HANDLING
                currentPhaseLabel = "Waiting for stride"
                currentConfidence = 22
                feedback = "Waiting for movement"
            }
        }
    }

    private fun evaluateWalk(
        classified: DetectedActivity,
        f: WindowFeatures,
        linMag: Float,
        verticalProj: Float,
        now: Long
    ) {
        if (classified == DetectedActivity.SHAKING || f.dominantAxisReversals >= 4 ||
            (hasGyroscope && f.gyroRms > 4.2f && linMag > 9.5f)
        ) {
            rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
            return
        }

        if (hasHardwareStepDetector) {
            if (now - lastStepPulseMillis < 1700L) {
                antiCheatFlagged = false
                currentActivity = DetectedActivity.WALKING
                currentPhaseLabel = "Walking gait"
                currentConfidence = computeWalkConfidence(f, hardwareStep = true)
                feedback = "Correct movement detected"
            } else {
                currentActivity = DetectedActivity.HANDLING
                currentPhaseLabel = "Waiting for steps"
                currentConfidence = 25
                feedback = "Waiting for movement"
            }
            return
        }

        // Software gait fallback only when hardware step detector is absent
        val walkThreshold = (1.85f / sens).coerceIn(1.2f, 3.2f)
        if (verticalProj > walkThreshold && (now - lastWalkPeakMillis) in 330L..1400L && f.verticalEnergyRatio >= 0.65f) {
            lastWalkPeakMillis = now
            walkPeaksWindow.addLast(now)
            while (walkPeaksWindow.size > 10) walkPeaksWindow.removeFirst()
            val conf = computeWalkConfidence(f, hardwareStep = false)
            currentPhaseLabel = "Walking step"
            incrementProgress(1, now, DetectedActivity.WALKING, conf, "Repetition verified")
        } else if (verticalProj > walkThreshold && lastWalkPeakMillis == 0L) {
            lastWalkPeakMillis = now
            currentActivity = DetectedActivity.WALKING
            currentPhaseLabel = "Step started"
            currentConfidence = 62
            feedback = "Correct movement detected"
        }
    }

    private fun evaluateJump(
        classified: DetectedActivity,
        f: WindowFeatures,
        rawMag: Float,
        verticalProj: Float,
        linMag: Float,
        now: Long
    ) {
        if (classified == DetectedActivity.ROTATING || (hasGyroscope && f.gyroRms > 4.8f && jumpPhase != JumpPhase.AIRBORNE)) {
            jumpPhase = JumpPhase.IDLE
            rejectMotion("Hold your phone securely", DetectedActivity.ROTATING)
            return
        }
        if (classified == DetectedActivity.SHAKING && jumpPhase == JumpPhase.IDLE) {
            rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
            return
        }

        val takeoffThresh = (5.0f / sens).coerceIn(3.4f, 7.8f)
        val landingThresh = (6.4f / sens).coerceIn(4.4f, 10.2f)

        when (jumpPhase) {
            JumpPhase.IDLE -> {
                if (verticalProj > takeoffThresh && (now - lastRepMillis) > 450L && abs(verticalProj) > f.horizontalRms) {
                    jumpPhase = JumpPhase.TAKEOFF
                    jumpPhaseStartMillis = now
                    jumpPeakTakeoff = verticalProj
                    antiCheatFlagged = false
                    currentActivity = DetectedActivity.JUMPING
                    currentPhaseLabel = "Takeoff"
                    currentConfidence = 64
                    feedback = "Complete the repetition"
                } else if (linMag > 2.2f) {
                    currentActivity = DetectedActivity.HANDLING
                    currentPhaseLabel = "Ready to jump"
                    currentConfidence = 28
                    feedback = "Waiting for movement"
                }
            }
            JumpPhase.TAKEOFF -> {
                if (verticalProj > jumpPeakTakeoff) jumpPeakTakeoff = verticalProj
                if (rawMag < 5.9f && (now - jumpPhaseStartMillis) in 30L..420L) {
                    jumpPhase = JumpPhase.AIRBORNE
                    jumpPhaseStartMillis = now
                    currentPhaseLabel = "Airborne"
                    currentConfidence = 78
                } else if (now - jumpPhaseStartMillis > 450L) {
                    jumpPhase = JumpPhase.IDLE
                    rejectMotion("Complete the repetition", DetectedActivity.HANDLING)
                }
            }
            JumpPhase.AIRBORNE -> {
                val airDuration = now - jumpPhaseStartMillis
                if (airDuration >= 65L && (verticalProj > landingThresh || linMag > landingThresh)) {
                    jumpPhase = JumpPhase.IDLE
                    val conf = computeJumpConfidence(airDuration, linMag, f)
                    currentPhaseLabel = "Landing verified"
                    incrementProgress(1, now, DetectedActivity.JUMPING, conf, "Repetition verified")
                } else if (airDuration > 750L) {
                    jumpPhase = JumpPhase.IDLE
                    rejectMotion("Complete the repetition", DetectedActivity.HANDLING)
                }
            }
            JumpPhase.LANDING_SETTLE -> {
                jumpPhase = JumpPhase.IDLE
            }
        }
    }

    private fun evaluateStairs(
        classified: DetectedActivity,
        f: WindowFeatures,
        linMag: Float,
        verticalProj: Float,
        now: Long
    ) {
        if (classified == DetectedActivity.SHAKING) {
            rejectMotion("Phone shaking detected", DetectedActivity.SHAKING)
            return
        }
        if (hasHardwareStepDetector) {
            val altDelta = abs(smoothedAltitudeMeters - lastStairStepAltitude)
            if (hasBarometer && altDelta >= 0.75f && (now - lastStepPulseMillis) > 2500L && f.maxLinMag < 1.35f) {
                rejectMotion("Elevator movement detected — climb stairs", DetectedActivity.SUSPICIOUS)
                lastStairStepAltitude = smoothedAltitudeMeters
            }
            return
        }
        val thresh = (2.1f / sens).coerceIn(1.3f, 3.5f)
        if (verticalProj > thresh && (now - lastWalkPeakMillis) in 350L..1500L && linMag < 13.5f && f.verticalEnergyRatio >= 0.75f) {
            lastWalkPeakMillis = now
            val altGain = abs(smoothedAltitudeMeters - lastStairStepAltitude)
            if (!hasBarometer || altGain >= 0.14f || stairStepsSinceAltitudeGain < 3) {
                stairStepsSinceAltitudeGain++
                if (altGain >= 0.14f) {
                    lastStairStepAltitude = smoothedAltitudeMeters
                    stairStepsSinceAltitudeGain = 0
                }
                currentPhaseLabel = "Climbing step"
                incrementProgress(1, now, DetectedActivity.STAIR_CLIMBING, computeStairsConfidence(f, altGain), "Repetition verified")
            } else {
                feedback = "Incorrect activity detected — climb stairs"
            }
        }
    }

    private fun incrementProgress(
        delta: Int,
        now: Long,
        activity: DetectedActivity,
        confidence: Int,
        message: String
    ) {
        antiCheatFlagged = false
        lastRepMillis = now
        currentActivity = activity
        currentConfidence = confidence.coerceIn(50, 99)
        acceptedReps += delta
        if (!diagnosticMode) {
            progressCount = (progressCount + delta).coerceAtMost(targetCount)
            if (progressCount >= targetCount) {
                completed = true
            }
        } else {
            progressCount += delta
        }
        feedback = message
    }

    private fun rejectMotion(reason: String, detected: DetectedActivity) {
        antiCheatFlagged = true
        rejectedReps++
        lastRejectionReason = reason
        currentActivity = detected
        currentConfidence = 12
        currentPhaseLabel = "Rejected"
        feedback = reason
    }

    private fun computeSquatConfidence(
        cycleDurationMs: Long,
        descentImp: Float,
        ascentImp: Float,
        vertRatio: Float,
        gyroRms: Float
    ): Int {
        val ratioMin = min(descentImp, ascentImp)
        val ratioMax = max(descentImp, ascentImp).coerceAtLeast(0.01f)
        val symmetryScore = ((ratioMin / ratioMax).coerceIn(0f, 1f)) * 28f
        val verticalScore = ((vertRatio / (vertRatio + 0.9f)).coerceIn(0f, 1f)) * 32f
        val gyroScore = (1f - (gyroRms / 2.6f).coerceIn(0f, 1f)) * 24f
        val targetDuration = calibrationProfile?.avgCycleDurationMs ?: 1900L
        val durationErr = abs(cycleDurationMs - targetDuration).toFloat() / targetDuration.toFloat().coerceAtLeast(1000f)
        val timingScore = (1f - durationErr.coerceIn(0f, 1f)) * 15f
        return (symmetryScore + verticalScore + gyroScore + timingScore).toInt().coerceIn(58, 98)
    }

    private fun computeRunConfidence(cadence: Int, f: WindowFeatures): Int {
        val cadenceScore = (1f - (abs(cadence - 175) / 95f).coerceIn(0f, 1f)) * 42f
        val vertScore = (f.verticalEnergyRatio / (f.verticalEnergyRatio + 0.7f)) * 34f
        val gyroScore = (1f - (f.gyroRms / 4.5f).coerceIn(0f, 1f)) * 22f
        return (cadenceScore + vertScore + gyroScore).toInt().coerceIn(60, 98)
    }

    private fun computeWalkConfidence(f: WindowFeatures, hardwareStep: Boolean): Int {
        val base = if (hardwareStep) 36f else 24f
        val vertScore = (f.verticalEnergyRatio / (f.verticalEnergyRatio + 0.8f)) * 34f
        val gyroScore = (1f - (f.gyroRms / 3.8f).coerceIn(0f, 1f)) * 28f
        return (base + vertScore + gyroScore).toInt().coerceIn(58, 97)
    }

    private fun computeJumpConfidence(airMs: Long, impactMag: Float, f: WindowFeatures): Int {
        val airScore = (1f - (abs(airMs - 260L) / 420f).coerceIn(0f, 1f)) * 38f
        val impactScore = ((impactMag / 16f).coerceIn(0.4f, 1f)) * 32f
        val gyroScore = (1f - (f.gyroRms / 4.5f).coerceIn(0f, 1f)) * 28f
        return (airScore + impactScore + gyroScore).toInt().coerceIn(62, 98)
    }

    private fun computeShakeConfidence(linMag: Float, threshold: Float, f: WindowFeatures): Int {
        val intensity = ((linMag / (threshold * 1.45f)).coerceIn(0.45f, 1f)) * 55f
        val oscScore = ((f.dominantAxisReversals / 4f).coerceIn(0.3f, 1f)) * 42f
        return (intensity + oscScore).toInt().coerceIn(62, 98)
    }

    private fun computeStairsConfidence(f: WindowFeatures, altGain: Float): Int {
        val baroScore = if (hasBarometer) ((altGain / 0.35f).coerceIn(0.3f, 1f)) * 38f else 20f
        val vertScore = (f.verticalEnergyRatio / (f.verticalEnergyRatio + 0.9f)) * 34f
        val gyroScore = (1f - (f.gyroRms / 3.8f).coerceIn(0f, 1f)) * 26f
        return (baroScore + vertScore + gyroScore).toInt().coerceIn(58, 97)
    }

    private fun computeGeneralConfidence(activity: DetectedActivity, f: WindowFeatures): Int = when (activity) {
        DetectedActivity.STATIONARY -> 0
        DetectedActivity.SHAKING -> computeShakeConfidence(f.maxLinMag, 7.0f, f)
        DetectedActivity.ROTATING -> ((f.gyroRms / 4f).coerceIn(0.4f, 1f) * 90f).toInt()
        DetectedActivity.RUNNING -> computeRunConfidence(computeRunCadenceSpm(lastSensorUpdateMillis).coerceAtLeast(150), f)
        DetectedActivity.WALKING -> computeWalkConfidence(f, hasHardwareStepDetector)
        DetectedActivity.SQUATTING -> 82
        DetectedActivity.JUMPING -> 84
        DetectedActivity.STAIR_CLIMBING -> computeStairsConfidence(f, abs(smoothedAltitudeMeters - lastStairStepAltitude))
        DetectedActivity.HANDLING -> 45
        DetectedActivity.UNKNOWN, DetectedActivity.SUSPICIOUS -> 25
    }

    private fun computeCadenceSpm(now: Long): Int {
        if (targetChallenge == ChallengeType.RUN) return computeRunCadenceSpm(now)
        if (stepTimestamps.size < 2) return 0
        val recent = stepTimestamps.filter { now - it < 4000L }
        if (recent.size < 2) return 0
        val spanMs = (recent.last() - recent.first()).coerceAtLeast(300L)
        return (((recent.size - 1) * 60_000L) / spanMs).toInt().coerceIn(0, 320)
    }

    private fun computeRunCadenceSpm(now: Long): Int {
        val recent = runPeaksWindow.filter { now - it < 2200L }
        if (recent.size < 2) return 0
        val spanMs = (recent.last() - recent.first()).coerceAtLeast(250L)
        return (((recent.size - 1) * 60_000L) / spanMs).toInt().coerceIn(0, 360)
    }
}
