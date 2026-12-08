package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface WakeMotionRoute {
    @Serializable data object Onboarding : WakeMotionRoute
    @Serializable data class PermissionSetup(val fromSettings: Boolean = false) : WakeMotionRoute
    @Serializable data object Dashboard : WakeMotionRoute
    @Serializable data object AlarmsList : WakeMotionRoute
    @Serializable data class AlarmEditor(
        val alarmId: Long = 0L,
        val preselectedNoteId: Long = -1L,
        val initialReminderTypeName: String? = null
    ) : WakeMotionRoute
    @Serializable data object NotesList : WakeMotionRoute
    @Serializable data class NoteEditor(
        val noteId: Long = 0L,
        val initialChecklist: Boolean = false
    ) : WakeMotionRoute
    @Serializable data object AlarmHistory : WakeMotionRoute
    @Serializable data object Challenges : WakeMotionRoute
    @Serializable data class ChallengePractice(val challengeName: String) : WakeMotionRoute
    @Serializable data object ProgressStats : WakeMotionRoute
    @Serializable data object AlarmHealth : WakeMotionRoute
    @Serializable data object SensorDiagnostics : WakeMotionRoute
    @Serializable data object Settings : WakeMotionRoute
    @Serializable data class WakeUpVerification(val alarmId: Long = -1L, val attempt: Int = 1) : WakeMotionRoute
}
