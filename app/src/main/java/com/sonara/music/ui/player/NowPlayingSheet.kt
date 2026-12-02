package com.sonara.music.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.Track
import com.sonara.music.playback.DspState
import com.sonara.music.playback.PlaybackUiState
import com.sonara.music.playback.SleepTimerMode
import com.sonara.music.ui.LyricsUiState
import com.sonara.music.ui.components.DynamicMeshBackground
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.formatDurationMs
import com.sonara.music.ui.components.rememberArtworkPalette

@Composable
fun NowPlayingSheet(
    playbackState: PlaybackUiState,
    lyricsState: LyricsUiState,
    dspState: DspState,
    showRomaji: Boolean,
    showTranslation: Boolean,
    autoplayEnabled: Boolean,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onExportTrack: (Track) -> Unit,
    onToggleAutoplay: () -> Unit,
    onToggleRomaji: () -> Unit,
    onToggleTranslation: () -> Unit,
    onOpenEq: () -> Unit,
    onSelectSleepTimer: (SleepTimerMode) -> Unit,
    onSetSpeedPitch: (Float, Float) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit
) {
    val track = playbackState.currentTrack ?: return
    val palette = rememberArtworkPalette(track.artworkUri, track.title)

    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }

    val artScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1f else 0.88f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "artScale"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Dynamic Mesh Gradient Backdrop
        DynamicMeshBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Tutup", tint = Color.White)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "NOW PLAYING",
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${track.displayQuality} • ${track.sourceType.name}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = onOpenEq,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Icon(Icons.Default.Equalizer, contentDescription = "Equalizer", tint = Color.White)
                }
            }

            // Center Area: Artwork OR Kinetic Synced Lyrics OR Queue
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    showQueue -> QueuePanel(
                        queue = playbackState.queue,
                        currentIndex = playbackState.currentIndex,
                        onSelectIndex = {
                            onJumpToQueueIndex(it)
                            showQueue = false
                        }
                    )

                    showLyrics -> KineticLyricsPanel(
                        track = track,
                        positionMs = playbackState.positionMs,
                        lyricsState = lyricsState,
                        showRomaji = showRomaji,
                        showTranslation = showTranslation,
                        onToggleRomaji = onToggleRomaji,
                        onToggleTranslation = onToggleTranslation,
                        onSeekTo = onSeekTo
                    )

                    else -> Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        TrackArtwork(
                            artworkUri = track.artworkUri,
                            title = track.title,
                            size = 276.dp,
                            cornerRadius = 26.dp,
                            modifier = Modifier
                                .scale(artScale)
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
                        )
                        Spacer(Modifier.height(28.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { onToggleDownload(track) },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (track.downloadState == DownloadState.COMPLETED) Color(0x3310B981)
                                            else Color.White.copy(alpha = 0.12f)
                                        )
                                ) {
                                    Icon(
                                        imageVector = if (track.downloadState == DownloadState.COMPLETED) Icons.Default.DownloadDone else Icons.Default.Download,
                                        contentDescription = "Download",
                                        tint = if (track.downloadState == DownloadState.COMPLETED) Color(0xFF34D399) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(track) },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorit",
                                        tint = if (track.isFavorite) Color(0xFFFB7185) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!playbackState.errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC991B1B))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = playbackState.errorMessage,
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Seekbar
            val duration = playbackState.durationMs.coerceAtLeast(1L)
            val sliderProgress = (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            Slider(
                value = sliderProgress,
                onValueChange = { frac -> onSeekTo((frac * duration).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatDurationMs(playbackState.positionMs), fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
                Text(formatDurationMs(playbackState.durationMs), fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
            }

            Spacer(Modifier.height(8.dp))

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playbackState.shuffleEnabled) Color(0xFFF0ABFC) else Color.White.copy(alpha = 0.55f)
                    )
                }
                IconButton(onClick = onSkipPrev) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Sebelumnya", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    if (playbackState.isBuffering) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), color = Color.Black, strokeWidth = 2.5.dp)
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.Black,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                IconButton(onClick = onSkipNext) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Berikutnya", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) Color(0xFFF0ABFC) else Color.White.copy(alpha = 0.55f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Footer Action Strip: Lyrics / Autoplay / Device EQ / Speed / Sleep / Queue / Export
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FooterPillButton(
                    active = showLyrics,
                    onClick = {
                        showLyrics = !showLyrics
                        if (showLyrics) showQueue = false
                    }
                ) {
                    Icon(Icons.Default.Lyrics, contentDescription = "Lirik", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Lirik", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                FooterPillButton(active = autoplayEnabled, onClick = onToggleAutoplay) {
                    Icon(Icons.Default.AllInclusive, contentDescription = "Radio", modifier = Modifier.size(16.dp))
                }

                FooterPillButton(active = false, onClick = onOpenEq) {
                    Text(
                        text = "${dspState.activeDevice.shortLabel} • ${dspState.activePresetName}",
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FooterPillButton(active = playbackState.playbackSpeed != 1f || playbackState.playbackPitch != 1f, onClick = { showSpeedDialog = true }) {
                    Icon(Icons.Default.Speed, contentDescription = "Speed", modifier = Modifier.size(16.dp))
                }

                FooterPillButton(active = playbackState.sleepTimerMode != SleepTimerMode.OFF, onClick = { showSleepDialog = true }) {
                    Icon(Icons.Default.Bedtime, contentDescription = "Sleep Timer", modifier = Modifier.size(16.dp))
                }

                FooterPillButton(
                    active = showQueue,
                    onClick = {
                        showQueue = !showQueue
                        if (showQueue) showLyrics = false
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Antrean", modifier = Modifier.size(16.dp))
                }
            }

            if (track.isPlayableOffline) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { onExportTrack(track) }) {
                    Text("Export file audio ke Music/Sonara/", fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f))
                }
            }
        }
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SleepTimerMode.entries.forEach { mode ->
                        TextButton(
                            onClick = {
                                onSelectSleepTimer(mode)
                                showSleepDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (playbackState.sleepTimerMode == mode) "✓ ${mode.label}" else mode.label,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showSpeedDialog) {
        var speed by remember { mutableStateOf(playbackState.playbackSpeed) }
        var pitch by remember { mutableStateOf(playbackState.playbackPitch) }
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Kecepatan & Pitch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Speed: ${"%.2f".format(speed)}x")
                    Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.5f..2.0f)
                    Text("Pitch: ${"%.2f".format(pitch)}x")
                    Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.5f..2.0f)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetSpeedPitch(speed, pitch)
                    showSpeedDialog = false
                }) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onSetSpeedPitch(1f, 1f)
                    showSpeedDialog = false
                }) { Text("Reset") }
            }
        )
    }
}

@Composable
private fun KineticLyricsPanel(
    track: Track,
    positionMs: Long,
    lyricsState: LyricsUiState,
    showRomaji: Boolean,
    showTranslation: Boolean,
    onToggleRomaji: () -> Unit,
    onToggleTranslation: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    val doc = lyricsState.document
    val activeIdx = doc?.activeLineIndexAt(positionMs) ?: -1

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (lyricsState.isTranslating) "ML Kit menerjemahkan offline..." else (doc?.provider ?: "LRCLIB + ML Kit"),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FooterPillButton(active = showRomaji, onClick = onToggleRomaji) {
                    Text("Romaji", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                FooterPillButton(active = showTranslation, onClick = onToggleTranslation) {
                    Text("ID", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            lyricsState.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            }

            doc == null || doc.lines.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = lyricsState.error ?: "Lirik tidak tersedia untuk lagu ini.",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(doc.lines) { idx, line ->
                        val isActive = idx == activeIdx
                        val alpha = when {
                            !doc.isSynced -> 0.92f
                            isActive -> 1f
                            idx < activeIdx -> 0.38f
                            else -> 0.56f
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { if (doc.isSynced) onSeekTo(line.timestampMs) }
                                .alpha(alpha)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = line.text,
                                fontSize = if (isActive) 22.sp else 17.sp,
                                lineHeight = if (isActive) 28.sp else 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            if (showRomaji && !line.romanized.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = line.romanized,
                                    fontSize = 13.sp,
                                    color = Color(0xFFF5D0FE),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (showTranslation && !line.translated.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = line.translated,
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.82f),
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueuePanel(
    queue: List<Track>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        Text("Antrean Putar (${queue.size})", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(queue) { idx, item ->
                val active = idx == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                        .clickable { onSelectIndex(idx) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(artworkUri = item.artworkUri, title = item.title, size = 40.dp, cornerRadius = 8.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, color = Color.White, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun FooterPillButton(
    active: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides if (active) Color.Black else Color.White
        ) {
            content()
        }
    }
}
