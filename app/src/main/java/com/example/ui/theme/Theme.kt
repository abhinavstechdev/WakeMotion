package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.domain.model.ThemeMode

@Immutable
data class WakeMotionPalette(
    val isDark: Boolean,
    val background: Color,
    val cardSecondary: Color,
    val cardElevated: Color,
    val heroDarkCard: Color,
    val heroDarkCardText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderSubtle: Color,
    val accentRed: Color,
    val accentRedSoft: Color,
    val dotPatternColor: Color,
    val successGreen: Color,
    val warningAmber: Color
)

private val LightWakePalette = WakeMotionPalette(
    isDark = false,
    background = WakeBgLight,
    cardSecondary = WakeSurfaceLight,
    cardElevated = WakeSurfaceElevatedLight,
    heroDarkCard = WakeSurfaceDark,
    heroDarkCardText = WakeTextPrimaryDark,
    textPrimary = WakeTextPrimaryLight,
    textSecondary = WakeTextSecondaryLight,
    borderSubtle = WakeBorderLight,
    accentRed = WakeAccentRed,
    accentRedSoft = WakeAccentRedSoft,
    dotPatternColor = Color(0x28111111),
    successGreen = WakeSuccessGreen,
    warningAmber = WakeWarningAmber
)

private val DarkWakePalette = WakeMotionPalette(
    isDark = true,
    background = WakeBgDark,
    cardSecondary = WakeSurfaceDark,
    cardElevated = WakeSurfaceElevatedDark,
    heroDarkCard = WakeSurfaceElevatedDark,
    heroDarkCardText = WakeTextPrimaryDark,
    textPrimary = WakeTextPrimaryDark,
    textSecondary = WakeTextSecondaryDark,
    borderSubtle = WakeBorderDark,
    accentRed = WakeAccentRed,
    accentRedSoft = WakeAccentRedSoft,
    dotPatternColor = Color(0x33F5F5F5),
    successGreen = WakeSuccessGreen,
    warningAmber = WakeWarningAmber
)

val LocalWakePalette = staticCompositionLocalOf { LightWakePalette }

val WakeMotionShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun WakeMotionTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    preferences: AppPreferences = AppPreferences(),
    forceDark: Boolean? = null,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = forceDark ?: when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val systemScale = rememberSystemAnimatorScale()
    val motionSpec = MotionSpec.fromPreferences(preferences, systemScale)
    val themeColorMs = if (motionSpec.isAnimated) motionSpec.screenTransitionMs.coerceIn(120, 320) else 0
    val animSpec = tween<Color>(durationMillis = themeColorMs, easing = motionSpec.emphasizedEasing)

    val targetPalette = if (useDark) DarkWakePalette else LightWakePalette

    val background by animateColorAsState(targetPalette.background, animSpec, label = "theme_bg")
    val cardSecondary by animateColorAsState(targetPalette.cardSecondary, animSpec, label = "theme_card")
    val cardElevated by animateColorAsState(targetPalette.cardElevated, animSpec, label = "theme_elev")
    val heroDarkCard by animateColorAsState(targetPalette.heroDarkCard, animSpec, label = "theme_hero")
    val textPrimary by animateColorAsState(targetPalette.textPrimary, animSpec, label = "theme_tp")
    val textSecondary by animateColorAsState(targetPalette.textSecondary, animSpec, label = "theme_ts")
    val borderSubtle by animateColorAsState(targetPalette.borderSubtle, animSpec, label = "theme_border")
    val dotPatternColor by animateColorAsState(targetPalette.dotPatternColor, animSpec, label = "theme_dots")

    val wakePalette = targetPalette.copy(
        background = background,
        cardSecondary = cardSecondary,
        cardElevated = cardElevated,
        heroDarkCard = heroDarkCard,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        borderSubtle = borderSubtle,
        dotPatternColor = dotPatternColor
    )

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = WakeAccentRed,
            onPrimary = Color.White,
            primaryContainer = Color(0xFF331412),
            onPrimaryContainer = Color.White,
            secondary = cardElevated,
            onSecondary = textPrimary,
            secondaryContainer = cardElevated,
            onSecondaryContainer = textPrimary,
            tertiary = WakeAccentRed,
            onTertiary = Color.White,
            tertiaryContainer = cardSecondary,
            onTertiaryContainer = textPrimary,
            background = background,
            onBackground = textPrimary,
            surface = cardSecondary,
            onSurface = textPrimary,
            surfaceVariant = cardElevated,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = background,
            surfaceContainerLow = cardSecondary,
            surfaceContainer = cardSecondary,
            surfaceContainerHigh = cardElevated,
            surfaceContainerHighest = cardElevated,
            outline = borderSubtle,
            outlineVariant = borderSubtle,
            error = WakeAccentRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = WakeAccentRed,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE5E3),
            onPrimaryContainer = Color(0xFF5A0A06),
            secondary = heroDarkCard,
            onSecondary = Color.White,
            secondaryContainer = heroDarkCard,
            onSecondaryContainer = Color.White,
            tertiary = WakeAccentRed,
            onTertiary = Color.White,
            tertiaryContainer = cardSecondary,
            onTertiaryContainer = textPrimary,
            background = background,
            onBackground = textPrimary,
            surface = cardSecondary,
            onSurface = textPrimary,
            surfaceVariant = cardSecondary,
            onSurfaceVariant = textSecondary,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = background,
            surfaceContainer = cardSecondary,
            surfaceContainerHigh = cardSecondary,
            surfaceContainerHighest = WakeBorderLight,
            outline = borderSubtle,
            outlineVariant = borderSubtle,
            error = WakeAccentRed,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        LocalWakePalette provides wakePalette,
        LocalMotionSpec provides motionSpec
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WakeMotionTypography,
            shapes = WakeMotionShapes,
            content = content
        )
    }
}
