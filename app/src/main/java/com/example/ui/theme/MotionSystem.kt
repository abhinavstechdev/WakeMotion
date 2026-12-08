@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.example.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.AppPreferences
import com.example.domain.model.AnimationSpeedPreset
import kotlin.math.roundToInt

/**
 * Unified Nothing OS + Swiss Minimalist Motion Specification.
 * Single source of truth for durations, curves, springs, and reduced-motion fallbacks.
 */
@Immutable
data class MotionSpec(
    val masterEnabled: Boolean = true,
    val speedPreset: AnimationSpeedPreset = AnimationSpeedPreset.BALANCED,
    val intensity: Float = 1.0f,
    val screenTransitionsEnabled: Boolean = true,
    val sharedElementsEnabled: Boolean = true,
    val buttonFeedbackEnabled: Boolean = true,
    val gestureAnimationsEnabled: Boolean = true,
    val listAnimationsEnabled: Boolean = true,
    val ambientAnimationsEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val hapticIntensity: Float = 0.85f,
    val reducedMotion: Boolean = false,
    val performanceMode: Boolean = false,
    val systemAnimatorScale: Float = 1.0f
) {
    val effectiveScale: Float
        get() {
            if (!masterEnabled || speedPreset == AnimationSpeedPreset.INSTANT) return 0f
            val base = speedPreset.scaleMultiplier * systemAnimatorScale.coerceIn(0f, 2f)
            val perfFactor = if (performanceMode) 0.72f else 1f
            val reducedFactor = if (reducedMotion) 0.45f else 1f
            return (base * perfFactor * reducedFactor).coerceIn(0f, 1.8f)
        }

    val isAnimated: Boolean
        get() = effectiveScale > 0.01f

    val allowComplexMotion: Boolean
        get() = isAnimated && !reducedMotion

    val allowAmbient: Boolean
        get() = isAnimated && ambientAnimationsEnabled && !reducedMotion && !performanceMode

    val allowSharedElements: Boolean
        get() = allowComplexMotion && sharedElementsEnabled && screenTransitionsEnabled

    val allowHaptics: Boolean
        get() = hapticFeedbackEnabled && hapticIntensity > 0.05f

    private fun scaledMs(baseMs: Int, minMs: Int = 0): Int {
        if (!isAnimated) return 0
        val raw = (baseMs * effectiveScale).roundToInt()
        return if (raw <= 0) 0 else raw.coerceAtLeast(minMs)
    }

    // Durations strictly mapped to the Motion System Table
    val buttonFeedbackMs: Int get() = scaledMs(95, 50)          // 70–120 ms
    val checkboxMs: Int get() = scaledMs(140, 70)               // 100–180 ms
    val toggleMs: Int get() = scaledMs(180, 90)                 // 150–220 ms
    val filterChipMs: Int get() = scaledMs(170, 80)             // 150–200 ms
    val cardInteractionMs: Int get() = scaledMs(210, 100)       // 180–250 ms
    val menuExpandMs: Int get() = scaledMs(215, 110)            // 180–250 ms
    val screenTransitionMs: Int get() = scaledMs(280, 120)      // 220–350 ms
    val sharedElementMs: Int get() = scaledMs(320, 140)         // 250–400 ms
    val bottomSheetMs: Int get() = scaledMs(290, 130)           // 250–350 ms
    val dialogMs: Int get() = scaledMs(210, 100)                // 180–250 ms

    val pressScaleAmount: Float
        get() = if (!isAnimated || !buttonFeedbackEnabled) 1f
        else (1f - 0.032f * intensity.coerceIn(0.3f, 1.25f)).coerceIn(0.94f, 0.99f)

    // Easing curves: natural Nothing OS deceleration / acceleration
    val emphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val standardEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val exitEasing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

    fun <T> uiTween(durationMs: Int = cardInteractionMs): FiniteAnimationSpec<T> =
        if (!isAnimated || durationMs <= 0) tween(0)
        else tween(durationMillis = durationMs, easing = emphasizedEasing)

    fun <T> snappySpring(): FiniteAnimationSpec<T> =
        if (!isAnimated) tween(0)
        else spring(
            dampingRatio = if (reducedMotion) Spring.DampingRatioNoBouncy else 0.86f,
            stiffness = if (speedPreset == AnimationSpeedPreset.FAST) 780f else 560f
        )

    fun <T> layoutSpring(): FiniteAnimationSpec<T> =
        if (!isAnimated) tween(0)
        else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (speedPreset == AnimationSpeedPreset.FAST) 620f else 440f
        )

    fun <T> sharedBoundsSpring(): FiniteAnimationSpec<T> =
        if (!allowSharedElements) tween(0)
        else spring(
            dampingRatio = 0.88f,
            stiffness = when (speedPreset) {
                AnimationSpeedPreset.FAST -> 540f
                AnimationSpeedPreset.RELAXED -> 280f
                else -> 400f
            }
        )

    fun <T> intOffsetSpring(): FiniteAnimationSpec<IntOffset> =
        if (!isAnimated) tween(0)
        else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (speedPreset == AnimationSpeedPreset.FAST) 580f else 420f
        )

    fun screenEnterForward(): EnterTransition {
        if (!isAnimated || !screenTransitionsEnabled) return EnterTransition.None
        val dur = screenTransitionMs
        if (reducedMotion) return fadeIn(tween(dur.coerceAtMost(140), easing = standardEasing))
        val slideDiv = (14f / intensity.coerceIn(0.4f, 1.25f)).roundToInt().coerceIn(8, 28)
        return fadeIn(tween(dur, easing = emphasizedEasing)) +
            slideInHorizontally(tween(dur, easing = emphasizedEasing)) { it / slideDiv } +
            scaleIn(tween(dur, easing = emphasizedEasing), initialScale = 0.985f)
    }

    fun screenExitForward(): ExitTransition {
        if (!isAnimated || !screenTransitionsEnabled) return ExitTransition.None
        val dur = (screenTransitionMs * 0.85f).roundToInt()
        if (reducedMotion) return fadeOut(tween(dur.coerceAtMost(120), easing = exitEasing))
        return fadeOut(tween(dur, easing = exitEasing)) +
            slideOutHorizontally(tween(dur, easing = emphasizedEasing)) { -it / 24 }
    }

    fun screenPopEnter(): EnterTransition {
        if (!isAnimated || !screenTransitionsEnabled) return EnterTransition.None
        val dur = screenTransitionMs
        if (reducedMotion) return fadeIn(tween(dur.coerceAtMost(140), easing = standardEasing))
        return fadeIn(tween(dur, easing = emphasizedEasing)) +
            slideInHorizontally(tween(dur, easing = emphasizedEasing)) { -it / 24 }
    }

    fun screenPopExit(): ExitTransition {
        if (!isAnimated || !screenTransitionsEnabled) return ExitTransition.None
        val dur = screenTransitionMs
        if (reducedMotion) return fadeOut(tween(dur.coerceAtMost(120), easing = exitEasing))
        val slideDiv = (14f / intensity.coerceIn(0.4f, 1.25f)).roundToInt().coerceIn(8, 28)
        return fadeOut(tween(dur, easing = exitEasing)) +
            slideOutHorizontally(tween(dur, easing = emphasizedEasing)) { it / slideDiv } +
            scaleOut(tween(dur, easing = exitEasing), targetScale = 0.985f)
    }

    fun modalEnter(): EnterTransition {
        if (!isAnimated || !screenTransitionsEnabled) return EnterTransition.None
        val dur = screenTransitionMs
        if (reducedMotion) return fadeIn(tween(dur.coerceAtMost(140)))
        return fadeIn(tween(dur, easing = emphasizedEasing)) +
            slideInVertically(tween(dur, easing = emphasizedEasing)) { it / 18 }
    }

    fun modalExit(): ExitTransition {
        if (!isAnimated || !screenTransitionsEnabled) return ExitTransition.None
        val dur = (screenTransitionMs * 0.85f).roundToInt()
        if (reducedMotion) return fadeOut(tween(dur.coerceAtMost(120)))
        return fadeOut(tween(dur, easing = exitEasing)) +
            slideOutVertically(tween(dur, easing = emphasizedEasing)) { it / 18 }
    }

    fun <S> subtleContentTransform(): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        val dur = filterChipMs
        if (!isAnimated) {
            EnterTransition.None togetherWith ExitTransition.None
        } else if (reducedMotion) {
            fadeIn(tween(dur.coerceAtMost(120))) togetherWith fadeOut(tween(dur.coerceAtMost(100)))
        } else {
            (fadeIn(tween(dur, easing = emphasizedEasing)) + scaleIn(tween(dur), initialScale = 0.97f)) togetherWith
                (fadeOut(tween((dur * 0.75f).roundToInt(), easing = exitEasing)) + scaleOut(tween(dur), targetScale = 0.98f))
        }
    }

    companion object {
        fun fromPreferences(prefs: AppPreferences, systemScale: Float = 1f): MotionSpec = MotionSpec(
            masterEnabled = prefs.animationsEnabled,
            speedPreset = prefs.animationSpeedPreset,
            intensity = prefs.animationIntensity.coerceIn(0.25f, 1.25f),
            screenTransitionsEnabled = prefs.screenTransitionsEnabled,
            sharedElementsEnabled = prefs.sharedElementTransitionsEnabled,
            buttonFeedbackEnabled = prefs.buttonFeedbackEnabled,
            gestureAnimationsEnabled = prefs.gestureAnimationsEnabled,
            listAnimationsEnabled = prefs.listAnimationsEnabled,
            ambientAnimationsEnabled = prefs.ambientAnimationsEnabled,
            hapticFeedbackEnabled = prefs.hapticFeedbackEnabled,
            hapticIntensity = prefs.hapticIntensity,
            reducedMotion = prefs.reducedMotion,
            performanceMode = prefs.performanceMode,
            systemAnimatorScale = if (prefs.followSystemAnimationPreferences) systemScale else 1f
        )
    }
}

val LocalMotionSpec = staticCompositionLocalOf { MotionSpec() }
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun rememberSystemAnimatorScale(): Float {
    val context = LocalContext.current
    return remember(context) {
        readSystemAnimatorScale(context)
    }
}

fun readSystemAnimatorScale(context: Context): Float = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
}.getOrDefault(1.0f)

/**
 * Interactive press-scale + ripple + optional haptic feedback modifier obeying MotionSpec.
 */
fun Modifier.motionClickable(
    enabled: Boolean = true,
    performHaptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) motion.pressScaleAmount else 1f,
        animationSpec = if (motion.isAnimated && motion.buttonFeedbackEnabled) {
            tween(durationMillis = motion.buttonFeedbackMs, easing = motion.emphasizedEasing)
        } else {
            tween(0)
        },
        label = "motion_press_scale"
    )

    this
        .scale(scale)
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = ripple(),
            onClick = {
                if (performHaptic && motion.allowHaptics) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
}

/**
 * Shared bounds modifier when SharedTransitionScope & AnimatedVisibilityScope are available and enabled.
 */
fun Modifier.sharedElementContainer(key: String): Modifier = composed {
    val motion = LocalMotionSpec.current
    val sharedScope = LocalSharedTransitionScope.current
    val animScope = LocalNavAnimatedVisibilityScope.current
    if (motion.allowSharedElements && sharedScope != null && animScope != null) {
        with(sharedScope) {
            this@composed.sharedBounds(
                sharedContentState = rememberSharedContentState(key = key),
                animatedVisibilityScope = animScope,
                boundsTransform = { _, _ -> motion.sharedBoundsSpring() },
                resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds()
            )
        }
    } else {
        this
    }
}

fun Modifier.sharedElementItem(key: String): Modifier = composed {
    val motion = LocalMotionSpec.current
    val sharedScope = LocalSharedTransitionScope.current
    val animScope = LocalNavAnimatedVisibilityScope.current
    if (motion.allowSharedElements && sharedScope != null && animScope != null) {
        with(sharedScope) {
            this@composed.sharedElement(
                state = rememberSharedContentState(key = key),
                animatedVisibilityScope = animScope,
                boundsTransform = { _, _ -> motion.sharedBoundsSpring() }
            )
        }
    } else {
        this
    }
}

/**
 * Subtle staggered entrance modifier for list items & Bento cards (interruptible & non-blocking).
 */
fun Modifier.staggeredEntrance(index: Int): Modifier = composed {
    val motion = LocalMotionSpec.current
    if (!motion.isAnimated || !motion.listAnimationsEnabled || motion.reducedMotion) {
        return@composed this
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val delayMs = (index.coerceAtMost(6) * 24L * motion.effectiveScale).toLong()
        if (delayMs > 0L) kotlinx.coroutines.delay(delayMs)
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(motion.cardInteractionMs, easing = motion.emphasizedEasing),
        label = "stagger_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 18f * motion.intensity,
        animationSpec = tween(motion.cardInteractionMs, easing = motion.emphasizedEasing),
        label = "stagger_offset"
    )
    this.graphicsLayer {
        this.alpha = alpha
        translationY = offsetY
    }
}

/**
 * Animated Nothing OS Modal Dialog wrapper with smooth scale + opacity entrance.
 */
@Composable
fun AnimatedNothingDialog(
    onDismissRequest: () -> Unit,
    usePlatformDefaultWidth: Boolean = true,
    maxWidth: Dp = 520.dp,
    containerColor: Color = LocalWakePalette.current.cardElevated,
    content: @Composable BoxScope.() -> Unit
) {
    val motion = LocalMotionSpec.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val animAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = motion.uiTween(motion.dialogMs),
        label = "dialog_alpha"
    )
    val animScale by animateFloatAsState(
        targetValue = if (visible) 1f else if (motion.reducedMotion || !motion.isAnimated) 1f else 0.93f,
        animationSpec = motion.snappySpring(),
        label = "dialog_scale"
    )

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = usePlatformDefaultWidth)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = containerColor,
            modifier = Modifier
                .widthIn(max = maxWidth)
                .graphicsLayer {
                    alpha = animAlpha
                    scaleX = animScale
                    scaleY = animScale
                }
        ) {
            Box(content = content)
        }
    }
}

/**
 * Lightweight 3-dot Nothing OS loading indicator that stops completely when inactive.
 */
@Composable
fun NothingDotLoader(
    active: Boolean = true,
    dotSize: Dp = 7.dp,
    color: Color = LocalWakePalette.current.accentRed,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSpec.current
    if (!active) return

    if (!motion.isAnimated || motion.reducedMotion) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { idx ->
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(color.copy(alpha = if (idx == 0) 1f else 0.55f))
                )
            }
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "nothing_dot_loader")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (900 / motion.effectiveScale.coerceAtLeast(0.4f)).roundToInt().coerceIn(500, 1400), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dot_phase"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { idx ->
            val dist = kotlin.math.abs(phase - idx).coerceAtMost(1.5f)
            val weight = (1f - dist / 1.5f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .scale(0.75f + 0.4f * weight)
                    .alpha(0.32f + 0.68f * weight)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Animated Snackbar Banner matching Nothing OS (non-blocking, crisp enter/exit).
 */
@Composable
fun NothingSnackbarBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    var visible by remember(message) { mutableStateOf(false) }
    LaunchedEffect(message) { visible = true }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "snack_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 24f,
        animationSpec = motion.snappySpring(),
        label = "snack_slide"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.heroDarkCard,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .graphicsLayer {
                this.alpha = alpha
                translationY = if (motion.isAnimated && !motion.reducedMotion) offsetY else 0f
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(palette.accentRed)
            )
            androidx.compose.material3.Text(
                text = message,
                color = Color.White,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
