package com.sonara.music.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class MeshPalette(
    val primary: Color = Color(0xFF701A75),
    val secondary: Color = Color(0xFF312E81),
    val accent: Color = Color(0xFF9F1239)
)

@Composable
fun rememberArtworkPalette(artworkUri: String?, fallbackKey: String): MeshPalette {
    val context = LocalContext.current
    val fallback = remember(fallbackKey) { deterministicPalette(fallbackKey) }
    var palette by remember(artworkUri, fallbackKey) { mutableStateOf(fallback) }

    LaunchedEffect(artworkUri) {
        if (artworkUri.isNullOrBlank()) {
            palette = fallback
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val loader = context.imageLoader
                val req = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .allowHardware(false)
                    .size(160)
                    .build()
                val result = loader.execute(req) as? SuccessResult
                val bmp: Bitmap? = (result?.drawable as? BitmapDrawable)?.bitmap
                bmp?.let { bitmap ->
                    val p = Palette.from(bitmap).generate()
                    val c1 = p.vibrantSwatch?.rgb ?: p.dominantSwatch?.rgb ?: p.darkVibrantSwatch?.rgb
                    val c2 = p.darkVibrantSwatch?.rgb ?: p.mutedSwatch?.rgb ?: p.darkMutedSwatch?.rgb
                    val c3 = p.lightVibrantSwatch?.rgb ?: p.darkMutedSwatch?.rgb
                    MeshPalette(
                        primary = c1?.let(::Color) ?: fallback.primary,
                        secondary = c2?.let(::Color) ?: fallback.secondary,
                        accent = c3?.let(::Color) ?: fallback.accent
                    )
                }
            }.getOrNull()
        }
        if (extracted != null) palette = extracted
    }
    return palette
}

private fun deterministicPalette(seed: String): MeshPalette {
    val palettes = listOf(
        MeshPalette(Color(0xFF9D174D), Color(0xFF581C87), Color(0xFF1E1B4B)),
        MeshPalette(Color(0xFF0F766E), Color(0xFF0369A1), Color(0xFF172554)),
        MeshPalette(Color(0xFFB45309), Color(0xFF991B1B), Color(0xFF292524)),
        MeshPalette(Color(0xFF6D28D9), Color(0xFFBE185D), Color(0xFF0F172A)),
        MeshPalette(Color(0xFF1D4ED8), Color(0xFF0E7490), Color(0xFF1E1B4B))
    )
    return palettes[abs(seed.hashCode()) % palettes.size]
}

@Composable
fun DynamicMeshBackground(
    palette: MeshPalette,
    modifier: Modifier = Modifier
) {
    val c1 by animateColorAsState(palette.primary, tween(900), label = "meshC1")
    val c2 by animateColorAsState(palette.secondary, tween(900), label = "meshC2")
    val c3 by animateColorAsState(palette.accent, tween(900), label = "meshC3")

    val infiniteTransition = rememberInfiniteTransition(label = "meshMotion")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "meshPhase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(Color(0xFF050508))

        val w = size.width
        val h = size.height

        val p1 = Offset(
            x = w * (0.25f + 0.22f * cos(phase)),
            y = h * (0.22f + 0.14f * sin(phase))
        )
        val p2 = Offset(
            x = w * (0.78f + 0.18f * sin(phase * 0.8f)),
            y = h * (0.46f + 0.18f * cos(phase * 0.7f))
        )
        val p3 = Offset(
            x = w * (0.35f + 0.25f * sin(phase * 1.1f)),
            y = h * (0.82f + 0.12f * cos(phase * 0.9f))
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.76f), Color.Transparent),
                center = p1,
                radius = w * 0.95f
            ),
            radius = w * 0.95f,
            center = p1
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.68f), Color.Transparent),
                center = p2,
                radius = w * 0.95f
            ),
            radius = w * 0.95f,
            center = p2
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c3.copy(alpha = 0.56f), Color.Transparent),
                center = p3,
                radius = w * 0.9f
            ),
            radius = w * 0.9f,
            center = p3
        )
        drawRect(Color.Black.copy(alpha = 0.34f))
    }
}

@Composable
fun TrackArtwork(
    artworkUri: String?,
    title: String,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val palette = remember(title) { deterministicPalette(title) }
    val shape = remember(cornerRadius) { ContinuousSquircleShape(cornerRadius) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(palette.primary, palette.secondary))),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(size * 0.42f)
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUri)
                    .crossfade(true)
                    .build(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun SourceBadge(sourceType: SourceType, modifier: Modifier = Modifier) {
    val (label, bg, fg) = when (sourceType) {
        SourceType.LOCAL -> Triple("LOCAL", Color(0x2810B981), Color(0xFF34D399))
        SourceType.YOUTUBE -> Triple("YT", Color(0x28F43F5E), Color(0xFFFB7185))
        SourceType.SOUNDCLOUD -> Triple("SC", Color(0x28F97316), Color(0xFFFB923C))
        SourceType.BANDCAMP -> Triple("BC", Color(0x280EA5E9), Color(0xFF38BDF8))
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun MicroMetaChip(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.75f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun Track.microTag(): String = when (sourceType) {
    SourceType.LOCAL -> audioFormat.uppercase()
    SourceType.YOUTUBE -> "YT"
    SourceType.SOUNDCLOUD -> "SC"
    SourceType.BANDCAMP -> "BC"
}

/**
 * Clean Hybrid Metrolist + OuterTune track row with optional multi-select & swipe-right-to-play-next.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRowItem(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onSwipePlayNext: (() -> Unit)? = null
) {
    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
        else -> Color.Transparent
    }
    val rowShape = remember { ContinuousSquircleShape(14.dp) }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 78.dp.toPx() }
    var dragOffsetX by remember(track.id) { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rowSwipeX"
    )

    val swipeModifier = if (onSwipePlayNext != null && !isSelectionMode) {
        Modifier.pointerInput(track.id) {
            detectHorizontalDragGestures(
                onHorizontalDrag = { change, dragAmount ->
                    val next = (dragOffsetX + dragAmount).coerceIn(0f, swipeThresholdPx * 1.3f)
                    if (next > 0f || dragOffsetX > 0f) {
                        change.consume()
                        dragOffsetX = next
                    }
                },
                onDragEnd = {
                    if (dragOffsetX >= swipeThresholdPx) {
                        onSwipePlayNext()
                    }
                    dragOffsetX = 0f
                },
                onDragCancel = { dragOffsetX = 0f }
            )
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .then(swipeModifier)
    ) {
        if (animatedDragX > 4f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Putar Berikutnya",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = animatedDragX }
                .clip(rowShape)
                .background(containerColor)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onMoreClick
                )
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Dipilih" else "Belum dipilih",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(22.dp)
                )
            }

            Box(contentAlignment = Alignment.Center) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    title = track.title,
                    size = 52.dp,
                    cornerRadius = 12.dp
                )
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(ContinuousSquircleShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Sedang diputar",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.downloadState == DownloadState.COMPLETED && track.sourceType != SourceType.LOCAL) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = "Tersimpan offline",
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MicroMetaChip(text = track.microTag())
                    val durationSuffix = if (track.durationMs > 0L) " • ${formatDurationMs(track.durationMs)}" else ""
                    Text(
                        text = "${track.artist}$durationSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!trailingBadge.isNullOrBlank()) {
                Spacer(Modifier.width(6.dp))
                MicroMetaChip(text = trailingBadge)
            }

            if (!isSelectionMode) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opsi lagu",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackGridCard(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false
) {
    val palette = remember(track.title) { deterministicPalette(track.title) }
    val cardShape = remember { ContinuousSquircleShape(18.dp) }
    val artShape = remember { ContinuousSquircleShape(13.dp) }
    Column(
        modifier = modifier
            .sonaraGlassSurface(
                shape = cardShape,
                tint = when {
                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f)
                    isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                    else -> null
                }
            )
            .combinedClickable(onClick = onClick, onLongClick = onMoreClick)
            .padding(9.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(artShape)
                .background(Brush.linearGradient(listOf(palette.primary, palette.secondary))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(36.dp)
            )
            if (!track.artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(track.artworkUri)
                        .crossfade(true)
                        .build(),
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = track.microTag(),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                )
            } else if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
