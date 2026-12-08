package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.AppPreferences
import com.example.domain.model.AlarmOutcome
import com.example.ui.components.AutoScrollSelectionRow
import com.example.ui.components.BentoCard
import com.example.ui.components.DotMatrixText
import com.example.ui.components.NothingSelectionChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.AnimatedNothingDialog
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlarmHistoryScreen(
    history: List<AlarmHistoryEntity>,
    preferences: AppPreferences,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    var outcomeFilter by remember { mutableStateOf<AlarmOutcome?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filtered = remember(history, outcomeFilter) {
        if (outcomeFilter == null) history else history.filter { it.outcome == outcomeFilter }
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    DotMatrixText(
                        text = "HISTORY.",
                        dotSize = 3.dp,
                        dotSpacing = 1.2.dp,
                        charSpacing = 3.5.dp,
                        color = palette.textPrimary,
                        accentLastDotColor = palette.accentRed
                    )
                }
                if (history.isNotEmpty()) {
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear History", tint = palette.accentRed)
                    }
                }
            }

            val filterOptions = remember { listOf<AlarmOutcome?>(null) + AlarmOutcome.entries }
            AutoScrollSelectionRow(
                items = filterOptions,
                selectedIndex = filterOptions.indexOf(outcomeFilter).coerceAtLeast(0),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 2.dp),
                key = { _, out -> out?.name ?: "ALL" }
            ) { _, out ->
                NothingSelectionChip(
                    selected = outcomeFilter == out,
                    onClick = { outcomeFilter = if (out != null && outcomeFilter == out) null else out },
                    label = if (out == null) "All (${history.size})" else out.displayLabel()
                )
            }

            Text(
                text = "Auto-retention: ${preferences.historyRetentionDays} days",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(52.dp))
                        Text("No alarm events recorded yet", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        Text(
                            "Completed, dismissed, snoozed, missed, and failed triggers appear here with delivery latency.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val (badgeColor, badgeBg) = when (item.outcome) {
                            AlarmOutcome.COMPLETED, AlarmOutcome.DISMISSED -> palette.successGreen to palette.successGreen.copy(alpha = 0.14f)
                            AlarmOutcome.CHALLENGE_SWITCHED -> Color(0xFF4C8DFF) to Color(0xFF4C8DFF).copy(alpha = 0.14f)
                            AlarmOutcome.ORDINARY_BYPASSED, AlarmOutcome.SNOOZED -> palette.warningAmber to palette.warningAmber.copy(alpha = 0.15f)
                            AlarmOutcome.MISSED, AlarmOutcome.FAILED, AlarmOutcome.EMERGENCY_DISMISSED -> palette.accentRed to palette.accentRedSoft
                        }
                        val fmt = remember { SimpleDateFormat("MMM d · HH:mm:ss", Locale.getDefault()) }

                        BentoCard(
                            containerColor = palette.cardSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (motion.isAnimated && motion.listAnimationsEnabled) Modifier.animateItem() else Modifier)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (item.isPrivateNote) "${item.alarmLabel} (Private)" else item.alarmLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusPill(
                                        text = item.outcome.displayLabel().uppercase(),
                                        textColor = badgeColor,
                                        backgroundColor = badgeBg
                                    )
                                }
                                Text(
                                    text = "Scheduled: ${fmt.format(Date(item.scheduledTimeMillis))} · Triggered: ${fmt.format(Date(item.actualTriggerMillis))}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = "Delay: +${item.deliveryDelaySeconds}s · Duration: ${item.dismissDurationSeconds}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                if (item.failureReason.isNotBlank()) {
                                    val detailColor = when (item.outcome) {
                                        AlarmOutcome.MISSED, AlarmOutcome.FAILED, AlarmOutcome.EMERGENCY_DISMISSED -> palette.accentRed
                                        AlarmOutcome.CHALLENGE_SWITCHED -> Color(0xFF4C8DFF)
                                        else -> palette.textSecondary
                                    }
                                    Text(item.failureReason, style = MaterialTheme.typography.bodyMedium, color = detailColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AnimatedNothingDialog(onDismissRequest = { showClearDialog = false }) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Clear Alarm History?", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text("Removes all past alarm trigger records from this device.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onClearHistory(); showClearDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRed)
                    ) { Text("Clear", color = Color.White) }
                }
            }
        }
    }
}
