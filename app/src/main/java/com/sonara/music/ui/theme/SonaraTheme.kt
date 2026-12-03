package com.sonara.music.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sonara.music.data.local.AppFontStyle
import com.sonara.music.data.local.AppThemeMode

val LocalSonaraIsDarkTheme = staticCompositionLocalOf { true }

private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFFE879F9),
    onPrimary = Color(0xFF280033),
    primaryContainer = Color(0xFF4A155A),
    onPrimaryContainer = Color(0xFFFAD8FF),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF0A0D2E),
    secondaryContainer = Color(0xFF232959),
    onSecondaryContainer = Color(0xFFE0E4FF),
    tertiary = Color(0xFFFB7185),
    onTertiary = Color(0xFF3F0012),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF141419),
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0B0F),
    surfaceContainer = Color(0xFF121218),
    surfaceContainerHigh = Color(0xFF1B1B23),
    surfaceContainerHighest = Color(0xFF252530),
    outline = Color(0xFF2C2C34),
    outlineVariant = Color(0xFF1E1E24)
)

private val SoftDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE879F9),
    onPrimary = Color(0xFF280033),
    primaryContainer = Color(0xFF531E63),
    onPrimaryContainer = Color(0xFFFAD8FF),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF0C1138),
    secondaryContainer = Color(0xFF272D5C),
    onSecondaryContainer = Color(0xFFE0E4FF),
    tertiary = Color(0xFFFB7185),
    background = Color(0xFF101116),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF14161D),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF20232E),
    onSurfaceVariant = Color(0xFFB4B8C5),
    surfaceContainerLowest = Color(0xFF0B0C10),
    surfaceContainerLow = Color(0xFF161820),
    surfaceContainer = Color(0xFF1C1F29),
    surfaceContainerHigh = Color(0xFF242834),
    surfaceContainerHighest = Color(0xFF2E3342),
    outline = Color(0xFF363B4D),
    outlineVariant = Color(0xFF262A38)
)

private val LightCleanColorScheme = lightColorScheme(
    primary = Color(0xFFA21CAF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFAD8FF),
    onPrimaryContainer = Color(0xFF3A0045),
    secondary = Color(0xFF4F46E5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = Color(0xFFE11D48),
    background = Color(0xFFF7F7FA),
    onBackground = Color(0xFF111114),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFECECF2),
    onSurfaceVariant = Color(0xFF52525B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F3F8),
    surfaceContainer = Color(0xFFECECF3),
    surfaceContainerHigh = Color(0xFFE5E5EE),
    surfaceContainerHighest = Color(0xFFDDDDE8),
    outline = Color(0xFFD4D4DD),
    outlineVariant = Color(0xFFE4E4EC)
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
        headlineLarge = base.headlineLarge.copy(fontFamily = family, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = base.headlineMedium.copy(fontFamily = family, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = family, fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontFamily = family, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
        titleMedium = base.titleMedium.copy(fontFamily = family, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
        titleSmall = base.titleSmall.copy(fontFamily = family, fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.copy(fontFamily = family, lineHeight = 22.sp),
        bodyMedium = base.bodyMedium.copy(fontFamily = family, lineHeight = 20.sp),
        bodySmall = base.bodySmall.copy(fontFamily = family, lineHeight = 16.sp),
        labelLarge = base.labelLarge.copy(fontFamily = family, fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontFamily = family, fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.copy(fontFamily = family, letterSpacing = 0.4.sp)
    )
}

@Composable
fun SonaraTheme(
    themeMode: AppThemeMode = AppThemeMode.AMOLED,
    fontStyle: AppFontStyle = AppFontStyle.SANS,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isDark = themeMode != AppThemeMode.LIGHT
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

    CompositionLocalProvider(LocalSonaraIsDarkTheme provides isDark) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildTypography(fontStyle),
            content = content
        )
    }
}
