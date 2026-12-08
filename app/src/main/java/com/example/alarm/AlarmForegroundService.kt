package com.example.alarm

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.WakeMotionApp
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryEntity
import com.example.domain.model.AlarmCategory
import com.example.domain.model.AlarmOutcome
import com.example.domain.model.BuiltInRingtone
import com.example.domain.model.ChallengeStep
import com.example.domain.model.ChallengeType
import com.example.domain.model.DifficultyLevel
import com.example.domain.model.DismissalMethod
import com.example.domain.model.PhonePlacement
import com.example.domain.model.ReminderPriority
import com.example.widgets.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ActiveAlarmUiSession(
    val isActive: Boolean = false,
    val alarmId: Long = -1L,
    val alarmLabel: String = "Morning Alarm",
    val alarmDescription: String = "",
    val noteId: Long? = null,
    val noteTitleDisplay: String? = null,
    val isNotePrivate: Boolean = false,
    val category: AlarmCategory = AlarmCategory.WAKEUP,
    val priority: ReminderPriority = ReminderPriority.HIGH,
    val dismissalMethod: DismissalMethod = DismissalMethod.TAP,
    val isTestAlarm: Boolean = false,
    val isVerificationPrompt: Boolean = false,
    val isVerificationFollowUp: Boolean = false,
    val verifyAttempt: Int = 1,
    val verificationResponseSeconds: Int = 45,
    val verificationPromptStartedAtMillis: Long = 0L,
    val strictMode: Boolean = false,
    val snoozeAllowed: Boolean = true,
    val snoozeDurationMinutes: Int = 5,
    val remainingSnoozes: Int = 3,
    val unlimitedSnooze: Boolean = false,
    val scheduledAtMillis: Long = System.currentTimeMillis(),
    val startedAtMillis: Long = System.currentTimeMillis(),
    val deliveryDelaySeconds: Int = 0,
    val steps: List<ChallengeStep> = emptyList(),
    val currentStepIndex: Int = 0,
    val isCompletedSummary: Boolean = false,
    val fallbackRingtoneNotice: String? = null,
    val tempSilenceUntilMillis: Long = 0L,
    val switchedFromChallenge: ChallengeType? = null,
    val switchReason: String? = null,
    val accumulatedSteps: Int = 0,
    val accumulatedRunSeconds: Int = 0,
    val accumulatedJumps: Int = 0,
    val accumulatedShakes: Int = 0,
    val accumulatedSquats: Int = 0,
    val accumulatedStairs: Int = 0
) {
    val currentStep: ChallengeStep?
        get() = steps.getOrNull(currentStepIndex)
}

object ActiveAlarmSessionHolder {
    private val _session = MutableStateFlow(ActiveAlarmUiSession())
    val session: StateFlow<ActiveAlarmUiSession> = _session.asStateFlow()

    fun update(transform: (ActiveAlarmUiSession) -> ActiveAlarmUiSession) {
        _session.value = transform(_session.value)
    }

    fun reset() {
        _session.value = ActiveAlarmUiSession()
    }
}

class AlarmForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audioEngine: AlarmAudioEngine
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null
    private var activeJob: Job? = null
    private var verificationTimeoutJob: Job? = null
    private var tempSilenceJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        audioEngine = AlarmAudioEngine(this)
        ensureNotificationChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                stopAlarmAndService()
                return START_NOT_STICKY
            }
            ACTION_CONFIRM_AWAKE -> {
                verificationTimeoutJob?.cancel()
                verificationTimeoutJob = null
                stopAlarmAndService()
                return START_NOT_STICKY
            }
            ACTION_SILENCE_FOR_SUMMARY -> {
                tempSilenceJob?.cancel()
                tempSilenceJob = null
                ActiveAlarmSessionHolder.update { it.copy(tempSilenceUntilMillis = 0L) }
                audioEngine.silenceAudioOnly()
                audioEngine.stopVibrationOnly()
                return START_NOT_STICKY
            }
            ACTION_SILENCE_AUDIO_ONLY -> {
                tempSilenceJob?.cancel()
                tempSilenceJob = null
                audioEngine.silenceAudioOnly()
                return START_STICKY
            }
            ACTION_TEMP_SILENCE_30S -> {
                val cur = ActiveAlarmSessionHolder.session.value
                if (!cur.isActive || cur.isCompletedSummary) return START_NOT_STICKY
                tempSilenceJob?.cancel()
                val resumeAt = System.currentTimeMillis() + 30_000L
                audioEngine.pauseForTemporarySilence()
                ActiveAlarmSessionHolder.update { it.copy(tempSilenceUntilMillis = resumeAt) }
                tempSilenceJob = serviceScope.launch {
                    kotlinx.coroutines.delay(30_000L)
                    val latest = ActiveAlarmSessionHolder.session.value
                    if (latest.isActive && !latest.isCompletedSummary) {
                        ActiveAlarmSessionHolder.update { it.copy(tempSilenceUntilMillis = 0L) }
                        audioEngine.resumeFromTemporarySilence()
                    }
                }
                return START_STICKY
            }
            ACTION_DUCK_AUDIO -> {
                val duck = intent.getBooleanExtra(EXTRA_DUCK, false)
                audioEngine.duckForCall(duck)
                return START_STICKY
            }
            ACTION_START_WAKE_CHECK -> {
                val alarmId = intent.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, -1L)
                val scheduledAt = intent.getLongExtra(AlarmReceiver.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
                val verifyAttempt = intent.getIntExtra(AlarmReceiver.EXTRA_VERIFY_ATTEMPT, 1)

                val initialNotif = buildWakeVerificationNotification(
                    alarmId = alarmId,
                    title = "Wake-Up Verification",
                    body = "Tap I Am Awake to confirm you're up"
                )
                startForeground(NOTIFICATION_ID, initialNotif)
                acquireWakeLock()

                activeJob?.cancel()
                verificationTimeoutJob?.cancel()
                activeJob = serviceScope.launch {
                    val app = applicationContext as WakeMotionApp
                    val prefs = app.repository.getPreferencesSnapshot()
                    val alarm = if (alarmId > 0L) app.repository.getAlarmById(alarmId) else null
                    val responseSec = prefs.verificationResponseSeconds.coerceIn(15, 180)
                    val now = System.currentTimeMillis()
                    val effectiveLabel = alarm?.label ?: "Wake-Up Check"

                    audioEngine.playGentleVerificationCue(prefs.hapticIntensity)

                    val verifySteps = if (alarm != null) {
                        resolveChallengeSteps(alarm, app, isTest = false, isVerify = true, prefs.approvedRandomChallengesMask)
                    } else {
                        listOf(ChallengeStep(ChallengeType.SHAKE, 15, DifficultyLevel.EASY, PhonePlacement.HAND_HELD))
                    }

                    ActiveAlarmSessionHolder.update {
                        ActiveAlarmUiSession(
                            isActive = true,
                            alarmId = alarmId,
                            alarmLabel = effectiveLabel,
                            category = alarm?.category ?: AlarmCategory.WAKEUP,
                            priority = alarm?.priority ?: ReminderPriority.HIGH,
                            dismissalMethod = DismissalMethod.PHYSICAL_CHALLENGE,
                            isTestAlarm = false,
                            isVerificationPrompt = true,
                            isVerificationFollowUp = false,
                            verifyAttempt = verifyAttempt,
                            verificationResponseSeconds = responseSec,
                            verificationPromptStartedAtMillis = now,
                            strictMode = alarm?.strictMode ?: true,
                            snoozeAllowed = false,
                            scheduledAtMillis = scheduledAt,
                            startedAtMillis = now,
                            steps = verifySteps,
                            currentStepIndex = 0
                        )
                    }

                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(
                        NOTIFICATION_ID,
                        buildWakeVerificationNotification(
                            alarmId = alarmId,
                            title = "Are you still awake? · $effectiveLabel",
                            body = "Tap 'I Am Awake' within ${responseSec}s to prevent a follow-up alarm."
                        )
                    )

                    launchRingingActivityIfNeeded(force = true)

                    verificationTimeoutJob = serviceScope.launch {
                        kotlinx.coroutines.delay(responseSec * 1000L)
                        // User did not confirm within window -> start loud follow-up verification challenge
                        startRingingSession(
                            alarmId = alarmId,
                            snoozeCount = 0,
                            scheduledAt = System.currentTimeMillis(),
                            isTest = false,
                            isVerify = true,
                            verifyAttempt = verifyAttempt,
                            testConfigJson = null
                        )
                    }
                }
            }
            ACTION_START_ALARM, null -> {
                val alarmId = intent?.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, -1L) ?: -1L
                val snoozeCount = intent?.getIntExtra(AlarmReceiver.EXTRA_SNOOZE_COUNT, 0) ?: 0
                val scheduledAt = intent?.getLongExtra(AlarmReceiver.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
                    ?: System.currentTimeMillis()
                val isTest = intent?.getBooleanExtra(AlarmReceiver.EXTRA_IS_TEST, false) ?: false
                val isVerify = intent?.getBooleanExtra(AlarmReceiver.EXTRA_IS_VERIFICATION, false) ?: false
                val verifyAttempt = intent?.getIntExtra(AlarmReceiver.EXTRA_VERIFY_ATTEMPT, 1) ?: 1
                val testConfigJson = intent?.getStringExtra(EXTRA_TEST_ALARM_JSON)

                val initialNotif = buildAlarmNotification(
                    alarmId = alarmId,
                    scheduledAt = scheduledAt,
                    title = "WakeMotion Alarm",
                    body = "Open alarm screen to dismiss",
                    isPrivate = false,
                    hasNote = false,
                    allowNotifDismiss = false,
                    allowNotifSnooze = false
                )
                startForeground(NOTIFICATION_ID, initialNotif)
                acquireWakeLock()

                activeJob?.cancel()
                verificationTimeoutJob?.cancel()
                tempSilenceJob?.cancel()
                tempSilenceJob = null
                activeJob = serviceScope.launch {
                    startRingingSession(
                        alarmId = alarmId,
                        snoozeCount = snoozeCount,
                        scheduledAt = scheduledAt,
                        isTest = isTest,
                        isVerify = isVerify,
                        verifyAttempt = verifyAttempt,
                        testConfigJson = testConfigJson
                    )
                }
            }
        }
        return START_STICKY
    }

    private suspend fun startRingingSession(
        alarmId: Long,
        snoozeCount: Int,
        scheduledAt: Long,
        isTest: Boolean,
        isVerify: Boolean,
        verifyAttempt: Int,
        testConfigJson: String?
    ) {
        val app = applicationContext as WakeMotionApp
        val prefs = app.repository.getPreferencesSnapshot()
        val loadedAlarm = if (alarmId > 0L) app.repository.getAlarmById(alarmId) else null
        val testConfigAlarm = testConfigJson?.let { raw ->
            runCatching {
                kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                    .decodeFromString<AlarmEntity>(raw)
                    .copy(id = -1L)
            }.getOrNull()
        }

        val alarm = testConfigAlarm ?: loadedAlarm ?: AlarmEntity(
            id = -1L,
            label = if (isTest) "Test Alarm" else if (isVerify) "Wake-Up Verification" else "Morning Alarm",
            dismissalMethod = if (isTest || isVerify) DismissalMethod.PHYSICAL_CHALLENGE else DismissalMethod.TAP,
            challengeType = ChallengeType.SHAKE,
            difficulty = DifficultyLevel.EASY,
            customTarget = if (isTest) 10 else 20,
            builtInRingtoneId = prefs.defaultBuiltInRingtoneId,
            volumePercent = prefs.defaultVolumePercent,
            vibrationPattern = prefs.defaultVibrationPattern,
            gradualVolume = prefs.defaultGradualVolume
        )

        val note = alarm.noteId?.let { app.repository.getNoteById(it) }
        val isNotePrivate = note?.isLocked == true && (alarm.hidePrivateContentOnLockScreen || prefs.hideLockedNotesOnLockScreen)
        val noteDisplay = when {
            note == null -> null
            isNotePrivate -> "Private Note (Locked)"
            else -> note.title
        }

        val effectiveDismissalMethod = when {
            isVerify -> DismissalMethod.PHYSICAL_CHALLENGE
            isTest && loadedAlarm == null && testConfigAlarm == null -> DismissalMethod.PHYSICAL_CHALLENGE
            else -> alarm.dismissalMethod
        }
        val resolvedSteps = resolveChallengeSteps(alarm, app, isTest, isVerify, prefs.approvedRandomChallengesMask)
        val remainingSnoozes = if (alarm.unlimitedSnooze) 99 else (alarm.maxSnoozeCount - snoozeCount).coerceAtLeast(0)
        val canSnooze = !alarm.snoozeDisabled && !isVerify && (alarm.unlimitedSnooze || remainingSnoozes > 0)
        val now = System.currentTimeMillis()
        val delaySec = ((now - scheduledAt).coerceAtLeast(0L) / 1000L).toInt()

        val customRingtone = alarm.customRingtoneId?.let { app.repository.getCustomRingtoneById(it) }
        val playbackResult = audioEngine.start(
            sourceType = alarm.ringtoneSourceType,
            builtInRingtoneId = alarm.builtInRingtoneId.ifBlank { BuiltInRingtone.DIGITAL_PULSE.id },
            customRingtone = customRingtone,
            soundOutputMode = alarm.soundOutputMode,
            volumePercent = alarm.volumePercent,
            gradualVolume = alarm.gradualVolume,
            fadeInSeconds = alarm.fadeInSeconds,
            loopPlayback = alarm.loopPlayback,
            maxRingingSeconds = alarm.maxRingingSeconds,
            vibrationPattern = alarm.vibrationPattern,
            customPulseMs = alarm.customVibePulseMs,
            customPauseMs = alarm.customVibePauseMs,
            vibrationIntensity = alarm.vibrationIntensity,
            enableFlashAlert = prefs.cameraFlashAlertEnabled,
            onAutoTimeout = { handleAlarmAutoTimeout() }
        )

        if (playbackResult.usedFallbackRingtone) {
            app.repository.recordScheduleFailure(playbackResult.fallbackReason)
        }

        ActiveAlarmSessionHolder.update {
            ActiveAlarmUiSession(
                isActive = true,
                alarmId = alarm.id,
                alarmLabel = if (isVerify) "${alarm.label} · Verify Awake" else alarm.label,
                alarmDescription = if (isNotePrivate) "" else alarm.description,
                noteId = alarm.noteId,
                noteTitleDisplay = noteDisplay,
                isNotePrivate = isNotePrivate,
                category = alarm.category,
                priority = alarm.priority,
                dismissalMethod = effectiveDismissalMethod,
                isTestAlarm = isTest,
                isVerificationPrompt = false,
                isVerificationFollowUp = isVerify,
                verifyAttempt = verifyAttempt,
                strictMode = alarm.strictMode || isVerify,
                snoozeAllowed = canSnooze,
                snoozeDurationMinutes = alarm.snoozeDurationMinutes,
                remainingSnoozes = remainingSnoozes,
                unlimitedSnooze = alarm.unlimitedSnooze,
                scheduledAtMillis = scheduledAt,
                startedAtMillis = now,
                deliveryDelaySeconds = delaySec,
                steps = resolvedSteps,
                currentStepIndex = 0,
                isCompletedSummary = false,
                fallbackRingtoneNotice = playbackResult.fallbackReason.ifBlank { null }
            )
        }

        // Re-schedule next occurrence if repeating, or disable one-shot
        if (!isTest && !isVerify && alarm.id > 0L) {
            val updatedOcc = alarm.occurrencesCompleted + 1
            if (alarm.isRepeating()) {
                val nextAlarmObj = alarm.copy(occurrencesCompleted = updatedOcc, triggerEpochMillisOverride = null)
                app.repository.saveAlarm(nextAlarmObj)
                app.alarmScheduler.scheduleAlarm(nextAlarmObj)
            } else if (snoozeCount == 0) {
                app.repository.setAlarmEnabled(alarm.id, false)
            }
            WidgetUpdater.refreshAll(this@AlarmForegroundService)
        }

        val allowNotifDismiss = effectiveDismissalMethod == DismissalMethod.TAP && !alarm.strictMode && !isVerify
        val notifBody = when {
            isNotePrivate -> "Private alarm · Tap to open"
            !allowNotifDismiss -> "${effectiveDismissalMethod.label} required to dismiss"
            noteDisplay != null -> "$noteDisplay · ${effectiveDismissalMethod.label}"
            else -> "${alarm.category.label} · ${effectiveDismissalMethod.label}"
        }

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(
            NOTIFICATION_ID,
            buildAlarmNotification(
                alarmId = alarm.id,
                scheduledAt = scheduledAt,
                title = if (isVerify) "${alarm.label} · Verify Awake" else alarm.label,
                body = notifBody,
                isPrivate = isNotePrivate,
                hasNote = alarm.noteId != null,
                allowNotifDismiss = allowNotifDismiss,
                allowNotifSnooze = canSnooze
            )
        )

        val shouldLaunch = alarm.fullScreenPreferred || prefs.defaultFullScreenPreferred || isVerify
        launchRingingActivityIfNeeded(force = shouldLaunch)
    }

    private fun launchRingingActivityIfNeeded(force: Boolean) {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (force || !pm.isInteractive || km.isKeyguardLocked) {
            val ringIntent = Intent(this@AlarmForegroundService, AlarmRingingActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            runCatching { startActivity(ringIntent) }
        }
    }

    private fun handleAlarmAutoTimeout() {
        val snapshot = ActiveAlarmSessionHolder.session.value
        serviceScope.launch {
            val app = applicationContext as WakeMotionApp
            val prefs = app.repository.getPreferencesSnapshot()
            if (snapshot.isActive && !snapshot.isTestAlarm) {
                val elapsedSec = ((System.currentTimeMillis() - snapshot.startedAtMillis) / 1000L)
                    .toInt().coerceAtLeast(1)
                app.repository.recordHistory(
                    AlarmHistoryEntity(
                        alarmId = snapshot.alarmId,
                        alarmLabel = snapshot.alarmLabel,
                        outcome = AlarmOutcome.MISSED,
                        challengeType = snapshot.steps.firstOrNull()?.challengeType ?: ChallengeType.SHAKE,
                        scheduledTimeMillis = snapshot.scheduledAtMillis,
                        actualTriggerMillis = snapshot.startedAtMillis,
                        deliveryDelaySeconds = snapshot.deliveryDelaySeconds,
                        dismissDurationSeconds = elapsedSec,
                        isPrivateNote = snapshot.isNotePrivate
                    )
                )
                if (prefs.missedAlarmNotificationsEnabled) {
                    postMissedAlarmNotification(snapshot)
                }
                WidgetUpdater.refreshAll(this@AlarmForegroundService)
            }
            stopAlarmAndService()
        }
    }

    private fun postMissedAlarmNotification(session: ActiveAlarmUiSession) {
        ensureNotificationChannel(this)
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_WIDGET_ROUTE, MainActivity.WIDGET_ROUTE_REMINDERS)
        }
        val pi = PendingIntent.getActivity(
            this,
            (session.alarmId + 20_000).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (session.isNotePrivate) {
            "A private alarm timed out without dismissal."
        } else {
            "${session.alarmLabel} timed out without dismissal."
        }
        val notif = NotificationCompat.Builder(this, MISSED_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Missed Alarm")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setVisibility(if (session.isNotePrivate) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify((MISSED_NOTIF_OFFSET + session.alarmId.coerceAtLeast(1L)).toInt(), notif)
    }

    private fun resolveChallengeSteps(
        alarm: AlarmEntity,
        app: WakeMotionApp,
        isTest: Boolean,
        isVerify: Boolean,
        approvedMask: Int
    ): List<ChallengeStep> {
        if (isTest && alarm.id <= 0L) {
            return listOf(ChallengeStep(ChallengeType.SHAKE, 10, DifficultyLevel.EASY, PhonePlacement.HAND_HELD))
        }
        if (isVerify) {
            val followType = if (app.sensorAvailability.isChallengeSupported(alarm.verificationFollowUpChallenge)) {
                alarm.verificationFollowUpChallenge
            } else ChallengeType.SHAKE
            return listOf(ChallengeStep(followType, 15, DifficultyLevel.EASY, followType.recommendedPlacement()))
        }
        val rawSteps = alarm.challengeSequence()
        return rawSteps.map { step ->
            if (step.challengeType == ChallengeType.RANDOM) {
                val eligible = ChallengeType.selectableSingleChallenges().filterIndexed { idx, type ->
                    ((approvedMask and (1 shl idx)) != 0) && app.sensorAvailability.isChallengeSupported(type)
                }.ifEmpty { listOf(ChallengeType.SHAKE) }
                val picked = eligible.random()
                val target = if (alarm.lowImpactAlternative && (picked == ChallengeType.JUMP || picked == ChallengeType.RUN)) {
                    DifficultyLevel.EASY.defaultTargetFor(ChallengeType.WALK)
                } else {
                    step.difficulty.defaultTargetFor(picked)
                }
                val finalType = if (alarm.lowImpactAlternative && (picked == ChallengeType.JUMP || picked == ChallengeType.RUN)) {
                    ChallengeType.WALK
                } else picked
                step.copy(challengeType = finalType, targetCount = target)
            } else if (alarm.lowImpactAlternative && (step.challengeType == ChallengeType.JUMP || step.challengeType == ChallengeType.RUN)) {
                step.copy(challengeType = ChallengeType.WALK, targetCount = 30)
            } else {
                step
            }
        }
    }

    private fun buildWakeVerificationNotification(
        alarmId: Long,
        title: String,
        body: String
    ): Notification {
        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPi = PendingIntent.getActivity(
            this, 1101, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val confirmIntent = Intent(this, AlarmForegroundService::class.java).apply {
            action = ACTION_CONFIRM_AWAKE
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
        }
        val confirmPi = PendingIntent.getService(
            this, 1102, confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .addAction(0, "I Am Awake", confirmPi)
            .build()
    }

    private fun buildAlarmNotification(
        alarmId: Long,
        scheduledAt: Long,
        title: String,
        body: String,
        isPrivate: Boolean,
        hasNote: Boolean,
        allowNotifDismiss: Boolean,
        allowNotifSnooze: Boolean
    ): Notification {
        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this, 1001, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(if (isPrivate) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)

        if (allowNotifDismiss) {
            val dismissIntent = Intent(this, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_NOTIF_DISMISS
                putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmReceiver.EXTRA_SCHEDULED_AT, scheduledAt)
            }
            val dismissPi = PendingIntent.getBroadcast(
                this, 1002, dismissIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Dismiss", dismissPi)
        } else {
            builder.addAction(0, "Open Challenge", fullScreenPendingIntent)
        }

        if (allowNotifSnooze) {
            val snoozeIntent = Intent(this, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_NOTIF_SNOOZE
                putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmReceiver.EXTRA_SCHEDULED_AT, scheduledAt)
            }
            val snoozePi = PendingIntent.getBroadcast(
                this, 1003, snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Snooze", snoozePi)
        }

        if (hasNote) {
            val noteIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_WIDGET_ROUTE, MainActivity.WIDGET_ROUTE_NOTES)
            }
            val notePi = PendingIntent.getActivity(
                this, 1004, noteIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Open Note", notePi)
        }
        return builder.build()
    }

    @Suppress("DEPRECATION")
    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (wakeLock?.isHeld != true) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WakeMotion::AlarmWakeLock").apply {
                acquire(15 * 60 * 1000L)
            }
        }
        if (screenWakeLock?.isHeld != true) {
            screenWakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "WakeMotion::AlarmScreenWake"
            ).apply {
                acquire(90_000L)
            }
        }
    }

    private fun stopAlarmAndService() {
        verificationTimeoutJob?.cancel()
        verificationTimeoutJob = null
        tempSilenceJob?.cancel()
        tempSilenceJob = null
        audioEngine.stop()
        ActiveAlarmSessionHolder.reset()
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (screenWakeLock?.isHeld == true) screenWakeLock?.release() }
        wakeLock = null
        screenWakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        verificationTimeoutJob?.cancel()
        tempSilenceJob?.cancel()
        audioEngine.stop()
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (screenWakeLock?.isHeld == true) screenWakeLock?.release() }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "wakemotion_alarm_channel"
        const val REMINDER_CHANNEL_ID = "wakemotion_reminder_channel"
        const val SILENT_CHANNEL_ID = "wakemotion_silent_channel"
        const val PERSISTENT_CHANNEL_ID = "wakemotion_persistent_channel"
        const val MISSED_CHANNEL_ID = "wakemotion_missed_channel"
        const val NOTIFICATION_ID = 4041
        private const val MISSED_NOTIF_OFFSET = 25_000L

        const val ACTION_START_ALARM = "com.example.wakemotion.SERVICE_START_ALARM"
        const val ACTION_START_WAKE_CHECK = "com.example.wakemotion.SERVICE_START_WAKE_CHECK"
        const val ACTION_CONFIRM_AWAKE = "com.example.wakemotion.SERVICE_CONFIRM_AWAKE"
        const val ACTION_STOP_ALARM = "com.example.wakemotion.SERVICE_STOP_ALARM"
        const val ACTION_SILENCE_FOR_SUMMARY = "com.example.wakemotion.SERVICE_SILENCE"
        const val ACTION_SILENCE_AUDIO_ONLY = "com.example.wakemotion.SERVICE_SILENCE_AUDIO"
        const val ACTION_TEMP_SILENCE_30S = "com.example.wakemotion.SERVICE_TEMP_SILENCE_30S"
        const val ACTION_DUCK_AUDIO = "com.example.wakemotion.SERVICE_DUCK"
        const val EXTRA_DUCK = "extra_duck"
        const val EXTRA_TEST_ALARM_JSON = "extra_test_alarm_json"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID, "WakeMotion Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                            description = "High-priority full-screen alarm notifications"
                            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                            setBypassDnd(true)
                            setSound(null, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                        }
                    )
                }
                if (nm.getNotificationChannel(REMINDER_CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(REMINDER_CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                            description = "Standard and checklist reminder notifications"
                        }
                    )
                }
                if (nm.getNotificationChannel(SILENT_CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(SILENT_CHANNEL_ID, "Silent Reminders", NotificationManager.IMPORTANCE_LOW).apply {
                            description = "Quiet reminders without sound or vibration"
                            setSound(null, null)
                            enableVibration(false)
                        }
                    )
                }
                if (nm.getNotificationChannel(PERSISTENT_CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(PERSISTENT_CHANNEL_ID, "Persistent Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                            description = "Ongoing reminder notifications until completed"
                        }
                    )
                }
                if (nm.getNotificationChannel(MISSED_CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(MISSED_CHANNEL_ID, "Missed Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                            description = "Alerts when an alarm times out without dismissal"
                        }
                    )
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply { action = ACTION_STOP_ALARM }
            context.startService(intent)
        }

        fun confirmAwake(context: Context) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply { action = ACTION_CONFIRM_AWAKE }
            context.startService(intent)
        }

        fun silenceForSummary(context: Context) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply { action = ACTION_SILENCE_FOR_SUMMARY }
            context.startService(intent)
        }

        fun silenceAudioOnly(context: Context) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply { action = ACTION_SILENCE_AUDIO_ONLY }
            context.startService(intent)
        }

        fun silenceTemporarily30s(context: Context) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply { action = ACTION_TEMP_SILENCE_30S }
            context.startService(intent)
        }
    }
}
