package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.RingtonePreviewController
import com.example.data.local.AlarmEntity
import com.example.data.local.AppPreferences
import com.example.data.local.CustomRingtoneEntity
import com.example.data.local.NoteEntity
import com.example.data.repository.WakeMotionRepository
import com.example.domain.model.AlarmCategory
import com.example.domain.model.BuiltInRingtone
import com.example.domain.model.ChallengeStep
import com.example.domain.model.ChallengeType
import com.example.domain.model.DifficultyLevel
import com.example.domain.model.DismissalMethod
import com.example.domain.model.PhonePlacement
import com.example.domain.model.RecurrenceType
import com.example.domain.model.ReminderPriority
import com.example.domain.model.ReminderType
import com.example.domain.model.RingtoneSourceType
import com.example.domain.model.SoundOutputMode
import com.example.domain.model.VibrationPattern
import com.example.sensor.SensorAvailability
import com.example.ui.components.AutoScrollSelectionRow
import com.example.ui.components.NothingSelectionChip
import com.example.ui.components.challengeIconFor
import com.example.ui.theme.AnimatedNothingDialog
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.motionClickable
import com.example.ui.theme.sharedElementContainer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorScreen(
    existingAlarm: AlarmEntity?,
    preselectedNoteId: Long = -1L,
    initialReminderType: ReminderType? = null,
    notes: List<NoteEntity>,
    customRingtones: List<CustomRingtoneEntity>,
    preferences: AppPreferences,
    sensorAvailability: SensorAvailability,
    previewController: RingtonePreviewController,
    onImportAudioUri: (Uri, (CustomRingtoneEntity) -> Unit) -> Unit,
    onImportSystemSound: (String, String, (CustomRingtoneEntity) -> Unit) -> Unit,
    onSaveCustomRingtone: (CustomRingtoneEntity) -> Unit,
    onDeleteCustomRingtone: (CustomRingtoneEntity) -> Unit,
    onToggleFavoriteBuiltIn: (String) -> Unit,
    onTestAlarmConfig: (AlarmEntity) -> Unit,
    onBack: () -> Unit,
    onSave: (AlarmEntity) -> Unit,
    isActiveAlarmLock: Boolean = false
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current

    var label by remember(existingAlarm) { mutableStateOf(existingAlarm?.label ?: "Morning Alarm") }
    var description by remember(existingAlarm) { mutableStateOf(existingAlarm?.description ?: "") }
    var noteId by remember(existingAlarm, preselectedNoteId) {
        mutableStateOf(
            existingAlarm?.noteId ?: preselectedNoteId.takeIf { it > 0L }
        )
    }
    var category by remember(existingAlarm) { mutableStateOf(existingAlarm?.category ?: AlarmCategory.WAKEUP) }
    var priority by remember(existingAlarm) { mutableStateOf(existingAlarm?.priority ?: ReminderPriority.HIGH) }
    var reminderType by remember(existingAlarm, initialReminderType) {
        mutableStateOf(existingAlarm?.reminderType ?: initialReminderType ?: preferences.defaultReminderType)
    }
    var countdownMinutes by remember(existingAlarm) {
        mutableIntStateOf(((existingAlarm?.countdownSeconds ?: 300) / 60).coerceAtLeast(1))
    }

    var hour by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.hour ?: 6) }
    var minute by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.minute ?: 30) }
    var use24Hour by remember(preferences.use24HourClock) { mutableStateOf(preferences.use24HourClock) }

    var recurrenceType by remember(existingAlarm) { mutableStateOf(existingAlarm?.recurrenceType ?: RecurrenceType.ONCE) }
    var repeatMask by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.repeatDaysMask ?: 0) }
    var repeatIntervalValue by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.repeatIntervalValue ?: 1) }
    var specificEpochDay by remember(existingAlarm) { mutableStateOf(existingAlarm?.specificDateEpochDay) }
    var repeatUntilEpochDay by remember(existingAlarm) { mutableStateOf(existingAlarm?.repeatUntilEpochDay) }
    var repeatMaxOccurrences by remember(existingAlarm) { mutableStateOf(existingAlarm?.repeatMaxOccurrences) }
    var advanceReminderMinutes by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.advanceReminderMinutes ?: 0) }

    var ringtoneSourceType by remember(existingAlarm) { mutableStateOf(existingAlarm?.ringtoneSourceType ?: RingtoneSourceType.BUILT_IN) }
    var builtInRingtoneId by remember(existingAlarm) { mutableStateOf(existingAlarm?.builtInRingtoneId ?: preferences.defaultBuiltInRingtoneId) }
    var customRingtoneId by remember(existingAlarm) { mutableStateOf(existingAlarm?.customRingtoneId) }
    var soundOutputMode by remember(existingAlarm) { mutableStateOf(existingAlarm?.soundOutputMode ?: SoundOutputMode.SOUND_AND_VIBRATION) }
    var volumePercent by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.volumePercent ?: preferences.defaultVolumePercent) }
    var gradualVolume by remember(existingAlarm) { mutableStateOf(existingAlarm?.gradualVolume ?: preferences.defaultGradualVolume) }
    var fadeInSeconds by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.fadeInSeconds ?: 15) }
    var loopPlayback by remember(existingAlarm) { mutableStateOf(existingAlarm?.loopPlayback ?: true) }
    var maxRingingSeconds by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.maxRingingSeconds ?: preferences.defaultMaxRingingSeconds) }
    var bypassDnd by remember(existingAlarm) { mutableStateOf(existingAlarm?.bypassDndIfPermitted ?: false) }

    var vibrationPattern by remember(existingAlarm) { mutableStateOf(existingAlarm?.vibrationPattern ?: preferences.defaultVibrationPattern) }
    var customVibePulseMs by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.customVibePulseMs ?: 300) }
    var customVibePauseMs by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.customVibePauseMs ?: 250) }
    var vibrationIntensity by remember(existingAlarm) { mutableFloatStateOf(existingAlarm?.vibrationIntensity ?: 0.9f) }

    var snoozeDisabled by remember(existingAlarm) { mutableStateOf(existingAlarm?.snoozeDisabled ?: false) }
    var snoozeDuration by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.snoozeDurationMinutes ?: preferences.defaultSnoozeMinutes) }
    var maxSnooze by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.maxSnoozeCount ?: 3) }
    var unlimitedSnooze by remember(existingAlarm) { mutableStateOf(existingAlarm?.unlimitedSnooze ?: false) }
    var escalatingSnooze by remember(existingAlarm) { mutableStateOf(existingAlarm?.escalatingSnooze ?: false) }

    var dismissalMethod by remember(existingAlarm) { mutableStateOf(existingAlarm?.dismissalMethod ?: DismissalMethod.PHYSICAL_CHALLENGE) }
    var challengeType by remember(existingAlarm) { mutableStateOf(existingAlarm?.challengeType ?: ChallengeType.RUN) }
    var difficulty by remember(existingAlarm) { mutableStateOf(existingAlarm?.difficulty ?: DifficultyLevel.MEDIUM) }
    var customTarget by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.effectiveTarget() ?: DifficultyLevel.MEDIUM.defaultTargetFor(ChallengeType.RUN))
    }
    var placement by remember(existingAlarm) { mutableStateOf(existingAlarm?.placement ?: PhonePlacement.ANY) }
    var combinedSteps by remember(existingAlarm) {
        mutableStateOf(
            existingAlarm?.challengeSequence()?.takeIf { existingAlarm.challengeType == ChallengeType.COMBINED }
                ?: listOf(
                    ChallengeStep(ChallengeType.SHAKE, 20),
                    ChallengeStep(ChallengeType.WALK, 30),
                    ChallengeStep(ChallengeType.JUMP, 10)
                )
        )
    }
    var fullScreenPreferred by remember(existingAlarm) { mutableStateOf(existingAlarm?.fullScreenPreferred ?: preferences.defaultFullScreenPreferred) }
    var hidePrivateOnLock by remember(existingAlarm) { mutableStateOf(existingAlarm?.hidePrivateContentOnLockScreen ?: preferences.hideLockedNotesOnLockScreen) }
    var strictMode by remember(existingAlarm) { mutableStateOf(existingAlarm?.strictMode ?: preferences.defaultStrictMode) }
    var wakeVerify by remember(existingAlarm) { mutableStateOf(existingAlarm?.wakeUpVerificationEnabled ?: preferences.defaultWakeVerification) }
    var verifyDelayMin by remember(existingAlarm) { mutableIntStateOf(existingAlarm?.verificationDelayMinutes ?: preferences.verificationDelayMinutes) }
    var verifyFollowUp by remember(existingAlarm) { mutableStateOf(existingAlarm?.verificationFollowUpChallenge ?: ChallengeType.SHAKE) }
    var lowImpact by remember(existingAlarm) { mutableStateOf(existingAlarm?.lowImpactAlternative ?: preferences.lowImpactModePreferred) }

    var showTargetSheet by remember { mutableStateOf(false) }
    var showDifficultySheet by remember { mutableStateOf(false) }
    var showRingtoneDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showUntilDatePicker by remember { mutableStateOf(false) }
    var showNotePicker by remember { mutableStateOf(false) }

    fun buildAlarmEntity(): AlarmEntity {
        val countdownOverride = if (reminderType == ReminderType.COUNTDOWN) {
            System.currentTimeMillis() + countdownMinutes * 60_000L
        } else null
        val effectiveHour = if (countdownOverride != null) {
            Calendar.getInstance().apply { timeInMillis = countdownOverride }.get(Calendar.HOUR_OF_DAY)
        } else hour
        val effectiveMinute = if (countdownOverride != null) {
            Calendar.getInstance().apply { timeInMillis = countdownOverride }.get(Calendar.MINUTE)
        } else minute

        return AlarmEntity(
            id = existingAlarm?.id ?: 0L,
            label = label.ifBlank { reminderType.label },
            description = description,
            noteId = noteId,
            category = category,
            priority = priority,
            reminderType = reminderType,
            hour = effectiveHour,
            minute = effectiveMinute,
            isEnabled = true,
            isCompleted = false,
            countdownSeconds = if (reminderType == ReminderType.COUNTDOWN) countdownMinutes * 60 else 0,
            triggerEpochMillisOverride = countdownOverride,
            recurrenceType = recurrenceType,
            repeatDaysMask = if (recurrenceType == RecurrenceType.WEEKLY_DAYS || recurrenceType == RecurrenceType.ONCE) repeatMask else 0,
            repeatIntervalValue = repeatIntervalValue.coerceAtLeast(1),
            specificDateEpochDay = specificEpochDay,
            repeatUntilEpochDay = repeatUntilEpochDay,
            repeatMaxOccurrences = repeatMaxOccurrences,
            advanceReminderMinutes = advanceReminderMinutes,
            ringtoneSourceType = ringtoneSourceType,
            builtInRingtoneId = builtInRingtoneId,
            customRingtoneId = customRingtoneId,
            soundOutputMode = soundOutputMode,
            volumePercent = volumePercent,
            gradualVolume = gradualVolume,
            fadeInSeconds = fadeInSeconds,
            loopPlayback = loopPlayback,
            maxRingingSeconds = maxRingingSeconds,
            bypassDndIfPermitted = bypassDnd,
            vibrationPattern = vibrationPattern,
            customVibePulseMs = customVibePulseMs,
            customVibePauseMs = customVibePauseMs,
            vibrationIntensity = vibrationIntensity,
            snoozeDurationMinutes = snoozeDuration,
            maxSnoozeCount = maxSnooze,
            unlimitedSnooze = unlimitedSnooze,
            escalatingSnooze = escalatingSnooze,
            snoozeDisabled = snoozeDisabled,
            dismissalMethod = dismissalMethod,
            challengeType = challengeType,
            difficulty = difficulty,
            customTarget = customTarget,
            placement = placement,
            combinedSequenceJson = Json.encodeToString(combinedSteps),
            fullScreenPreferred = fullScreenPreferred,
            hidePrivateContentOnLockScreen = hidePrivateOnLock,
            wakeUpVerificationEnabled = wakeVerify,
            verificationDelayMinutes = verifyDelayMin,
            verificationResponseSeconds = preferences.verificationResponseSeconds,
            verificationFollowUpChallenge = verifyFollowUp,
            strictMode = strictMode,
            lowImpactAlternative = lowImpact
        )
    }

    val previewEntity = buildAlarmEntity()
    val nextOccurrenceMillis = WakeMotionRepository.computeNextTriggerMillis(previewEntity)
    val selectedNote = notes.firstOrNull { it.id == noteId }
    val selectedSoundDisplay = when (ringtoneSourceType) {
        RingtoneSourceType.RANDOM_BUILT_IN -> "Random Built-In"
        RingtoneSourceType.CUSTOM_STORAGE, RingtoneSourceType.SYSTEM_RINGTONE ->
            customRingtones.firstOrNull { it.id == customRingtoneId }?.name ?: "Custom Sound"
        RingtoneSourceType.BUILT_IN -> BuiltInRingtone.fromId(builtInRingtoneId).title
    }

    val sharedKey = existingAlarm?.id?.let { "alarm_card_$it" }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (sharedKey != null) Modifier.sharedElementContainer(sharedKey) else Modifier)
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Text(
                    text = if (existingAlarm == null) "Set Alarm" else "Edit Reminder",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onTestAlarmConfig(previewEntity) }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Test Current Alarm", tint = palette.accentRed)
                }
                Button(
                    onClick = { onSave(previewEntity) },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("save_alarm_button")
                ) {
                    Text("Save", color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (isActiveAlarmLock) {
                    item(key = "active_alarm_lock_banner") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.accentRedSoft,
                            border = BorderStroke(1.dp, palette.accentRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Active Alarm Lock: Challenge requirements, snooze rules, and Strict Mode settings are locked while an alarm is ringing.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.accentRed,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
                // Time Wheel or Countdown Picker
                item {
                    AnimatedContent(
                        targetState = reminderType == ReminderType.COUNTDOWN,
                        transitionSpec = motion.subtleContentTransform(),
                        label = "time_picker_mode"
                    ) { isCountdown ->
                        if (isCountdown) {
                            val countdownOptions = remember { listOf(1, 5, 10, 15, 30, 45, 60) }
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = palette.cardSecondary,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("COUNTDOWN DURATION", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
                                    Text("$countdownMinutes minutes", fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                    AutoScrollSelectionRow(
                                        items = countdownOptions,
                                        selectedIndex = countdownOptions.indexOf(countdownMinutes).coerceAtLeast(0),
                                        key = { _, m -> m }
                                    ) { _, m ->
                                        NothingSelectionChip(
                                            selected = countdownMinutes == m,
                                            onClick = { countdownMinutes = m },
                                            label = "${m}m",
                                            unselectedColor = palette.background
                                        )
                                    }
                                }
                            }
                        } else {
                            WheelTimePicker(
                                hour24 = hour,
                                minute = minute,
                                use24Hour = use24Hour,
                                onHourChange = { hour = it },
                                onMinuteChange = { minute = it },
                                onToggle24Hour = { use24Hour = it }
                            )
                        }
                    }
                }

                // Clear Vertical Hierarchy Next Occurrence Card
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.heroDarkCard,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "NEXT OCCURRENCE",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF999999)
                            )
                            if (nextOccurrenceMillis != null) {
                                val pattern = if (use24Hour) "EEEE, MMMM d · HH:mm" else "EEEE, MMMM d · hh:mm a"
                                val formattedDateTime = remember(nextOccurrenceMillis, use24Hour) {
                                    SimpleDateFormat(pattern, Locale.getDefault()).format(Date(nextOccurrenceMillis))
                                }
                                Text(
                                    text = formattedDateTime,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Text(
                                    text = WakeMotionRepository.formatDetailedRemainingTime(nextOccurrenceMillis),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.accentRed
                                )
                            } else {
                                Text(
                                    text = "No upcoming trigger",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Adjust the scheduled date, time, or recurrence",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.accentRed
                                )
                            }
                        }
                    }
                }

                // Reminder Type, Label, Description, Note, Category, Priority
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.cardSecondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Reminder Type", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = ReminderType.entries,
                                selectedIndex = ReminderType.entries.indexOf(reminderType),
                                key = { _, rt -> rt.name }
                            ) { _, rt ->
                                NothingSelectionChip(
                                    selected = reminderType == rt,
                                    onClick = { reminderType = rt },
                                    label = rt.label,
                                    unselectedColor = palette.background
                                )
                            }

                            OutlinedTextField(
                                value = label,
                                onValueChange = { label = it },
                                label = { Text("Alarm / Reminder title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("alarm_label_input")
                            )

                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Description (optional)") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )

                            EditorOptionRow(
                                title = "Associated Note",
                                value = selectedNote?.let { if (it.isLocked) "${it.title} (Locked)" else it.title } ?: "None (Standalone)",
                                onClick = { showNotePicker = true }
                            )

                            Text("Category", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = AlarmCategory.entries,
                                selectedIndex = AlarmCategory.entries.indexOf(category),
                                key = { _, cat -> cat.name }
                            ) { _, cat ->
                                NothingSelectionChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = cat.label,
                                    unselectedColor = palette.background
                                )
                            }

                            Text("Priority", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = ReminderPriority.entries,
                                selectedIndex = ReminderPriority.entries.indexOf(priority),
                                key = { _, pr -> pr.name }
                            ) { _, pr ->
                                NothingSelectionChip(
                                    selected = priority == pr,
                                    onClick = { priority = pr },
                                    label = pr.label,
                                    useAccentWhenSelected = pr == ReminderPriority.HIGH || pr == ReminderPriority.URGENT,
                                    unselectedColor = palette.background
                                )
                            }
                        }
                    }
                }

                // Dismissal Method & Activity Challenge
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.cardSecondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Dismissal Method", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = DismissalMethod.entries,
                                selectedIndex = DismissalMethod.entries.indexOf(dismissalMethod),
                                key = { _, dm -> dm.name }
                            ) { _, dm ->
                                NothingSelectionChip(
                                    selected = dismissalMethod == dm,
                                    onClick = { dismissalMethod = dm },
                                    label = dm.label,
                                    enabled = !isActiveAlarmLock,
                                    unselectedColor = palette.background
                                )
                            }
                            Text(dismissalMethod.description, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)

                            AnimatedVisibility(
                                visible = dismissalMethod == DismissalMethod.PHYSICAL_CHALLENGE,
                                enter = fadeIn(motion.uiTween(motion.menuExpandMs)) + expandVertically(motion.uiTween(motion.menuExpandMs)),
                                exit = fadeOut(motion.uiTween(motion.buttonFeedbackMs)) + shrinkVertically(motion.uiTween(motion.buttonFeedbackMs))
                            ) {
                                val challengeRowState = rememberLazyListState()
                                val selectedChallengeIdx = ChallengeType.entries.indexOf(challengeType)
                                LaunchedEffect(selectedChallengeIdx) {
                                    if (selectedChallengeIdx >= 0) {
                                        if (motion.isAnimated && !motion.reducedMotion) {
                                            challengeRowState.animateScrollToItem(selectedChallengeIdx)
                                        } else {
                                            challengeRowState.scrollToItem(selectedChallengeIdx)
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    LazyRow(
                                        state = challengeRowState,
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(ChallengeType.entries, key = { it.name }) { type ->
                                            val supported = sensorAvailability.isChallengeSupported(type)
                                            val canSelect = supported && !isActiveAlarmLock
                                            val selected = challengeType == type
                                            val tileBg by animateColorAsState(
                                                targetValue = if (selected) palette.heroDarkCard else palette.background,
                                                animationSpec = motion.uiTween(motion.cardInteractionMs),
                                                label = "chal_bg_${type.name}"
                                            )
                                            val tileScale by animateFloatAsState(
                                                targetValue = if (selected && motion.isAnimated && !motion.reducedMotion) 1.04f else 1f,
                                                animationSpec = motion.snappySpring(),
                                                label = "chal_scale_${type.name}"
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = tileBg,
                                                border = BorderStroke(1.dp, if (selected) palette.accentRed else palette.borderSubtle),
                                                modifier = Modifier
                                                    .widthIn(min = 84.dp)
                                                    .heightIn(min = 82.dp)
                                                    .alpha(if (canSelect) 1f else 0.45f)
                                                    .scale(tileScale)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .motionClickable(enabled = canSelect, performHaptic = true) {
                                                        challengeType = type
                                                        if (difficulty != DifficultyLevel.CUSTOM) {
                                                            customTarget = difficulty.defaultTargetFor(type)
                                                        }
                                                    }
                                                    .testTag("select_challenge_${type.name.lowercase()}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                                    verticalArrangement = Arrangement.Center,
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(
                                                        imageVector = challengeIconFor(type),
                                                        contentDescription = type.title,
                                                        tint = if (selected) palette.accentRed else palette.textPrimary,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        type.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = if (selected) Color.White else palette.textPrimary,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    EditorOptionRow(
                                        title = if (challengeType.isDurationBased) "Duration" else "Target",
                                        value = if (challengeType == ChallengeType.COMBINED) "${combinedSteps.size} steps"
                                        else if (challengeType.isDurationBased) "$customTarget seconds"
                                        else "$customTarget ${challengeType.unitLabel.lowercase()}",
                                        enabled = !isActiveAlarmLock,
                                        onClick = { showTargetSheet = true }
                                    )
                                    EditorOptionRow(
                                        title = "Difficulty",
                                        value = difficulty.label,
                                        enabled = !isActiveAlarmLock,
                                        onClick = { showDifficultySheet = true }
                                    )

                                    AnimatedVisibility(visible = challengeType == ChallengeType.COMBINED) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            combinedSteps.forEachIndexed { idx, step ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("${idx + 1}. ${step.challengeType.title} (${step.targetCount})", color = palette.textPrimary)
                                                    Row {
                                                        IconButton(
                                                            enabled = !isActiveAlarmLock,
                                                            onClick = {
                                                                combinedSteps = combinedSteps.toMutableList().also {
                                                                    it[idx] = step.copy(targetCount = (step.targetCount - 5).coerceAtLeast(5))
                                                                }
                                                            }
                                                        ) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease") }
                                                        IconButton(
                                                            enabled = !isActiveAlarmLock,
                                                            onClick = {
                                                                combinedSteps = combinedSteps.toMutableList().also {
                                                                    it[idx] = step.copy(targetCount = (step.targetCount + 5).coerceAtMost(200))
                                                                }
                                                            }
                                                        ) { Icon(Icons.Rounded.Add, contentDescription = "Increase") }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Sound, Volume, Fade-In, Loop, Duration, Vibration
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.cardSecondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EditorOptionRow(
                                title = "Ringtone & Vibration",
                                value = "$selectedSoundDisplay · ${vibrationPattern.label}",
                                onClick = { showRingtoneDialog = true }
                            )
                            HorizontalDivider(color = palette.borderSubtle)

                            Text("Sound Output Mode", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = SoundOutputMode.entries,
                                selectedIndex = SoundOutputMode.entries.indexOf(soundOutputMode),
                                key = { _, m -> m.name }
                            ) { _, mode ->
                                NothingSelectionChip(
                                    selected = soundOutputMode == mode,
                                    onClick = { soundOutputMode = mode },
                                    label = mode.label,
                                    unselectedColor = palette.background
                                )
                            }

                            Text("Alarm Volume: $volumePercent%", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            Slider(
                                value = volumePercent.toFloat(),
                                onValueChange = { volumePercent = it.toInt() },
                                valueRange = 10f..100f,
                                colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
                            )

                            ToggleRow("Gradual volume increase", gradualVolume) { gradualVolume = it }
                            AnimatedVisibility(visible = gradualVolume) {
                                val fadeOptions = remember { listOf(5, 10, 15, 30, 60) }
                                AutoScrollSelectionRow(
                                    items = fadeOptions,
                                    selectedIndex = fadeOptions.indexOf(fadeInSeconds).coerceAtLeast(0),
                                    key = { _, s -> s }
                                ) { _, sec ->
                                    NothingSelectionChip(
                                        selected = fadeInSeconds == sec,
                                        onClick = { fadeInSeconds = sec },
                                        label = "${sec}s",
                                        unselectedColor = palette.background
                                    )
                                }
                            }
                            ToggleRow("Loop audio continuously", loopPlayback) { loopPlayback = it }
                            ToggleRow("Bypass Do Not Disturb (if permitted)", bypassDnd) { bypassDnd = it }
                            AnimatedVisibility(visible = bypassDnd) {
                                val editorContext = androidx.compose.ui.platform.LocalContext.current
                                val nm = remember(editorContext) {
                                    editorContext.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                                }
                                var dndGranted by remember { mutableStateOf(nm.isNotificationPolicyAccessGranted) }
                                val dndLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
                                androidx.compose.runtime.DisposableEffect(dndLifecycle) {
                                    val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
                                        if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                                            dndGranted = nm.isNotificationPolicyAccessGranted
                                        }
                                    }
                                    dndLifecycle.lifecycle.addObserver(obs)
                                    onDispose { dndLifecycle.lifecycle.removeObserver(obs) }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.background,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (dndGranted) "Do Not Disturb access is granted"
                                            else "Grant Do Not Disturb access so this alarm breaks through DND.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (dndGranted) palette.successGreen else palette.accentRed,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!dndGranted) {
                                            TextButton(
                                                onClick = {
                                                    runCatching {
                                                        editorContext.startActivity(
                                                            android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        )
                                                    }
                                                }
                                            ) {
                                                Text("Grant", color = palette.accentRed)
                                            }
                                        }
                                    }
                                }
                            }

                            Text("Maximum ringing duration", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            val maxRingOptions = remember { listOf(60 to "1m", 180 to "3m", 300 to "5m", 600 to "10m") }
                            AutoScrollSelectionRow(
                                items = maxRingOptions,
                                selectedIndex = maxRingOptions.indexOfFirst { it.first == maxRingingSeconds }.coerceAtLeast(0),
                                key = { _, pair -> pair.first }
                            ) { _, (sec, lbl) ->
                                NothingSelectionChip(
                                    selected = maxRingingSeconds == sec,
                                    onClick = { maxRingingSeconds = sec },
                                    label = lbl,
                                    unselectedColor = palette.background
                                )
                            }
                        }
                    }
                }

                // Recurrence, Advance Reminder & End Conditions
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.cardSecondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Recurrence & Schedule", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            AutoScrollSelectionRow(
                                items = RecurrenceType.entries,
                                selectedIndex = RecurrenceType.entries.indexOf(recurrenceType),
                                key = { _, rec -> rec.name }
                            ) { _, rec ->
                                NothingSelectionChip(
                                    selected = recurrenceType == rec,
                                    onClick = { recurrenceType = rec },
                                    label = rec.label,
                                    unselectedColor = palette.background
                                )
                            }

                            AnimatedVisibility(
                                visible = recurrenceType == RecurrenceType.WEEKLY_DAYS || recurrenceType == RecurrenceType.ONCE
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Select days of week", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val days = listOf("S", "M", "T", "W", "T", "F", "S")
                                        days.forEachIndexed { idx, letter ->
                                            val active = (repeatMask and (1 shl idx)) != 0
                                            val dayBg by animateColorAsState(
                                                if (active) palette.accentRed else palette.background,
                                                motion.uiTween(motion.filterChipMs),
                                                label = "day_chip_bg_$idx"
                                            )
                                            val dayScale by animateFloatAsState(
                                                if (active && motion.isAnimated && !motion.reducedMotion) 1.08f else 1f,
                                                motion.snappySpring(),
                                                label = "day_chip_scale_$idx"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .scale(dayScale)
                                                    .clip(CircleShape)
                                                    .background(dayBg)
                                                    .clickable {
                                                        if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        specificEpochDay = null
                                                        repeatMask = repeatMask xor (1 shl idx)
                                                        if (repeatMask != 0 && recurrenceType == RecurrenceType.ONCE) {
                                                            recurrenceType = RecurrenceType.WEEKLY_DAYS
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(letter, color = if (active) Color.White else palette.textPrimary, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = recurrenceType == RecurrenceType.INTERVAL_MINUTES ||
                                    recurrenceType == RecurrenceType.INTERVAL_HOURS ||
                                    recurrenceType == RecurrenceType.INTERVAL_DAYS
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Interval value: $repeatIntervalValue", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                                    Row {
                                        IconButton(onClick = { repeatIntervalValue = (repeatIntervalValue - 1).coerceAtLeast(1) }) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                                        }
                                        IconButton(onClick = { repeatIntervalValue = (repeatIntervalValue + 1).coerceAtMost(90) }) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase")
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = specificEpochDay?.let { "Date: ${LocalDate.ofEpochDay(it)}" } ?: "Specific date (optional)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                                TextButton(onClick = {
                                    if (specificEpochDay != null) specificEpochDay = null else showDatePicker = true
                                }) {
                                    Text(if (specificEpochDay != null) "Clear" else "Pick Date", color = palette.accentRed)
                                }
                            }

                            if (recurrenceType != RecurrenceType.ONCE) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = repeatUntilEpochDay?.let { "Ends: ${LocalDate.ofEpochDay(it)}" } ?: "Repeat until date (optional)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                    TextButton(onClick = {
                                        if (repeatUntilEpochDay != null) repeatUntilEpochDay = null else showUntilDatePicker = true
                                    }) {
                                        Text(if (repeatUntilEpochDay != null) "Clear" else "End Date", color = palette.accentRed)
                                    }
                                }
                            }

                            Text("Advance reminder before scheduled time", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            val advanceOptions = remember {
                                listOf(0 to "On time", 5 to "5m early", 15 to "15m early", 30 to "30m early", 60 to "1h early", 1440 to "1d early")
                            }
                            AutoScrollSelectionRow(
                                items = advanceOptions,
                                selectedIndex = advanceOptions.indexOfFirst { it.first == advanceReminderMinutes }.coerceAtLeast(0),
                                key = { _, pair -> pair.first }
                            ) { _, (m, lbl) ->
                                NothingSelectionChip(
                                    selected = advanceReminderMinutes == m,
                                    onClick = { advanceReminderMinutes = m },
                                    label = lbl,
                                    unselectedColor = palette.background
                                )
                            }
                        }
                    }
                }

                // Snooze, Full-Screen, Lock-Screen Privacy, Strict Mode & Wake Verification
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.cardSecondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ToggleRow("Disable snooze completely", snoozeDisabled, enabled = !isActiveAlarmLock) { snoozeDisabled = it }
                            AnimatedVisibility(visible = !snoozeDisabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Snooze duration", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    val snoozeOptions = remember { listOf(1, 3, 5, 10, 15, 30, 60) }
                                    AutoScrollSelectionRow(
                                        items = snoozeOptions,
                                        selectedIndex = snoozeOptions.indexOf(snoozeDuration).coerceAtLeast(0),
                                        key = { _, m -> m }
                                    ) { _, mins ->
                                        NothingSelectionChip(
                                            selected = snoozeDuration == mins,
                                            onClick = { snoozeDuration = mins },
                                            label = if (mins == 60) "1h" else "${mins}m",
                                            enabled = !isActiveAlarmLock,
                                            unselectedColor = palette.background
                                        )
                                    }
                                    ToggleRow("Unlimited snoozes", unlimitedSnooze, enabled = !isActiveAlarmLock) { unlimitedSnooze = it }
                                    AnimatedVisibility(visible = !unlimitedSnooze) {
                                        val maxCounts = remember { listOf(1, 2, 3, 5) }
                                        AutoScrollSelectionRow(
                                            items = maxCounts,
                                            selectedIndex = maxCounts.indexOf(maxSnooze).coerceAtLeast(0),
                                            key = { _, m -> m }
                                        ) { _, max ->
                                            NothingSelectionChip(
                                                selected = maxSnooze == max,
                                                onClick = { maxSnooze = max },
                                                label = "Max ${max}x",
                                                enabled = !isActiveAlarmLock,
                                                unselectedColor = palette.background
                                            )
                                        }
                                    }
                                    ToggleRow("Increasing snooze intervals", escalatingSnooze, enabled = !isActiveAlarmLock) { escalatingSnooze = it }
                                }
                            }

                            HorizontalDivider(color = palette.borderSubtle)
                            ToggleRow("Full-screen AMOLED alarm interface", fullScreenPreferred) { fullScreenPreferred = it }
                            ToggleRow("Hide private note on lock screen", hidePrivateOnLock) { hidePrivateOnLock = it }
                            ToggleRow("Strict mode (lock normal dismiss)", strictMode, enabled = !isActiveAlarmLock) { strictMode = it }
                            ToggleRow("Wake-up verification check", wakeVerify, enabled = !isActiveAlarmLock) { wakeVerify = it }
                            ToggleRow("Low-impact alternative (swap jumps/runs)", lowImpact, enabled = !isActiveAlarmLock) { lowImpact = it }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showRingtoneDialog) {
        RingtoneAndVibrationDialog(
            initialSourceType = ringtoneSourceType,
            initialBuiltInId = builtInRingtoneId,
            initialCustomId = customRingtoneId,
            initialVolumePercent = volumePercent,
            initialVibrationPattern = vibrationPattern,
            initialCustomPulseMs = customVibePulseMs,
            initialCustomPauseMs = customVibePauseMs,
            initialVibrationIntensity = vibrationIntensity,
            customRingtones = customRingtones,
            preferences = preferences,
            previewController = previewController,
            onImportAudioUri = onImportAudioUri,
            onImportSystemSound = onImportSystemSound,
            onSaveCustomRingtone = onSaveCustomRingtone,
            onDeleteCustomRingtone = onDeleteCustomRingtone,
            onToggleFavoriteBuiltIn = onToggleFavoriteBuiltIn,
            onApplySelection = { src, bId, cId, vib, pulse, pause, intensity ->
                ringtoneSourceType = src
                builtInRingtoneId = bId
                customRingtoneId = cId
                vibrationPattern = vib
                customVibePulseMs = pulse
                customVibePauseMs = pause
                vibrationIntensity = intensity
                showRingtoneDialog = false
            },
            onDismiss = { showRingtoneDialog = false }
        )
    }

    if (showNotePicker) {
        AnimatedNothingDialog(onDismissRequest = { showNotePicker = false }) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Associate Note / Checklist", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (noteId == null) palette.heroDarkCard else palette.cardSecondary,
                    modifier = Modifier.fillMaxWidth().motionClickable(performHaptic = true) { noteId = null; showNotePicker = false }
                ) {
                    Text(
                        "None (Standalone Alarm)",
                        color = if (noteId == null) Color.White else palette.textPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                notes.forEach { n ->
                    val sel = noteId == n.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) palette.heroDarkCard else palette.cardSecondary,
                        modifier = Modifier.fillMaxWidth().motionClickable(performHaptic = true) { noteId = n.id; showNotePicker = false }
                    ) {
                        Text(
                            text = if (n.isLocked) "${n.title} (Private)" else n.title,
                            color = if (sel) Color.White else palette.textPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showNotePicker = false }) { Text("Close") }
                }
            }
        }
    }

    if (showTargetSheet) {
        AnimatedNothingDialog(onDismissRequest = { showTargetSheet = false }) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Customize Target", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text("$customTarget ${challengeType.unitLabel.lowercase()}", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                Slider(
                    value = customTarget.toFloat(),
                    onValueChange = {
                        customTarget = it.toInt().coerceAtLeast(5)
                        difficulty = DifficultyLevel.CUSTOM
                    },
                    valueRange = 5f..200f,
                    colors = SliderDefaults.colors(thumbColor = palette.accentRed, activeTrackColor = palette.accentRed)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = { showTargetSheet = false },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                    ) { Text("Done", color = Color.White) }
                }
            }
        }
    }

    if (showDifficultySheet) {
        AnimatedNothingDialog(onDismissRequest = { showDifficultySheet = false }) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Difficulty", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                DifficultyLevel.entries.forEach { level ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (difficulty == level) palette.heroDarkCard else palette.cardSecondary,
                        modifier = Modifier.fillMaxWidth().motionClickable(performHaptic = true) {
                            difficulty = level
                            if (level != DifficultyLevel.CUSTOM) {
                                customTarget = level.defaultTargetFor(challengeType)
                            }
                            showDifficultySheet = false
                        }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(level.label, color = if (difficulty == level) Color.White else palette.textPrimary)
                            if (level != DifficultyLevel.CUSTOM) {
                                Text("${level.defaultTargetFor(challengeType)}", color = palette.accentRed)
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showDifficultySheet = false }) { Text("Close") }
                }
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { millis ->
                        specificEpochDay = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("Set Date", color = palette.accentRed) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dateState) }
    }

    if (showUntilDatePicker) {
        val dateState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showUntilDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { millis ->
                        repeatUntilEpochDay = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                    }
                    showUntilDatePicker = false
                }) { Text("Set End Date", color = palette.accentRed) }
            },
            dismissButton = { TextButton(onClick = { showUntilDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dateState) }
    }
}

internal fun hour24ToHour12(hour24: Int): Int {
    val norm = ((hour24 % 24) + 24) % 24
    return when {
        norm == 0 -> 12
        norm > 12 -> norm - 12
        else -> norm
    }
}

internal fun hour12ToHour24(hour12: Int, isAm: Boolean): Int {
    val h = ((hour12 - 1).coerceIn(0, 11)) + 1
    return when {
        isAm && h == 12 -> 0
        isAm -> h
        !isAm && h == 12 -> 12
        else -> h + 12
    }
}

internal fun normalizeWheelModulo(index: Int, count: Int): Int = ((index % count) + count) % count

@Composable
private fun WheelTimePicker(
    hour24: Int,
    minute: Int,
    use24Hour: Boolean,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    onToggle24Hour: (Boolean) -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    var showKeyboardInput by remember { mutableStateOf(false) }

    val isAm = hour24 < 12
    val hourCount = if (use24Hour) 24 else 12
    val hourLabels = remember(use24Hour) {
        if (use24Hour) (0..23).map { String.format(Locale.getDefault(), "%02d", it) }
        else (1..12).map { String.format(Locale.getDefault(), "%02d", it) }
    }
    val minuteLabels = remember {
        (0..59).map { String.format(Locale.getDefault(), "%02d", it) }
    }
    val currentHourIdx = if (use24Hour) hour24.coerceIn(0, 23) else (hour24ToHour12(hour24) - 1).coerceIn(0, 11)
    val currentMinuteIdx = minute.coerceIn(0, 59)

    val itemHeight = 52.dp

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.cardSecondary,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight * 3),
                contentAlignment = Alignment.Center
            ) {
                // Center highlight band spanning behind the active hour, colon, minute, and AM/PM
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (palette.isDark) palette.cardElevated else Color.White,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                ) {}

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WheelColumn(
                        items = hourLabels,
                        selectedIndex = currentHourIdx,
                        itemHeight = itemHeight,
                        onSelectedIndexChange = { idx ->
                            val newHour24 = if (use24Hour) idx else hour12ToHour24(idx + 1, isAm)
                            onHourChange(newHour24)
                        },
                        onCenterTap = { showKeyboardInput = true },
                        modifier = Modifier
                            .width(86.dp)
                            .testTag("wheel_picker_hours")
                    )

                    Text(
                        text = ":",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    WheelColumn(
                        items = minuteLabels,
                        selectedIndex = currentMinuteIdx,
                        itemHeight = itemHeight,
                        onSelectedIndexChange = { m -> onMinuteChange(m) },
                        onCenterTap = { showKeyboardInput = true },
                        modifier = Modifier
                            .width(86.dp)
                            .testTag("wheel_picker_minutes")
                    )

                    if (!use24Hour) {
                        Spacer(modifier = Modifier.width(12.dp))
                        AmPmWheelSelector(
                            isAm = isAm,
                            itemHeight = itemHeight,
                            onSelectAm = { targetAm ->
                                if (targetAm != isAm) {
                                    if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onHourChange(hour12ToHour24(hour24ToHour12(hour24), targetAm))
                                }
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NothingSelectionChip(
                        selected = use24Hour,
                        onClick = { onToggle24Hour(true) },
                        label = "24H",
                        unselectedColor = palette.background
                    )
                    NothingSelectionChip(
                        selected = !use24Hour,
                        onClick = { onToggle24Hour(false) },
                        label = "AM / PM",
                        unselectedColor = palette.background
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.background,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { showKeyboardInput = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Type time", tint = palette.accentRed, modifier = Modifier.size(15.dp))
                        Text("Type", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    }
                }
            }
        }
    }

    if (showKeyboardInput) {
        DirectTimeInputDialog(
            initialHour24 = hour24,
            initialMinute = minute,
            use24Hour = use24Hour,
            onConfirm = { newH24, newM ->
                onHourChange(newH24)
                onMinuteChange(newM)
                showKeyboardInput = false
            },
            onDismiss = { showKeyboardInput = false }
        )
    }
}

@Composable
private fun WheelColumn(
    items: List<String>,
    selectedIndex: Int,
    itemHeight: Dp,
    onSelectedIndexChange: (Int) -> Unit,
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val count = items.size.coerceAtLeast(1)
    val loops = 400
    val virtualTotal = count * loops
    val midBase = (loops / 2) * count

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (midBase + selectedIndex).coerceIn(0, virtualTotal - 1)
    )
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    // Consume residual vertical scroll/fling so parent LazyColumn does not hijack wheel drags
    val scrollIsolation = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                Offset(0f, available.y)
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                Velocity(0f, available.y)
        }
    }

    val centeredVirtualIndex by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: (midBase + selectedIndex)
        }
    }

    val latestCallback by rememberUpdatedState(onSelectedIndexChange)

    LaunchedEffect(listState, count) {
        snapshotFlow { centeredVirtualIndex }
            .distinctUntilChanged()
            .collect { vIdx ->
                if (listState.isScrollInProgress) {
                    if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestCallback(normalizeWheelModulo(vIdx, count))
                }
            }
    }

    LaunchedEffect(listState, count) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                val settled = normalizeWheelModulo(centeredVirtualIndex, count)
                latestCallback(settled)
            }
    }

    LaunchedEffect(selectedIndex, count) {
        if (!listState.isScrollInProgress) {
            val centeredMod = normalizeWheelModulo(centeredVirtualIndex, count)
            if (centeredMod != selectedIndex) {
                val baseBlock = (centeredVirtualIndex / count) * count
                val target = (baseBlock + selectedIndex).coerceIn(0, virtualTotal - 1)
                listState.scrollToItem(target)
            }
        }
    }

    Box(
        modifier = modifier
            .height(itemHeight * 3)
            .nestedScroll(scrollIsolation),
        contentAlignment = Alignment.Center
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            items(virtualTotal) { vIdx ->
                val modIdx = normalizeWheelModulo(vIdx, count)
                val visualState by remember(vIdx) {
                    derivedStateOf {
                        val layout = listState.layoutInfo
                        val info = layout.visibleItemsInfo.firstOrNull { it.index == vIdx }
                        if (info == null) {
                            0.35f to 0.84f
                        } else {
                            val centerY = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                            val itemCenter = info.offset + info.size / 2f
                            val dist = (abs(itemCenter - centerY) / info.size.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1.5f)
                            val alpha = (1f - dist * 0.56f).coerceIn(0.30f, 1f)
                            val scale = (1f - dist * 0.18f).coerceIn(0.80f, 1f)
                            alpha to scale
                        }
                    }
                }
                val isCentered = vIdx == centeredVirtualIndex
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (isCentered) {
                                onCenterTap()
                            } else {
                                if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestCallback(modIdx)
                                scope.launch { listState.animateScrollToItem(vIdx) }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = items[modIdx],
                        fontSize = 32.sp,
                        fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCentered) palette.textPrimary else palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer {
                            alpha = visualState.first
                            scaleX = visualState.second
                            scaleY = visualState.second
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AmPmWheelSelector(
    isAm: Boolean,
    itemHeight: Dp,
    onSelectAm: (Boolean) -> Unit
) {
    val palette = LocalWakePalette.current
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .width(62.dp)
            .height(itemHeight * 3)
            .pointerInput(isAm) {
                detectVerticalDragGestures(
                    onDragEnd = { dragAccum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                        if (dragAccum > 32f && isAm) {
                            onSelectAm(false)
                            dragAccum = 0f
                        } else if (dragAccum < -32f && !isAm) {
                            onSelectAm(true)
                            dragAccum = 0f
                        }
                    }
                )
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectAm(true) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "AM",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isAm) FontWeight.Bold else FontWeight.Medium,
                color = if (isAm) palette.accentRed else palette.textSecondary.copy(alpha = 0.45f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectAm(false) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "PM",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (!isAm) FontWeight.Bold else FontWeight.Medium,
                color = if (!isAm) palette.accentRed else palette.textSecondary.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
private fun DirectTimeInputDialog(
    initialHour24: Int,
    initialMinute: Int,
    use24Hour: Boolean,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWakePalette.current
    var isAm by remember { mutableStateOf(initialHour24 < 12) }
    var hourText by remember {
        mutableStateOf(
            if (use24Hour) String.format(Locale.getDefault(), "%02d", initialHour24)
            else String.format(Locale.getDefault(), "%02d", hour24ToHour12(initialHour24))
        )
    }
    var minuteText by remember {
        mutableStateOf(String.format(Locale.getDefault(), "%02d", initialMinute))
    }

    val parsedH = hourText.toIntOrNull()
    val parsedM = minuteText.toIntOrNull()
    val hourValid = parsedH != null && (if (use24Hour) parsedH in 0..23 else parsedH in 1..12)
    val minuteValid = parsedM != null && parsedM in 0..59

    AnimatedNothingDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Enter Time", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = hourText,
                    onValueChange = { raw -> hourText = raw.filter(Char::isDigit).take(2) },
                    label = { Text(if (use24Hour) "Hour (0-23)" else "Hour (1-12)") },
                    singleLine = true,
                    isError = hourText.isNotEmpty() && !hourValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Text(":", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                OutlinedTextField(
                    value = minuteText,
                    onValueChange = { raw -> minuteText = raw.filter(Char::isDigit).take(2) },
                    label = { Text("Min (0-59)") },
                    singleLine = true,
                    isError = minuteText.isNotEmpty() && !minuteValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            if (!use24Hour) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NothingSelectionChip(
                        selected = isAm,
                        onClick = { isAm = true },
                        label = "AM",
                        useAccentWhenSelected = true,
                        unselectedColor = palette.background
                    )
                    NothingSelectionChip(
                        selected = !isAm,
                        onClick = { isAm = false },
                        label = "PM",
                        useAccentWhenSelected = true,
                        unselectedColor = palette.background
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = hourValid && minuteValid,
                    onClick = {
                        val finalH24 = if (use24Hour) parsedH!! else hour12ToHour24(parsedH!!, isAm)
                        onConfirm(finalH24, parsedM!!)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                ) {
                    Text("Set Time", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun EditorOptionRow(
    title: String,
    value: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = LocalWakePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .motionClickable(enabled = enabled, performHaptic = true, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        Spacer(modifier = Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textSecondary)
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalWakePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accentRed)
        )
    }
}
