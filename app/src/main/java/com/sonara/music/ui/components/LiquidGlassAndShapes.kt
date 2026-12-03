package com.sonara.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sonara.music.data.local.SurfaceStyle
import com.sonara.music.ui.theme.LocalSonaraIsDarkTheme
import com.sonara.music.ui.theme.LocalSonaraSurfaceStyle

/**
 * Apple-style G2 continuous curvature squircle shape using cubic Bezier smoothing
 * for softer, more organic corners than standard circular arcs.
 */
class ContinuousSquircleShape(
    private val cornerRadius: Dp = 20.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(minOf(w, h) * 0.5f)
        // Smoothness overshoot extends tangent handles slightly past classic circular 0.552
        val s = (r * 1.18f).coerceAtMost(minOf(w, h) * 0.5f)
        val c = r * 0.24f

        val path = Path().apply {
            moveTo(s, 0f)
            lineTo(w - s, 0f)
            cubicTo(w - c, 0f, w, c, w, s)
            lineTo(w, h - s)
            cubicTo(w, h - c, w - c, h, w - s, h)
            lineTo(s, h)
            cubicTo(c, h, 0f, h - c, 0f, h - s)
            lineTo(0f, s)
            cubicTo(0f, c, c, 0f, s, 0f)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Applies Sonara Liquid Glass (translucent frosted tint + specular highlight + refractive border)
 * or clean Flat surface depending on the active [SurfaceStyle].
 */
fun Modifier.sonaraGlassSurface(
    shape: Shape,
    tint: Color? = null,
    borderAlpha: Float = 0.16f
): Modifier = composed {
    val isDark = LocalSonaraIsDarkTheme.current
    val surfaceStyle = LocalSonaraSurfaceStyle.current
    val isGlass = surfaceStyle == SurfaceStyle.GLASS

    val baseBg = tint ?: if (isGlass) {
        if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    if (!isGlass) {
        this
            .clip(shape)
            .background(baseBg)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    } else {
        val specularTop = if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.65f)
        val specularBottom = if (isDark) Color.Black.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.15f)
        val borderBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) borderAlpha * 1.4f else 0.75f),
                Color.White.copy(alpha = if (isDark) borderAlpha * 0.35f else 0.25f)
            )
        )
        this
            .clip(shape)
            .background(baseBg)
            .background(Brush.verticalGradient(listOf(specularTop, specularBottom)))
            .border(1.dp, borderBrush, shape)
    }
}
