package com.sonara.music.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.compose.AsyncImage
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
                val loader = ImageLoader(context)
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

/**
 * Apple Music-inspired organic moving mesh gradient derived from the active album artwork palette.
 */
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
        drawRect(Color(0xFF06060A))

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
                colors = listOf(c1.copy(alpha = 0.78f), Color.Transparent),
                center = p1,
                radius = w * 0.95f
            ),
            radius = w * 0.95f,
            center = p1
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.70f), Color.Transparent),
                center = p2,
                radius = w * 0.95f
            ),
            radius = w * 0.95f,
            center = p2
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c3.copy(alpha = 0.60f), Color.Transparent),
                center = p3,
                radius = w * 0.9f
            ),
            radius = w * 0.9f,
            center = p3
        )
        drawRect(Color.Black.copy(alpha = 0.28f))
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
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(listOf(palette.primary, palette.secondary))),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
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
fun TrackRowItem(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleDownload: () -> Unit,
    onExportToMusic: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val bgColor = if (isActive) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(artworkUri = track.artworkUri, title = track.title, size = 48.dp, cornerRadius = 11.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.downloadState == DownloadState.COMPLETED && track.sourceType != SourceType.LOCAL) {
                    Icon(
                        imageVector = Icons.Default.DownloadDone,
                        contentDescription = "Offline",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${track.artist} • ${track.displayQuality}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        SourceBadge(track.sourceType)
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Opsi",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Putar Berikutnya") },
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Tambah ke Playlist") },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                if (track.sourceType != SourceType.LOCAL) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (track.downloadState == DownloadState.COMPLETED) "Hapus Unduhan Offline"
                                else "Unduh Offline (+ Lirik & Cover)"
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleDownload()
                        }
                    )
                }
                if (onExportToMusic != null && track.isPlayableOffline) {
                    DropdownMenuItem(
                        text = { Text("Export ke Folder Music/") },
                        onClick = {
                            menuExpanded = false
                            onExportToMusic()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    onTogglePlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = Color(0xEE18181D),
        contentColor = Color.White,
        tonalElevation = 8.dp,
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(artworkUri = track.artworkUri, title = track.title, size = 42.dp, cornerRadius = 10.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} • ${track.displayQuality}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorit",
                        tint = if (track.isFavorite) Color(0xFFFB7185) else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.18f)
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
