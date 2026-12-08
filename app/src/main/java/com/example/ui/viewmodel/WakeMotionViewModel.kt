package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WakeMotionApp
import com.example.alarm.ActiveAlarmSessionHolder
import com.example.alarm.ActiveAlarmUiSession
import com.example.alarm.AlarmForegroundService
import com.example.alarm.AlarmReceiver
import com.example.alarm.PermissionAuditReport
import com.example.alarm.RingtonePreviewController
import com.example.alarm.ScheduleResult
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.AppPreferences
import com.example.data.local.CustomRingtoneEntity
import com.example.data.local.NoteEntity
import com.example.data.repository.WakeMotionRepository
import com.example.domain.model.AlarmCategory
import com.example.domain.model.AlarmOutcome
import com.example.domain.model.AlarmStatsSummary
import com.example.domain.model.ChecklistItem
import com.example.domain.model.DismissalMethod
import com.example.domain.model.RecurrenceType
import com.example.domain.model.ReminderPriority
import com.example.domain.model.ReminderType
import com.example.domain.model.RingtoneSourceType
import com.example.domain.model.StatsPeriod
import com.example.sensor.SensorAvailability
import com.example.sensor.SensorCapabilityManager
import com.example.widgets.WidgetUpdater
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class WakeMotionViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WakeMotionApp
    private val repository = app.repository
    private val scheduler = app.alarmScheduler
    private val permissionManager = app.permissionStatusManager

    val sensorAvailability: SensorAvailability = SensorCapabilityManager(application).inspectCapabilities()
    val previewController: RingtonePreviewController = RingtonePreviewController(application)

    private val _initialPreferencesLoaded = MutableStateFlow(false)
    val initialPreferencesLoaded: StateFlow<Boolean> = _initialPreferencesLoaded.asStateFlow()

    val preferences: StateFlow<AppPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    val alarms: StateFlow<List<AlarmEntity>> = repository.alarmsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = repository.notesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customRingtones: StateFlow<List<CustomRingtoneEntity>> = repository.customRingtonesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<AlarmHistoryEntity>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPeriod = MutableStateFlow(StatsPeriod.WEEK)
    val selectedPeriod: StateFlow<StatsPeriod> = _selectedPeriod.asStateFlow()

    val stats: StateFlow<AlarmStatsSummary> = _selectedPeriod
        .flatMapLatest { period -> repository.observeStats(period) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AlarmStatsSummary())

    private val _permissionReport = MutableStateFlow(permissionManager.audit())
    val permissionReport: StateFlow<PermissionAuditReport> = _permissionReport.asStateFlow()

    private val _tickerMillis = MutableStateFlow(System.currentTimeMillis())

    val nextAlarm: StateFlow<Pair<AlarmEntity, Long>?> = combine(alarms, _tickerMillis) { list, now ->
        list.mapNotNull { alarm ->
            WakeMotionRepository.computeNextTriggerMillis(alarm, now)?.let { trigger -> alarm to trigger }
        }.minByOrNull { it.second }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeAlarmSession: StateFlow<ActiveAlarmUiSession> = ActiveAlarmSessionHolder.session

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.getPreferencesSnapshot()
            _initialPreferencesLoaded.value = true
        }
        viewModelScope.launch {
            alarms.collect { list ->
                val hasDnd = list.any { it.isEnabled && !it.isCompleted && it.bypassDndIfPermitted }
                _permissionReport.value = permissionManager.audit(hasBypassDndAlarm = hasDnd)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                _tickerMillis.value = System.currentTimeMillis()
            }
        }
    }

    fun refreshPermissions() {
        val hasDnd = alarms.value.any { it.isEnabled && !it.isCompleted && it.bypassDndIfPermitted }
        _permissionReport.value = permissionManager.audit(hasBypassDndAlarm = hasDnd)
        _tickerMillis.value = System.currentTimeMillis()
    }

    fun selectStatsPeriod(period: StatsPeriod) {
        _selectedPeriod.value = period
    }

    fun markOnboardingCompleted() {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(onboardingCompleted = true) }
        }
    }

    fun markPermissionsSetupCompleted() {
        viewModelScope.launch {
            repository.updatePreferences {
                it.copy(onboardingCompleted = true, permissionsSetupCompleted = true)
            }
        }
    }

    fun saveAlarm(alarm: AlarmEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val activeSession = ActiveAlarmSessionHolder.session.value
            val effectiveAlarm = if (activeSession.isActive && alarm.id > 0L) {
                val existing = repository.getAlarmById(alarm.id)
                if (existing != null) {
                    _messages.tryEmit("Challenge & strict mode edits are locked while an alarm is active")
                    alarm.copy(
                        dismissalMethod = existing.dismissalMethod,
                        challengeType = existing.challengeType,
                        difficulty = existing.difficulty,
                        customTarget = existing.customTarget,
                        placement = existing.placement,
                        combinedSequenceJson = existing.combinedSequenceJson,
                        strictMode = existing.strictMode,
                        snoozeDisabled = existing.snoozeDisabled,
                        snoozeDurationMinutes = existing.snoozeDurationMinutes,
                        maxSnoozeCount = existing.maxSnoozeCount,
                        unlimitedSnooze = existing.unlimitedSnooze,
                        escalatingSnooze = existing.escalatingSnooze,
                        wakeUpVerificationEnabled = existing.wakeUpVerificationEnabled,
                        verificationDelayMinutes = existing.verificationDelayMinutes,
                        verificationFollowUpChallenge = existing.verificationFollowUpChallenge,
                        lowImpactAlternative = existing.lowImpactAlternative
                    )
                } else alarm
            } else alarm

            val savedId = repository.saveAlarm(effectiveAlarm)
            val persisted = effectiveAlarm.copy(id = savedId)
            val result = scheduler.scheduleAlarm(persisted)
            handleScheduleFeedback(result, persisted)
            recordRingtoneUsed(
                when (persisted.ringtoneSourceType) {
                    RingtoneSourceType.BUILT_IN -> "builtin:${persisted.builtInRingtoneId}"
                    RingtoneSourceType.CUSTOM_STORAGE, RingtoneSourceType.SYSTEM_RINGTONE -> "custom:${persisted.customRingtoneId ?: 0L}"
                    RingtoneSourceType.RANDOM_BUILT_IN -> "random"
                }
            )
            _tickerMillis.value = System.currentTimeMillis()
            WidgetUpdater.refreshAll(app)
            onSaved(savedId)
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        val activeSession = ActiveAlarmSessionHolder.session.value
        if (activeSession.isActive && !enabled && activeSession.alarmId == alarm.id) {
            _messages.tryEmit("Complete or stop the active alarm before disabling it")
            return
        }
        viewModelScope.launch {
            val updated = alarm.copy(
                isEnabled = enabled,
                isCompleted = if (enabled) false else alarm.isCompleted
            )
            repository.saveAlarm(updated)
            val result = scheduler.scheduleAlarm(updated)
            handleScheduleFeedback(result, updated)
            _tickerMillis.value = System.currentTimeMillis()
            WidgetUpdater.refreshAll(app)
        }
    }

    fun markAlarmCompleted(alarm: AlarmEntity) {
        val activeSession = ActiveAlarmSessionHolder.session.value
        if (activeSession.isActive && activeSession.alarmId == alarm.id) {
            _messages.tryEmit("Complete the active alarm on the ringing screen")
            return
        }
        viewModelScope.launch {
            scheduler.cancelAlarm(alarm.id)
            repository.setAlarmCompleted(alarm.id, true)
            val note = alarm.noteId?.let { repository.getNoteById(it) }
            repository.recordHistory(
                AlarmHistoryEntity(
                    alarmId = alarm.id,
                    alarmLabel = alarm.label,
                    outcome = AlarmOutcome.COMPLETED,
                    challengeType = alarm.challengeType,
                    scheduledTimeMillis = System.currentTimeMillis(),
                    actualTriggerMillis = System.currentTimeMillis(),
                    isPrivateNote = note?.isLocked == true
                )
            )
            _tickerMillis.value = System.currentTimeMillis()
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Marked '${alarm.label}' completed")
        }
    }

    fun rescheduleAlarmByMinutes(alarm: AlarmEntity, addMinutes: Int) {
        val activeSession = ActiveAlarmSessionHolder.session.value
        if (activeSession.isActive && activeSession.alarmId == alarm.id) {
            _messages.tryEmit("Cannot reschedule an actively ringing alarm")
            return
        }
        viewModelScope.launch {
            val base = WakeMotionRepository.computeNextTriggerMillis(alarm) ?: System.currentTimeMillis()
            val target = base + addMinutes * 60_000L
            val cal = Calendar.getInstance().apply { timeInMillis = target }
            val updated = alarm.copy(
                isEnabled = true,
                isCompleted = false,
                snoozedUntilMillis = null,
                hour = cal.get(Calendar.HOUR_OF_DAY),
                minute = cal.get(Calendar.MINUTE),
                triggerEpochMillisOverride = if (alarm.recurrenceType == RecurrenceType.ONCE) target else null
            )
            repository.saveAlarm(updated)
            scheduler.scheduleAlarm(updated)
            _tickerMillis.value = System.currentTimeMillis()
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Rescheduled '${alarm.label}' +${addMinutes}m")
        }
    }

    fun snoozeAlarmCustom(
        alarm: AlarmEntity,
        customMinutes: Int? = null,
        untilTomorrow: Boolean = false,
        specificHourMinute: Pair<Int, Int>? = null
    ) {
        viewModelScope.launch {
            val target = scheduler.computeSnoozeTargetMillis(
                alarm = alarm,
                customMinutes = customMinutes,
                untilTomorrow = untilTomorrow,
                specificHourMinute = specificHourMinute
            )
            val nextCount = alarm.snoozeCountUsed + 1
            val updated = alarm.copy(
                isEnabled = true,
                isCompleted = false,
                snoozedUntilMillis = target,
                snoozeCountUsed = nextCount
            )
            repository.saveAlarm(updated)
            scheduler.scheduleSnoozeAt(alarm.id, target, nextCount)
            _tickerMillis.value = System.currentTimeMillis()
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Snoozed ${WakeMotionRepository.formatRemainingTime(target)}")
        }
    }

    fun createQuickTimerAlarm(durationSeconds: Int, title: String = "Countdown Timer") {
        viewModelScope.launch {
            val prefs = repository.getPreferencesSnapshot()
            val triggerAt = System.currentTimeMillis() + durationSeconds.coerceAtLeast(10) * 1000L
            val cal = Calendar.getInstance().apply { timeInMillis = triggerAt }
            val entity = AlarmEntity(
                label = title,
                category = AlarmCategory.TIMER,
                priority = ReminderPriority.HIGH,
                reminderType = ReminderType.COUNTDOWN,
                hour = cal.get(Calendar.HOUR_OF_DAY),
                minute = cal.get(Calendar.MINUTE),
                isEnabled = true,
                countdownSeconds = durationSeconds,
                triggerEpochMillisOverride = triggerAt,
                builtInRingtoneId = prefs.defaultBuiltInRingtoneId,
                volumePercent = prefs.defaultVolumePercent,
                vibrationPattern = prefs.defaultVibrationPattern,
                gradualVolume = prefs.defaultGradualVolume,
                dismissalMethod = DismissalMethod.TAP,
                fullScreenPreferred = prefs.defaultFullScreenPreferred
            )
            val id = repository.saveAlarm(entity)
            val res = scheduler.scheduleAlarm(entity.copy(id = id))
            handleScheduleFeedback(res, entity.copy(id = id))
            _tickerMillis.value = System.currentTimeMillis()
            WidgetUpdater.refreshAll(app)
        }
    }

    fun duplicateAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val newId = repository.duplicateAlarm(alarm)
            val copied = alarm.copy(id = newId)
            val result = scheduler.scheduleAlarm(copied)
            handleScheduleFeedback(result, copied)
            WidgetUpdater.refreshAll(app)
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        val activeSession = ActiveAlarmSessionHolder.session.value
        if (activeSession.isActive && activeSession.alarmId == alarm.id) {
            _messages.tryEmit("Finish or stop the active alarm before deleting it")
            return
        }
        viewModelScope.launch {
            scheduler.cancelAlarm(alarm.id)
            repository.deleteAlarm(alarm)
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Reminder deleted")
        }
    }

    // Notes & Checklists
    fun saveNote(note: NoteEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveNote(note)
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Note saved")
            onSaved(id)
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            if (note.isTrashed) {
                repository.deleteNote(note)
                _messages.tryEmit("Note permanently deleted")
            } else {
                repository.saveNote(note.copy(isTrashed = true, isPinned = false))
                _messages.tryEmit("Moved to Trash")
            }
            WidgetUpdater.refreshAll(app)
        }
    }

    fun restoreNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.saveNote(note.copy(isTrashed = false, isArchived = false))
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Note restored")
        }
    }

    fun toggleNotePinned(note: NoteEntity) {
        viewModelScope.launch {
            repository.saveNote(note.copy(isPinned = !note.isPinned, isArchived = false, isTrashed = false))
            WidgetUpdater.refreshAll(app)
        }
    }

    fun toggleNoteArchived(note: NoteEntity) {
        viewModelScope.launch {
            val arch = !note.isArchived
            repository.saveNote(note.copy(isArchived = arch, isPinned = if (arch) false else note.isPinned, isTrashed = false))
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit(if (arch) "Note archived" else "Note unarchived")
        }
    }

    fun batchArchiveNotes(targetNotes: List<NoteEntity>) {
        viewModelScope.launch {
            targetNotes.forEach { n -> repository.saveNote(n.copy(isArchived = true, isPinned = false, isTrashed = false)) }
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Archived ${targetNotes.size} notes")
        }
    }

    fun batchTrashNotes(targetNotes: List<NoteEntity>) {
        viewModelScope.launch {
            targetNotes.forEach { n ->
                if (n.isTrashed) repository.deleteNote(n)
                else repository.saveNote(n.copy(isTrashed = true, isPinned = false))
            }
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Updated ${targetNotes.size} notes")
        }
    }

    fun batchMoveToFolder(targetNotes: List<NoteEntity>, folderName: String) {
        viewModelScope.launch {
            targetNotes.forEach { n -> repository.saveNote(n.copy(folderName = folderName.trim())) }
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit(if (folderName.isBlank()) "Removed folder" else "Moved to '$folderName'")
        }
    }

    fun batchAddTag(targetNotes: List<NoteEntity>, tag: String) {
        val clean = tag.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            targetNotes.forEach { n ->
                val tags = (n.tagsList() + clean).distinct().joinToString(",")
                repository.saveNote(n.copy(tagsCsv = tags))
            }
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Tagged ${targetNotes.size} notes with #$clean")
        }
    }

    fun recordRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        viewModelScope.launch {
            repository.updatePreferences { prefs ->
                val list = prefs.recentSearchList().toMutableList()
                list.remove(clean)
                list.add(0, clean)
                prefs.copy(recentSearchesCsv = list.take(6).joinToString("|"))
            }
        }
    }

    fun toggleChecklistItem(note: NoteEntity, itemId: String) {
        viewModelScope.launch {
            val items = note.checklistItems().map { item ->
                if (item.id == itemId) item.copy(isChecked = !item.isChecked) else item
            }
            val updated = note.copy(checklistJson = Json.encodeToString(items))
            repository.saveNote(updated)
            WidgetUpdater.refreshAll(app)
        }
    }

    // Custom Ringtones
    fun importAudioUri(uri: Uri, onImported: (CustomRingtoneEntity) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val (name, durationMs) = previewController.probeAudioMetadata(uri)
            val entity = CustomRingtoneEntity(
                name = name.ifBlank { "Custom Sound" },
                uriString = uri.toString(),
                sourceType = RingtoneSourceType.CUSTOM_STORAGE,
                durationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs
            )
            val id = repository.saveCustomRingtone(entity)
            val saved = entity.copy(id = id)
            _messages.tryEmit("Imported '${saved.name}'")
            onImported(saved)
        }
    }

    fun importSystemSound(title: String, uriString: String, onImported: (CustomRingtoneEntity) -> Unit = {}) {
        viewModelScope.launch {
            val existing = customRingtones.value.firstOrNull { it.uriString == uriString }
            if (existing != null) {
                onImported(existing)
                return@launch
            }
            val (_, dur) = runCatching {
                previewController.probeAudioMetadata(Uri.parse(uriString))
            }.getOrDefault(title to 0L)
            val entity = CustomRingtoneEntity(
                name = title,
                uriString = uriString,
                sourceType = RingtoneSourceType.SYSTEM_RINGTONE,
                durationMs = dur,
                trimStartMs = 0L,
                trimEndMs = dur
            )
            val id = repository.saveCustomRingtone(entity)
            onImported(entity.copy(id = id))
        }
    }

    fun saveCustomRingtone(ringtone: CustomRingtoneEntity) {
        viewModelScope.launch {
            repository.saveCustomRingtone(ringtone)
        }
    }

    fun deleteCustomRingtone(ringtone: CustomRingtoneEntity) {
        viewModelScope.launch {
            repository.deleteCustomRingtone(ringtone)
            _messages.tryEmit("Removed '${ringtone.name}'")
        }
    }

    fun toggleFavoriteBuiltIn(builtInId: String) {
        viewModelScope.launch {
            repository.updatePreferences { prefs ->
                val current = prefs.favoriteBuiltInSet().toMutableSet()
                if (!current.add(builtInId)) current.remove(builtInId)
                prefs.copy(favoriteBuiltInRingtoneIds = current.joinToString(","))
            }
        }
    }

    fun recordRingtoneUsed(key: String) {
        viewModelScope.launch {
            repository.updatePreferences { prefs ->
                val list = prefs.recentRingtoneList().toMutableList()
                list.remove(key)
                list.add(0, key)
                prefs.copy(recentRingtoneIds = list.take(10).joinToString(","))
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("Alarm history cleared")
        }
    }

    fun rescheduleAllAlarms() {
        viewModelScope.launch {
            val results = scheduler.rescheduleAll(repository)
            val anyFailed = results.any { it is ScheduleResult.Failed || it is ScheduleResult.WarningFallback }
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit(
                if (anyFailed) "Some alarms scheduled with fallback — check Alarm Health"
                else "All enabled alarms verified and rescheduled"
            )
        }
    }

    fun triggerTestAlarm(overrideAlarm: AlarmEntity? = null) {
        val serviceIntent = Intent(app, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_START_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, -1L)
            putExtra(AlarmReceiver.EXTRA_IS_TEST, true)
            if (overrideAlarm != null) {
                putExtra(AlarmForegroundService.EXTRA_TEST_ALARM_JSON, Json.encodeToString(overrideAlarm))
            }
        }
        ContextCompat.startForegroundService(app, serviceIntent)
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch {
            val isAlarmActive = ActiveAlarmSessionHolder.session.value.isActive
            repository.updatePreferences { current ->
                val updated = transform(current)
                if (isAlarmActive) {
                    updated.copy(
                        defaultStrictMode = current.defaultStrictMode,
                        approvedRandomChallengesMask = current.approvedRandomChallengesMask
                    )
                } else {
                    updated
                }
            }
            WidgetUpdater.refreshAll(app)
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val res = repository.importBackupJson(rawJson)
            if (res.isSuccess) {
                scheduler.rescheduleAll(repository)
                WidgetUpdater.refreshAll(app)
                _messages.tryEmit("Restored ${res.getOrDefault(0)} alarms, notes, and settings")
            } else {
                _messages.tryEmit("Import failed: invalid backup JSON")
            }
        }
    }

    fun clearAllPersonalData() {
        viewModelScope.launch {
            alarms.value.forEach { scheduler.cancelAlarm(it.id) }
            repository.clearAllPersonalData()
            WidgetUpdater.refreshAll(app)
            _messages.tryEmit("All local WakeMotion data erased")
        }
    }

    override fun onCleared() {
        previewController.stop()
        super.onCleared()
    }

    private suspend fun handleScheduleFeedback(result: ScheduleResult, alarm: AlarmEntity) {
        when (result) {
            is ScheduleResult.Scheduled -> {
                _messages.tryEmit(
                    "${alarm.label} set ${WakeMotionRepository.formatRemainingTime(result.triggerAtMillis)}"
                )
            }
            is ScheduleResult.WarningFallback -> {
                repository.recordScheduleFailure(result.reason)
                _messages.tryEmit(result.reason)
            }
            is ScheduleResult.Failed -> {
                repository.recordScheduleFailure(result.reason)
                _messages.tryEmit(result.reason)
            }
            ScheduleResult.DisabledOrPassed -> Unit
        }
    }
}
