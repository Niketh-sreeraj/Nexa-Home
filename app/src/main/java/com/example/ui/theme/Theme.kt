package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.core.AppColorPalette
import com.example.core.ThemeMode

@Immutable
data class NexaSemanticColors(
    val hairline: Color,
    val healthy: Color,
    val healthyContainer: Color,
    val radar: Color,
    val radarContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val critical: Color,
    val criticalContainer: Color,
)

private fun semanticColorsFor(dark: Boolean, palette: AppColorPalette): NexaSemanticColors {
    val accent = Color(if (dark) palette.darkSecondaryHex else palette.lightPrimaryHex)
    val primary = Color(if (dark) palette.darkPrimaryHex else palette.lightPrimaryHex)
    return if (dark) {
        NexaSemanticColors(
            hairline = lerp(PureObsidianBlack, primary, 0.28f),
            healthy = HealthyNeonGreen,
            healthyContainer = HealthyDarkContainer,
            radar = accent,
            radarContainer = lerp(PureObsidianBlack, accent, 0.22f),
            warning = WarningNeonAmber,
            warningContainer = WarningDarkContainer,
            critical = CriticalNeonRed,
            criticalContainer = CriticalDarkContainer,
        )
    } else {
        NexaSemanticColors(
            hairline = lerp(PureWhiteBg, primary, 0.22f),
            healthy = HealthyGreen,
            healthyContainer = HealthyGreenContainer,
            radar = accent,
            radarContainer = lerp(PureWhiteBg, accent, 0.14f),
            warning = WarningAmber,
            warningContainer = WarningAmberContainer,
            critical = CriticalCrimson,
            criticalContainer = CriticalContainerLight,
        )
    }
}

val LocalNexaColors = staticCompositionLocalOf {
    semanticColorsFor(dark = false, palette = AppColorPalette.PURPLE_NEON)
}

private fun lightSchemeFor(palette: AppColorPalette): ColorScheme {
    val primary = Color(palette.lightPrimaryHex)
    val secondary = Color(palette.lightSecondaryHex)
    val tertiary = when (palette) {
        AppColorPalette.PURPLE_NEON, AppColorPalette.PINK_ROSE -> Color(0xFFF43F5E)
        AppColorPalette.CYBER_CYAN -> Color(0xFF0EA5E9)
        AppColorPalette.EMERALD_MINT -> Color(0xFF14B8A6)
        AppColorPalette.SOLAR_AMBER -> Color(0xFFEA580C)
        AppColorPalette.COBALT_INDIGO -> Color(0xFF7C3AED)
    }
    val surfaceTint = lerp(PureWhiteBg, primary, 0.045f)
    val surfaceVariantTint = lerp(PureWhiteBg, primary, 0.11f)
    val surfaceHighTint = lerp(PureWhiteBg, primary, 0.16f)
    val outlineTint = lerp(PureWhiteBg, primary, 0.24f)

    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = lerp(PureWhiteBg, primary, 0.18f),
        onPrimaryContainer = lerp(Color.Black, primary, 0.45f),
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = lerp(PureWhiteBg, secondary, 0.18f),
        onSecondaryContainer = lerp(Color.Black, secondary, 0.45f),
        tertiary = tertiary,
        onTertiary = Color.White,
        tertiaryContainer = lerp(PureWhiteBg, tertiary, 0.16f),
        onTertiaryContainer = lerp(Color.Black, tertiary, 0.45f),
        background = PureWhiteBg,
        onBackground = PlumInk,
        surface = surfaceTint,
        onSurface = PlumInk,
        surfaceVariant = surfaceVariantTint,
        onSurfaceVariant = lerp(PlumInk, PureWhiteBg, 0.42f),
        surfaceContainerLow = PureWhiteBg,
        surfaceContainer = surfaceTint,
        surfaceContainerHigh = surfaceHighTint,
        outline = outlineTint,
        outlineVariant = outlineTint,
        error = CriticalCrimson,
        onError = Color.White,
        errorContainer = CriticalContainerLight,
        onErrorContainer = Color(0xFF691818),
    )
}

private fun darkSchemeFor(palette: AppColorPalette): ColorScheme {
    val primary = Color(palette.darkPrimaryHex)
    val secondary = Color(palette.darkSecondaryHex)
    val tertiary = when (palette) {
        AppColorPalette.PURPLE_NEON -> NeonPinkTertiary
        AppColorPalette.PINK_ROSE -> Color(0xFFC084FC)
        AppColorPalette.CYBER_CYAN -> Color(0xFFA855F7)
        AppColorPalette.EMERALD_MINT -> Color(0xFF22D3EE)
        AppColorPalette.SOLAR_AMBER -> Color(0xFFF43F5E)
        AppColorPalette.COBALT_INDIGO -> Color(0xFF38BDF8)
    }
    val surfaceTint = lerp(PureObsidianBlack, primary, 0.08f)
    val surfaceVariantTint = lerp(PureObsidianBlack, primary, 0.16f)
    val surfaceHighTint = lerp(PureObsidianBlack, primary, 0.23f)
    val outlineTint = lerp(PureObsidianBlack, primary, 0.32f)

    return darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF0A0612),
        primaryContainer = lerp(PureObsidianBlack, primary, 0.30f),
        onPrimaryContainer = lerp(Color.White, primary, 0.30f),
        secondary = secondary,
        onSecondary = Color(0xFF041F1C),
        secondaryContainer = lerp(PureObsidianBlack, secondary, 0.26f),
        onSecondaryContainer = lerp(Color.White, secondary, 0.35f),
        tertiary = tertiary,
        onTertiary = Color.White,
        tertiaryContainer = lerp(PureObsidianBlack, tertiary, 0.28f),
        onTertiaryContainer = lerp(Color.White, tertiary, 0.35f),
        background = PureObsidianBlack,
        onBackground = NeonWhiteInk,
        surface = surfaceTint,
        onSurface = NeonWhiteInk,
        surfaceVariant = surfaceVariantTint,
        onSurfaceVariant = lerp(NeonWhiteInk, primary, 0.38f),
        surfaceContainerLow = surfaceTint,
        surfaceContainer = surfaceVariantTint,
        surfaceContainerHigh = surfaceHighTint,
        outline = outlineTint,
        outlineVariant = outlineTint,
        error = CriticalNeonRed,
        onError = Color(0xFF3E0010),
        errorContainer = CriticalDarkContainer,
        onErrorContainer = Color(0xFFFFCCD5),
    )
}

private val NexaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NexaHomeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorPalette: AppColorPalette = AppColorPalette.PURPLE_NEON,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) darkSchemeFor(colorPalette) else lightSchemeFor(colorPalette)
    val semanticColors = semanticColorsFor(dark = darkTheme, palette = colorPalette)

    CompositionLocalProvider(LocalNexaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = NexaShapes,
            content = content,
        )
    }
}
