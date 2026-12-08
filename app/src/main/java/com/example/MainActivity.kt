@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.ChallengeType
import com.example.domain.model.ReminderType
import com.example.ui.components.DotMatrixText
import com.example.ui.components.MainNavTab
import com.example.ui.components.MotionBottomNavigationBar
import com.example.ui.components.WakeMotionLogoEmblem
import com.example.ui.navigation.WakeMotionRoute
import com.example.ui.screens.AlarmEditorScreen
import com.example.ui.screens.AlarmHealthCenterScreen
import com.example.ui.screens.AlarmHistoryScreen
import com.example.ui.screens.AlarmsListScreen
import com.example.ui.screens.ChallengePracticeScreen
import com.example.ui.screens.ChallengesScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PermissionSetupScreen
import com.example.ui.screens.ProgressStatsScreen
import com.example.ui.screens.SensorDiagnosticsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WakeUpVerificationScreen
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalNavAnimatedVisibilityScope
import com.example.ui.theme.LocalSharedTransitionScope
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.NothingDotLoader
import com.example.ui.theme.NothingSnackbarBanner
import com.example.ui.theme.WakeMotionTheme
import com.example.ui.viewmodel.WakeMotionViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private var latestIntentState by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        latestIntentState = intent

        setContent {
            val viewModel: WakeMotionViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            WakeMotionTheme(
                themeMode = preferences.themeMode,
                preferences = preferences
            ) {
                WakeMotionNavRoot(
                    viewModel = viewModel,
                    latestIntent = latestIntentState
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntentState = intent
    }

    companion object {
        const val EXTRA_WIDGET_ROUTE = "extra_widget_route"
        const val EXTRA_OPEN_NOTE_ID = "extra_open_note_id"
        const val WIDGET_ROUTE_ADD_ALARM = "add_alarm"
        const val WIDGET_ROUTE_QUICK_TIMER = "quick_timer"
        const val WIDGET_ROUTE_REMINDERS = "reminders"
        const val WIDGET_ROUTE_NOTES = "notes"
        const val WIDGET_ROUTE_STATS = "stats"
        const val WIDGET_ROUTE_HEALTH = "health"
    }
}

@Composable
private fun WakeMotionNavRoot(
    viewModel: WakeMotionViewModel,
    latestIntent: Intent?
) {
    val navController = rememberNavController()
    val preferencesLoaded by viewModel.initialPreferencesLoaded.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val customRingtones by viewModel.customRingtones.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val permissionReport by viewModel.permissionReport.collectAsStateWithLifecycle()
    val nextAlarm by viewModel.nextAlarm.collectAsStateWithLifecycle()
    val activeAlarmSession by viewModel.activeAlarmSession.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val motion = LocalMotionSpec.current
    val palette = LocalWakePalette.current

    var appUnlocked by rememberSaveable { mutableStateOf(false) }
    var lastNavTapMillis by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero artificial delay launch reveal until DataStore emits initial preferences snapshot
    AnimatedContent(
        targetState = preferencesLoaded,
        transitionSpec = {
            if (!motion.isAnimated) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            else fadeIn(tween(motion.screenTransitionMs)) togetherWith fadeOut(tween((motion.screenTransitionMs * 0.7f).roundToInt()))
        },
        label = "launch_reveal"
    ) { loaded ->
        if (!loaded) {
            LaunchBrandOverlay()
            return@AnimatedContent
        }

        val needsAppLock = preferences.appLockPin.isNotBlank() && !appUnlocked
        if (needsAppLock) {
            AppPinLockGate(
                expectedPin = preferences.appLockPin,
                onUnlocked = { appUnlocked = true }
            )
            return@AnimatedContent
        }

        val initialAction = latestIntent?.getStringExtra(MainActivity.EXTRA_WIDGET_ROUTE)
        val initialNoteId = latestIntent?.getLongExtra(MainActivity.EXTRA_OPEN_NOTE_ID, -1L) ?: -1L

        val startDestination: WakeMotionRoute = remember {
            when {
                !preferences.onboardingCompleted -> WakeMotionRoute.Onboarding
                !preferences.permissionsSetupCompleted -> WakeMotionRoute.PermissionSetup(fromSettings = false)
                initialAction == MainActivity.WIDGET_ROUTE_ADD_ALARM -> WakeMotionRoute.AlarmEditor(0L)
                initialAction == MainActivity.WIDGET_ROUTE_QUICK_TIMER ->
                    WakeMotionRoute.AlarmEditor(0L, initialReminderTypeName = ReminderType.COUNTDOWN.name)
                initialAction == MainActivity.WIDGET_ROUTE_REMINDERS -> WakeMotionRoute.AlarmsList
                initialAction == MainActivity.WIDGET_ROUTE_NOTES -> {
                    if (initialNoteId > 0L) WakeMotionRoute.NoteEditor(initialNoteId) else WakeMotionRoute.NotesList
                }
                initialAction == MainActivity.WIDGET_ROUTE_STATS -> WakeMotionRoute.ProgressStats
                initialAction == MainActivity.WIDGET_ROUTE_HEALTH -> WakeMotionRoute.AlarmHealth
                else -> WakeMotionRoute.Dashboard
            }
        }

        LaunchedEffect(latestIntent) {
            if (!preferences.onboardingCompleted || !preferences.permissionsSetupCompleted) return@LaunchedEffect
            val action = latestIntent?.getStringExtra(MainActivity.EXTRA_WIDGET_ROUTE) ?: return@LaunchedEffect
            val openNote = latestIntent.getLongExtra(MainActivity.EXTRA_OPEN_NOTE_ID, -1L)
            when (action) {
                MainActivity.WIDGET_ROUTE_ADD_ALARM -> navController.navigate(WakeMotionRoute.AlarmEditor(0L)) { launchSingleTop = true }
                MainActivity.WIDGET_ROUTE_QUICK_TIMER -> navController.navigate(
                    WakeMotionRoute.AlarmEditor(0L, initialReminderTypeName = ReminderType.COUNTDOWN.name)
                ) { launchSingleTop = true }
                MainActivity.WIDGET_ROUTE_REMINDERS -> navController.navigate(WakeMotionRoute.AlarmsList) { launchSingleTop = true }
                MainActivity.WIDGET_ROUTE_NOTES -> {
                    if (openNote > 0L) navController.navigate(WakeMotionRoute.NoteEditor(openNote)) { launchSingleTop = true }
                    else navController.navigate(WakeMotionRoute.NotesList) { launchSingleTop = true }
                }
                MainActivity.WIDGET_ROUTE_STATS -> navController.navigate(WakeMotionRoute.ProgressStats) { launchSingleTop = true }
                MainActivity.WIDGET_ROUTE_HEALTH -> navController.navigate(WakeMotionRoute.AlarmHealth) { launchSingleTop = true }
            }
        }

        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        val activeBottomTab: MainNavTab? = when {
            currentDestination?.hasRoute<WakeMotionRoute.Dashboard>() == true -> MainNavTab.HOME
            currentDestination?.hasRoute<WakeMotionRoute.NotesList>() == true -> MainNavTab.NOTES
            currentDestination?.hasRoute<WakeMotionRoute.AlarmsList>() == true -> MainNavTab.REMINDERS
            currentDestination?.hasRoute<WakeMotionRoute.Challenges>() == true -> MainNavTab.CHALLENGES
            currentDestination?.hasRoute<WakeMotionRoute.Settings>() == true -> MainNavTab.SETTINGS
            else -> null
        }

        fun guardedNavigate(route: WakeMotionRoute, asRootTab: Boolean = false) {
            val now = System.currentTimeMillis()
            if (now - lastNavTapMillis < 180L) return
            lastNavTapMillis = now
            if (asRootTab) {
                navController.navigate(route) {
                    popUpTo(WakeMotionRoute.Dashboard) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            } else {
                navController.navigate(route) { launchSingleTop = true }
            }
        }

        Scaffold(
            containerColor = palette.background,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    NothingSnackbarBanner(message = data.visuals.message)
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = activeBottomTab != null,
                    enter = if (!motion.isAnimated) androidx.compose.animation.EnterTransition.None
                    else fadeIn(tween(motion.bottomSheetMs)) + slideInVertically(tween(motion.bottomSheetMs)) { it },
                    exit = if (!motion.isAnimated) androidx.compose.animation.ExitTransition.None
                    else fadeOut(tween(motion.buttonFeedbackMs)) + slideOutVertically(tween(motion.buttonFeedbackMs)) { it }
                ) {
                    MotionBottomNavigationBar(
                        selectedTab = activeBottomTab ?: MainNavTab.HOME,
                        onSelectTab = { tab ->
                            val route = when (tab) {
                                MainNavTab.HOME -> WakeMotionRoute.Dashboard
                                MainNavTab.NOTES -> WakeMotionRoute.NotesList
                                MainNavTab.REMINDERS -> WakeMotionRoute.AlarmsList
                                MainNavTab.CHALLENGES -> WakeMotionRoute.Challenges
                                MainNavTab.SETTINGS -> WakeMotionRoute.Settings
                            }
                            guardedNavigate(route, asRootTab = true)
                        }
                    )
                }
            }
        ) { innerPadding ->
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = startDestination,
                            enterTransition = { motion.screenEnterForward() },
                            exitTransition = { motion.screenExitForward() },
                            popEnterTransition = { motion.screenPopEnter() },
                            popExitTransition = { motion.screenPopExit() }
                        ) {
                            composable<WakeMotionRoute.Onboarding> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    OnboardingScreen(
                                        reducedMotion = preferences.reducedMotion,
                                        onGetStarted = {
                                            viewModel.markOnboardingCompleted()
                                            navController.navigate(WakeMotionRoute.PermissionSetup(fromSettings = false)) {
                                                popUpTo(WakeMotionRoute.Onboarding) { inclusive = true }
                                            }
                                        },
                                        onTryChallenge = {
                                            guardedNavigate(WakeMotionRoute.ChallengePractice(ChallengeType.RUN.name))
                                        }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.PermissionSetup> { backStack ->
                                val route = backStack.toRoute<WakeMotionRoute.PermissionSetup>()
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    PermissionSetupScreen(
                                        report = permissionReport,
                                        fromSettings = route.fromSettings,
                                        reducedMotion = preferences.reducedMotion,
                                        onRefreshPermissions = { viewModel.refreshPermissions() },
                                        onTestAlarm = { viewModel.triggerTestAlarm() },
                                        onCompleteSetup = {
                                            viewModel.markPermissionsSetupCompleted()
                                            navController.navigate(WakeMotionRoute.Dashboard) {
                                                popUpTo(0) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.Dashboard> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    HomeDashboardScreen(
                                        alarms = alarms,
                                        notes = notes,
                                        historyCount = history.size,
                                        nextAlarm = nextAlarm,
                                        stats = stats,
                                        preferences = preferences,
                                        permissionReport = permissionReport,
                                        onOpenSettings = { guardedNavigate(WakeMotionRoute.Settings, asRootTab = true) },
                                        onOpenAlarmsList = { guardedNavigate(WakeMotionRoute.AlarmsList, asRootTab = true) },
                                        onOpenNotes = { guardedNavigate(WakeMotionRoute.NotesList, asRootTab = true) },
                                        onOpenHistory = { guardedNavigate(WakeMotionRoute.AlarmHistory) },
                                        onAddAlarm = { guardedNavigate(WakeMotionRoute.AlarmEditor(0L)) },
                                        onAddQuickTimer = {
                                            guardedNavigate(
                                                WakeMotionRoute.AlarmEditor(0L, initialReminderTypeName = ReminderType.COUNTDOWN.name)
                                            )
                                        },
                                        onCreateNote = { asChecklist ->
                                            guardedNavigate(WakeMotionRoute.NoteEditor(0L, initialChecklist = asChecklist))
                                        },
                                        onEditAlarm = { id -> guardedNavigate(WakeMotionRoute.AlarmEditor(id)) },
                                        onToggleAlarm = { alarm, enabled -> viewModel.toggleAlarm(alarm, enabled) },
                                        onOpenChallenges = { guardedNavigate(WakeMotionRoute.Challenges, asRootTab = true) },
                                        onOpenStats = { guardedNavigate(WakeMotionRoute.ProgressStats) },
                                        onOpenHealthCenter = { guardedNavigate(WakeMotionRoute.AlarmHealth) }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.AlarmsList> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    AlarmsListScreen(
                                        alarms = alarms,
                                        notes = notes,
                                        preferences = preferences,
                                        onBack = { navController.popBackStack() },
                                        onAddAlarm = { guardedNavigate(WakeMotionRoute.AlarmEditor(0L)) },
                                        onEditAlarm = { id -> guardedNavigate(WakeMotionRoute.AlarmEditor(id)) },
                                        onToggleAlarm = { alarm, enabled -> viewModel.toggleAlarm(alarm, enabled) },
                                        onCompleteAlarm = { alarm -> viewModel.markAlarmCompleted(alarm) },
                                        onReschedulePlus1h = { alarm -> viewModel.rescheduleAlarmByMinutes(alarm, 60) },
                                        onDuplicateAlarm = { alarm -> viewModel.duplicateAlarm(alarm) },
                                        onDeleteAlarm = { alarm -> viewModel.deleteAlarm(alarm) },
                                        onCreateQuickTimer = { secs, title -> viewModel.createQuickTimerAlarm(secs, title) },
                                        onOpenHistory = { guardedNavigate(WakeMotionRoute.AlarmHistory) },
                                        activeRingingAlarmId = if (activeAlarmSession.isActive) activeAlarmSession.alarmId else null
                                    )
                                }
                            }

                            composable<WakeMotionRoute.AlarmEditor>(
                                enterTransition = { motion.modalEnter() },
                                popExitTransition = { motion.modalExit() }
                            ) { backStack ->
                                val route = backStack.toRoute<WakeMotionRoute.AlarmEditor>()
                                val existing = alarms.firstOrNull { it.id == route.alarmId }
                                val initType = route.initialReminderTypeName?.let { name ->
                                    ReminderType.entries.firstOrNull { it.name == name }
                                }
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    AlarmEditorScreen(
                                        existingAlarm = existing,
                                        preselectedNoteId = route.preselectedNoteId,
                                        initialReminderType = initType,
                                        notes = notes,
                                        customRingtones = customRingtones,
                                        preferences = preferences,
                                        sensorAvailability = viewModel.sensorAvailability,
                                        previewController = viewModel.previewController,
                                        onImportAudioUri = { uri, cb -> viewModel.importAudioUri(uri, cb) },
                                        onImportSystemSound = { title, uriStr, cb -> viewModel.importSystemSound(title, uriStr, cb) },
                                        onSaveCustomRingtone = { viewModel.saveCustomRingtone(it) },
                                        onDeleteCustomRingtone = { viewModel.deleteCustomRingtone(it) },
                                        onToggleFavoriteBuiltIn = { viewModel.toggleFavoriteBuiltIn(it) },
                                        onTestAlarmConfig = { cfg -> viewModel.triggerTestAlarm(cfg) },
                                        onBack = { navController.popBackStack() },
                                        onSave = { entity ->
                                            viewModel.saveAlarm(entity) {
                                                navController.popBackStack()
                                            }
                                        },
                                        isActiveAlarmLock = activeAlarmSession.isActive
                                    )
                                }
                            }

                            composable<WakeMotionRoute.NotesList> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    NotesListScreen(
                                        notes = notes,
                                        alarms = alarms,
                                        preferences = preferences,
                                        onBack = { navController.popBackStack() },
                                        onCreateNote = { asChecklist ->
                                            guardedNavigate(WakeMotionRoute.NoteEditor(0L, initialChecklist = asChecklist))
                                        },
                                        onCreateReminder = { guardedNavigate(WakeMotionRoute.AlarmEditor(0L)) },
                                        onEditNote = { id -> guardedNavigate(WakeMotionRoute.NoteEditor(id)) },
                                        onTogglePin = { viewModel.toggleNotePinned(it) },
                                        onToggleArchive = { viewModel.toggleNoteArchived(it) },
                                        onDeleteNote = { viewModel.deleteNote(it) },
                                        onRestoreNote = { viewModel.restoreNote(it) },
                                        onBatchArchive = { viewModel.batchArchiveNotes(it) },
                                        onBatchTrash = { viewModel.batchTrashNotes(it) },
                                        onBatchMoveFolder = { list, f -> viewModel.batchMoveToFolder(list, f) },
                                        onBatchAddTag = { list, t -> viewModel.batchAddTag(list, t) },
                                        onToggleGridMode = { grid -> viewModel.updatePreferences { p -> p.copy(noteGridView = grid) } },
                                        onRecordSearch = { q -> viewModel.recordRecentSearch(q) }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.NoteEditor>(
                                enterTransition = { motion.modalEnter() },
                                popExitTransition = { motion.modalExit() }
                            ) { backStack ->
                                val route = backStack.toRoute<WakeMotionRoute.NoteEditor>()
                                val existing = notes.firstOrNull { it.id == route.noteId }
                                val linked = alarms.filter { it.noteId == route.noteId && route.noteId > 0L }
                                val existingFolders = remember(notes) {
                                    notes.map { it.folderName }.filter { it.isNotBlank() }.distinct()
                                }
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    NoteEditorScreen(
                                        noteId = route.noteId,
                                        existingNote = existing,
                                        initialChecklist = route.initialChecklist,
                                        linkedAlarms = linked,
                                        availableFolders = existingFolders,
                                        appLockPin = preferences.appLockPin,
                                        use24Hour = preferences.use24HourClock,
                                        onBack = { navController.popBackStack() },
                                        onSaveNote = { entity, popAfter ->
                                            viewModel.saveNote(entity) { savedId ->
                                                if (popAfter) {
                                                    navController.popBackStack()
                                                } else if (route.noteId == 0L) {
                                                    navController.navigate(WakeMotionRoute.NoteEditor(savedId)) {
                                                        popUpTo(WakeMotionRoute.NoteEditor(0L)) { inclusive = true }
                                                    }
                                                }
                                            }
                                        },
                                        onAddReminderForNote = { nid ->
                                            guardedNavigate(WakeMotionRoute.AlarmEditor(0L, preselectedNoteId = nid))
                                        },
                                        onEditAlarm = { aid -> guardedNavigate(WakeMotionRoute.AlarmEditor(aid)) },
                                        onToggleAlarm = { alarm, enabled -> viewModel.toggleAlarm(alarm, enabled) }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.AlarmHistory> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    AlarmHistoryScreen(
                                        history = history,
                                        preferences = preferences,
                                        onClearHistory = { viewModel.clearHistory() },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.Challenges> {
                                val activeType = nextAlarm?.first?.challengeType ?: ChallengeType.RUN
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    ChallengesScreen(
                                        selectedChallenge = activeType,
                                        sensorAvailability = viewModel.sensorAvailability,
                                        reducedMotion = preferences.reducedMotion,
                                        onBack = { navController.popBackStack() },
                                        onSelectForPractice = { type ->
                                            guardedNavigate(WakeMotionRoute.ChallengePractice(type.name))
                                        }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.ChallengePractice> { backStack ->
                                val route = backStack.toRoute<WakeMotionRoute.ChallengePractice>()
                                val type = ChallengeType.entries.firstOrNull { it.name == route.challengeName } ?: ChallengeType.RUN
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    ChallengePracticeScreen(
                                        challengeType = type,
                                        preferences = preferences,
                                        sensorAvailability = viewModel.sensorAvailability,
                                        onUpdateSensitivity = { t, sens ->
                                            viewModel.updatePreferences { p ->
                                                when (t) {
                                                    ChallengeType.SHAKE -> p.copy(shakeSensitivity = sens)
                                                    ChallengeType.WALK -> p.copy(walkSensitivity = sens)
                                                    ChallengeType.RUN -> p.copy(runSensitivity = sens)
                                                    ChallengeType.JUMP -> p.copy(jumpSensitivity = sens)
                                                    ChallengeType.SQUAT -> p.copy(squatSensitivity = sens)
                                                    ChallengeType.STAIRS -> p.copy(stairsSensitivity = sens)
                                                    else -> p
                                                }
                                            }
                                        },
                                        onSaveCalibrationProfile = { profile ->
                                            viewModel.updatePreferences { p -> p.withCalibrationProfile(profile) }
                                        },
                                        onResetCalibration = { targetType ->
                                            viewModel.updatePreferences { p ->
                                                val cleared = p.withoutCalibration(targetType)
                                                when (targetType) {
                                                    ChallengeType.SHAKE -> cleared.copy(shakeSensitivity = 1.0f)
                                                    ChallengeType.WALK -> cleared.copy(walkSensitivity = 1.0f)
                                                    ChallengeType.RUN -> cleared.copy(runSensitivity = 1.0f)
                                                    ChallengeType.JUMP -> cleared.copy(jumpSensitivity = 1.0f)
                                                    ChallengeType.SQUAT -> cleared.copy(squatSensitivity = 1.0f)
                                                    ChallengeType.STAIRS -> cleared.copy(stairsSensitivity = 1.0f)
                                                    else -> cleared
                                                }
                                            }
                                        },
                                        onSwitchChallenge = { alt ->
                                            navController.navigate(WakeMotionRoute.ChallengePractice(alt.name)) {
                                                popUpTo(WakeMotionRoute.ChallengePractice(type.name)) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.ProgressStats> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    ProgressStatsScreen(
                                        stats = stats,
                                        selectedPeriod = selectedPeriod,
                                        reducedMotion = preferences.reducedMotion,
                                        onSelectPeriod = { viewModel.selectStatsPeriod(it) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.AlarmHealth> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    AlarmHealthCenterScreen(
                                        report = permissionReport,
                                        sensorAvailability = viewModel.sensorAvailability,
                                        nextAlarm = nextAlarm,
                                        customRingtones = customRingtones,
                                        preferences = preferences,
                                        onRepairPermissions = {
                                            guardedNavigate(WakeMotionRoute.PermissionSetup(fromSettings = true))
                                        },
                                        onRescheduleAll = { viewModel.rescheduleAllAlarms() },
                                        onTestAlarm = { viewModel.triggerTestAlarm() },
                                        onOpenHistory = { guardedNavigate(WakeMotionRoute.AlarmHistory) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.SensorDiagnostics> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    SensorDiagnosticsScreen(
                                        preferences = preferences,
                                        sensorAvailability = viewModel.sensorAvailability,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable<WakeMotionRoute.Settings> {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    SettingsScreen(
                                        preferences = preferences,
                                        permissionReport = permissionReport,
                                        onUpdatePreferences = { transform -> viewModel.updatePreferences(transform) },
                                        onOpenPermissions = {
                                            guardedNavigate(WakeMotionRoute.PermissionSetup(fromSettings = true))
                                        },
                                        onOpenHealthCenter = { guardedNavigate(WakeMotionRoute.AlarmHealth) },
                                        onOpenHistory = { guardedNavigate(WakeMotionRoute.AlarmHistory) },
                                        onOpenCalibration = {
                                            guardedNavigate(WakeMotionRoute.ChallengePractice(ChallengeType.SQUAT.name))
                                        },
                                        onOpenSensorDiagnostics = {
                                            guardedNavigate(WakeMotionRoute.SensorDiagnostics)
                                        },
                                        onTestAlarm = { viewModel.triggerTestAlarm() },
                                        onExportJson = { viewModel.exportBackupJson() },
                                        onImportJson = { raw -> viewModel.importBackupJson(raw) },
                                        onClearAllData = {
                                            viewModel.clearAllPersonalData()
                                            navController.navigate(WakeMotionRoute.Onboarding) {
                                                popUpTo(0) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() },
                                        isAlarmActive = activeAlarmSession.isActive
                                    )
                                }
                            }

                            composable<WakeMotionRoute.WakeUpVerification> { backStack ->
                                val route = backStack.toRoute<WakeMotionRoute.WakeUpVerification>()
                                val activityContext = androidx.compose.ui.platform.LocalContext.current
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    WakeUpVerificationScreen(
                                        responseSeconds = preferences.verificationResponseSeconds,
                                        attempt = route.attempt,
                                        onConfirmAwake = {
                                            com.example.alarm.AlarmForegroundService.confirmAwake(activityContext)
                                            navController.popBackStack()
                                        },
                                        onTimeoutFollowUp = {
                                            val followIntent = Intent(
                                                activityContext,
                                                com.example.alarm.AlarmForegroundService::class.java
                                            ).apply {
                                                action = com.example.alarm.AlarmForegroundService.ACTION_START_ALARM
                                                putExtra(com.example.alarm.AlarmReceiver.EXTRA_ALARM_ID, route.alarmId)
                                                putExtra(com.example.alarm.AlarmReceiver.EXTRA_IS_VERIFICATION, true)
                                                putExtra(com.example.alarm.AlarmReceiver.EXTRA_VERIFY_ATTEMPT, route.attempt)
                                            }
                                            androidx.core.content.ContextCompat.startForegroundService(activityContext, followIntent)
                                        }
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
private fun LaunchBrandOverlay() {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }

    val reveal by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.15f,
        animationSpec = motion.uiTween(motion.screenTransitionMs),
        label = "launch_dot_reveal"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            WakeMotionLogoEmblem(size = 44.dp, animateOrbit = true)
            DotMatrixText(
                text = "WAKEMOTION.",
                dotSize = 3.5.dp,
                dotSpacing = 1.6.dp,
                charSpacing = 4.dp,
                color = palette.textPrimary,
                accentLastDotColor = palette.accentRed,
                revealProgress = reveal
            )
            NothingDotLoader(active = true)
        }
    }
}

@Composable
fun AppPinLockGate(
    expectedPin: String,
    onUnlocked: () -> Unit,
    title: String = "Enter PIN to Unlock"
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var entered by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    val shakeOffset = remember { Animatable(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.accentRed, modifier = Modifier.size(34.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            ) {
                repeat(4) { idx ->
                    val filled = idx < entered.length
                    val dotScale by animateFloatAsState(
                        targetValue = if (filled && motion.isAnimated) 1.25f else 1f,
                        animationSpec = motion.snappySpring(),
                        label = "pin_dot_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .size((14 * dotScale).dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isError -> palette.accentRed
                                    filled -> palette.textPrimary
                                    else -> palette.borderSubtle
                                }
                            )
                    )
                }
            }

            if (isError) {
                Text("Incorrect PIN", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "<")
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(modifier = Modifier.size(68.dp))
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = palette.cardSecondary,
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isError = false
                                            if (key == "<") {
                                                if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                            } else if (entered.length < 4) {
                                                val next = entered + key
                                                entered = next
                                                if (next.length == 4) {
                                                    if (next == expectedPin) {
                                                        onUnlocked()
                                                    } else {
                                                        isError = true
                                                        entered = ""
                                                        if (motion.isAnimated && !motion.reducedMotion) {
                                                            scope.launch {
                                                                listOf(-18f, 18f, -12f, 12f, 0f).forEach { target ->
                                                                    shakeOffset.animateTo(target, tween(45))
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "<") {
                                            Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = palette.textPrimary)
                                        } else {
                                            Text(key, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, color = palette.textPrimary)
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
}
