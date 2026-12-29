package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

val NexusShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun buildDarkColorScheme(accent: Color): ColorScheme {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    val isNeutral = hsv[1] < 0.12f

    val primary = accent
    val onPrimary = if (accent.luminance() > 0.45f) Color(0xFF0A0D14) else Color.White

    val primaryContainer = if (isNeutral) {
        Color(0xFF282E3D)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.78f).coerceIn(0f, 1f), 0.24f)))
    }
    val onPrimaryContainer = if (isNeutral) {
        Color(0xFFF1F5F9)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.35f).coerceIn(0f, 1f), 0.96f)))
    }

    val secHue = (hsv[0] + 42f) % 360f
    val secondary = if (isNeutral) {
        Color(0xFF94A3B8)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(secHue, (hsv[1] * 0.65f).coerceIn(0.35f, 0.85f), 0.92f)))
    }
    val onSecondary = if (secondary.luminance() > 0.45f) Color(0xFF0A0D14) else Color.White
    val secondaryContainer = if (isNeutral) {
        Color(0xFF1F2433)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(secHue, 0.55f, 0.25f)))
    }
    val onSecondaryContainer = if (isNeutral) {
        Color(0xFFE2E8F0)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(secHue, 0.30f, 0.95f)))
    }

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = AmberThink,
        onTertiary = Color(0xFF1F1602),
        tertiaryContainer = AmberContainer,
        onTertiaryContainer = Color(0xFFFDE68A),
        background = ObsidianVoid,
        onBackground = TextPrimaryDark,
        surface = ObsidianSurface,
        onSurface = TextPrimaryDark,
        surfaceVariant = ObsidianSurfaceContainer,
        onSurfaceVariant = TextSecondaryDark,
        surfaceContainerLowest = ObsidianVoid,
        surfaceContainerLow = ObsidianSurfaceContainerLow,
        surfaceContainer = ObsidianSurfaceContainer,
        surfaceContainerHigh = ObsidianSurfaceContainerHigh,
        surfaceContainerHighest = ObsidianSurfaceContainerHighest,
        outline = OutlineDark,
        outlineVariant = OutlineVariantDark,
        error = RoseError,
        onError = Color(0xFF28070F),
        errorContainer = RoseContainer,
        onErrorContainer = Color(0xFFFECDD3),
    )
}

private fun buildLightColorScheme(accent: Color): ColorScheme {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    val isNeutral = hsv[1] < 0.12f

    // Darken bright accents in light mode so text & buttons remain crisp and accessible
    val primary = if (isNeutral) {
        Color(0xFF1E293B)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], hsv[1].coerceIn(0.45f, 0.95f), 0.52f)))
    }
    val onPrimary = if (primary.luminance() > 0.5f) Color(0xFF11131C) else Color.White
    val primaryContainer = if (isNeutral) {
        Color(0xFFE2E8F0)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.22f, 0.96f)))
    }
    val onPrimaryContainer = if (isNeutral) {
        Color(0xFF0F172A)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.85f, 0.26f)))
    }

    val secHue = (hsv[0] + 42f) % 360f
    val secondary = if (isNeutral) {
        Color(0xFF475569)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(secHue, 0.72f, 0.54f)))
    }
    val secondaryContainer = if (isNeutral) {
        Color(0xFFEDEFF2)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(secHue, 0.20f, 0.95f)))
    }
    val onSecondaryContainer = if (isNeutral) {
        Color(0xFF1E293B)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(secHue, 0.80f, 0.28f)))
    }

    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = Color(0xFFD97706),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFEF3C7),
        onTertiaryContainer = Color(0xFF451A03),
        background = LightVoid,
        onBackground = TextPrimaryLight,
        surface = LightSurface,
        onSurface = TextPrimaryLight,
        surfaceVariant = LightSurfaceLow,
        onSurfaceVariant = TextSecondaryLight,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = LightSurfaceLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceHigh,
        surfaceContainerHighest = Color(0xFF94A3B8),
        outline = OutlineLight,
        outlineVariant = Color(0xFFE2E8F0),
        error = Color(0xFFE11D48),
        onError = Color.White,
        errorContainer = Color(0xFFFFE4E6),
        onErrorContainer = Color(0xFF4C0519),
    )
}

@Composable
fun NexusAITheme(
    darkTheme: Boolean = true,
    accentColor: Color = ThemeCatalog.colorFromArgb(ThemeCatalog.DEFAULT_ACCENT_ARGB),
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(darkTheme, accentColor) {
        if (darkTheme) buildDarkColorScheme(accentColor) else buildLightColorScheme(accentColor)
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexusTypography,
        shapes = NexusShapes,
        content = content,
    )
}
