package com.sonara.music.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.sonara.music.data.local.AppFontStyle
import com.sonara.music.data.local.AppThemeMode

private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFFE879F9),
    onPrimary = Color(0xFF1E0024),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF0A0D2E),
    tertiary = Color(0xFFFB7185),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF121216),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF27272A)
)

private val SoftDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE879F9),
    onPrimary = Color(0xFF1E0024),
    secondary = Color(0xFF818CF8),
    tertiary = Color(0xFFFB7185),
    background = Color(0xFF121318),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF171920),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF222530),
    onSurfaceVariant = Color(0xFFB4B8C5),
    outline = Color(0xFF333848)
)

private val LightCleanColorScheme = lightColorScheme(
    primary = Color(0xFFA21CAF),
    onPrimary = Color.White,
    secondary = Color(0xFF4F46E5),
    tertiary = Color(0xFFE11D48),
    background = Color(0xFFF6F6F9),
    onBackground = Color(0xFF111114),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFEAEAF0),
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFFD4D4D8)
)

private fun buildTypography(fontStyle: AppFontStyle): Typography {
    val family = when (fontStyle) {
        AppFontStyle.SANS -> FontFamily.SansSerif
        AppFontStyle.SERIF -> FontFamily.Serif
        AppFontStyle.MONO -> FontFamily.Monospace
    }
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family)
    )
}

@Composable
fun SonaraTheme(
    themeMode: AppThemeMode = AppThemeMode.AMOLED,
    fontStyle: AppFontStyle = AppFontStyle.SANS,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when (themeMode) {
        AppThemeMode.AMOLED -> AmoledColorScheme
        AppThemeMode.SOFT_DARK -> SoftDarkColorScheme
        AppThemeMode.LIGHT -> LightCleanColorScheme
        AppThemeMode.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(context)
            } else {
                SoftDarkColorScheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildTypography(fontStyle),
        content = content
    )
}
