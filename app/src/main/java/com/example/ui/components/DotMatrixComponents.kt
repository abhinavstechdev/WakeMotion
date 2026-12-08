package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.Note
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.ChallengeType
import com.example.ui.theme.LocalMotionSpec
import com.example.ui.theme.LocalWakePalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// 5x7 Circular Dot-Matrix Bitmaps matching Nothing OS visual language
private val DOT_GLYPHS: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
    ':' to listOf("00", "00", "11", "00", "11", "00", "00"),
    '.' to listOf("00", "00", "00", "00", "00", "11", "11"),
    '-' to listOf("0000", "0000", "0000", "1111", "0000", "0000", "0000"),
    '>' to listOf("1000", "0100", "0010", "0001", "0010", "0100", "1000"),
    ' ' to listOf("000", "000", "000", "000", "000", "000", "000"),
    'A' to listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
    'B' to listOf("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
    'C' to listOf("01110", "10001", "10000", "10000", "10000", "10001", "01110"),
    'D' to listOf("11110", "10001", "10001", "10001", "10001", "10001", "11110"),
    'E' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
    'F' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
    'G' to listOf("01110", "10001", "10000", "10111", "10001", "10001", "01110"),
    'H' to listOf("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
    'I' to listOf("01110", "00100", "00100", "00100", "00100", "00100", "01110"),
    'J' to listOf("00111", "00010", "00010", "00010", "10010", "10010", "01100"),
    'K' to listOf("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
    'L' to listOf("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
    'M' to listOf("10001", "11011", "10101", "10001", "10001", "10001", "10001"),
    'N' to listOf("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
    'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
    'P' to listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
    'Q' to listOf("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
    'R' to listOf("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
    'S' to listOf("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
    'T' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
    'U' to listOf("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
    'V' to listOf("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
    'W' to listOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
    'X' to listOf("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
    'Y' to listOf("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
    'Z' to listOf("11111", "00001", "00010", "00100", "01000", "10000", "11111")
)

/**
 * Renders authentic circular dot-matrix text (e.g. "06:30", "WAKE", "MOTION.")
 * Supports optional reveal progress (0f..1f) for crisp launch/onboarding reveal.
 */
@Composable
fun DotMatrixText(
    text: String,
    dotSize: Dp = 4.dp,
    dotSpacing: Dp = 2.dp,
    charSpacing: Dp = 6.dp,
    color: Color = LocalWakePalette.current.textPrimary,
    accentLastDotColor: Color? = null,
    revealProgress: Float = 1f,
    modifier: Modifier = Modifier
) {
    val upper = text.uppercase()
    val glyphs = remember(upper) {
        upper.map { ch -> ch to (DOT_GLYPHS[ch] ?: DOT_GLYPHS[' ']!!) }
    }

    val totalCols = glyphs.sumOf { it.second[0].length }
    val rawWidthDp = (dotSize + dotSpacing) * totalCols + charSpacing * (glyphs.size - 1).coerceAtLeast(0)
    val rawHeightDp = (dotSize + dotSpacing) * 7

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        val scaleFactor = if (constraints.hasBoundedWidth && maxWidth > 0.dp && rawWidthDp > maxWidth) {
            (maxWidth / rawWidthDp).coerceIn(0.32f, 1f)
        } else {
            1f
        }
        val effDotSize = dotSize * scaleFactor
        val effDotSpacing = dotSpacing * scaleFactor
        val effCharSpacing = charSpacing * scaleFactor
        val widthDp = rawWidthDp * scaleFactor
        val heightDp = rawHeightDp * scaleFactor

        Canvas(
            modifier = Modifier
                .width(widthDp)
                .height(heightDp)
        ) {
            val dotPx = effDotSize.toPx()
            val radius = dotPx / 2f
            val stepPx = (effDotSize + effDotSpacing).toPx()
            val charGapPx = effCharSpacing.toPx()
            val clampedReveal = revealProgress.coerceIn(0f, 1f)

            var xOffset = 0f
            var colGlobal = 0
            glyphs.forEachIndexed { idx, (ch, rows) ->
                val cols = rows[0].length
                val isAccentDot = accentLastDotColor != null && ch == '.' && idx == glyphs.lastIndex
                val drawColor = if (isAccentDot) accentLastDotColor!! else color

                for (c in 0 until cols) {
                    val colFraction = if (totalCols <= 1) 0f else colGlobal.toFloat() / totalCols.toFloat()
                    val localScale = if (clampedReveal >= 0.999f) 1f else {
                        ((clampedReveal - colFraction * 0.7f) / 0.3f).coerceIn(0f, 1f)
                    }
                    if (localScale > 0.02f) {
                        for (r in 0 until 7) {
                            if (rows[r][c] == '1') {
                                drawCircle(
                                    color = drawColor.copy(alpha = drawColor.alpha * localScale),
                                    radius = radius * localScale,
                                    center = Offset(
                                        x = xOffset + c * stepPx + radius,
                                        y = r * stepPx + radius
                                    )
                                )
                            }
                        }
                    }
                    colGlobal++
                }
                xOffset += cols * stepPx + charGapPx
            }
        }
    }
}

/**
 * 8-dot circular logo emblem with optional ambient rotation when active.
 */
@Composable
fun WakeMotionLogoEmblem(
    size: Dp = 26.dp,
    color: Color = LocalWakePalette.current.textPrimary,
    accentColor: Color = LocalWakePalette.current.accentRed,
    animateOrbit: Boolean = false,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSpec.current
    val orbitAngle = if (animateOrbit && motion.allowAmbient) {
        val infinite = rememberInfiniteTransition(label = "emblem_orbit")
        val deg by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Restart),
            label = "orbit_deg"
        )
        deg
    } else 0f

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val ringR = this.size.minDimension * 0.34f
        val dotR = this.size.minDimension * 0.085f
        for (i in 0 until 8) {
            val angle = (i * 45.0 - 90.0 + orbitAngle) * PI / 180.0
            val cx = center.x + (ringR * cos(angle)).toFloat()
            val cy = center.y + (ringR * sin(angle)).toFloat()
            drawCircle(
                color = if (i == 0) accentColor else color,
                radius = dotR,
                center = Offset(cx, cy)
            )
        }
        drawCircle(
            color = color.copy(alpha = 0.55f),
            radius = dotR * 0.7f,
            center = center
        )
    }
}

/**
 * Subtle Nothing OS halftone radial dot ornament for Onboarding & Alarm Ringing screens.
 */
@Composable
fun HalftoneCornerPattern(
    dotColor: Color = LocalWakePalette.current.dotPatternColor,
    pulseScale: Float = 1f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val spacing = 14.dp.toPx()
        val topRightCenter = Offset(size.width * 0.92f, size.height * 0.08f)
        val maxR = size.minDimension * 0.52f * pulseScale
        val minR = size.minDimension * 0.14f

        var y = 0f
        while (y < size.height * 0.45f) {
            var x = size.width * 0.4f
            while (x < size.width) {
                val dx = x - topRightCenter.x
                val dy = y - topRightCenter.y
                val dist = sqrt(dx * dx + dy * dy)
                if (dist in minR..maxR) {
                    val norm = 1f - ((dist - minR) / (maxR - minR).coerceAtLeast(1f))
                    drawCircle(
                        color = dotColor.copy(alpha = dotColor.alpha * (0.4f + 0.6f * norm)),
                        radius = (1.6f + norm * 2.2f).dp.toPx(),
                        center = Offset(x, y)
                    )
                }
                x += spacing
            }
            y += spacing
        }
    }
}

/**
 * Nothing OS 60-segment circular progress ring with red active ticks.
 */
@Composable
fun SegmentedCircularProgress(
    progress: Float,
    totalSegments: Int = 60,
    activeColor: Color = LocalWakePalette.current.accentRed,
    inactiveColor: Color = Color(0xFF343438),
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
    centerContent: @Composable BoxScope.() -> Unit
) {
    val motion = LocalMotionSpec.current
    val useTween = motion.isAnimated && !reducedMotion
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (useTween) tween(motion.cardInteractionMs, easing = motion.emphasizedEasing) else tween(0),
        label = "segmented_ring_progress"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 6.dp.toPx()
            val innerR = outerR - 18.dp.toPx()
            val activeCount = (animatedProgress * totalSegments).toInt()

            for (i in 0 until totalSegments) {
                val angleDeg = -90.0 + (360.0 / totalSegments) * i
                val angleRad = angleDeg * PI / 180.0
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                val start = Offset(center.x + innerR * cosA, center.y + innerR * sinA)
                val end = Offset(center.x + outerR * cosA, center.y + outerR * sinA)
                val isActive = i < activeCount
                drawLine(
                    color = if (isActive) activeColor else inactiveColor,
                    start = start,
                    end = end,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        centerContent()
    }
}

/**
 * Real-time sensor / audio waveform bar strip.
 */
@Composable
fun MotionWaveVisualizer(
    samples: List<Float>,
    activeColor: Color = LocalWakePalette.current.accentRed,
    trackColor: Color = LocalWakePalette.current.borderSubtle,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 32
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.dp.toPx())
        val padded = if (samples.size >= barCount) samples.takeLast(barCount)
        else List(barCount - samples.size) { 0.04f } + samples

        padded.forEachIndexed { idx, v ->
            val h = (size.height * v.coerceIn(0.08f, 1f)).coerceAtLeast(4.dp.toPx())
            val x = idx * (barWidth + gap)
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = if (v > 0.25f) activeColor else trackColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Premium Bento Card obeying LocalMotionSpec (press spring + Material ripple + optional long click + color transition).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BentoCard(
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    containerColor: Color = LocalWakePalette.current.cardSecondary,
    border: BorderStroke? = null,
    cornerRadius: Dp = 24.dp,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shouldScale = isPressed && !reducedMotion && motion.isAnimated && motion.buttonFeedbackEnabled && (onClick != null || onLongClick != null)
    val scale by animateFloatAsState(
        targetValue = if (shouldScale) motion.pressScaleAmount else 1f,
        animationSpec = if (motion.isAnimated && !reducedMotion) {
            tween(durationMillis = motion.buttonFeedbackMs, easing = motion.emphasizedEasing)
        } else tween(0),
        label = "bento_press_scale"
    )
    val animContainerColor by animateColorAsState(
        targetValue = containerColor,
        animationSpec = motion.uiTween(motion.cardInteractionMs),
        label = "bento_container_color"
    )

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = animContainerColor,
        border = border,
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(cornerRadius))
            .then(
                if (onClick != null && onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = onClick,
                        onLongClick = {
                            if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    )
                } else if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = onClick
                    )
                } else Modifier
            )
    ) {
        Box(modifier = Modifier.padding(18.dp), content = content)
    }
}

fun challengeIconFor(type: ChallengeType): ImageVector = when (type) {
    ChallengeType.RUN -> Icons.AutoMirrored.Rounded.DirectionsRun
    ChallengeType.SHAKE -> Icons.Rounded.Vibration
    ChallengeType.JUMP -> Icons.Rounded.KeyboardDoubleArrowUp
    ChallengeType.SQUAT -> Icons.Rounded.AccessibilityNew
    ChallengeType.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
    ChallengeType.STAIRS -> Icons.Rounded.Stairs
    ChallengeType.RANDOM -> Icons.Rounded.Shuffle
    ChallengeType.COMBINED -> Icons.Rounded.Layers
}

@Composable
fun StatusPill(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSpec.current
    val animBg by animateColorAsState(backgroundColor, motion.uiTween(motion.filterChipMs), label = "pill_bg")
    val animFg by animateColorAsState(textColor, motion.uiTween(motion.filterChipMs), label = "pill_fg")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(animBg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = animFg,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Nothing OS monochrome/red selection chip replacing default M3 FilterChip purple surfaces.
 */
@Composable
fun NothingSelectionChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    leadingIcon: ImageVector? = null,
    useAccentWhenSelected: Boolean = false,
    unselectedColor: Color = LocalWakePalette.current.cardElevated,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current

    val targetBg = when {
        selected && useAccentWhenSelected -> palette.accentRed
        selected -> palette.heroDarkCard
        else -> unselectedColor
    }
    val targetFg = if (selected) Color.White else palette.textPrimary
    val targetBorder = when {
        selected && useAccentWhenSelected -> palette.accentRed
        selected -> if (palette.isDark) palette.textSecondary.copy(alpha = 0.55f) else palette.heroDarkCard
        else -> palette.borderSubtle
    }

    val animBg by animateColorAsState(targetBg, motion.uiTween(motion.filterChipMs), label = "chip_bg")
    val animFg by animateColorAsState(targetFg, motion.uiTween(motion.filterChipMs), label = "chip_fg")
    val animBorder by animateColorAsState(targetBorder, motion.uiTween(motion.filterChipMs), label = "chip_border")

    Surface(
        shape = RoundedCornerShape(50),
        color = animBg,
        border = BorderStroke(1.dp, animBorder),
        modifier = modifier
            .heightIn(min = 40.dp)
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled) {
                if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected && !useAccentWhenSelected) palette.accentRed else animFg,
                    modifier = Modifier.size(16.dp)
                )
            } else if (selected && !useAccentWhenSelected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.accentRed)
                )
            }
            Text(
                text = label,
                color = animFg,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Smooth horizontally scrollable LazyRow that automatically scrolls the selected item into view.
 */
@Composable
fun <T> AutoScrollSelectionRow(
    items: List<T>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    key: ((index: Int, item: T) -> Any)? = null,
    itemContent: @Composable (index: Int, item: T) -> Unit
) {
    val listState = rememberLazyListState()
    val motion = LocalMotionSpec.current

    LaunchedEffect(selectedIndex, items.size) {
        if (selectedIndex in items.indices) {
            val visibleIndices = listState.layoutInfo.visibleItemsInfo
            val targetInfo = visibleIndices.firstOrNull { it.index == selectedIndex }
            val viewportEnd = listState.layoutInfo.viewportEndOffset
            val viewportStart = listState.layoutInfo.viewportStartOffset
            val isFullyVisible = targetInfo != null &&
                targetInfo.offset >= viewportStart &&
                (targetInfo.offset + targetInfo.size) <= viewportEnd
            if (!isFullyVisible) {
                if (motion.isAnimated && !motion.reducedMotion) {
                    listState.animateScrollToItem(selectedIndex)
                } else {
                    listState.scrollToItem(selectedIndex)
                }
            }
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(
            items = items,
            key = if (key != null) { idx, item -> key(idx, item) } else null
        ) { idx, item ->
            itemContent(idx, item)
        }
    }
}

enum class MainNavTab(val label: String, val icon: ImageVector, val testTag: String) {
    HOME("Home", Icons.Rounded.Home, "nav_tab_home"),
    NOTES("Notes", Icons.AutoMirrored.Rounded.Note, "nav_tab_notes"),
    REMINDERS("Alarms", Icons.Rounded.Alarm, "nav_tab_reminders"),
    CHALLENGES("Motion", Icons.Rounded.GridView, "nav_tab_challenges"),
    SETTINGS("Settings", Icons.Rounded.Settings, "nav_tab_settings")
}

/**
 * Nothing OS persistent bottom navigation bar with sliding indicator pill, icon morph, and tap guard.
 */
@Composable
fun MotionBottomNavigationBar(
    selectedTab: MainNavTab,
    onSelectTab: (MainNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current

    Surface(
        color = palette.cardElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val isNarrow = maxWidth < 360.dp
            Row(
                modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainNavTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) palette.heroDarkCard else Color.Transparent,
                        animationSpec = motion.uiTween(motion.filterChipMs),
                        label = "nav_pill_${tab.name}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) palette.accentRed else palette.textSecondary,
                        animationSpec = motion.uiTween(motion.filterChipMs),
                        label = "nav_tint_${tab.name}"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) Color.White else palette.textSecondary,
                        animationSpec = motion.uiTween(motion.filterChipMs),
                        label = "nav_lbl_${tab.name}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected && motion.isAnimated && !motion.reducedMotion) 1.12f else 1f,
                        animationSpec = motion.snappySpring(),
                        label = "nav_scale_${tab.name}"
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp, minWidth = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillColor)
                            .clickable {
                                if (!selected) {
                                    if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                }
                            }
                            .padding(
                                horizontal = when {
                                    selected && isNarrow -> 10.dp
                                    selected -> 14.dp
                                    isNarrow -> 8.dp
                                    else -> 12.dp
                                },
                                vertical = 10.dp
                            )
                            .testTag(tab.testTag)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(if (isNarrow) 19.dp else 21.dp)
                                .scale(iconScale)
                        )
                        AnimatedVisibility(
                            visible = selected,
                            enter = if (motion.isAnimated) fadeIn(tween(motion.filterChipMs)) + expandVertically() else fadeIn(tween(0)),
                            exit = if (motion.isAnimated) fadeOut(tween(motion.buttonFeedbackMs)) + shrinkVertically() else fadeOut(tween(0))
                        ) {
                            Row {
                                Spacer(modifier = Modifier.width(if (isNarrow) 4.dp else 6.dp))
                                Text(
                                    text = tab.label,
                                    color = labelColor,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

data class FabMenuAction(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit
)

/**
 * Expandable Nothing OS Creation FAB with icon rotation (+ -> x) and staggered action pills.
 */
@Composable
fun ExpandableCreationFab(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    actions: List<FabMenuAction>,
    modifier: Modifier = Modifier
) {
    val palette = LocalWakePalette.current
    val motion = LocalMotionSpec.current
    val haptic = LocalHapticFeedback.current

    val iconRotation by animateFloatAsState(
        targetValue = if (expanded && motion.isAnimated && !motion.reducedMotion) 45f else 0f,
        animationSpec = motion.snappySpring(),
        label = "fab_icon_rot"
    )
    val fabScale by animateFloatAsState(
        targetValue = if (expanded && motion.isAnimated) 1.04f else 1f,
        animationSpec = motion.snappySpring(),
        label = "fab_scale"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = if (!motion.isAnimated) EnterTransition.None else {
                fadeIn(tween(motion.menuExpandMs)) +
                    expandVertically(expandFrom = Alignment.Bottom) +
                    scaleIn(tween(motion.menuExpandMs), initialScale = 0.92f)
            },
            exit = if (!motion.isAnimated) ExitTransition.None else {
                fadeOut(tween((motion.menuExpandMs * 0.8f).roundToInt())) +
                    shrinkVertically(shrinkTowards = Alignment.Bottom) +
                    scaleOut(tween(motion.menuExpandMs), targetScale = 0.92f)
            }
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.forEach { action ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.heroDarkCard,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                action.onClick()
                            }
                            .testTag(action.testTag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(action.icon, contentDescription = null, tint = palette.accentRed, modifier = Modifier.size(19.dp))
                            Text(action.label, color = Color.White, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (motion.allowHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleExpanded()
            },
            shape = CircleShape,
            containerColor = if (expanded) palette.accentRed else palette.heroDarkCard,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp, pressedElevation = 4.dp),
            modifier = Modifier
                .size(58.dp)
                .scale(fabScale)
                .testTag("expandable_creation_fab")
        ) {
            Icon(
                imageVector = if (expanded && motion.reducedMotion) Icons.Rounded.Close else Icons.Rounded.Add,
                contentDescription = if (expanded) "Close creation menu" else "Create note or alarm",
                tint = if (expanded) Color.White else palette.accentRed,
                modifier = Modifier
                    .size(26.dp)
                    .rotate(iconRotation)
            )
        }
    }
}
