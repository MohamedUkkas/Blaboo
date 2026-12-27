package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.data.AccentTheme
import com.example.data.ThemeMode

private fun accentPair(accentTheme: AccentTheme): Triple<Color, Color, Color> = when (accentTheme) {
    AccentTheme.ELECTRIC -> Triple(ElectricPurple, SoftLavender, CoralPink)
    AccentTheme.CORAL -> Triple(CoralPink, CoralSoft, ElectricPurple)
    AccentTheme.MINT -> Triple(MintFresh, MintSoft, ElectricPurple)
    AccentTheme.SUNSET -> Triple(SunsetOrange, SunsetSoft, CoralPink)
}

private fun buildLightColors(accentTheme: AccentTheme): ColorScheme {
    val (primary, primaryContainer, secondary) = accentPair(accentTheme)
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = DeepCharcoal,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = CoralSoft,
        onSecondaryContainer = DeepCharcoal,
        tertiary = SunshineYellow,
        onTertiary = DeepCharcoal,
        tertiaryContainer = SunshineSoft,
        onTertiaryContainer = DeepCharcoal,
        background = WarmOffWhite,
        onBackground = DeepCharcoal,
        surface = PureSurface,
        onSurface = DeepCharcoal,
        surfaceVariant = SurfaceTintLight,
        onSurfaceVariant = MutedPlum,
        outline = HairlineLavender,
        outlineVariant = HairlineLavender,
        error = DangerRed,
        onError = Color.White,
        errorContainer = DangerSoft,
        onErrorContainer = DeepCharcoal,
    )
}

private fun buildDarkColors(accentTheme: AccentTheme): ColorScheme {
    val (primary, _, secondary) = accentPair(accentTheme)
    val darkPrimary = when (accentTheme) {
        AccentTheme.ELECTRIC -> ElectricPurpleLight
        AccentTheme.CORAL -> Color(0xFFFF82A7)
        AccentTheme.MINT -> Color(0xFF4BE0B8)
        AccentTheme.SUNSET -> Color(0xFFFF9B70)
    }
    return darkColorScheme(
        primary = darkPrimary,
        onPrimary = NightCanvas,
        primaryContainer = Color(0xFF2F2359),
        onPrimaryContainer = NightText,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFF4A2034),
        onSecondaryContainer = NightText,
        tertiary = SunshineYellow,
        onTertiary = NightCanvas,
        tertiaryContainer = Color(0xFF423516),
        onTertiaryContainer = NightText,
        background = NightCanvas,
        onBackground = NightText,
        surface = NightSurface,
        onSurface = NightText,
        surfaceVariant = NightSurfaceHigh,
        onSurfaceVariant = NightMuted,
        outline = NightBorder,
        outlineVariant = NightBorder,
        error = Color(0xFFFF6E87),
        onError = NightCanvas,
        errorContainer = Color(0xFF4D1A26),
        onErrorContainer = NightText,
    )
}

@Composable
fun AskDropTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentTheme: AccentTheme = AccentTheme.ELECTRIC,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (darkTheme) buildDarkColors(accentTheme) else buildLightColors(accentTheme)
    MaterialTheme(
        colorScheme = colors,
        typography = AskDropTypography,
        shapes = AskDropShapes,
        content = content,
    )
}
