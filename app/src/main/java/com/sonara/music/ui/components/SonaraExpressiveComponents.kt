package com.sonara.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonara.music.data.local.PlayerSliderStyle
import kotlin.math.PI
import kotlin.math.sin

enum class DockTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Beranda", Icons.Rounded.Home, Icons.Outlined.Home),
    SEARCH("Cari", Icons.Rounded.Search, Icons.Outlined.Search),
    LIBRARY("Pustaka", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    YOU("Kamu", Icons.Rounded.Person, Icons.Outlined.Person)
}

/**
 * Sonara Signature 4-tab Floating Liquid Glass Pill Navigation Dock.
 */
@Composable
fun FloatingGlassPillDock(
    selectedTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val dockShape = remember { ContinuousSquircleShape(30.dp) }
    val itemShape = remember { ContinuousSquircleShape(24.dp) }

    Box(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .sonaraGlassSurface(shape = dockShape, borderAlpha = 0.22f)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val pillBg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(220),
                    label = "dockPillBg"
                )
                val tint by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(220),
                    label = "dockPillTint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(itemShape)
                        .background(pillBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) }
                        )
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = tab.label,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Unified seekbar supporting all 5 Sonara/Auvalys-inspired slider styles:
 * Squiggly, Wavy, iOS Pill, Slim, and Default M3.
 */
@Composable
fun SonaraSeekBar(
    progress: Float,
    isPlaying: Boolean,
    style: PlayerSliderStyle,
    onSeekFinished: (Float) -> Unit,
    onSeekPreview: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.25f)
) {
    when (style) {
        PlayerSliderStyle.DEFAULT -> {
            val clamped = progress.coerceIn(0f, 1f)
            var isDragging by remember { mutableStateOf(false) }
            var dragVal by remember { mutableFloatStateOf(clamped) }
            Slider(
                value = if (isDragging) dragVal else clamped,
                onValueChange = {
                    isDragging = true
                    dragVal = it
                    onSeekPreview?.invoke(it)
                },
                onValueChangeFinished = {
                    val finalVal = dragVal
                    isDragging = false
                    onSeekFinished(finalVal)
                },
                colors = SliderDefaults.colors(
                    thumbColor = activeColor,
                    activeTrackColor = activeColor,
                    inactiveTrackColor = inactiveColor
                ),
                modifier = modifier.fillMaxWidth()
            )
        }

        PlayerSliderStyle.IOS_PILL -> {
            val clamped = progress.coerceIn(0f, 1f)
            var isDragging by remember { mutableStateOf(false) }
            var dragProgress by remember { mutableFloatStateOf(clamped) }
            val shown = if (isDragging) dragProgress else clamped
            val barHeight by animateDpAsState(
                targetValue = if (isDragging) 11.dp else 6.dp,
                animationSpec = tween(160),
                label = "iosPillHeight"
            )

            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onSeekFinished(frac)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                dragProgress = frac
                                onSeekPreview?.invoke(frac)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                dragProgress = frac
                                onSeekPreview?.invoke(frac)
                            },
                            onDragEnd = {
                                val finalFrac = dragProgress
                                isDragging = false
                                onSeekFinished(finalFrac)
                            },
                            onDragCancel = { isDragging = false }
                        )
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                ) {
                    val radius = size.height / 2f
                    drawRoundRect(
                        color = inactiveColor,
                        size = size,
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    if (shown > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            size = Size((size.width * shown).coerceAtLeast(size.height), size.height),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    }
                }
            }
        }

        PlayerSliderStyle.SLIM -> {
            WaveOrSlimSeekBar(
                progress = progress,
                isPlaying = isPlaying,
                amplitudeDp = 0f,
                wavelengthDp = 24f,
                trackStrokeDp = 2.4f,
                usePillThumb = false,
                onSeekFinished = onSeekFinished,
                onSeekPreview = onSeekPreview,
                modifier = modifier,
                activeColor = activeColor,
                inactiveColor = inactiveColor
            )
        }

        PlayerSliderStyle.WAVY -> {
            WaveOrSlimSeekBar(
                progress = progress,
                isPlaying = isPlaying,
                amplitudeDp = 4.2f,
                wavelengthDp = 36f,
                trackStrokeDp = 3.2f,
                usePillThumb = false,
                onSeekFinished = onSeekFinished,
                onSeekPreview = onSeekPreview,
                modifier = modifier,
                activeColor = activeColor,
                inactiveColor = inactiveColor
            )
        }

        PlayerSliderStyle.SQUIGGLY -> {
            WaveOrSlimSeekBar(
                progress = progress,
                isPlaying = isPlaying,
                amplitudeDp = 3.2f,
                wavelengthDp = 24f,
                trackStrokeDp = 3.2f,
                usePillThumb = true,
                onSeekFinished = onSeekFinished,
                onSeekPreview = onSeekPreview,
                modifier = modifier,
                activeColor = activeColor,
                inactiveColor = inactiveColor
            )
        }
    }
}

@Composable
fun SquigglySeekBar(
    progress: Float,
    isPlaying: Boolean,
    onSeekFinished: (Float) -> Unit,
    onSeekPreview: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.25f)
) {
    WaveOrSlimSeekBar(
        progress = progress,
        isPlaying = isPlaying,
        amplitudeDp = 3.2f,
        wavelengthDp = 24f,
        trackStrokeDp = 3.2f,
        usePillThumb = true,
        onSeekFinished = onSeekFinished,
        onSeekPreview = onSeekPreview,
        modifier = modifier,
        activeColor = activeColor,
        inactiveColor = inactiveColor
    )
}

@Composable
private fun WaveOrSlimSeekBar(
    progress: Float,
    isPlaying: Boolean,
    amplitudeDp: Float,
    wavelengthDp: Float,
    trackStrokeDp: Float,
    usePillThumb: Boolean,
    onSeekFinished: (Float) -> Unit,
    onSeekPreview: ((Float) -> Unit)?,
    modifier: Modifier,
    activeColor: Color,
    inactiveColor: Color
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(clampedProgress) }
    val displayProgress = if (isDragging) dragProgress else clampedProgress

    val waveMultiplier by animateFloatAsState(
        targetValue = if (isPlaying && !isDragging && amplitudeDp > 0f) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "seekWaveAmp"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "seekWavePhase")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "seekPhase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekFinished(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragProgress = frac
                        onSeekPreview?.invoke(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragProgress = frac
                        onSeekPreview?.invoke(frac)
                    },
                    onDragEnd = {
                        val finalFrac = dragProgress
                        isDragging = false
                        onSeekFinished(finalFrac)
                    },
                    onDragCancel = { isDragging = false }
                )
            }
    ) {
        val centerY = size.height / 2f
        val trackStroke = trackStrokeDp.dp.toPx()
        val usableWidth = size.width
        val activeEndX = (usableWidth * displayProgress).coerceIn(0f, usableWidth)

        if (activeEndX < usableWidth) {
            drawLine(
                color = inactiveColor,
                start = Offset(activeEndX, centerY),
                end = Offset(usableWidth, centerY),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round
            )
        }

        if (activeEndX > 0f) {
            if (amplitudeDp <= 0f || waveMultiplier <= 0.01f) {
                drawLine(
                    color = activeColor,
                    start = Offset(0f, centerY),
                    end = Offset(activeEndX, centerY),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round
                )
            } else {
                val amplitude = amplitudeDp.dp.toPx() * waveMultiplier
                val wavelength = wavelengthDp.dp.toPx()
                val path = Path()
                val stepPx = 3f
                var x = 0f
                path.moveTo(0f, centerY + amplitude * sin(-phase))
                while (x < activeEndX) {
                    x = (x + stepPx).coerceAtMost(activeEndX)
                    val angle = (x / wavelength) * (2f * PI).toFloat() - phase
                    val y = centerY + amplitude * sin(angle)
                    path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = activeColor,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                )
            }
        }

        if (usePillThumb) {
            val thumbHalfWidth = 2.dp.toPx()
            val thumbHalfHeight = if (isDragging) 11.dp.toPx() else 9.dp.toPx()
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(
                    x = (activeEndX - thumbHalfWidth).coerceIn(0f, usableWidth - thumbHalfWidth * 2f),
                    y = centerY - thumbHalfHeight
                ),
                size = Size(thumbHalfWidth * 2f, thumbHalfHeight * 2f),
                cornerRadius = CornerRadius(thumbHalfWidth, thumbHalfWidth)
            )
        } else {
            val radius = if (isDragging) 7.5.dp.toPx() else 5.5.dp.toPx()
            drawCircle(
                color = activeColor,
                radius = radius,
                center = Offset(activeEndX.coerceIn(radius, (usableWidth - radius).coerceAtLeast(radius)), centerY)
            )
        }
    }
}

/**
 * Material 3 Expressive Play/Pause button that morphs between circle (paused) and squircle (playing).
 */
@Composable
fun MorphingPlayPauseButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.White,
    contentColor: Color = Color.Black,
    size: Dp = 68.dp
) {
    val cornerPercent by animateIntAsState(
        targetValue = if (isPlaying) 28 else 50,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "playMorphCorner"
    )
    val shape = RoundedCornerShape(percent = cornerPercent)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier.size(size * 0.38f),
                color = contentColor,
                strokeWidth = 2.6.dp
            )
        } else {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Jeda" else "Putar",
                tint = contentColor,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = remember { ContinuousSquircleShape(22.dp) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .sonaraGlassSurface(shape = shape)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(actionLabel, fontSize = 13.sp)
            }
        }
    }
}
