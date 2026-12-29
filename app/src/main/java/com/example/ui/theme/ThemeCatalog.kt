package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

data class ThemePreset(
    val id: String,
    val name: String,
    val primaryColor: Color,
)

object ThemeCatalog {
    const val DEFAULT_ACCENT_ARGB: Int = 0xFF2DD4BF.toInt() // Electric Teal

    val presets: List<ThemePreset> = listOf(
        ThemePreset("teal", "Teal", Color(0xFF2DD4BF)),
        ThemePreset("coral", "Coral", Color(0xFFFF8A5B)),
        ThemePreset("violet", "Violet", Color(0xFF9D8BFF)),
        ThemePreset("ocean", "Ocean", Color(0xFF38BDF8)),
        ThemePreset("emerald", "Emerald", Color(0xFF34D399)),
        ThemePreset("amber", "Amber", Color(0xFFFBBF24)),
        ThemePreset("rose", "Rose", Color(0xFFFB7185)),
        ThemePreset("indigo", "Indigo", Color(0xFF818CF8)),
        ThemePreset("lime", "Lime", Color(0xFFA3E635)),
        ThemePreset("snow", "Snow", Color(0xFFF1F5F9)),
    )

    fun colorFromArgb(argb: Int): Color = Color(argb)

    fun hueOf(color: Color): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return hsv[0]
    }

    fun saturationOf(color: Color): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return hsv[1]
    }

    fun colorFromHueAndSaturation(hue: Float, saturation: Float, value: Float = 0.92f): Color {
        val hsv = floatArrayOf(
            hue.coerceIn(0f, 360f),
            saturation.coerceIn(0f, 1f),
            value.coerceIn(0.45f, 1f),
        )
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}
