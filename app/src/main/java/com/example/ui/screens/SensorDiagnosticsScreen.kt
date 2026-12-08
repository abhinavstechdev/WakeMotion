package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppPreferences
import com.example.domain.model.ChallengeType
import com.example.sensor.SensorAvailability
import com.example.sensor.SensorFusionEngine
import com.example.ui.components.AutoScrollSelectionRow
import com.example.ui.components.BentoCard
import com.example.ui.components.NothingSelectionChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalWakePalette

@Composable
fun SensorDiagnosticsScreen(
    preferences: AppPreferences,
    sensorAvailability: SensorAvailability,
    onBack: () -> Unit
) {
    val palette = LocalWakePalette.current
    val context = LocalContext.current
    val engine = remember(context) { SensorFusionEngine(context) }
    val telemetry by engine.telemetry.collectAsStateWithLifecycle()

    val modes = remember {
        listOf(ChallengeType.RANDOM) + ChallengeType.selectableSingleChallenges()
    }
    var selectedMode by remember { mutableStateOf(ChallengeType.SQUAT) }
    var isTesting by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { engine.stop() }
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
                    engine.stop()
                    onBack()
                }, modifier = Modifier.testTag("sensor_diagnostics_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sensor Diagnostics",
                        style = MaterialTheme.typography.headlineSmall,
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
                StatusPill(
                    text = if (isTesting) "LIVE" else "IDLE",
                    textColor = if (isTesting) Color.White else palette.textSecondary,
                    backgroundColor = if (isTesting) palette.accentRed else palette.cardSecondary
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Activity Test Mode Selector
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Motion Testing Mode", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = modes,
                                selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0),
                                key = { _, m -> m.name }
                            ) { _, mode ->
                                val label = if (mode == ChallengeType.RANDOM) "Auto Classify" else mode.title
                                NothingSelectionChip(
                                    selected = selectedMode == mode,
                                    onClick = {
                                        selectedMode = mode
                                        if (isTesting) {
                                            engine.start(
                                                challengeType = mode,
                                                targetCount = 999,
                                                sensitivityMultiplier = preferences.sensitivityFor(mode),
                                                restNoiseOffset = preferences.accelerometerRestOffset,
                                                placement = mode.recommendedPlacement(),
                                                calibrationProfile = preferences.calibrationFor(mode),
                                                diagnosticMode = true
                                            )
                                        }
                                    },
                                    label = label,
                                    unselectedColor = palette.background
                                )
                            }

                            Button(
                                onClick = {
                                    if (isTesting) {
                                        engine.stop()
                                        isTesting = false
                                    } else {
                                        engine.start(
                                            challengeType = selectedMode,
                                            targetCount = 999,
                                            sensitivityMultiplier = preferences.sensitivityFor(selectedMode),
                                            restNoiseOffset = preferences.accelerometerRestOffset,
                                            placement = selectedMode.recommendedPlacement(),
                                            calibrationProfile = preferences.calibrationFor(selectedMode),
                                            diagnosticMode = true
                                        )
                                        isTesting = true
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isTesting) Color(0xFF2B2B30) else palette.accentRed
                                ),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("diag_toggle_button")
                            ) {
                                Icon(
                                    if (isTesting) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isTesting) "Stop Live Sensor Test" else "Start Live Sensor Test", color = Color.White)
                            }
                        }
                    }
                }

                // Live Detection & Real-Time Graphs
                item {
                    BentoCard(containerColor = palette.heroDarkCard, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("LIVE CLASSIFICATION", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
                                Text(
                                    text = "Confidence: ${telemetry.confidencePercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(telemetry.detectedActivity.label, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                    Text("Phase: ${telemetry.currentPhase}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB5B5BE))
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Accepted: ${telemetry.acceptedReps}", style = MaterialTheme.typography.titleMedium, color = palette.successGreen)
                                    Text(
                                        "Rejected: ${telemetry.rejectedReps}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (telemetry.rejectedReps > 0) palette.accentRed else Color(0xFF9A9AA2)
                                    )
                                }
                            }

                            Text(
                                text = telemetry.feedbackMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (telemetry.antiCheatFlagged) palette.accentRed else Color(0xFFDADAE0)
                            )
                            if (telemetry.lastRejectionReason.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF241315),
                                    border = BorderStroke(1.dp, palette.accentRed.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = "Last rejection: ${telemetry.lastRejectionReason}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accentRed,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            MultiAxisMotionGraph(
                                verticalWave = telemetry.recentVerticalWave,
                                horizontalWave = telemetry.recentHorizontalWave,
                                gyroWave = telemetry.recentGyroWave,
                                accentRed = palette.accentRed,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Red: Vertical", style = MaterialTheme.typography.labelSmall, color = palette.accentRed)
                                Text("White: Horizontal", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                Text("Gray: Gyroscope", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9E9EA6))
                            }
                        }
                    }
                }

                // Live Raw Telemetry Vectors
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Sensors, contentDescription = null, tint = palette.accentRed, modifier = Modifier.size(20.dp))
                                Text("Live Multi-Sensor Telemetry", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            }
                            TelemetryVectorRow("Accelerometer", telemetry.accelX, telemetry.accelY, telemetry.accelZ, "m/s²")
                            TelemetryVectorRow("Linear Accel", telemetry.linearX, telemetry.linearY, telemetry.linearZ, "m/s²")
                            TelemetryVectorRow("Gravity", telemetry.gravityX, telemetry.gravityY, telemetry.gravityZ, "m/s²")
                            TelemetryVectorRow("Gyroscope", telemetry.gyroX, telemetry.gyroY, telemetry.gyroZ, "rad/s")
                            DiagPairRow("Vertical / Horizontal", "${"%.2f".format(telemetry.verticalAccel)} / ${"%.2f".format(telemetry.horizontalMagnitude)} m/s²")
                            DiagPairRow("Device Orientation", "Pitch ${"%.0f".format(telemetry.pitchDeg)}° · Roll ${"%.0f".format(telemetry.rollDeg)}° · Align ${"%.2f".format(telemetry.tiltAlignmentCos)}")
                            DiagPairRow("Barometer Altitude Δ", "${"%.2f".format(telemetry.altitudeDeltaMeters)} m")
                            DiagPairRow("Cadence / Steps", "${telemetry.cadenceSpm} spm · Counter Δ ${telemetry.stepCounterDelta}")
                        }
                    }
                }

                // Hardware Availability Matrix
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Hardware Sensor Matrix (${sensorAvailability.totalAvailableCount}/9)",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            val rows = listOf(
                                "Accelerometer" to sensorAvailability.hasAccelerometer,
                                "Gyroscope" to sensorAvailability.hasGyroscope,
                                "Gravity" to sensorAvailability.hasGravity,
                                "Linear Acceleration" to sensorAvailability.hasLinearAcceleration,
                                "Step Detector" to sensorAvailability.hasStepDetector,
                                "Step Counter" to sensorAvailability.hasStepCounter,
                                "Rotation Vector" to sensorAvailability.hasRotationVector,
                                "Barometer (Pressure)" to sensorAvailability.hasBarometer,
                                "Proximity" to sensorAvailability.hasProximity
                            )
                            rows.forEach { (name, ok) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    StatusPill(
                                        text = if (ok) "AVAILABLE" else "UNAVAILABLE",
                                        textColor = if (ok) palette.successGreen else palette.accentRed,
                                        backgroundColor = if (ok) palette.successGreen.copy(alpha = 0.14f) else palette.accentRedSoft
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiAxisMotionGraph(
    verticalWave: List<Float>,
    horizontalWave: List<Float>,
    gyroWave: List<Float>,
    accentRed: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .background(Color(0xFF101013), RoundedCornerShape(14.dp))
            .padding(8.dp)
    ) {
        val midY = size.height / 2f
        drawLine(
            color = Color(0xFF282830),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )

        fun drawSeries(samples: List<Float>, color: Color, strokeDp: Float) {
            if (samples.size < 2) return
            val path = Path()
            val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
            samples.forEachIndexed { i, v ->
                val x = i * stepX
                val y = size.height - (v.coerceIn(0f, 1f) * size.height)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        drawSeries(gyroWave, Color(0xFF8A8A96), 1.5f)
        drawSeries(horizontalWave, Color.White, 1.8f)
        drawSeries(verticalWave, accentRed, 2.4f)
    }
}

@Composable
private fun TelemetryVectorRow(label: String, x: Float, y: Float, z: Float, unit: String) {
    val palette = LocalWakePalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, modifier = Modifier.weight(0.42f))
        Text(
            text = "${"%.2f".format(x)}, ${"%.2f".format(y)}, ${"%.2f".format(z)} $unit",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun DiagPairRow(label: String, value: String) {
    val palette = LocalWakePalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, modifier = Modifier.weight(0.45f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
    }
}
