package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AlarmStatsSummary
import com.example.domain.model.StatsPeriod
import com.example.ui.components.BentoCard
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.staggeredEntrance

@Composable
fun ProgressStatsScreen(
    stats: AlarmStatsSummary,
    selectedPeriod: StatsPeriod,
    reducedMotion: Boolean,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current

    val animStreak by animateIntAsState(
        targetValue = stats.currentStreakDays,
        animationSpec = motion.uiTween(motion.sharedElementMs),
        label = "stats_streak"
    )
    val animCompleted by animateIntAsState(
        targetValue = stats.totalAlarmsCompleted,
        animationSpec = motion.uiTween(motion.sharedElementMs),
        label = "stats_completed"
    )
    val animAvgDismiss by animateIntAsState(
        targetValue = stats.averageDismissSeconds,
        animationSpec = motion.uiTween(motion.sharedElementMs),
        label = "stats_avg_dismiss"
    )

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("stats_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Your Progress",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
            }

            // Segmented Period Tabs matching reference image
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.cardSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatsPeriod.entries.forEach { period ->
                        val active = period == selectedPeriod
                        val pillBg by animateColorAsState(
                            targetValue = if (active) palette.heroDarkCard else Color.Transparent,
                            animationSpec = motion.uiTween(motion.filterChipMs),
                            label = "stats_tab_bg_${period.name}"
                        )
                        val pillText by animateColorAsState(
                            targetValue = if (active) Color.White else palette.textPrimary,
                            animationSpec = motion.uiTween(motion.filterChipMs),
                            label = "stats_tab_fg_${period.name}"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
                                .clickable { onSelectPeriod(period) }
                                .padding(vertical = 10.dp)
                                .testTag("stats_period_${period.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = pillText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
                targetState = selectedPeriod,
                transitionSpec = motion.subtleContentTransform(),
                label = "stats_period_content"
            ) { _ ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Streak Hero Card
                item {
                    BentoCard(
                        containerColor = palette.cardSecondary,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth().staggeredEntrance(0)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = palette.accentRed,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$animStreak-day streak",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (stats.currentStreakDays > 0) "Keep it up! Longest: ${stats.longestStreakDays} days"
                                    else "Complete an alarm challenge to start your streak",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }

                // 2-Column Primary Metrics (Alarms completed & Avg. dismiss time)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .staggeredEntrance(1),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BentoCard(
                            containerColor = palette.cardSecondary,
                            reducedMotion = reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 126.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = palette.textPrimary)
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Alarms completed", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Text("$animCompleted", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                }
                            }
                        }

                        BentoCard(
                            containerColor = palette.cardSecondary,
                            reducedMotion = reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 126.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = palette.textPrimary)
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Avg. dismiss time", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Text("$animAvgDismiss s", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                }
                            }
                        }
                    }
                }

                // 2-Column Weekly Wake-Up Success & Bypass Frequency
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .staggeredEntrance(2),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BentoCard(
                            containerColor = palette.cardSecondary,
                            reducedMotion = reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 120.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = palette.successGreen)
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Weekly success", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Text("${stats.weeklySuccessRatePercent}%", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                }
                            }
                        }

                        BentoCard(
                            containerColor = palette.cardSecondary,
                            reducedMotion = reducedMotion,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 120.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = palette.accentRed)
                                Spacer(modifier = Modifier.height(10.dp))
                                Column {
                                    Text("Bypass frequency", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    Text("${stats.bypassFrequencyPercent}%", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                }
                            }
                        }
                    }
                }

                // Behavioral Insights Card
                if (stats.behavioralInsight.isNotBlank()) {
                    item {
                        BentoCard(
                            containerColor = palette.heroDarkCard,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Insights,
                                    contentDescription = "Behavioral Insight",
                                    tint = palette.accentRed,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                                    Text("BEHAVIORAL INSIGHT", style = MaterialTheme.typography.labelMedium, color = palette.accentRed)
                                    Text(
                                        text = stats.behavioralInsight,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFE5E5EB)
                                    )
                                }
                            }
                        }
                    }
                }

                // Weekly/Period Activity Bar Chart matching reference image
                item {
                    BentoCard(
                        containerColor = palette.cardSecondary,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Activity Consistency", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    "${stats.periodSuccessRatePercent}% period success",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accentRed
                                )
                            }

                            val bars = stats.dailyBarValues
                            val maxVal = (bars.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)

                            if (bars.isEmpty() || bars.all { it.second == 0f }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No completed alarm sessions recorded in this period yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    bars.forEach { (label, value) ->
                                        val norm = (value / maxVal).coerceIn(0.12f, 1f)
                                        val animatedHeight by animateFloatAsState(
                                            targetValue = norm,
                                            animationSpec = if (!motion.isAnimated || reducedMotion) tween(0) else motion.uiTween(motion.sharedElementMs),
                                            label = "bar_$label"
                                        )
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom,
                                            modifier = Modifier.fillMaxHeight()
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .width(24.dp),
                                                contentAlignment = Alignment.BottomCenter
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .fillMaxHeight(animatedHeight)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (value > 0f) palette.accentRed else palette.borderSubtle
                                                        )
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Detailed Physical Activity Totals Grid
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Physical Activity Totals", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            StatDetailRow("Total steps", "${stats.totalSteps}")
                            StatDetailRow("Total running duration", "${stats.totalRunSeconds} s")
                            StatDetailRow("Total jumps", "${stats.totalJumps}")
                            StatDetailRow("Total shakes", "${stats.totalShakes}")
                            StatDetailRow("Total squats", "${stats.totalSquats}")
                            StatDetailRow("Total stairs climbed", "${stats.totalStairsSteps} steps")
                        }
                    }
                }

                // Reliability & Outcome Breakdown
                item {
                    BentoCard(containerColor = palette.cardSecondary, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Outcome Breakdown", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            StatDetailRow("Top challenge", stats.mostSelectedChallenge?.title ?: "None yet")
                            StatDetailRow("Longest streak", "${stats.longestStreakDays} days")
                            StatDetailRow("Challenge completions", "${stats.totalAlarmsCompleted}")
                            StatDetailRow("Challenge switches", "${stats.challengeSwitches}")
                            StatDetailRow("Ordinary bypasses", "${stats.ordinaryBypasses}")
                            StatDetailRow("Emergency dismissals", "${stats.emergencyDismissals}")
                            StatDetailRow("Snoozed alarms", "${stats.snoozedAlarms}")
                            StatDetailRow("Missed alarms", "${stats.missedAlarms}")
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun StatDetailRow(label: String, value: String) {
    val palette = LocalWakePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
    }
}
