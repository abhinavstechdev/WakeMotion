package com.example

import com.example.data.local.AppPreferences
import com.example.domain.model.ChallengeType
import com.example.domain.model.PhonePlacement
import com.example.sensor.DetectedActivity
import com.example.sensor.MotionClassifier
import com.example.sensor.SensorAvailability
import com.example.ui.screens.ActivityCalibrationBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MotionClassifierTest {

    private fun feedCalmStanding(
        classifier: MotionClassifier,
        startMs: Long,
        durationMs: Long = 320L,
        stepMs: Long = 40L
    ): Long {
        var t = startMs
        val steps = (durationMs / stepMs).toInt().coerceAtLeast(3)
        repeat(steps) {
            t += stepMs
            classifier.onGyroscopeSample(0.05f, 0.04f, 0.03f)
            classifier.onRotationVectorData(0.96f, 82f, 2f)
            classifier.onLinearAccelerationSample(0.04f, 0.03f, 0.05f, t)
        }
        return t
    }

    private fun feedGenuineSquat(
        classifier: MotionClassifier,
        startMs: Long,
        cycleScale: Float = 1.0f,
        stepMs: Long = 40L
    ): Long {
        var t = feedCalmStanding(classifier, startMs, durationMs = 240L, stepMs = stepMs)
        // Phase 2: Controlled descent (downward negative acceleration)
        val descSteps = (11 * cycleScale).toInt().coerceAtLeast(6)
        for (i in 0 until descSteps) {
            t += stepMs
            val phase = i.toFloat() / descSteps.toFloat()
            val v = -2.2f * sin(phase * PI).toFloat()
            classifier.onGyroscopeSample(0.25f, 0.15f, 0.10f)
            classifier.onRotationVectorData(0.92f, 76f, 3f)
            classifier.onLinearAccelerationSample(0.12f, 0.10f, v, t)
        }
        // Phase 3: Bottom deceleration / brief pause
        val bottomSteps = (4 * cycleScale).toInt().coerceAtLeast(3)
        for (i in 0 until bottomSteps) {
            t += stepMs
            val v = if (i == 0) 0.55f else 0.08f
            classifier.onGyroscopeSample(0.10f, 0.08f, 0.05f)
            classifier.onRotationVectorData(0.88f, 72f, 3f)
            classifier.onLinearAccelerationSample(0.06f, 0.05f, v, t)
        }
        // Phase 4: Controlled ascent (upward positive acceleration)
        val ascSteps = (11 * cycleScale).toInt().coerceAtLeast(6)
        for (i in 0 until ascSteps) {
            t += stepMs
            val phase = i.toFloat() / ascSteps.toFloat()
            val v = 2.4f * sin(phase * PI).toFloat()
            classifier.onGyroscopeSample(0.22f, 0.14f, 0.09f)
            classifier.onRotationVectorData(0.93f, 78f, 2f)
            classifier.onLinearAccelerationSample(0.10f, 0.08f, v, t)
        }
        // Phase 5: Return to stable standing posture
        t = feedCalmStanding(classifier, t, durationMs = 280L, stepMs = stepMs)
        return t
    }

    @Test
    fun `squat accepts genuine normal slow and athletic squats with full 5-phase sequence`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.SQUAT,
            targetCount = 3,
            placement = PhonePlacement.CHEST_ARM,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        var t = 1000L
        t = feedGenuineSquat(classifier, t, cycleScale = 1.0f) // Normal ~1.25s
        assertEquals(1, classifier.snapshot().acceptedReps)

        t = feedGenuineSquat(classifier, t + 450L, cycleScale = 1.8f) // Slow controlled ~2.2s
        assertEquals(2, classifier.snapshot().acceptedReps)

        t = feedGenuineSquat(classifier, t + 450L, cycleScale = 0.95f) // Athletic ~1.05s
        val snap = classifier.snapshot()
        assertEquals(3, snap.progressCount)
        assertEquals(3, snap.acceptedReps)
        assertEquals(0, snap.rejectedReps)
        assertTrue(snap.isCompleted)
        assertTrue(snap.confidencePercent in 58..99)
        assertFalse(snap.antiCheatFlagged)
    }

    @Test
    fun `squat rejects abnormally fast sub-second bounce cycles`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.SQUAT,
            targetCount = 2,
            placement = PhonePlacement.CHEST_ARM,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        var t = feedCalmStanding(classifier, 1000L)
        // Abnormally fast ~520ms cycle
        t = feedGenuineSquat(classifier, t, cycleScale = 0.30f, stepMs = 25L)
        val snap = classifier.snapshot()
        assertEquals(0, snap.acceptedReps)
        assertEquals(0, snap.progressCount)
        assertTrue(snap.rejectedReps >= 1)
    }

    @Test
    fun `squat rejects rapid vertical phone shaking cheat`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.SQUAT,
            targetCount = 3,
            placement = PhonePlacement.CHEST_ARM,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)
        var t = feedCalmStanding(classifier, 1000L)

        // Rapid 4 Hz vertical shaking
        repeat(24) { i ->
            t += 65L
            val v = if (i % 2 == 0) 6.5f else -6.5f
            classifier.onGyroscopeSample(0.5f, 0.3f, 0.2f)
            classifier.onRotationVectorData(0.95f, 82f, 2f)
            classifier.onLinearAccelerationSample(0.4f, 0.3f, v, t)
        }
        val snap = classifier.snapshot()
        assertEquals(0, snap.progressCount)
        assertEquals(0, snap.acceptedReps)
        assertTrue(snap.rejectedReps >= 1)
        assertTrue(snap.antiCheatFlagged)
    }

    @Test
    fun `squat rejects horizontal shaking cheat`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.SQUAT,
            targetCount = 2,
            placement = PhonePlacement.POCKET,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)
        var t = feedCalmStanding(classifier, 1000L)

        repeat(20) { i ->
            t += 80L
            val x = if (i % 2 == 0) 7.5f else -7.5f
            classifier.onGyroscopeSample(0.9f, 0.4f, 0.4f)
            classifier.onRotationVectorData(0.92f, 80f, 5f)
            classifier.onLinearAccelerationSample(x, 1.5f, -0.4f, t)
        }
        val snap = classifier.snapshot()
        assertEquals(0, snap.progressCount)
        assertTrue(snap.rejectedReps >= 1)
        assertTrue(snap.antiCheatFlagged)
    }

    @Test
    fun `squat rejects wrist rotation cheat`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.SQUAT,
            targetCount = 2,
            placement = PhonePlacement.CHEST_ARM,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)
        var t = feedCalmStanding(classifier, 1000L)

        repeat(18) {
            t += 50L
            classifier.onGyroscopeSample(4.6f, 2.2f, 1.8f)
            classifier.onRotationVectorData(0.90f, 75f, 12f)
            classifier.onLinearAccelerationSample(0.4f, 0.3f, -1.8f, t)
        }
        val snap = classifier.snapshot()
        assertEquals(0, snap.progressCount)
        assertTrue(snap.rejectedReps >= 1)
        assertTrue(snap.antiCheatFlagged)
    }

    @Test
    fun `squat rejects incomplete squats and preserves already verified reps on pause`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.SQUAT,
            targetCount = 3,
            placement = PhonePlacement.CHEST_ARM,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        // Complete 1 verified squat first
        var t = feedGenuineSquat(classifier, 1000L)
        assertEquals(1, classifier.snapshot().progressCount)

        // Incomplete squat: descent only, no return to standing
        t += 500L
        t = feedCalmStanding(classifier, t)
        repeat(8) {
            t += 45L
            classifier.onGyroscopeSample(0.2f, 0.1f, 0.1f)
            classifier.onRotationVectorData(0.92f, 76f, 2f)
            classifier.onLinearAccelerationSample(0.1f, 0.1f, -1.9f, t)
        }
        // User lingers without completing ascent (>2.6s)
        repeat(60) {
            t += 50L
            classifier.onLinearAccelerationSample(0.05f, 0.05f, 0.05f, t)
        }
        val snap = classifier.snapshot()
        assertEquals(1, snap.progressCount) // Verified rep preserved!
        assertTrue(snap.rejectedReps >= 1)

        // Wrong flat phone position -> pauses without clearing verified rep
        t += 50L
        classifier.onRotationVectorData(0.10f, 5f, 2f)
        classifier.onLinearAccelerationSample(0f, 0f, -1.5f, t)
        val pausedSnap = classifier.snapshot()
        assertEquals(1, pausedSnap.progressCount)
        assertTrue(pausedSnap.feedbackMessage.contains("Adjust phone position"))
    }

    @Test
    fun `run counts genuine running in place and rejects wrist shaking and walking`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.RUN,
            targetCount = 2,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        var t = 1000L
        // 1. Stationary lateral wrist shake -> rejected
        repeat(14) { i ->
            t += 70L
            val side = if (i % 2 == 0) 11.5f else -11.5f
            classifier.onGyroscopeSample(6.5f, 3.0f, 2.0f)
            classifier.onLinearAccelerationSample(side, 1.0f, 0.5f, t)
        }
        assertEquals(0, classifier.snapshot().progressCount)
        assertTrue(classifier.snapshot().antiCheatFlagged)

        // 2. Ordinary walking (~100 spm, 600ms step interval) -> rejected for Run
        t += 1500L
        repeat(6) {
            t += 600L
            classifier.onGyroscopeSample(0.4f, 0.3f, 0.2f)
            classifier.onLinearAccelerationSample(0.3f, 0.3f, 5.2f, t)
        }
        assertEquals(0, classifier.snapshot().progressCount)

        // 3. Genuine running (~175 spm, strong vertical bounces)
        t += 500L
        repeat(12) { i ->
            t += 220L
            val bounce = if (i % 2 == 0) 7.4f else 6.9f
            classifier.onGyroscopeSample(0.4f, 0.3f, 0.2f)
            classifier.onLinearAccelerationSample(0.4f, 0.4f, bounce, t)
            t += 120L
            classifier.onLinearAccelerationSample(0.2f, 0.2f, 0.4f, t)
        }
        val runSnap = classifier.snapshot()
        assertTrue("Expected running progress >= 1s, got ${runSnap.progressCount}", runSnap.progressCount >= 1)
        assertEquals(DetectedActivity.RUNNING, runSnap.detectedActivity)
        assertFalse(runSnap.antiCheatFlagged)
    }

    @Test
    fun `walk counts genuine steps and rejects stationary shaking`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.WALK,
            targetCount = 3,
            hasHardwareStepDetector = true,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        var t = 1000L
        // Stationary violent shaking
        repeat(10) { i ->
            t += 80L
            classifier.onGyroscopeSample(5.5f, 3.0f, 2.0f)
            classifier.onLinearAccelerationSample(if (i % 2 == 0) 13f else -13f, 2f, 1f, t)
        }
        classifier.onHardwareStepDetected(t + 50L)
        assertEquals(0, classifier.snapshot().progressCount)
        assertTrue(classifier.snapshot().antiCheatFlagged)

        // Genuine walking
        t += 1600L
        repeat(3) {
            t += 550L
            classifier.onGyroscopeSample(0.4f, 0.2f, 0.2f)
            classifier.onLinearAccelerationSample(0.3f, 0.3f, 2.2f, t)
            classifier.onHardwareStepDetected(t + 20L)
        }
        val snap = classifier.snapshot()
        assertEquals(3, snap.progressCount)
        assertTrue(snap.isCompleted)
        assertEquals(DetectedActivity.WALKING, snap.detectedActivity)
    }

    @Test
    fun `jump detects takeoff airborne landing and rejects rapid shaking and spin`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.JUMP,
            targetCount = 1,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        var t = 1000L
        repeat(10) { i ->
            t += 45L
            classifier.onGyroscopeSample(6.5f, 3.0f, 2.0f)
            classifier.onAccelerometerSample(if (i % 2 == 0) 9f else -9f, 1f, 12f, t)
        }
        assertEquals(0, classifier.snapshot().progressCount)
        assertTrue(classifier.snapshot().antiCheatFlagged)

        // Genuine jump cycle after 1.4s calm posture clears shake window
        repeat(35) {
            t += 40L
            classifier.onGyroscopeSample(0.2f, 0.1f, 0.1f)
            classifier.onAccelerometerSample(0f, 0f, 9.81f, t)
        }
        t += 60L
        classifier.onAccelerometerSample(0f, 0f, 18.2f, t) // Takeoff
        t += 90L
        classifier.onAccelerometerSample(0f, 0f, 2.1f, t) // Airborne freefall
        t += 110L
        classifier.onAccelerometerSample(0f, 0f, 20.5f, t) // Landing

        val snap = classifier.snapshot()
        assertEquals(1, snap.progressCount)
        assertTrue(snap.isCompleted)
        assertEquals(DetectedActivity.JUMPING, snap.detectedActivity)
    }

    @Test
    fun `shake counts deliberate back and forth cycles and ignores ordinary gentle handling`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.SHAKE,
            targetCount = 3,
            sensitivityMultiplier = 1.0f
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        var t = 1000L
        // Gentle ordinary phone handling (pick up / move lightly) -> 0 shakes
        repeat(12) {
            t += 60L
            classifier.onLinearAccelerationSample(1.1f, -0.8f, 1.4f, t)
        }
        assertEquals(0, classifier.snapshot().progressCount)

        // Deliberate firm shaking
        repeat(3) {
            t += 120L
            classifier.onLinearAccelerationSample(12.5f, 1.0f, 0.5f, t)
            t += 120L
            classifier.onLinearAccelerationSample(-12.5f, -1.0f, -0.5f, t)
            t += 120L
        }
        val snap = classifier.snapshot()
        assertEquals(3, snap.progressCount)
        assertTrue(snap.isCompleted)
    }

    @Test
    fun `stairs validates step plus altitude gain and rejects elevator movement`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.STAIRS,
            targetCount = 3,
            hasHardwareStepDetector = true,
            hasGyroscope = true,
            hasBarometer = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        var t = 1000L
        classifier.onAltitudeSample(100.0f, t)

        // Elevator ride: smooth altitude increase of 3.0m while standing stationary (0 steps)
        repeat(10) { step ->
            t += 300L
            classifier.onGyroscopeSample(0.02f, 0.02f, 0.01f)
            classifier.onLinearAccelerationSample(0.05f, 0.05f, 0.12f, t)
            classifier.onAltitudeSample(100.0f + step * 0.35f, t)
        }
        val elevSnap = classifier.snapshot()
        assertEquals(0, elevSnap.progressCount)
        assertTrue(elevSnap.rejectedReps >= 1)
        assertTrue(elevSnap.lastRejectionReason.contains("Elevator"))

        // Genuine stair climbing: steps + altitude change
        repeat(3) { idx ->
            t += 520L
            classifier.onGyroscopeSample(0.3f, 0.2f, 0.1f)
            classifier.onLinearAccelerationSample(0.3f, 0.2f, 2.5f, t)
            classifier.onAltitudeSample(103.5f + (idx + 1) * 0.22f, t)
            classifier.onHardwareStepDetected(t + 20L)
        }
        val climbSnap = classifier.snapshot()
        assertEquals(3, climbSnap.progressCount)
        assertTrue(climbSnap.isCompleted)
        assertEquals(DetectedActivity.STAIR_CLIMBING, climbSnap.detectedActivity)
    }

    @Test
    fun `guided calibration builds profile from genuine squats and stores per-activity JSON`() {
        val classifier = MotionClassifier(
            targetChallenge = ChallengeType.SQUAT,
            targetCount = 3,
            placement = PhonePlacement.CHEST_ARM,
            hasGyroscope = true
        )
        classifier.onGravitySample(0f, 0f, 9.81f)

        var t = 1000L
        repeat(3) {
            t = feedGenuineSquat(classifier, t + 450L)
        }
        val snap = classifier.snapshot()
        assertTrue(snap.isCompleted)
        val profile = ActivityCalibrationBuilder.buildProfile(ChallengeType.SQUAT, PhonePlacement.CHEST_ARM, snap)
        assertTrue(profile.isCalibrated)
        assertEquals(3, profile.sampleRepsCount)
        assertTrue(profile.avgCycleDurationMs >= 1000L)
        assertTrue(profile.calibrationConfidencePercent in 60..99)

        val prefs = AppPreferences().withCalibrationProfile(profile)
        val loaded = prefs.calibrationFor(ChallengeType.SQUAT)
        assertTrue(loaded != null && loaded.isCalibrated)
        assertEquals(PhonePlacement.CHEST_ARM, loaded?.recommendedPlacement)
    }

    @Test
    fun `sensor capability gates unsupported challenges and offers valid alternatives`() {
        val noBaro = SensorAvailability(
            hasAccelerometer = true,
            hasGyroscope = true,
            hasGravity = true,
            hasLinearAcceleration = true,
            hasStepDetector = true,
            hasStepCounter = true,
            hasRotationVector = true,
            hasBarometer = false,
            hasProximity = true
        )
        assertFalse(noBaro.isChallengeSupported(ChallengeType.STAIRS))
        assertTrue(noBaro.isChallengeSupported(ChallengeType.SQUAT))
        assertTrue(noBaro.alternativeChallengesFor(ChallengeType.STAIRS).contains(ChallengeType.SQUAT))

        val accelOnlyNoFusion = SensorAvailability(
            hasAccelerometer = true,
            hasGyroscope = false,
            hasGravity = false,
            hasLinearAcceleration = false,
            hasStepDetector = false,
            hasStepCounter = false,
            hasRotationVector = false,
            hasBarometer = false,
            hasProximity = false
        )
        assertFalse(accelOnlyNoFusion.isChallengeSupported(ChallengeType.SQUAT))
        assertTrue(accelOnlyNoFusion.isChallengeSupported(ChallengeType.SHAKE))
    }
}
