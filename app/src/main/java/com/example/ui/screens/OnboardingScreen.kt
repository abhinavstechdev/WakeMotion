package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.DotMatrixText
import com.example.ui.components.HalftoneCornerPattern
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import com.example.ui.theme.staggeredEntrance

@Composable
fun OnboardingScreen(
    reducedMotion: Boolean,
    onGetStarted: () -> Unit,
    onTryChallenge: () -> Unit
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
    }

    val dotReveal by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (motion.isAnimated && !reducedMotion) {
            tween(motion.sharedElementMs + 80, easing = motion.emphasizedEasing)
        } else tween(0),
        label = "onboarding_dot_reveal"
    )
    val halftonePulse = if (motion.allowAmbient && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "onboarding_halftone")
        val p by infinite.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
            label = "halftone_scale"
        )
        p
    } else 1f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        HalftoneCornerPattern(dotColor = palette.dotPatternColor, pulseScale = halftonePulse)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                AnimatedVisibility(
                    visible = visible,
                    modifier = Modifier.weight(1f, fill = false),
                    enter = when {
                        !motion.isAnimated -> androidx.compose.animation.EnterTransition.None
                        reducedMotion || motion.reducedMotion -> fadeIn(tween(motion.cardInteractionMs))
                        else -> fadeIn(tween(motion.screenTransitionMs)) + slideInVertically(tween(motion.screenTransitionMs)) { it / 8 }
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DotMatrixText(
                            text = "WAKE",
                            dotSize = 6.dp,
                            dotSpacing = 2.5.dp,
                            charSpacing = 7.dp,
                            color = palette.textPrimary,
                            revealProgress = dotReveal
                        )
                        DotMatrixText(
                            text = "MOTION.",
                            dotSize = 6.dp,
                            dotSpacing = 2.5.dp,
                            charSpacing = 7.dp,
                            color = palette.textPrimary,
                            accentLastDotColor = palette.accentRed,
                            revealProgress = dotReveal
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "The alarm that gets you moving.",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OnboardingFeatureRow(
                                icon = Icons.Rounded.Sensors,
                                title = "Multi-Sensor Motion Verification",
                                detail = "Run, jump, squat, walk, or climb stairs verified by real device sensors.",
                                index = 0
                            )
                            OnboardingFeatureRow(
                                icon = Icons.Rounded.Bolt,
                                title = "Built for Morning Reliability",
                                detail = "Exact alarm scheduling, lock-screen takeover, and automatic reboot recovery.",
                                index = 1
                            )
                            OnboardingFeatureRow(
                                icon = Icons.Rounded.LockOpen,
                                title = "100% Offline & Private",
                                detail = "No accounts, no cloud tracking, and an emergency dismiss always within reach.",
                                index = 2
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onGetStarted,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.heroDarkCard,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("onboarding_get_started_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Get Started", style = MaterialTheme.typography.titleMedium)
                    }

                    Button(
                        onClick = onTryChallenge,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.cardSecondary,
                            contentColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("onboarding_try_challenge_button")
                    ) {
                        Text("Try a Challenge", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    detail: String,
    index: Int
) {
    val palette = LocalWakePalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accentRed,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
        }
    }
}
