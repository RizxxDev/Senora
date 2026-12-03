package com.sonara.music.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

data class SonaraAccentPreset(
    val name: String,
    val argb: Long
)

object SonaraAccentPresets {
    val ALL = listOf(
        SonaraAccentPreset("Violet", 0xFFE879F9L),
        SonaraAccentPreset("Rose", 0xFFFB7185L),
        SonaraAccentPreset("Indigo", 0xFF818CF8L),
        SonaraAccentPreset("Sky", 0xFF38BDF8L),
        SonaraAccentPreset("Cyan", 0xFF22D3EEL),
        SonaraAccentPreset("Teal", 0xFF2DD4BFL),
        SonaraAccentPreset("Emerald", 0xFF34D399L),
        SonaraAccentPreset("Amber", 0xFFFBBF24L),
        SonaraAccentPreset("Orange", 0xFFFB923CL),
        SonaraAccentPreset("Crimson", 0xFFEF4444L),
        SonaraAccentPreset("Lavender", 0xFFC084FCL),
        SonaraAccentPreset("Gold", 0xFFEAB308L),
        SonaraAccentPreset("Sakura", 0xFFF472B6L),
        SonaraAccentPreset("Matcha", 0xFF84CC16L),
        SonaraAccentPreset("Ocean", 0xFF3B82F6L),
        SonaraAccentPreset("Mono", 0xFFD4D4D8L)
    )
}

/**
 * Pure-Kotlin HSL tonal palette builder powering Full-App Dynamic Color from album artwork,
 * custom accent presets, or neutral monochrome across AMOLED, Soft Dark, and Light modes.
 */
fun buildDynamicColorScheme(
    seedColor: Color,
    isDark: Boolean,
    isAmoled: Boolean,
    isNeutral: Boolean
): ColorScheme {
    val hsl = rgbToHsl(seedColor)
    val baseHue = hsl[0]
    val sat = if (isNeutral) 0.06f else hsl[1].coerceIn(0.38f, 0.85f)

    return if (isDark) {
        val primary = hslToColor(baseHue, sat, 0.74f)
        val onPrimary = hslToColor(baseHue, (sat * 0.85f), 0.14f)
        val primaryContainer = hslToColor(baseHue, (sat * 0.78f), 0.25f)
        val onPrimaryContainer = hslToColor(baseHue, sat, 0.92f)

        val secHue = (baseHue + 36f) % 360f
        val secondary = hslToColor(secHue, (sat * 0.72f), 0.72f)
        val onSecondary = hslToColor(secHue, (sat * 0.7f), 0.14f)
        val secondaryContainer = hslToColor(secHue, (sat * 0.6f), 0.24f)
        val onSecondaryContainer = hslToColor(secHue, (sat * 0.7f), 0.90f)

        val tertHue = (baseHue + 310f) % 360f
        val tertiary = hslToColor(tertHue, (sat * 0.75f), 0.74f)
        val onTertiary = hslToColor(tertHue, (sat * 0.7f), 0.14f)

        val surfaceTintSat = if (isNeutral) 0.01f else 0.08f
        val bg = if (isAmoled) Color(0xFF000000) else hslToColor(baseHue, surfaceTintSat, 0.07f)
        val surface = if (isAmoled) Color(0xFF000000) else hslToColor(baseHue, surfaceTintSat, 0.09f)
        val surfaceVariant = hslToColor(baseHue, surfaceTintSat, if (isAmoled) 0.10f else 0.14f)

        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            background = bg,
            onBackground = Color(0xFFF5F5F7),
            surface = surface,
            onSurface = Color(0xFFF5F5F7),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFFB4B6C2),
            surfaceContainerLowest = if (isAmoled) Color(0xFF000000) else hslToColor(baseHue, surfaceTintSat, 0.05f),
            surfaceContainerLow = hslToColor(baseHue, surfaceTintSat, if (isAmoled) 0.06f else 0.10f),
            surfaceContainer = hslToColor(baseHue, surfaceTintSat, if (isAmoled) 0.09f else 0.13f),
            surfaceContainerHigh = hslToColor(baseHue, surfaceTintSat, if (isAmoled) 0.13f else 0.17f),
            surfaceContainerHighest = hslToColor(baseHue, surfaceTintSat, if (isAmoled) 0.18f else 0.22f),
            outline = hslToColor(baseHue, surfaceTintSat, 0.28f),
            outlineVariant = hslToColor(baseHue, surfaceTintSat, 0.18f)
        )
    } else {
        val primary = hslToColor(baseHue, (sat * 0.92f).coerceIn(0.06f, 0.85f), 0.40f)
        val primaryContainer = hslToColor(baseHue, (sat * 0.85f), 0.90f)
        val onPrimaryContainer = hslToColor(baseHue, sat, 0.16f)

        val secHue = (baseHue + 36f) % 360f
        val secondary = hslToColor(secHue, (sat * 0.78f), 0.44f)
        val secondaryContainer = hslToColor(secHue, (sat * 0.75f), 0.90f)
        val onSecondaryContainer = hslToColor(secHue, sat, 0.18f)

        val tertHue = (baseHue + 310f) % 360f
        val tertiary = hslToColor(tertHue, (sat * 0.8f), 0.46f)
        val surfaceTintSat = if (isNeutral) 0.01f else 0.12f

        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = Color.White,
            background = hslToColor(baseHue, surfaceTintSat, 0.97f),
            onBackground = Color(0xFF111115),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF111115),
            surfaceVariant = hslToColor(baseHue, surfaceTintSat, 0.92f),
            onSurfaceVariant = Color(0xFF52525C),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = hslToColor(baseHue, surfaceTintSat, 0.95f),
            surfaceContainer = hslToColor(baseHue, surfaceTintSat, 0.92f),
            surfaceContainerHigh = hslToColor(baseHue, surfaceTintSat, 0.89f),
            surfaceContainerHighest = hslToColor(baseHue, surfaceTintSat, 0.86f),
            outline = hslToColor(baseHue, surfaceTintSat, 0.78f),
            outlineVariant = hslToColor(baseHue, surfaceTintSat, 0.87f)
        )
    }
}

private fun rgbToHsl(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    val d = max - min
    if (d == 0f) return floatArrayOf(280f, 0f, l)

    val s = d / (1f - abs(2f * l - 1f)).coerceAtLeast(0.0001f)
    val h = when (max) {
        r -> ((g - b) / d + if (g < b) 6f else 0f) * 60f
        g -> ((b - r) / d + 2f) * 60f
        else -> ((r - g) / d + 4f) * 60f
    }
    return floatArrayOf((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToColor(hue: Float, sat: Float, light: Float): Color {
    val c = (1f - abs(2f * light - 1f)) * sat
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = light - c / 2f
    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}
