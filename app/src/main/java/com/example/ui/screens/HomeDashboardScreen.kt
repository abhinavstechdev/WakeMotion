package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Note
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmHealthStatus
import com.example.alarm.PermissionAuditReport
import com.example.data.local.AlarmEntity
import com.example.data.local.AppPreferences
import com.example.data.local.NoteEntity
import com.example.data.repository.WakeMotionRepository
import com.example.domain.model.AlarmStatsSummary
import com.example.ui.components.BentoCard
import com.example.ui.components.DotMatrixText
import com.example.ui.components.ExpandableCreationFab
import com.example.ui.components.FabMenuAction
import com.example.ui.components.StatusPill
import com.example.ui.components.WakeMotionLogoEmblem
import com.example.ui.components.challengeIconFor
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.sharedElementContainer
import com.example.ui.theme.staggeredEntrance
import java.time.LocalTime
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    alarms: List<AlarmEntity>,
    notes: List<NoteEntity>,
    historyCount: Int,
    nextAlarm: Pair<AlarmEntity, Long>?,
    stats: AlarmStatsSummary,
    preferences: AppPreferences,
    permissionReport: PermissionAuditReport,
    onOpenSettings: () -> Unit,
    onOpenAlarmsList: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenHistory: () -> Unit,
    onAddAlarm: () -> Unit,
    onAddQuickTimer: () -> Unit,
    onCreateNote: (Boolean) -> Unit,
    onEditAlarm: (Long) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onOpenChallenges: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenHealthCenter: () -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    var fabExpanded by remember { mutableStateOf(false) }

    val greeting = remember(preferences.userName) {
        val hour = LocalTime.now().hour
        val part = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
        "$part, ${preferences.userName}"
    }

    val activeAlarmCount = alarms.count { it.isEnabled && !it.isCompleted }
    val activeNotesCount = notes.count { !it.isArchived && !it.isTrashed }

    val animActiveAlarms by animateIntAsState(
        targetValue = activeAlarmCount,
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "dash_active_alarms"
    )
    val animStreak by animateIntAsState(
        targetValue = stats.currentStreakDays,
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "dash_streak"
    )
    val animNotes by animateIntAsState(
        targetValue = activeNotesCount,
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "dash_notes"
    )
    val animHistory by animateIntAsState(
        targetValue = historyCount,
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "dash_history"
    )
    val animCompleted by animateIntAsState(
        targetValue = stats.totalAlarmsCompleted,
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "dash_completed"
    )
    val animWeeklySuccess by animateIntAsState(
        targetValue = stats.weeklySuccessRatePercent,
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "dash_weekly"
    )

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        floatingActionButton = {
            ExpandableCreationFab(
                expanded = fabExpanded,
                onToggleExpanded = { fabExpanded = !fabExpanded },
                actions = listOf(
                    FabMenuAction(
                        label = "Text Note",
                        icon = Icons.AutoMirrored.Rounded.NoteAdd,
                        testTag = "fab_action_text_note",
                        onClick = {
                            fabExpanded = false
                            onCreateNote(false)
                        }
                    ),
                    FabMenuAction(
                        label = "Checklist",
                        icon = Icons.Rounded.Checklist,
                        testTag = "fab_action_checklist",
                        onClick = {
                            fabExpanded = false
                            onCreateNote(true)
                        }
                    ),
                    FabMenuAction(
                        label = "Alarm / Reminder",
                        icon = Icons.Rounded.AlarmAdd,
                        testTag = "fab_action_alarm",
                        onClick = {
                            fabExpanded = false
                            onAddAlarm()
                        }
                    ),
                    FabMenuAction(
                        label = "Quick Timer",
                        icon = Icons.Rounded.HourglassTop,
                        testTag = "fab_action_quick_timer",
                        onClick = {
                            fabExpanded = false
                            onAddQuickTimer()
                        }
                    )
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "header") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WakeMotionLogoEmblem(
                                size = 28.dp,
                                animateOrbit = nextAlarm != null
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "WakeMotion",
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("dashboard_settings_button")
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = palette.textPrimary)
                            }
                        }
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }

                // Hero Next Alarm Black Bento Card
                item(key = "hero_next_alarm") {
                    NextAlarmHeroCard(
                        nextAlarm = nextAlarm,
                        use24Hour = preferences.use24HourClock,
                        reducedMotion = preferences.reducedMotion,
                        onCardClick = {
                            if (nextAlarm != null) onEditAlarm(nextAlarm.first.id)
                            else onAddAlarm()
                        },
                        onToggle = { enabled ->
                            nextAlarm?.first?.let { onToggleAlarm(it, enabled) }
                        },
                        modifier = Modifier
                            .staggeredEntrance(0)
                            .sharedElementContainer("next_alarm_hero")
                    )
                }

                // Row 1: Reminders & Streak
                item(key = "row_alarms_streak") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .staggeredEntrance(1),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BentoCard(
                            onClick = onOpenAlarmsList,
                            reducedMotion = preferences.reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 132.dp)
                                .sharedElementContainer("nav_card_alarms")
                                .testTag("bento_alarms_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.Alarm, contentDescription = "Reminders & Alarms", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Reminders & Alarms", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Text("$animActiveAlarms active", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                }
                            }
                        }

                        BentoCard(
                            onClick = onOpenStats,
                            reducedMotion = preferences.reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 132.dp)
                                .sharedElementContainer("nav_card_streak")
                                .testTag("bento_streak_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Wake-up Streak", tint = palette.accentRed, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Wake-up Streak", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text("$animStreak", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("days", style = MaterialTheme.typography.bodyLarge, color = palette.textSecondary, modifier = Modifier.padding(bottom = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Row 2: Notes & Checklists + Alarm History
                item(key = "row_notes_history") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .staggeredEntrance(2),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BentoCard(
                            onClick = onOpenNotes,
                            reducedMotion = preferences.reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 126.dp)
                                .sharedElementContainer("nav_card_notes")
                                .testTag("bento_notes_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Note, contentDescription = "Notes & Checklists", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Notes & Lists", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text("$animNotes saved", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                }
                            }
                        }

                        BentoCard(
                            onClick = onOpenHistory,
                            reducedMotion = preferences.reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 126.dp)
                                .sharedElementContainer("nav_card_history")
                                .testTag("bento_history_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = "Alarm History", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Alarm History", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text("$animHistory events", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }

                // Row 3: Activity Stats & Challenges
                item(key = "row_stats_challenges") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .staggeredEntrance(3),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BentoCard(
                            onClick = onOpenStats,
                            reducedMotion = preferences.reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 120.dp)
                                .sharedElementContainer("nav_card_stats")
                                .testTag("bento_stats_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.BarChart, contentDescription = "Activity Stats", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Activity Stats", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text("$animCompleted completed", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                }
                            }
                        }

                        BentoCard(
                            onClick = onOpenChallenges,
                            reducedMotion = preferences.reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 120.dp)
                                .sharedElementContainer("nav_card_challenges")
                                .testTag("bento_challenges_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.GridView, contentDescription = "Challenges", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Challenges", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text("6 sensors + calibrate", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }

                // Row 4: Weekly Performance & Avg Dismissal Time
                item(key = "row_weekly_avg") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .staggeredEntrance(4),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BentoCard(
                            onClick = onOpenStats,
                            reducedMotion = preferences.reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 114.dp)
                                .testTag("bento_weekly_perf_card")
                        ) {
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                Icon(Icons.Rounded.TrendingUp, contentDescription = "Weekly Performance", tint = palette.accentRed, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Weekly Success", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Text("$animWeeklySuccess%", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                }
                            }
                        }

                        BentoCard(
                            onClick = onOpenStats,
                            reducedMotion = preferences.reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 114.dp)
                                .testTag("bento_avg_dismiss_card")
                        ) {
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                Icon(Icons.Rounded.Timer, contentDescription = "Average Dismissal Time", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Avg. Dismiss", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Text("${stats.averageDismissSeconds} s", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                }
                            }
                        }
                    }
                }

                // Alarm Reliability Status Bento Card
                item(key = "reliability_card") {
                    val (statusColor, statusBg) = when (permissionReport.overallHealth) {
                        AlarmHealthStatus.READY -> palette.successGreen to palette.successGreen.copy(alpha = 0.14f)
                        AlarmHealthStatus.NEEDS_ATTENTION -> palette.warningAmber to palette.warningAmber.copy(alpha = 0.14f)
                        AlarmHealthStatus.RESTRICTED -> palette.accentRed to palette.accentRedSoft
                    }

                    BentoCard(
                        onClick = onOpenHealthCenter,
                        reducedMotion = preferences.reducedMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(5)
                            .sharedElementContainer("nav_card_health")
                            .testTag("bento_reliability_card")
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.HealthAndSafety, contentDescription = "Alarm Reliability", tint = statusColor, modifier = Modifier.size(26.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Alarm Reliability", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text("${permissionReport.requiredConfiguredCount}/${permissionReport.requiredTotalCount} safeguards active", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            }
                            StatusPill(text = permissionReport.overallHealth.label, textColor = statusColor, backgroundColor = statusBg)
                        }
                    }
                }

                item(key = "fab_bottom_clearance") {
                    Spacer(modifier = Modifier.height(74.dp))
                }
            }

            // Dismiss backdrop scrim for expandable FAB
            AnimatedVisibility(
                visible = fabExpanded,
                enter = fadeIn(motion.uiTween(motion.menuExpandMs)),
                exit = fadeOut(motion.uiTween(motion.buttonFeedbackMs))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.34f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { fabExpanded = false }
                        )
                )
            }
        }
    }
}

@Composable
private fun NextAlarmHeroCard(
    nextAlarm: Pair<AlarmEntity, Long>?,
    use24Hour: Boolean,
    reducedMotion: Boolean,
    onCardClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current

    val dotPulseScale = if (nextAlarm != null && motion.allowAmbient) {
        val infinite = rememberInfiniteTransition(label = "next_alarm_dot")
        val p by infinite.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "dot_scale"
        )
        p
    } else 1f

    val dotPulseAlpha = if (nextAlarm != null && motion.allowAmbient) {
        val infinite = rememberInfiniteTransition(label = "next_alarm_alpha")
        val a by infinite.animateFloat(
            initialValue = 0.65f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "dot_alpha"
        )
        a
    } else 1f

    BentoCard(
        onClick = onCardClick,
        containerColor = palette.heroDarkCard,
        cornerRadius = 26.dp,
        reducedMotion = reducedMotion,
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_next_alarm_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .scale(dotPulseScale)
                            .alpha(dotPulseAlpha)
                            .clip(CircleShape)
                            .background(if (nextAlarm != null) palette.accentRed else Color(0xFF55555D))
                    )
                    Text("NEXT ALARM", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9E9EA6))
                }
                if (nextAlarm != null) {
                    AnimatedContent(
                        targetState = WakeMotionRepository.formatRemainingTime(nextAlarm.second),
                        transitionSpec = motion.subtleContentTransform(),
                        label = "hero_remaining"
                    ) { remText ->
                        Text(
                            text = remText,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accentRed
                        )
                    }
                }
            }

            if (nextAlarm != null) {
                val (alarm, _) = nextAlarm
                val timeText = formatAlarmTime(alarm.hour, alarm.minute, use24Hour)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AnimatedContent(
                        targetState = timeText,
                        transitionSpec = motion.subtleContentTransform(),
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        label = "hero_clock"
                    ) { t ->
                        DotMatrixText(
                            text = t,
                            dotSize = 5.5.dp,
                            dotSpacing = 2.dp,
                            charSpacing = 6.dp,
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    DotMatrixText(
                        text = ">",
                        dotSize = 3.dp,
                        dotSpacing = 1.5.dp,
                        charSpacing = 0.dp,
                        color = Color(0xFF888890)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = challengeIconFor(alarm.challengeType),
                        contentDescription = alarm.challengeType.title,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${alarm.label} · ${alarm.dismissalMethod.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD0D0D6),
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = alarm.isEnabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = palette.accentRed,
                            uncheckedThumbColor = Color(0xFFB0B0B6),
                            uncheckedTrackColor = Color(0xFF2B2B30)
                        ),
                        modifier = Modifier.testTag("next_alarm_toggle_switch")
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DotMatrixText(
                        text = "--:--",
                        dotSize = 5.dp,
                        dotSpacing = 2.dp,
                        charSpacing = 5.dp,
                        color = Color(0xFF66666D)
                    )
                    Text(
                        text = "No active alarms scheduled. Use + to create an alarm or note.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB0B0B8)
                    )
                }
            }
        }
    }
}

fun formatAlarmTime(hour24: Int, minute: Int, use24Hour: Boolean): String {
    return if (use24Hour) {
        String.format(Locale.getDefault(), "%02d:%02d", hour24, minute)
    } else {
        val h12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        String.format(Locale.getDefault(), "%02d:%02d", h12, minute)
    }
}

fun formatAmPmSuffix(hour24: Int): String = if (hour24 < 12) "AM" else "PM"
