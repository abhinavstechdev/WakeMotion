package com.example.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Note
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.WakeMotionApp
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.AppPreferences
import com.example.domain.model.AlarmBrightnessMode
import com.example.domain.model.AlarmOutcome
import com.example.domain.model.ChallengeType
import com.example.domain.model.DismissalMethod
import com.example.domain.model.HardwareVolumeBehavior
import com.example.domain.model.PhonePlacement
import com.example.sensor.MotionTelemetryState
import com.example.sensor.SensorAvailability
import com.example.sensor.SensorFusionEngine
import com.example.ui.components.DotMatrixText
import com.example.ui.components.HalftoneCornerPattern
import com.example.ui.components.MotionWaveVisualizer
import com.example.ui.components.SegmentedCircularProgress
import com.example.ui.components.StatusPill
import com.example.ui.components.challengeIconFor
import com.example.ui.theme.AnimatedNothingDialog
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.WakeAccentRed
import com.example.ui.theme.WakeMotionTheme
import com.example.ui.theme.WakeSurfaceElevatedDark
import com.example.ui.theme.motionClickable
import com.example.widgets.WidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

class AlarmRingingActivity : ComponentActivity() {

    private lateinit var sensorEngine: SensorFusionEngine
    private lateinit var audioEngine: AlarmAudioEngine
    private var volumeBehavior: HardwareVolumeBehavior = HardwareVolumeBehavior.SNOOZE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenDisplay()

        sensorEngine = SensorFusionEngine(this)
        audioEngine = AlarmAudioEngine(this)

        setContent {
            val app = applicationContext as WakeMotionApp
            val prefs by app.repository.preferencesFlow.collectAsStateWithLifecycle(initialValue = AppPreferences())
            val session by ActiveAlarmSessionHolder.session.collectAsStateWithLifecycle()
            val telemetry by sensorEngine.telemetry.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            LaunchedEffect(prefs.hardwareVolumeButtonBehavior, prefs.alarmBrightnessMode) {
                volumeBehavior = prefs.hardwareVolumeButtonBehavior
                applyBrightness(prefs.alarmBrightnessMode)
            }

            var hadActiveSession by remember { mutableStateOf(false) }
            LaunchedEffect(session.isActive) {
                if (session.isActive) {
                    hadActiveSession = true
                } else if (hadActiveSession) {
                    sensorEngine.stop()
                    finish()
                }
            }

            WakeMotionTheme(
                themeMode = prefs.themeMode,
                preferences = prefs,
                forceDark = true
            ) {
                AlarmRingingScreen(
                    session = session,
                    telemetry = telemetry,
                    sensorAvailability = sensorEngine.availability,
                    use24Hour = prefs.use24HourClock,
                    reducedMotion = prefs.reducedMotion,
                    onStartStep = { step ->
                        if (sensorEngine.availability.isChallengeSupported(step.challengeType)) {
                            val resolvedPlacement = if (step.placement == PhonePlacement.ANY) {
                                step.challengeType.recommendedPlacement()
                            } else step.placement
                            sensorEngine.start(
                                challengeType = step.challengeType,
                                targetCount = step.targetCount,
                                sensitivityMultiplier = prefs.sensitivityFor(step.challengeType),
                                restNoiseOffset = prefs.accelerometerRestOffset,
                                placement = resolvedPlacement,
                                calibrationProfile = prefs.calibrationFor(step.challengeType)
                            )
                        } else {
                            sensorEngine.stop()
                        }
                    },
                    onSwitchUnsupportedStep = { altType ->
                        ActiveAlarmSessionHolder.update { current ->
                            val updatedSteps = current.steps.toMutableList()
                            val idx = current.currentStepIndex
                            if (idx in updatedSteps.indices) {
                                val old = updatedSteps[idx]
                                updatedSteps[idx] = old.copy(
                                    challengeType = altType,
                                    targetCount = old.difficulty.defaultTargetFor(altType),
                                    placement = altType.recommendedPlacement()
                                )
                            }
                            current.copy(steps = updatedSteps)
                        }
                    },
                    onSwitchToCognitive = { newMethod, reason ->
                        sensorEngine.stop()
                        val originalChallenge = session.currentStep?.challengeType ?: ChallengeType.SHAKE
                        ActiveAlarmSessionHolder.update { current ->
                            current.copy(
                                dismissalMethod = newMethod,
                                switchedFromChallenge = current.switchedFromChallenge ?: originalChallenge,
                                switchReason = reason
                            )
                        }
                    },
                    onDismissComplete = { markReminderCompleted ->
                        sensorEngine.stop()
                        AlarmForegroundService.silenceForSummary(this)
                        audioEngine.triggerCompletionHaptic(prefs.hapticIntensity)
                        scope.launch {
                            val elapsedSec = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L)
                                .toInt().coerceAtLeast(1)
                            if (!session.isTestAlarm) {
                                if (markReminderCompleted && session.alarmId > 0L) {
                                    app.repository.setAlarmCompleted(session.alarmId, true)
                                }
                                val switchedFrom = session.switchedFromChallenge
                                val finalOutcome = when {
                                    switchedFrom != null -> AlarmOutcome.CHALLENGE_SWITCHED
                                    markReminderCompleted -> AlarmOutcome.COMPLETED
                                    else -> AlarmOutcome.DISMISSED
                                }
                                val switchNote = if (switchedFrom != null) {
                                    "Switched ${switchedFrom.title} → ${session.dismissalMethod.label} (${session.switchReason ?: "Accessible mode"})"
                                } else ""
                                app.repository.recordHistory(
                                    AlarmHistoryEntity(
                                        alarmId = session.alarmId,
                                        alarmLabel = session.alarmLabel,
                                        outcome = finalOutcome,
                                        challengeType = switchedFrom ?: session.steps.firstOrNull()?.challengeType ?: ChallengeType.SHAKE,
                                        scheduledTimeMillis = session.scheduledAtMillis,
                                        actualTriggerMillis = session.startedAtMillis,
                                        deliveryDelaySeconds = session.deliveryDelaySeconds,
                                        dismissDurationSeconds = elapsedSec,
                                        failureReason = switchNote,
                                        isPrivateNote = session.isNotePrivate,
                                        stepsCount = session.accumulatedSteps,
                                        runDurationSeconds = session.accumulatedRunSeconds,
                                        jumpCount = session.accumulatedJumps,
                                        shakeCount = session.accumulatedShakes,
                                        squatCount = session.accumulatedSquats,
                                        stairsStepsCount = session.accumulatedStairs
                                    )
                                )
                                val alarm = if (session.alarmId > 0) app.repository.getAlarmById(session.alarmId) else null
                                if (alarm != null && alarm.wakeUpVerificationEnabled && !session.isVerificationFollowUp && !markReminderCompleted) {
                                    app.alarmScheduler.scheduleWakeUpVerification(
                                        alarmId = alarm.id,
                                        delayMinutes = alarm.verificationDelayMinutes,
                                        attempt = 1
                                    )
                                }
                                WidgetUpdater.refreshAll(this@AlarmRingingActivity)
                            }
                            if (session.dismissalMethod == DismissalMethod.PHYSICAL_CHALLENGE) {
                                ActiveAlarmSessionHolder.update { it.copy(isCompletedSummary = true) }
                            } else {
                                AlarmForegroundService.stop(this@AlarmRingingActivity)
                                finish()
                            }
                        }
                    },
                    onStepCompleted = { currentStep ->
                        val nextIdx = session.currentStepIndex + 1
                        val updatedTotals = accumulateStepMetrics(session, currentStep.challengeType, currentStep.targetCount)
                        if (nextIdx < session.steps.size) {
                            ActiveAlarmSessionHolder.update { updatedTotals.copy(currentStepIndex = nextIdx) }
                        } else {
                            ActiveAlarmSessionHolder.update { updatedTotals }
                            // Trigger final completion
                            sensorEngine.stop()
                            AlarmForegroundService.silenceForSummary(this)
                            audioEngine.triggerCompletionHaptic(prefs.hapticIntensity)
                            ActiveAlarmSessionHolder.update { updatedTotals.copy(isCompletedSummary = true) }
                            scope.launch {
                                val elapsedSec = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L)
                                    .toInt().coerceAtLeast(1)
                                if (!session.isTestAlarm) {
                                    app.repository.recordHistory(
                                        AlarmHistoryEntity(
                                            alarmId = session.alarmId,
                                            alarmLabel = session.alarmLabel,
                                            outcome = AlarmOutcome.COMPLETED,
                                            challengeType = session.steps.firstOrNull()?.challengeType ?: ChallengeType.SHAKE,
                                            scheduledTimeMillis = session.scheduledAtMillis,
                                            actualTriggerMillis = session.startedAtMillis,
                                            deliveryDelaySeconds = session.deliveryDelaySeconds,
                                            dismissDurationSeconds = elapsedSec,
                                            isPrivateNote = session.isNotePrivate,
                                            stepsCount = updatedTotals.accumulatedSteps,
                                            runDurationSeconds = updatedTotals.accumulatedRunSeconds,
                                            jumpCount = updatedTotals.accumulatedJumps,
                                            shakeCount = updatedTotals.accumulatedShakes,
                                            squatCount = updatedTotals.accumulatedSquats,
                                            stairsStepsCount = updatedTotals.accumulatedStairs
                                        )
                                    )
                                    val alarm = if (session.alarmId > 0L) app.repository.getAlarmById(session.alarmId) else null
                                    if (alarm != null && alarm.wakeUpVerificationEnabled && !session.isVerificationFollowUp) {
                                        app.alarmScheduler.scheduleWakeUpVerification(
                                            alarmId = alarm.id,
                                            delayMinutes = alarm.verificationDelayMinutes,
                                            attempt = 1
                                        )
                                    }
                                    WidgetUpdater.refreshAll(this@AlarmRingingActivity)
                                }
                            }
                        }
                    },
                    onSnooze = {
                        performSnoozeAndFinish(app, session)
                    },
                    onTemporarySilence30s = {
                        AlarmForegroundService.silenceTemporarily30s(this@AlarmRingingActivity)
                    },
                    onOrdinaryBypass = { scheduleWakeCheck3Min ->
                        sensorEngine.stop()
                        scope.launch {
                            val elapsedSec = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L)
                                .toInt().coerceAtLeast(1)
                            if (!session.isTestAlarm) {
                                app.repository.recordHistory(
                                    AlarmHistoryEntity(
                                        alarmId = session.alarmId,
                                        alarmLabel = session.alarmLabel,
                                        outcome = AlarmOutcome.ORDINARY_BYPASSED,
                                        challengeType = session.switchedFromChallenge ?: session.steps.firstOrNull()?.challengeType ?: ChallengeType.SHAKE,
                                        scheduledTimeMillis = session.scheduledAtMillis,
                                        actualTriggerMillis = session.startedAtMillis,
                                        deliveryDelaySeconds = session.deliveryDelaySeconds,
                                        dismissDurationSeconds = elapsedSec,
                                        failureReason = if (scheduleWakeCheck3Min) {
                                            "Ordinary bypass (15s hold + cognitive) · 3m wake check scheduled"
                                        } else {
                                            "Ordinary bypass (15s hold + cognitive)"
                                        },
                                        isPrivateNote = session.isNotePrivate
                                    )
                                )
                                WidgetUpdater.refreshAll(this@AlarmRingingActivity)
                            }
                            if (scheduleWakeCheck3Min) {
                                app.alarmScheduler.scheduleWakeUpVerification(
                                    alarmId = session.alarmId,
                                    delayMinutes = 3,
                                    attempt = 1
                                )
                            }
                            AlarmForegroundService.stop(this@AlarmRingingActivity)
                            finish()
                        }
                    },
                    onOpenNote = {
                        val noteId = session.noteId
                        if (noteId != null) {
                            val openIntent = Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(MainActivity.EXTRA_WIDGET_ROUTE, MainActivity.WIDGET_ROUTE_NOTES)
                                putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, noteId)
                            }
                            startActivity(openIntent)
                        }
                    },
                    onEmergencyDismiss = {
                        sensorEngine.stop()
                        scope.launch {
                            if (session.alarmId > 0L) {
                                app.alarmScheduler.cancelWakeUpVerification(session.alarmId)
                            }
                            if (!session.isTestAlarm) {
                                if (session.alarmId > 0L) {
                                    val alarm = app.repository.getAlarmById(session.alarmId)
                                    if (alarm != null) {
                                        val cleared = alarm.copy(
                                            snoozedUntilMillis = null,
                                            snoozeCountUsed = 0,
                                            isEnabled = if (alarm.isRepeating()) alarm.isEnabled else false
                                        )
                                        app.repository.saveAlarm(cleared)
                                        if (!alarm.isRepeating()) {
                                            app.alarmScheduler.cancelAlarm(alarm.id)
                                        }
                                    }
                                }
                                val elapsedSec = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L)
                                    .toInt().coerceAtLeast(1)
                                app.repository.recordHistory(
                                    AlarmHistoryEntity(
                                        alarmId = session.alarmId,
                                        alarmLabel = session.alarmLabel,
                                        outcome = AlarmOutcome.EMERGENCY_DISMISSED,
                                        challengeType = session.switchedFromChallenge ?: session.steps.firstOrNull()?.challengeType ?: ChallengeType.SHAKE,
                                        scheduledTimeMillis = session.scheduledAtMillis,
                                        actualTriggerMillis = session.startedAtMillis,
                                        deliveryDelaySeconds = session.deliveryDelaySeconds,
                                        dismissDurationSeconds = elapsedSec,
                                        failureReason = session.switchedFromChallenge?.let { prev ->
                                            "Genuine emergency stop (after switching from ${prev.title})"
                                        } ?: "Genuine emergency stop",
                                        isPrivateNote = session.isNotePrivate
                                    )
                                )
                                WidgetUpdater.refreshAll(this@AlarmRingingActivity)
                            }
                            AlarmForegroundService.stop(this@AlarmRingingActivity)
                            finish()
                        }
                    },
                    onConfirmAwake = {
                        sensorEngine.stop()
                        AlarmForegroundService.confirmAwake(this@AlarmRingingActivity)
                        finish()
                    },
                    onFinishSummary = {
                        AlarmForegroundService.stop(this@AlarmRingingActivity)
                        finish()
                    }
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            when (volumeBehavior) {
                HardwareVolumeBehavior.SILENCE -> {
                    AlarmForegroundService.silenceAudioOnly(this)
                    return true
                }
                HardwareVolumeBehavior.SNOOZE -> {
                    val session = ActiveAlarmSessionHolder.session.value
                    if (session.snoozeAllowed) {
                        performSnoozeAndFinish(applicationContext as WakeMotionApp, session)
                    } else {
                        AlarmForegroundService.silenceAudioOnly(this)
                    }
                    return true
                }
                HardwareVolumeBehavior.NONE -> Unit
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun performSnoozeAndFinish(app: WakeMotionApp, session: ActiveAlarmUiSession) {
        sensorEngine.stop()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            if (!session.isTestAlarm && session.alarmId > 0L) {
                val alarm = app.repository.getAlarmById(session.alarmId)
                if (alarm != null) {
                    val target = app.alarmScheduler.computeSnoozeTargetMillis(alarm)
                    val nextUsed = alarm.snoozeCountUsed + 1
                    app.repository.saveAlarm(
                        alarm.copy(
                            isEnabled = true,
                            snoozedUntilMillis = target,
                            snoozeCountUsed = nextUsed
                        )
                    )
                    app.alarmScheduler.scheduleSnoozeAt(alarm.id, target, nextUsed)
                    app.repository.recordHistory(
                        AlarmHistoryEntity(
                            alarmId = alarm.id,
                            alarmLabel = alarm.label,
                            outcome = AlarmOutcome.SNOOZED,
                            challengeType = session.steps.firstOrNull()?.challengeType ?: ChallengeType.SHAKE,
                            scheduledTimeMillis = session.scheduledAtMillis,
                            actualTriggerMillis = session.startedAtMillis,
                            isPrivateNote = session.isNotePrivate
                        )
                    )
                    WidgetUpdater.refreshAll(this@AlarmRingingActivity)
                }
            }
            AlarmForegroundService.stop(this@AlarmRingingActivity)
            finish()
        }
    }

    private fun applyBrightness(mode: AlarmBrightnessMode) {
        val lp = window.attributes
        lp.screenBrightness = when (mode) {
            AlarmBrightnessMode.SYSTEM -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            AlarmBrightnessMode.MEDIUM -> 0.55f
            AlarmBrightnessMode.MAX -> 1.0f
        }
        window.attributes = lp
    }

    private fun accumulateStepMetrics(
        session: ActiveAlarmUiSession,
        type: ChallengeType,
        count: Int
    ): ActiveAlarmUiSession {
        return when (type) {
            ChallengeType.WALK -> session.copy(accumulatedSteps = session.accumulatedSteps + count)
            ChallengeType.RUN -> session.copy(accumulatedRunSeconds = session.accumulatedRunSeconds + count)
            ChallengeType.JUMP -> session.copy(accumulatedJumps = session.accumulatedJumps + count)
            ChallengeType.SHAKE -> session.copy(accumulatedShakes = session.accumulatedShakes + count)
            ChallengeType.SQUAT -> session.copy(accumulatedSquats = session.accumulatedSquats + count)
            ChallengeType.STAIRS -> session.copy(accumulatedStairs = session.accumulatedStairs + count)
            else -> session
        }
    }

    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onDestroy() {
        sensorEngine.stop()
        super.onDestroy()
    }
}

@Composable
private fun AlarmRingingScreen(
    session: ActiveAlarmUiSession,
    telemetry: MotionTelemetryState,
    sensorAvailability: SensorAvailability,
    use24Hour: Boolean,
    reducedMotion: Boolean,
    onStartStep: (com.example.domain.model.ChallengeStep) -> Unit,
    onSwitchUnsupportedStep: (ChallengeType) -> Unit,
    onSwitchToCognitive: (DismissalMethod, String) -> Unit,
    onDismissComplete: (markCompleted: Boolean) -> Unit,
    onStepCompleted: (com.example.domain.model.ChallengeStep) -> Unit,
    onSnooze: () -> Unit,
    onTemporarySilence30s: () -> Unit,
    onOrdinaryBypass: (scheduleWakeCheck3Min: Boolean) -> Unit,
    onOpenNote: () -> Unit,
    onEmergencyDismiss: () -> Unit,
    onConfirmAwake: () -> Unit,
    onFinishSummary: () -> Unit
) {
    var showEmergencyDialog by remember { mutableStateOf(false) }
    var showOrdinaryBypassDialog by remember { mutableStateOf(false) }
    var showCognitiveSwitchDialog by remember { mutableStateOf(false) }
    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var completedStepTriggered by remember(session.currentStepIndex) { mutableStateOf(false) }

    BackHandler(enabled = session.isActive && !session.isCompletedSummary) {
        if (!session.strictMode && !session.isVerificationPrompt) {
            showEmergencyDialog = true
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now()
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val currentStep = session.currentStep
    LaunchedEffect(currentStep, session.isCompletedSummary, session.dismissalMethod, session.isVerificationPrompt) {
        if (!session.isVerificationPrompt &&
            session.dismissalMethod == DismissalMethod.PHYSICAL_CHALLENGE &&
            currentStep != null && !session.isCompletedSummary
        ) {
            onStartStep(currentStep)
        }
    }

    LaunchedEffect(telemetry.isCompleted, currentStep, session.isCompletedSummary, session.dismissalMethod, session.isVerificationPrompt) {
        if (!session.isVerificationPrompt &&
            session.dismissalMethod == DismissalMethod.PHYSICAL_CHALLENGE &&
            telemetry.isCompleted && currentStep != null && !session.isCompletedSummary && !completedStepTriggered
        ) {
            completedStepTriggered = true
            delay(350L)
            onStepCompleted(currentStep)
        }
    }

    val motion = LocalMotionSpec.current
    val pulseTransition = rememberInfiniteTransition(label = "alarm_indicator_pulse")
    val ambientPulse by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    val indicatorAlpha = if (motion.allowAmbient && !reducedMotion && !session.isCompletedSummary) ambientPulse else 1f
    val halftonePulse = if (motion.allowAmbient && !reducedMotion && !session.isCompletedSummary) {
        0.94f + 0.08f * (1f - ambientPulse)
    } else 1f

    val timeStr = remember(currentTime, use24Hour) {
        val fmt = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "hh:mm", Locale.getDefault())
        currentTime.format(fmt)
    }
    val dateStr = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())).uppercase()
    }

    // Pure AMOLED Black Background
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HalftoneCornerPattern(dotColor = Color(0x28F5F5F5), pulseScale = halftonePulse)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val viewMode = when {
                session.isCompletedSummary -> 2
                session.isVerificationPrompt -> 1
                else -> 0
            }
            AnimatedContent(
                targetState = viewMode,
                transitionSpec = {
                    if (!motion.isAnimated) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                    else fadeIn(tween(motion.screenTransitionMs)) togetherWith fadeOut(tween(motion.cardInteractionMs))
                },
                label = "ringing_to_summary"
            ) { mode ->
                if (mode == 2) {
                    MorningSummaryView(session = session, onFinish = onFinishSummary)
                } else if (mode == 1) {
                    WakeVerificationPromptCard(
                        session = session,
                        onConfirmAwake = onConfirmAwake
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 520.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top AMOLED Dot-Matrix Clock, Date, Indicator, Title, Category, Priority, Note
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .alpha(indicatorAlpha)
                                            .background(WakeAccentRed)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        Icons.Rounded.Alarm,
                                        contentDescription = "Active Alarm",
                                        tint = WakeAccentRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ALARM ACTIVE",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WakeAccentRed
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(session.category.label.uppercase(), Color.White, Color(0xFF1E1E22))
                                    StatusPill(session.priority.label.uppercase(), WakeAccentRed, Color(0x26FF3B30))
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            DotMatrixText(
                                text = timeStr,
                                dotSize = 5.5.dp,
                                dotSpacing = 2.5.dp,
                                charSpacing = 8.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFB5B5BE)
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = session.alarmLabel,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )

                            if (session.alarmDescription.isNotBlank()) {
                                Text(
                                    text = session.alarmDescription,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF9E9EA8)
                                )
                            }

                            session.noteTitleDisplay?.let { noteTitle ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF141416),
                                    border = BorderStroke(1.dp, Color(0xFF28282D))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (session.isNotePrivate) Icons.Rounded.Lock else Icons.AutoMirrored.Rounded.Note,
                                            contentDescription = null,
                                            tint = if (session.isNotePrivate) WakeAccentRed else Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = noteTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            session.fallbackRingtoneNotice?.let { notice ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(notice, style = MaterialTheme.typography.labelSmall, color = Color(0xFFF5A623))
                            }

                            if (session.switchedFromChallenge != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                StatusPill(
                                    text = "ACCESSIBLE SWITCH · FROM ${session.switchedFromChallenge.title.uppercase()}",
                                    textColor = Color(0xFF7CB7FF),
                                    backgroundColor = Color(0x264C8DFF)
                                )
                            }

                            val tempSilenceRemainingSec = ((session.tempSilenceUntilMillis - nowMillis) / 1000L)
                                .toInt()
                                .coerceAtLeast(0)
                            if (tempSilenceRemainingSec > 0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                StatusPill(
                                    text = "TEMPORARILY SILENCED · RESUMES IN ${tempSilenceRemainingSec}S",
                                    textColor = Color(0xFFFFB74D),
                                    backgroundColor = Color(0x26FF9800)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Center Dismissal Method Area
                        when (session.dismissalMethod) {
                            DismissalMethod.PHYSICAL_CHALLENGE -> {
                                PhysicalChallengeRingingPanel(
                                    session = session,
                                    telemetry = telemetry,
                                    sensorAvailability = sensorAvailability,
                                    reducedMotion = reducedMotion,
                                    onSwitchChallenge = onSwitchUnsupportedStep,
                                    onRequestCognitiveSwitch = { showCognitiveSwitchDialog = true }
                                )
                            }
                            DismissalMethod.TAP -> {
                                Button(
                                    onClick = { onDismissComplete(false) },
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = WakeAccentRed),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 68.dp)
                                        .testTag("amoled_tap_dismiss_button")
                                ) {
                                    Text("DISMISS ALARM", style = MaterialTheme.typography.titleLarge, color = Color.White)
                                }
                            }
                            DismissalMethod.SWIPE -> {
                                SwipeToDismissBar(onSwiped = { onDismissComplete(false) })
                            }
                            DismissalMethod.HOLD_3S -> {
                                HoldThreeSecondsButton(onHeld = { onDismissComplete(false) })
                            }
                            DismissalMethod.MATH -> {
                                MathDismissChallenge(onSolved = { onDismissComplete(false) })
                            }
                            DismissalMethod.TYPE_PHRASE -> {
                                TypePhraseDismissChallenge(onMatched = { onDismissComplete(false) })
                            }
                            DismissalMethod.MEMORY_PATTERN -> {
                                MemoryPatternDismissChallenge(onSolved = { onDismissComplete(false) })
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Bottom Action Controls (Snooze, 30s Silence, Switch/Complete/Note, Ordinary Bypass, Genuine Emergency Stop)
                        val silenceRemSec = ((session.tempSilenceUntilMillis - nowMillis) / 1000L).toInt().coerceAtLeast(0)
                        val isSilencedNow = silenceRemSec > 0
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (session.snoozeAllowed) {
                                val snoozeRemainingLabel = if (session.unlimitedSnooze) "Unlimited" else "${session.remainingSnoozes} left"
                                Button(
                                    onClick = onSnooze,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A1A1E)),
                                    border = BorderStroke(1.dp, Color(0xFF34343B)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("snooze_alarm_button")
                                ) {
                                    Icon(Icons.Rounded.Snooze, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Snooze ${session.snoozeDurationMinutes}m ($snoozeRemainingLabel)",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Row: Temporary 30s Silence + Cognitive Switch / Complete / Open Note
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onTemporarySilence30s,
                                    enabled = !isSilencedNow,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, if (isSilencedNow) Color(0xFFFF9800) else Color(0xFF2D2D33)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF121215),
                                        disabledContainerColor = Color(0xFF1C1710)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .testTag("temp_silence_30s_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.VolumeOff,
                                        contentDescription = null,
                                        tint = if (isSilencedNow) Color(0xFFFFB74D) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isSilencedNow) "Silenced ${silenceRemSec}s" else "Silence 30s",
                                        color = if (isSilencedNow) Color(0xFFFFB74D) else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (session.dismissalMethod == DismissalMethod.PHYSICAL_CHALLENGE) {
                                    OutlinedButton(
                                        onClick = { showCognitiveSwitchDialog = true },
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, Color(0xFF2D2D33)),
                                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF121215)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 50.dp)
                                            .testTag("switch_cognitive_button")
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color(0xFF7CB7FF), modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Switch Puzzle", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                } else if (!session.strictMode) {
                                    OutlinedButton(
                                        onClick = { onDismissComplete(true) },
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, Color(0xFF2D2D33)),
                                        modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Complete", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }

                            if (session.noteId != null) {
                                OutlinedButton(
                                    onClick = onOpenNote,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, Color(0xFF2D2D33)),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Note, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open Associated Note", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            // Separated Actions: Ordinary Challenge Bypass vs Genuine Emergency Stop
                            if (session.dismissalMethod != DismissalMethod.TAP) {
                                OutlinedButton(
                                    onClick = { showOrdinaryBypassDialog = true },
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, Color(0xFF3A2E20)),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF15120D)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ordinary_bypass_button")
                                ) {
                                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = Color(0xFFFFB74D), modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Bypass Challenge (15s Hold + Puzzle)", color = Color(0xFFFFD180), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            OutlinedButton(
                                onClick = { showEmergencyDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color(0xFF3E1C1E)),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF130B0C)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("emergency_dismiss_button")
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WakeAccentRed, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Genuine Emergency Stop", color = Color(0xFFFF8A80), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCognitiveSwitchDialog) {
        SwitchToCognitiveDialog(
            currentChallengeTitle = session.currentStep?.challengeType?.title ?: "Physical Activity",
            onSelectMethod = { method, reason ->
                showCognitiveSwitchDialog = false
                onSwitchToCognitive(method, reason)
            },
            onDismiss = { showCognitiveSwitchDialog = false }
        )
    }

    if (showOrdinaryBypassDialog) {
        OrdinaryBypassDialog(
            onCompleteBypass = { verifyIn3Min ->
                showOrdinaryBypassDialog = false
                onOrdinaryBypass(verifyIn3Min)
            },
            onDismiss = { showOrdinaryBypassDialog = false }
        )
    }

    if (showEmergencyDialog) {
        AnimatedNothingDialog(
            onDismissRequest = { showEmergencyDialog = false },
            containerColor = WakeSurfaceElevatedDark
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = WakeAccentRed)
                    Text("Genuine Emergency Stop", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Text(
                    "Use this for urgent safety needs, injury, or hardware issues. It stops immediately with no waiting period or challenge, does not auto-restart, and is not counted as a completed wake-up.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD0D0D6)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showEmergencyDialog = false }) {
                        Text("Back", color = Color.White)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            showEmergencyDialog = false
                            onEmergencyDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WakeAccentRed),
                        modifier = Modifier.testTag("confirm_emergency_stop_button")
                    ) { Text("Stop Immediately", color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun PhysicalChallengeRingingPanel(
    session: ActiveAlarmUiSession,
    telemetry: MotionTelemetryState,
    sensorAvailability: SensorAvailability,
    reducedMotion: Boolean,
    onSwitchChallenge: (ChallengeType) -> Unit,
    onRequestCognitiveSwitch: () -> Unit
) {
    val currentStep = session.currentStep
    val isSupported = currentStep == null || sensorAvailability.isChallengeSupported(currentStep.challengeType)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (currentStep != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = challengeIconFor(currentStep.challengeType),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${currentStep.challengeType.title} to dismiss",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }
        }

        if (!isSupported && currentStep != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1F1112),
                border = BorderStroke(1.dp, WakeAccentRed),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${currentStep.challengeType.title} Unsupported on Device",
                        style = MaterialTheme.typography.titleMedium,
                        color = WakeAccentRed
                    )
                    Text(
                        text = sensorAvailability.missingReasonFor(currentStep.challengeType)
                            ?: "Required hardware sensor unavailable. Switch to another physical or cognitive challenge below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE0E0E6)
                    )
                    val alts = sensorAvailability.alternativeChallengesFor(currentStep.challengeType).take(3)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        alts.forEach { alt ->
                            Button(
                                onClick = { onSwitchChallenge(alt) },
                                colors = ButtonDefaults.buttonColors(containerColor = WakeAccentRed),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(alt.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onRequestCognitiveSwitch,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF4C8DFF)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = Color(0xFF7CB7FF), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Switch to Accessible Cognitive Puzzle", color = Color.White)
                    }
                }
            }
            return@Column
        }

        SegmentedCircularProgress(
            progress = telemetry.progressFraction,
            activeColor = WakeAccentRed,
            inactiveColor = Color(0xFF28282E),
            reducedMotion = reducedMotion,
            modifier = Modifier.size(216.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${telemetry.progressCount}", fontSize = 54.sp, fontWeight = FontWeight.Light, color = Color.White)
                Text(
                    "/ ${telemetry.targetCount} ${currentStep?.challengeType?.unitLabel ?: "REPS"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9A9AA2)
                )
            }
        }

        Text(
            text = telemetry.feedbackMessage,
            style = MaterialTheme.typography.titleMedium,
            color = if (telemetry.antiCheatFlagged) WakeAccentRed else Color.White,
            textAlign = TextAlign.Center
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF121215),
            border = BorderStroke(1.dp, Color(0xFF26262C)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MotionWaveVisualizer(
                    samples = telemetry.recentWaveSamples,
                    activeColor = WakeAccentRed,
                    trackColor = Color(0xFF2B2B32),
                    modifier = Modifier.fillMaxWidth().height(28.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Activity: ${telemetry.detectedActivity.label}", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Text("Confidence: ${telemetry.confidencePercent}%", color = WakeAccentRed, style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Phase: ${telemetry.currentPhase}", color = Color(0xFFA6A6B0), style = MaterialTheme.typography.labelMedium)
                    if (telemetry.rejectedReps > 0) {
                        Text("Rejected: ${telemetry.rejectedReps}", color = WakeAccentRed, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeToDismissBar(onSwiped: () -> Unit) {
    val motion = LocalMotionSpec.current
    val scope = rememberCoroutineScope()
    var widthPx by remember { mutableIntStateOf(1) }
    val dragX = remember { Animatable(0f) }
    val thumbPx = with(LocalDensity.current) { 56.dp.toPx() }
    val maxDrag = (widthPx - thumbPx - 16f).coerceAtLeast(1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(Color(0xFF18181C))
            .onSizeChanged { widthPx = it.width }
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = "SWIPE TO DISMISS",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF9E9EA6).copy(alpha = (1f - (dragX.value / maxDrag) * 0.7f).coerceIn(0.25f, 1f)),
            modifier = Modifier.align(Alignment.Center)
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(dragX.value.roundToInt(), 0) }
                .size(56.dp)
                .clip(CircleShape)
                .background(WakeAccentRed)
                .pointerInput(maxDrag) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragX.value > maxDrag * 0.8f) {
                                onSwiped()
                            } else {
                                scope.launch { dragX.animateTo(0f, motion.snappySpring()) }
                            }
                        },
                        onDragCancel = {
                            scope.launch { dragX.animateTo(0f, motion.snappySpring()) }
                        }
                    ) { _, delta ->
                        scope.launch { dragX.snapTo((dragX.value + delta).coerceIn(0f, maxDrag)) }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Swipe to dismiss", tint = Color.White)
        }
    }
}

@Composable
private fun HoldThreeSecondsButton(onHeld: () -> Unit) {
    var holding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(holding) {
        if (holding) {
            val start = System.currentTimeMillis()
            while (holding && progress < 1f) {
                delay(40L)
                progress = ((System.currentTimeMillis() - start) / 3000f).coerceIn(0f, 1f)
            }
            if (progress >= 1f) onHeld()
        } else {
            progress = 0f
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(WakeAccentRed.copy(alpha = 0.25f + 0.75f * progress))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            holding = true
                            tryAwaitRelease()
                            holding = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (holding) "KEEP HOLDING (${(progress * 3).toInt() + 1}s)..." else "HOLD 3 SECONDS TO DISMISS",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = WakeAccentRed,
            trackColor = Color(0xFF242428),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun MathDismissChallenge(onSolved: () -> Unit) {
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val a = remember { Random.nextInt(12, 48) }
    val b = remember { Random.nextInt(7, 29) }
    val answer = a + b
    var input by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val shakeOffset = remember { Animatable(0f) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF141418),
        border = BorderStroke(1.dp, if (wrong) WakeAccentRed else Color(0xFF2B2B32)),
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("SOLVE TO DISMISS", style = MaterialTheme.typography.labelMedium, color = WakeAccentRed)
            Text("$a + $b = ?", fontSize = 32.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter(Char::isDigit); wrong = false },
                label = { Text("Answer") },
                isError = wrong,
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (input.toIntOrNull() == answer) {
                        onSolved()
                    } else {
                        wrong = true
                        if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (motion.isAnimated && !motion.reducedMotion) {
                            scope.launch {
                                listOf(-16f, 16f, -10f, 10f, 0f).forEach { shakeOffset.animateTo(it, tween(45)) }
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WakeAccentRed),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) { Text("Verify & Dismiss", color = Color.White) }
        }
    }
}

@Composable
private fun TypePhraseDismissChallenge(onMatched: () -> Unit) {
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val targetPhrase = remember { listOf("WAKE UP NOW", "START THE DAY", "FOCUS AND MOVE").random() }
    var input by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val shakeOffset = remember { Animatable(0f) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF141418),
        border = BorderStroke(1.dp, if (wrong) WakeAccentRed else Color(0xFF2B2B32)),
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("TYPE PHRASE TO DISMISS", style = MaterialTheme.typography.labelMedium, color = WakeAccentRed)
            Text(targetPhrase, style = MaterialTheme.typography.titleLarge, color = Color.White)
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.uppercase(); wrong = false },
                label = { Text("Enter exact phrase") },
                isError = wrong,
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (input.trim() == targetPhrase) {
                        onMatched()
                    } else {
                        wrong = true
                        if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (motion.isAnimated && !motion.reducedMotion) {
                            scope.launch {
                                listOf(-16f, 16f, -10f, 10f, 0f).forEach { shakeOffset.animateTo(it, tween(45)) }
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WakeAccentRed),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) { Text("Verify & Dismiss", color = Color.White) }
        }
    }
}

@Composable
private fun MemoryPatternDismissChallenge(onSolved: () -> Unit) {
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sequence = remember { (0..8).shuffled().take(4) }
    var showStep by remember { mutableIntStateOf(0) }
    var showing by remember { mutableStateOf(true) }
    val picked = remember { mutableStateListOf<Int>() }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(showing) {
        if (showing) {
            for (i in sequence.indices) {
                showStep = sequence[i]
                delay(550L)
            }
            showStep = -1
            showing = false
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF141418),
        border = BorderStroke(1.dp, Color(0xFF2B2B32)),
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (showing) "MEMORIZE DOT PATTERN..." else "REPEAT 4-DOT PATTERN (${picked.size}/4)",
                style = MaterialTheme.typography.labelMedium,
                color = WakeAccentRed
            )
            for (r in 0..2) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (c in 0..2) {
                        val idx = r * 3 + c
                        val lit = (showing && showStep == idx) || (!showing && idx in picked)
                        val dotScale by animateFloatAsState(
                            targetValue = if (lit && motion.isAnimated) 1.12f else 1f,
                            animationSpec = motion.snappySpring(),
                            label = "mem_dot_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .scale(dotScale)
                                .clip(CircleShape)
                                .background(if (lit) WakeAccentRed else Color(0xFF24242A))
                                .clickable(enabled = !showing) {
                                    if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val expected = sequence[picked.size]
                                    if (idx == expected) {
                                        picked.add(idx)
                                        if (picked.size == sequence.size) onSolved()
                                    } else {
                                        picked.clear()
                                        showing = true
                                        if (motion.isAnimated && !motion.reducedMotion) {
                                            scope.launch {
                                                listOf(-14f, 14f, -8f, 8f, 0f).forEach { shakeOffset.animateTo(it, tween(45)) }
                                            }
                                        }
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MorningSummaryView(
    session: ActiveAlarmUiSession,
    onFinish: () -> Unit
) {
    val motion = LocalMotionSpec.current
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val checkScale by animateFloatAsState(
        targetValue = if (appeared) 1f else if (motion.isAnimated) 0.5f else 1f,
        animationSpec = motion.snappySpring(),
        label = "summary_check_scale"
    )
    val elapsedSec = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L).toInt().coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = "Challenge Completed",
            tint = LocalWakePalette.current.successGreen,
            modifier = Modifier.size(72.dp).scale(checkScale)
        )
        Text("WAKE-UP VERIFIED", style = MaterialTheme.typography.labelMedium, color = LocalWakePalette.current.successGreen)
        Text("You're up and moving!", style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WakeSurfaceElevatedDark,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Morning Summary", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("Alarm: ${session.alarmLabel}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB5B5BE))
                Text("Dismissal time: ${elapsedSec}s", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB5B5BE))
                Text(
                    "Challenges completed: ${session.steps.joinToString { "${it.challengeType.title} (${it.targetCount})" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB5B5BE)
                )
            }
        }
        Button(
            onClick = onFinish,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WakeAccentRed),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)
        ) {
            Text("Done", color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun WakeVerificationPromptCard(
    session: ActiveAlarmUiSession,
    onConfirmAwake: () -> Unit
) {
    val totalSec = session.verificationResponseSeconds.coerceAtLeast(15)
    var remainingSec by remember(session.verificationPromptStartedAtMillis, totalSec) {
        val elapsed = if (session.verificationPromptStartedAtMillis > 0L) {
            ((System.currentTimeMillis() - session.verificationPromptStartedAtMillis) / 1000L).toInt().coerceAtLeast(0)
        } else 0
        mutableIntStateOf((totalSec - elapsed).coerceAtLeast(0))
    }

    LaunchedEffect(session.verificationPromptStartedAtMillis, totalSec) {
        while (remainingSec > 0) {
            delay(1000L)
            val elapsed = if (session.verificationPromptStartedAtMillis > 0L) {
                ((System.currentTimeMillis() - session.verificationPromptStartedAtMillis) / 1000L).toInt().coerceAtLeast(0)
            } else 0
            remainingSec = (totalSec - elapsed).coerceAtLeast(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Alarm,
            contentDescription = null,
            tint = WakeAccentRed,
            modifier = Modifier.size(64.dp)
        )
        Text(
            text = "WAKE-UP VERIFICATION · ATTEMPT ${session.verifyAttempt}",
            style = MaterialTheme.typography.labelMedium,
            color = WakeAccentRed
        )
        Text(
            text = "Are you still awake?",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${session.alarmLabel} · Tap confirm within ${remainingSec}s or the follow-up challenge alarm will ring.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color(0xFFC8C8D0),
            textAlign = TextAlign.Center
        )
        LinearProgressIndicator(
            progress = { (remainingSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f) },
            color = WakeAccentRed,
            trackColor = Color(0xFF24242A),
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        Button(
            onClick = onConfirmAwake,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WakeAccentRed),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag("confirm_still_awake_button")
        ) {
            Text("I Am Awake", color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SwitchToCognitiveDialog(
    currentChallengeTitle: String,
    onSelectMethod: (DismissalMethod, String) -> Unit,
    onDismiss: () -> Unit
) {
    val reasons = listOf(
        "Injured / physically unable",
        "Sensor detection issue",
        "Accessible mode needed"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    val cognitiveOptions = listOf(
        DismissalMethod.MATH to "Solve an arithmetic equation",
        DismissalMethod.TYPE_PHRASE to "Type the exact wake-up phrase",
        DismissalMethod.MEMORY_PATTERN to "Repeat the 4-dot visual memory pattern"
    )

    AnimatedNothingDialog(
        onDismissRequest = onDismiss,
        containerColor = WakeSurfaceElevatedDark
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Switch from $currentChallengeTitle",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Text(
                text = "Choose an accessible cognitive challenge instead. This is logged separately as a challenge switch in History & Stats.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFC8C8D0)
            )

            Text("Reason", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9E9EA6))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                reasons.forEach { reason ->
                    val selected = reason == selectedReason
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF232B3A) else Color(0xFF141418),
                        border = BorderStroke(1.dp, if (selected) Color(0xFF4C8DFF) else Color(0xFF28282E)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason }
                    ) {
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Text("Select Cognitive Challenge", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9E9EA6))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cognitiveOptions.forEach { (method, subtitle) ->
                    Button(
                        onClick = { onSelectMethod(method, selectedReason) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1E24)),
                        border = BorderStroke(1.dp, Color(0xFF34343D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("switch_cognitive_${method.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(method.label, color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Text(subtitle, color = Color(0xFFA6A6B0), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("Keep Activity", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun OrdinaryBypassDialog(
    onCompleteBypass: (scheduleWakeCheck3Min: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var holding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var holdUnlocked by remember { mutableStateOf(false) }
    var releasedEarly by remember { mutableStateOf(false) }

    val a = remember { Random.nextInt(14, 38) }
    val b = remember { Random.nextInt(12, 34) }
    val c = remember { Random.nextInt(11, 29) }
    val expected = a + b + c
    var input by remember { mutableStateOf("") }
    var wrongAnswer by remember { mutableStateOf(false) }
    var scheduleWakeCheck3Min by remember { mutableStateOf(true) }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(holding, holdUnlocked) {
        if (holding && !holdUnlocked) {
            releasedEarly = false
            val start = System.currentTimeMillis()
            var lastMilestoneSec = 0
            while (holding && !holdUnlocked) {
                delay(40L)
                val elapsedMs = System.currentTimeMillis() - start
                val frac = (elapsedMs / 15_000f).coerceIn(0f, 1f)
                progress = frac
                val elapsedSec = (elapsedMs / 1000L).toInt()
                if (elapsedSec > lastMilestoneSec && elapsedSec % 3 == 0 && motion.allowHaptics) {
                    lastMilestoneSec = elapsedSec
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                if (frac >= 1f) {
                    holdUnlocked = true
                    holding = false
                    if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
            if (!holdUnlocked) {
                progress = 0f
                releasedEarly = true
            }
        }
    }

    AnimatedNothingDialog(
        onDismissRequest = onDismiss,
        containerColor = WakeSurfaceElevatedDark
    ) {
        Column(
            modifier = Modifier
                .padding(22.dp)
                .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Ordinary Challenge Bypass",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )

            if (!holdUnlocked) {
                Text(
                    text = "Step 1 of 2: Press and hold continuously for 15 seconds to unlock the bypass verification puzzle. Releasing resets progress.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD0D0D6)
                )

                val remainSec = ((1f - progress) * 15f).roundToInt().coerceIn(0, 15)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Color(0xFFFF9800).copy(alpha = 0.22f + 0.65f * progress)
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    holding = true
                                    tryAwaitRelease()
                                    if (!holdUnlocked) {
                                        holding = false
                                        progress = 0f
                                        releasedEarly = true
                                    }
                                }
                            )
                        }
                        .testTag("ordinary_bypass_hold_target"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (holding) "KEEP HOLDING · ${remainSec}s LEFT" else "HOLD 15 SECONDS CONTINUOUSLY",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    color = Color(0xFFFF9800),
                    trackColor = Color(0xFF28282E),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )

                if (releasedEarly) {
                    Text(
                        text = "Released early — hold progress reset to 0s.",
                        style = MaterialTheme.typography.labelMedium,
                        color = WakeAccentRed
                    )
                }
            } else {
                Text(
                    text = "Step 2 of 2: Solve this calculation to confirm deliberate bypass.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD0D0D6)
                )
                Text(
                    text = "$a + $b + $c = ?",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit); wrongAnswer = false },
                    label = { Text("Enter total") },
                    isError = wrongAnswer,
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ordinary_bypass_math_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF141418),
                    border = BorderStroke(1.dp, Color(0xFF28282E)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wake-up check in 3 min",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Post an 'Are you still awake?' verification alarm after 3 minutes",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9E9EA6)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = scheduleWakeCheck3Min,
                            onCheckedChange = { scheduleWakeCheck3Min = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = WakeAccentRed
                            )
                        )
                    }
                }

                Button(
                    onClick = {
                        if (input.toIntOrNull() == expected) {
                            onCompleteBypass(scheduleWakeCheck3Min)
                        } else {
                            wrongAnswer = true
                            if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (motion.isAnimated && !motion.reducedMotion) {
                                scope.launch {
                                    listOf(-16f, 16f, -10f, 10f, 0f).forEach {
                                        shakeOffset.animateTo(it, tween(45))
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9800)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("ordinary_bypass_confirm_button")
                ) {
                    Text("Confirm Bypass", color = Color.Black, fontWeight = FontWeight.SemiBold)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Color.White)
                }
            }
        }
    }
}

