package com.sonara.music.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sonara.music.R
import com.sonara.music.data.local.AppFontStyle
import com.sonara.music.data.local.AppThemeMode
import com.sonara.music.data.local.ColorSource
import com.sonara.music.data.local.SurfaceStyle

val LocalSonaraIsDarkTheme = staticCompositionLocalOf { true }
val LocalSonaraSurfaceStyle = staticCompositionLocalOf { SurfaceStyle.GLASS }

@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(resId: Int): FontFamily = FontFamily(
    Font(
        resId = resId,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = resId,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = resId,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = resId,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    ),
    Font(
        resId = resId,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800))
    )
)

private fun buildTypography(fontStyle: AppFontStyle): Typography {
    val family = when (fontStyle) {
        AppFontStyle.SANS -> variableFontFamily(R.font.plus_jakarta_sans)
        AppFontStyle.DM_SANS -> variableFontFamily(R.font.dm_sans)
        AppFontStyle.SERIF -> variableFontFamily(R.font.playfair_display)
        AppFontStyle.MONO -> variableFontFamily(R.font.jetbrains_mono)
        AppFontStyle.SYSTEM -> FontFamily.Default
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
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 550)
    val primary by animateColorAsState(target.primary, spec, label = "dynPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "dynPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, spec, label = "dynSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "dynSecondaryContainer")
    return target.copy(
        primary = primary,
        primaryContainer = primaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer
    )
}

@Composable
fun SonaraTheme(
    themeMode: AppThemeMode = AppThemeMode.AMOLED,
    fontStyle: AppFontStyle = AppFontStyle.SANS,
    surfaceStyle: SurfaceStyle = SurfaceStyle.GLASS,
    colorSource: ColorSource = ColorSource.COVER,
    customAccentArgb: Long = 0xFFE879F9L,
    dynamicSeedColor: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.AMOLED, AppThemeMode.SOFT_DARK, AppThemeMode.MATERIAL_YOU -> true
    }

    val effectiveSeed = when (colorSource) {
        ColorSource.COVER -> dynamicSeedColor ?: Color(customAccentArgb)
        ColorSource.CUSTOM -> Color(customAccentArgb)
        ColorSource.NEUTRAL -> Color(0xFF9CA3AF)
    }

    val rawColorScheme = when (themeMode) {
        AppThemeMode.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                buildDynamicColorScheme(
                    seedColor = effectiveSeed,
                    isDark = true,
                    isAmoled = false,
                    isNeutral = colorSource == ColorSource.NEUTRAL
                )
            }
        }
        AppThemeMode.AMOLED -> buildDynamicColorScheme(
            seedColor = effectiveSeed,
            isDark = true,
            isAmoled = true,
            isNeutral = colorSource == ColorSource.NEUTRAL
        )
        AppThemeMode.SOFT_DARK -> buildDynamicColorScheme(
            seedColor = effectiveSeed,
            isDark = true,
            isAmoled = false,
            isNeutral = colorSource == ColorSource.NEUTRAL
        )
        AppThemeMode.LIGHT -> buildDynamicColorScheme(
            seedColor = effectiveSeed,
            isDark = false,
            isAmoled = false,
            isNeutral = colorSource == ColorSource.NEUTRAL
        )
        AppThemeMode.SYSTEM -> buildDynamicColorScheme(
            seedColor = effectiveSeed,
            isDark = systemDark,
            isAmoled = false,
            isNeutral = colorSource == ColorSource.NEUTRAL
        )
    }

    val animatedScheme = animateColorScheme(rawColorScheme)
    val typography = remember(fontStyle) { buildTypography(fontStyle) }

    CompositionLocalProvider(
        LocalSonaraIsDarkTheme provides isDark,
        LocalSonaraSurfaceStyle provides surfaceStyle
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = typography,
            content = content
        )
    }
}
