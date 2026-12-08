package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppPreferences
import com.example.domain.model.ActivityCalibrationProfile
import com.example.domain.model.ChallengeType
import com.example.domain.model.DifficultyLevel
import com.example.domain.model.PhonePlacement
import com.example.sensor.MotionTelemetryState
import com.example.sensor.SensorAvailability
import com.example.sensor.SensorFusionEngine
import com.example.ui.components.AutoScrollSelectionRow
import com.example.ui.components.BentoCard
import com.example.ui.components.MotionWaveVisualizer
import com.example.ui.components.NothingSelectionChip
import com.example.ui.components.SegmentedCircularProgress
import com.example.ui.components.StatusPill
import com.example.ui.components.challengeIconFor
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.sharedElementContainer
import com.example.ui.theme.staggeredEntrance
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class CalibrationStep {
    IDLE,
    POSITION_READY,
    STILLNESS_BASELINE,
    PERFORM_REPS,
    REVIEW_SAVE
}

object ActivityCalibrationBuilder {
    fun calibrationTargetFor(type: ChallengeType): Int = when (type) {
        ChallengeType.SQUAT -> 3
        ChallengeType.JUMP -> 3
        ChallengeType.RUN -> 4 // 4 seconds running
        ChallengeType.WALK -> 5
        ChallengeType.SHAKE -> 5
        ChallengeType.STAIRS -> 4
        else -> 3
    }

    fun buildProfile(
        challengeType: ChallengeType,
        placement: PhonePlacement,
        telemetry: MotionTelemetryState
    ): ActivityCalibrationProfile {
        val reps = telemetry.recordedRepMetrics
        val avgDuration = if (reps.isNotEmpty()) {
            reps.map { it.cycleDurationMs }.average().toLong().coerceIn(950L, 5500L)
        } else 1850L
        val minDuration = if (reps.isNotEmpty()) {
            (reps.minOf { it.cycleDurationMs } * 0.78f).toLong().coerceIn(900L, 2800L)
        } else 1000L
        val maxDuration = if (reps.isNotEmpty()) {
            (reps.maxOf { it.cycleDurationMs } * 1.45f).toLong().coerceIn(2400L, 6800L)
        } else 6200L
        val avgPeakVert = if (reps.isNotEmpty()) {
            reps.map { it.peakVerticalAscent }.average().toFloat().coerceIn(1.2f, 9.0f)
        } else 2.5f
        val avgDescent = if (reps.isNotEmpty()) {
            reps.map { it.peakVerticalDescent }.average().toFloat().coerceIn(1.1f, 8.5f)
        } else 2.2f
        val avgDomRatio = if (reps.isNotEmpty()) {
            reps.map { it.verticalDominanceRatio }.average().toFloat().coerceIn(1.15f, 6.0f)
        } else 1.7f
        val maxGyro = if (reps.isNotEmpty()) {
            reps.maxOf { it.gyroRms }.coerceIn(0.8f, 2.4f)
        } else 1.8f
        val avgTilt = if (reps.isNotEmpty()) {
            reps.map { it.tiltCos }.average().toFloat().coerceIn(0.45f, 1.0f)
        } else telemetry.tiltAlignmentCos.coerceIn(0.45f, 1.0f)
        val avgConf = if (reps.isNotEmpty()) {
            reps.map { it.confidencePercent }.average().roundToInt().coerceIn(60, 99)
        } else telemetry.confidencePercent.coerceIn(60, 98)

        return ActivityCalibrationProfile(
            challengeType = challengeType,
            isCalibrated = true,
            calibratedAtMillis = System.currentTimeMillis(),
            sampleRepsCount = telemetry.acceptedReps.coerceAtLeast(reps.size),
            avgCycleDurationMs = avgDuration,
            minCycleDurationMs = minDuration,
            maxCycleDurationMs = maxDuration,
            typicalPeakVertical = avgPeakVert,
            typicalDescentPeak = avgDescent,
            restNoiseFloor = telemetry.calibrationNoiseFloor.coerceIn(0.14f, 0.9f),
            typicalTiltCos = avgTilt,
            maxAllowedGyroRms = maxGyro,
            verticalDominanceRatio = avgDomRatio,
            recommendedPlacement = placement,
            calibrationConfidencePercent = avgConf
        )
    }
}

@Composable
fun ChallengesScreen(
    selectedChallenge: ChallengeType,
    sensorAvailability: SensorAvailability,
    reducedMotion: Boolean,
    onBack: () -> Unit,
    onSelectForPractice: (ChallengeType) -> Unit
) {
    val palette = LocalWakePalette.current
    val itemsList = remember { ChallengeType.entries }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("challenges_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "Challenges",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Tap any activity to practice & calibrate sensors",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(itemsList, key = { _, it -> it.name }) { idx, type ->
                    val isActive = type == selectedChallenge
                    val supported = sensorAvailability.isChallengeSupported(type)
                    val cardBg = if (isActive) palette.accentRed else palette.cardSecondary
                    val contentColor = if (isActive) Color.White else palette.textPrimary
                    val subColor = if (isActive) Color.White.copy(alpha = 0.85f) else palette.textSecondary

                    BentoCard(
                        onClick = { onSelectForPractice(type) },
                        containerColor = cardBg,
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .sharedElementContainer("challenge_card_${type.name}")
                            .staggeredEntrance(idx)
                            .heightIn(min = 152.dp)
                            .testTag("challenge_grid_card_${type.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 116.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = challengeIconFor(type),
                                    contentDescription = type.title,
                                    tint = contentColor,
                                    modifier = Modifier.size(30.dp)
                                )
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else if (!supported) {
                                    StatusPill(
                                        text = "No Sensor",
                                        textColor = palette.accentRed,
                                        backgroundColor = palette.accentRedSoft
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = type.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = contentColor
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = type.shortDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = subColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChallengePracticeScreen(
    challengeType: ChallengeType,
    preferences: AppPreferences,
    sensorAvailability: SensorAvailability,
    onUpdateSensitivity: (ChallengeType, Float) -> Unit,
    onSaveCalibrationProfile: (ActivityCalibrationProfile) -> Unit,
    onResetCalibration: (ChallengeType) -> Unit,
    onSwitchChallenge: (ChallengeType) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalWakePalette.current
    val context = LocalContext.current
    val fusionEngine = remember(context) { SensorFusionEngine(context) }
    val telemetry by fusionEngine.telemetry.collectAsStateWithLifecycle()

    val practiceType = remember(challengeType) {
        if (challengeType == ChallengeType.RANDOM || challengeType == ChallengeType.COMBINED) {
            ChallengeType.SHAKE
        } else challengeType
    }
    val existingCalibration = remember(preferences.activityCalibrationsJson, practiceType) {
        preferences.calibrationFor(practiceType)
    }

    var isPracticing by remember(practiceType) { mutableStateOf(false) }
    var calibrationStep by remember(practiceType) { mutableStateOf(CalibrationStep.IDLE) }
    var stillnessCountdown by remember { mutableIntStateOf(2) }
    var capturedCalibrationProfile by remember { mutableStateOf<ActivityCalibrationProfile?>(null) }

    var sensitivity by remember(challengeType, preferences) {
        mutableFloatStateOf(preferences.sensitivityFor(challengeType))
    }
    var placement by remember(practiceType, existingCalibration) {
        mutableStateOf(existingCalibration?.recommendedPlacement ?: practiceType.recommendedPlacement())
    }
    val targetCount = remember(practiceType) { DifficultyLevel.EASY.defaultTargetFor(practiceType) }
    val calibrationTarget = remember(practiceType) { ActivityCalibrationBuilder.calibrationTargetFor(practiceType) }
    val supported = sensorAvailability.isChallengeSupported(challengeType)

    // Guided calibration stillness countdown
    LaunchedEffect(calibrationStep) {
        if (calibrationStep == CalibrationStep.STILLNESS_BASELINE) {
            isPracticing = false
            fusionEngine.start(
                challengeType = practiceType,
                targetCount = calibrationTarget,
                sensitivityMultiplier = sensitivity,
                restNoiseOffset = preferences.accelerometerRestOffset,
                placement = placement
            )
            stillnessCountdown = 2
            while (stillnessCountdown > 0) {
                delay(1000L)
                stillnessCountdown--
            }
            // Restart clean session for genuine rep validation
            fusionEngine.start(
                challengeType = practiceType,
                targetCount = calibrationTarget,
                sensitivityMultiplier = sensitivity,
                restNoiseOffset = (telemetry.calibrationNoiseFloor - 0.24f).coerceIn(0f, 0.8f),
                placement = placement
            )
            calibrationStep = CalibrationStep.PERFORM_REPS
        }
    }

    // Detect calibration rep completion -> Review screen
    LaunchedEffect(calibrationStep, telemetry.isCompleted) {
        if (calibrationStep == CalibrationStep.PERFORM_REPS && telemetry.isCompleted) {
            capturedCalibrationProfile = ActivityCalibrationBuilder.buildProfile(
                challengeType = practiceType,
                placement = placement,
                telemetry = telemetry
            )
            fusionEngine.stop()
            calibrationStep = CalibrationStep.REVIEW_SAVE
        }
    }

    DisposableEffect(Unit) {
        onDispose { fusionEngine.stop() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    fusionEngine.stop()
                    onBack()
                }, modifier = Modifier.testTag("practice_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${challengeType.title} Practice & Calibration",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sensorAvailability.sensorHealthLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!supported) {
                    item {
                        BentoCard(containerColor = palette.accentRedSoft, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = palette.accentRed)
                                    Text(
                                        text = "Challenge Unavailable on Device Sensors",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.accentRed
                                    )
                                }
                                Text(
                                    text = sensorAvailability.missingReasonFor(challengeType)
                                        ?: "Required sensors are missing on this device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                                val alts = remember(challengeType) {
                                    sensorAvailability.alternativeChallengesFor(challengeType).take(3)
                                }
                                if (alts.isNotEmpty()) {
                                    Text("Switch to supported alternative:", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        alts.forEach { alt ->
                                            OutlinedButton(
                                                onClick = {
                                                    fusionEngine.stop()
                                                    onSwitchChallenge(alt)
                                                },
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Text(alt.title)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Guided Automatic Calibration Wizard Card
                item {
                    GuidedCalibrationCard(
                        challengeType = practiceType,
                        placement = placement,
                        existingProfile = existingCalibration,
                        step = calibrationStep,
                        stillnessSecondsLeft = stillnessCountdown,
                        calibrationTarget = calibrationTarget,
                        telemetry = telemetry,
                        capturedProfile = capturedCalibrationProfile,
                        supported = supported,
                        onStartCalibration = {
                            isPracticing = false
                            fusionEngine.stop()
                            calibrationStep = CalibrationStep.POSITION_READY
                        },
                        onConfirmPosition = {
                            calibrationStep = CalibrationStep.STILLNESS_BASELINE
                        },
                        onSaveProfile = { profile ->
                            onSaveCalibrationProfile(profile)
                            calibrationStep = CalibrationStep.IDLE
                        },
                        onCancelOrRecalibrate = { restart ->
                            fusionEngine.stop()
                            calibrationStep = if (restart) CalibrationStep.POSITION_READY else CalibrationStep.IDLE
                        }
                    )
                }

                // Live Segmented Progress & Telemetry Card
                item {
                    BentoCard(
                        containerColor = palette.heroDarkCard,
                        reducedMotion = preferences.reducedMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sharedElementContainer("challenge_card_${challengeType.name}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SegmentedCircularProgress(
                                progress = telemetry.progressFraction,
                                activeColor = palette.accentRed,
                                inactiveColor = Color(0xFF343438),
                                reducedMotion = preferences.reducedMotion,
                                modifier = Modifier.size(190.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${telemetry.progressCount}",
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.Light,
                                        color = Color.White
                                    )
                                    val displayTarget = if (calibrationStep == CalibrationStep.PERFORM_REPS) calibrationTarget else targetCount
                                    Text(
                                        text = "/ $displayTarget ${practiceType.unitLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF9A9AA2)
                                    )
                                }
                            }

                            Text(
                                text = if (isPracticing || calibrationStep != CalibrationStep.IDLE) {
                                    telemetry.feedbackMessage
                                } else {
                                    "Tap Start Practice to verify real movement detection"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (telemetry.antiCheatFlagged) palette.accentRed else Color.White
                            )

                            MotionWaveVisualizer(
                                samples = telemetry.recentWaveSamples,
                                activeColor = palette.accentRed,
                                trackColor = Color(0xFF333338),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Activity: ${telemetry.detectedActivity.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFD0D0D6)
                                )
                                Text(
                                    text = "Confidence: ${telemetry.confidencePercent}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.accentRed
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Phase: ${telemetry.currentPhase}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFB5B5BE)
                                )
                                Text(
                                    text = "Accepted ${telemetry.acceptedReps} · Rejected ${telemetry.rejectedReps}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (telemetry.rejectedReps > 0) palette.accentRed else Color(0xFFB5B5BE)
                                )
                            }

                            if (telemetry.lastRejectionReason.isNotBlank()) {
                                Text(
                                    text = "Last anti-cheat rejection: ${telemetry.lastRejectionReason}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accentRed
                                )
                            }

                            val practiceMotion = LocalMotionSpec.current
                            val practiceBtnBg by animateColorAsState(
                                targetValue = if (isPracticing) Color(0xFF2B2B30) else palette.accentRed,
                                animationSpec = practiceMotion.uiTween(practiceMotion.cardInteractionMs),
                                label = "practice_btn_bg"
                            )
                            Button(
                                onClick = {
                                    calibrationStep = CalibrationStep.IDLE
                                    if (isPracticing) {
                                        fusionEngine.stop()
                                        isPracticing = false
                                    } else {
                                        fusionEngine.start(
                                            challengeType = practiceType,
                                            targetCount = targetCount,
                                            sensitivityMultiplier = sensitivity,
                                            restNoiseOffset = preferences.accelerometerRestOffset,
                                            placement = placement,
                                            calibrationProfile = existingCalibration
                                        )
                                        isPracticing = true
                                    }
                                },
                                enabled = supported,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = practiceBtnBg),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("practice_toggle_button")
                            ) {
                                Icon(
                                    if (isPracticing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (isPracticing) "Stop Practice" else "Start Practice",
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Sensitivity & Placement Controls
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Holding Position & Sensitivity", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "Sensitivity: ${"%.2f".format(sensitivity)}x (higher detects gentler motion)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            Slider(
                                value = sensitivity,
                                onValueChange = {
                                    sensitivity = it
                                    onUpdateSensitivity(challengeType, it)
                                },
                                valueRange = 0.6f..1.6f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accentRed,
                                    activeTrackColor = palette.accentRed
                                )
                            )

                            Text("Recommended holding position", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = PhonePlacement.entries,
                                selectedIndex = PhonePlacement.entries.indexOf(placement),
                                key = { _, p -> p.name }
                            ) { _, p ->
                                NothingSelectionChip(
                                    selected = placement == p,
                                    onClick = { placement = p },
                                    label = p.label,
                                    unselectedColor = palette.background
                                )
                            }
                            Text(placement.guidance, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)

                            OutlinedButton(
                                onClick = {
                                    sensitivity = 1.0f
                                    onResetCalibration(practiceType)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset ${practiceType.title} Calibration & Sensitivity", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // Safety & Hardware Sensor Availability Card
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Safety & Instructions", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(challengeType.instruction, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("Safety: ${challengeType.safetyNote}", style = MaterialTheme.typography.bodyMedium, color = palette.accentRed)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Hardware Sensors (${sensorAvailability.totalAvailableCount}/9 detected)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            val sensorList = listOf(
                                "Accelerometer" to sensorAvailability.hasAccelerometer,
                                "Gyroscope" to sensorAvailability.hasGyroscope,
                                "Gravity" to sensorAvailability.hasGravity,
                                "Linear Accel" to sensorAvailability.hasLinearAcceleration,
                                "Step Detector" to sensorAvailability.hasStepDetector,
                                "Step Counter" to sensorAvailability.hasStepCounter,
                                "Rotation Vector" to sensorAvailability.hasRotationVector,
                                "Barometer" to sensorAvailability.hasBarometer,
                                "Proximity" to sensorAvailability.hasProximity
                            )
                            Text(
                                text = sensorList.joinToString(" · ") { (name, ok) -> "$name: ${if (ok) "OK" else "N/A"}" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidedCalibrationCard(
    challengeType: ChallengeType,
    placement: PhonePlacement,
    existingProfile: ActivityCalibrationProfile?,
    step: CalibrationStep,
    stillnessSecondsLeft: Int,
    calibrationTarget: Int,
    telemetry: MotionTelemetryState,
    capturedProfile: ActivityCalibrationProfile?,
    supported: Boolean,
    onStartCalibration: () -> Unit,
    onConfirmPosition: () -> Unit,
    onSaveProfile: (ActivityCalibrationProfile) -> Unit,
    onCancelOrRecalibrate: (restart: Boolean) -> Unit
) {
    val palette = LocalWakePalette.current

    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = palette.accentRed)
                    Text("Guided Calibration", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                }
                if (existingProfile?.isCalibrated == true) {
                    StatusPill(
                        text = "Calibrated",
                        textColor = palette.successGreen,
                        backgroundColor = palette.successGreen.copy(alpha = 0.14f)
                    )
                } else {
                    StatusPill(
                        text = "Calibration required",
                        textColor = palette.accentRed,
                        backgroundColor = palette.accentRedSoft
                    )
                }
            }

            when (step) {
                CalibrationStep.IDLE -> {
                    if (existingProfile?.isCalibrated == true) {
                        Text(
                            text = "Profile active (${existingProfile.recommendedPlacement.label}) · Avg cycle ${existingProfile.avgCycleDurationMs}ms · Peak ${"%.1f".format(existingProfile.typicalPeakVertical)} m/s² · Conf ${existingProfile.calibrationConfidencePercent}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    } else {
                        Text(
                            text = "Calibrate ${challengeType.title} by holding ${placement.label} and performing $calibrationTarget genuine repetitions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    Button(
                        onClick = onStartCalibration,
                        enabled = supported,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("start_guided_calibration_button")
                    ) {
                        Icon(Icons.Rounded.Sensors, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (existingProfile?.isCalibrated == true) "Recalibrate ${challengeType.title}" else "Start Guided Calibration",
                            color = Color.White
                        )
                    }
                }

                CalibrationStep.POSITION_READY -> {
                    Text("Step 1/3 · Holding Position", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
                    Text(
                        text = "Place phone: ${placement.label}. ${placement.guidance}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onCancelOrRecalibrate(false) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Cancel") }
                        Button(
                            onClick = onConfirmPosition,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("I'm Ready", color = Color.White) }
                    }
                }

                CalibrationStep.STILLNESS_BASELINE -> {
                    Text("Step 2/3 · Measuring Baseline Stillness", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
                    Text(
                        text = "Hold completely still for ${stillnessSecondsLeft}s to capture noise floor and posture baseline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    LinearProgressIndicator(
                        progress = { ((2 - stillnessSecondsLeft).toFloat() / 2f).coerceIn(0.15f, 1f) },
                        color = palette.accentRed,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CalibrationStep.PERFORM_REPS -> {
                    Text("Step 3/3 · Perform $calibrationTarget Genuine ${challengeType.unitLabel}", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
                    Text(
                        text = "Verified: ${telemetry.progressCount}/$calibrationTarget · Rejected cheats: ${telemetry.rejectedReps}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Status: ${telemetry.feedbackMessage}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (telemetry.antiCheatFlagged) palette.accentRed else palette.textSecondary
                    )
                    OutlinedButton(
                        onClick = { onCancelOrRecalibrate(false) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Cancel Calibration") }
                }

                CalibrationStep.REVIEW_SAVE -> {
                    val profile = capturedProfile
                    Text("Calibration Complete · Review Profile", style = MaterialTheme.typography.labelMedium, color = palette.successGreen)
                    if (profile != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.background,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Avg Cycle Duration: ${profile.avgCycleDurationMs} ms", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                Text("Peak Vertical: ${"%.2f".format(profile.typicalPeakVertical)} m/s²", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                Text("Vertical Dominance: ${"%.2f".format(profile.verticalDominanceRatio)}x", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                Text("Rest Noise Floor: ${"%.2f".format(profile.restNoiseFloor)} m/s²", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                Text("Calibration Confidence: ${profile.calibrationConfidencePercent}%", style = MaterialTheme.typography.bodyMedium, color = palette.accentRed)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onCancelOrRecalibrate(true) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Recalibrate") }
                        Button(
                            onClick = { if (profile != null) onSaveProfile(profile) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Save Profile", color = Color.White) }
                    }
                }
            }
        }
    }
}
