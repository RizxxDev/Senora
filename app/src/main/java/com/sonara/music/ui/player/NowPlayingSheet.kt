package com.sonara.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import com.sonara.music.playback.DspState
import com.sonara.music.playback.PlaybackUiState
import com.sonara.music.playback.SleepTimerMode
import com.sonara.music.ui.LyricsUiState
import com.sonara.music.ui.components.DynamicMeshBackground
import com.sonara.music.ui.components.MorphingPlayPauseButton
import com.sonara.music.ui.components.SquigglySeekBar
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.formatDurationMs
import com.sonara.music.ui.components.rememberArtworkPalette

enum class PlayerDrawerTab(val label: String) {
    UP_NEXT("Up Next"),
    LYRICS("Lirik")
}

/**
 * Fullscreen Now Playing content inside ExpandablePlayerSheet:
 * - Dynamic Mesh Gradient backdrop from album artwork
 * - Interactive audiophile quality/device pill linking straight to 10-Band EQ
 * - Horizontal swipeable artwork stage
 * - SquigglySeekBar + Morphing Play/Pause M3 Expressive controls
 * - Expandable bottom drawer for Up Next (Queue) and Kinetic/Word-by-Word Karaoke Lyrics
 */
@Composable
fun NowPlayingFullContent(
    playbackState: PlaybackUiState,
    lyricsState: LyricsUiState,
    dspState: DspState,
    downloadProgress: Float?,
    showRomaji: Boolean,
    showTranslation: Boolean,
    autoplayEnabled: Boolean,
    drawerTab: PlayerDrawerTab?,
    collapseDragModifier: Modifier,
    onDrawerTabChange: (PlayerDrawerTab?) -> Unit,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onOpenTrackMenu: (Track) -> Unit,
    onToggleAutoplay: () -> Unit,
    onToggleRomaji: () -> Unit,
    onToggleTranslation: () -> Unit,
    onOpenEq: () -> Unit,
    onSelectSleepTimer: (SleepTimerMode) -> Unit,
    onSetSpeedPitch: (Float, Float) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit
) {
    val track = playbackState.currentTrack ?: return
    val palette = rememberArtworkPalette(track.artworkUri, track.title)
    val density = LocalDensity.current

    var showSleepDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var previewSeekFraction by remember { mutableStateOf<Float?>(null) }

    val artScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1f else 0.90f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "artScale"
    )

    var artDragX by remember(track.id) { mutableFloatStateOf(0f) }
    val animatedArtDragX by animateFloatAsState(
        targetValue = artDragX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "artDragX"
    )
    val swipeThresholdPx = with(density) { 88.dp.toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
        DynamicMeshBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar (supports vertical drag-to-collapse)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(collapseDragModifier),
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
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup", tint = Color.White)
                }

                // Interactive Audiophile Quality & Output Device Pill -> opens 10-Band EQ
                val audiophileText = buildString {
                    append(track.audioFormat.uppercase())
                    if (track.bitrateKbps > 0) {
                        append(" • ")
                        append(track.bitrateKbps)
                        append("k")
                    }
                    append(" • ")
                    append(dspState.activeDevice.shortLabel)
                    if (dspState.enabled) {
                        append(" • ")
                        append(dspState.activePresetName)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            if (dspState.enabled) Color(0x33E879F9) else Color.White.copy(alpha = 0.14f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (dspState.enabled) Color(0x88F0ABFC) else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .clickable(onClick = onOpenEq)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = if (dspState.enabled) Color(0xFFF5D0FE) else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = audiophileText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { onOpenTrackMenu(track) },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi Lagu", tint = Color.White)
                }
            }

            // Center Stage: Swipeable Artwork + Track Header
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(collapseDragModifier),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                translationX = animatedArtDragX
                                rotationZ = (animatedArtDragX / 45f).coerceIn(-6f, 6f)
                            }
                            .pointerInput(track.id) {
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        artDragX = (artDragX + dragAmount)
                                            .coerceIn(-swipeThresholdPx * 1.3f, swipeThresholdPx * 1.3f)
                                    },
                                    onDragEnd = {
                                        if (artDragX <= -swipeThresholdPx) onSkipNext()
                                        else if (artDragX >= swipeThresholdPx) onSkipPrev()
                                        artDragX = 0f
                                    },
                                    onDragCancel = { artDragX = 0f }
                                )
                            }
                    ) {
                        TrackArtwork(
                            artworkUri = track.artworkUri,
                            title = track.title,
                            size = 284.dp,
                            cornerRadius = 26.dp,
                            modifier = Modifier
                                .scale(artScale)
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(26.dp))
                        )
                    }

                    Spacer(Modifier.height(26.dp))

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
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (track.sourceType != SourceType.LOCAL) {
                                IconButton(
                                    onClick = { onToggleDownload(track) },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (track.downloadState == DownloadState.COMPLETED) Color(0x3310B981)
                                            else Color.White.copy(alpha = 0.14f)
                                        )
                                ) {
                                    if (downloadProgress != null) {
                                        CircularProgressIndicator(
                                            progress = { downloadProgress },
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (track.downloadState == DownloadState.COMPLETED) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                            contentDescription = "Unduh Offline",
                                            tint = if (track.downloadState == DownloadState.COMPLETED) Color(0xFF34D399) else Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { onToggleFavorite(track) },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorit",
                                    tint = if (track.isFavorite) Color(0xFFFB7185) else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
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

            // Squiggly Seekbar + Duration Row
            val duration = playbackState.durationMs.coerceAtLeast(1L)
            val actualProgress = (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            val shownPosMs = previewSeekFraction?.let { (it * duration).toLong() } ?: playbackState.positionMs

            SquigglySeekBar(
                progress = actualProgress,
                isPlaying = playbackState.isPlaying,
                onSeekPreview = { previewSeekFraction = it },
                onSeekFinished = { frac ->
                    previewSeekFraction = null
                    onSeekTo((frac * duration).toLong())
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDurationMs(shownPosMs),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.78f)
                )
                if (playbackState.sleepTimerMode != SleepTimerMode.OFF) {
                    val sleepLabel = playbackState.sleepRemainingMs?.let {
                        "Sleep ${formatDurationMs(it)}"
                    } ?: "Sleep: Akhir Lagu"
                    Text(
                        text = sleepLabel,
                        fontSize = 10.5.sp,
                        color = Color(0xFFF5D0FE),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = formatDurationMs(playbackState.durationMs),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }

            Spacer(Modifier.height(10.dp))

            // M3 Expressive Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playbackState.shuffleEnabled) Color(0xFFF0ABFC) else Color.White.copy(alpha = 0.55f)
                    )
                }
                IconButton(onClick = onSkipPrev) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Sebelumnya",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
                MorphingPlayPauseButton(
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    onClick = onTogglePlay
                )
                IconButton(onClick = onSkipNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Berikutnya",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) Color(0xFFF0ABFC) else Color.White.copy(alpha = 0.55f)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Metrolist-style Bottom Drawer Bar: UP NEXT | LIRIK + Quick Tools
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var dragSum = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragSum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragSum += dragAmount
                                if (dragSum < -48f) {
                                    onDrawerTabChange(PlayerDrawerTab.UP_NEXT)
                                }
                            }
                        )
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerPillButton(
                        active = drawerTab == PlayerDrawerTab.UP_NEXT,
                        onClick = { onDrawerTabChange(PlayerDrawerTab.UP_NEXT) }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("UP NEXT", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    PlayerPillButton(
                        active = drawerTab == PlayerDrawerTab.LYRICS,
                        onClick = { onDrawerTabChange(PlayerDrawerTab.LYRICS) }
                    ) {
                        Icon(Icons.Rounded.Lyrics, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("LIRIK", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerPillButton(active = autoplayEnabled, onClick = onToggleAutoplay) {
                        Icon(Icons.Rounded.AllInclusive, contentDescription = "Radio", modifier = Modifier.size(16.dp))
                    }
                    PlayerPillButton(
                        active = playbackState.playbackSpeed != 1f || playbackState.playbackPitch != 1f,
                        onClick = { showSpeedDialog = true }
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = "Speed & Pitch", modifier = Modifier.size(16.dp))
                    }
                    PlayerPillButton(
                        active = playbackState.sleepTimerMode != SleepTimerMode.OFF,
                        onClick = { showSleepDialog = true }
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = "Sleep Timer", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Expandable Frosted Glass Drawer for Up Next & Kinetic Karaoke Lyrics
        AnimatedVisibility(
            visible = drawerTab != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            if (drawerTab != null) {
                ExpandablePlayerDrawer(
                    activeTab = drawerTab,
                    track = track,
                    playbackState = playbackState,
                    lyricsState = lyricsState,
                    showRomaji = showRomaji,
                    showTranslation = showTranslation,
                    onSelectTab = onDrawerTabChange,
                    onClose = { onDrawerTabChange(null) },
                    onSeekTo = onSeekTo,
                    onToggleRomaji = onToggleRomaji,
                    onToggleTranslation = onToggleTranslation,
                    onJumpToQueueIndex = onJumpToQueueIndex,
                    onRemoveFromQueue = onRemoveFromQueue
                )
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
        var speed by remember { mutableFloatStateOf(playbackState.playbackSpeed) }
        var pitch by remember { mutableFloatStateOf(playbackState.playbackPitch) }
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
private fun ExpandablePlayerDrawer(
    activeTab: PlayerDrawerTab,
    track: Track,
    playbackState: PlaybackUiState,
    lyricsState: LyricsUiState,
    showRomaji: Boolean,
    showTranslation: Boolean,
    onSelectTab: (PlayerDrawerTab) -> Unit,
    onClose: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleRomaji: () -> Unit,
    onToggleTranslation: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.84f)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Color(0xF0101016))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        // Drag-down handle & Tab switcher (drag gesture stays exclusively on header so LazyColumn scrolls cleanly)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var dragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragY = 0f },
                        onVerticalDrag = { _, delta -> dragY += delta },
                        onDragEnd = { if (dragY > 64f) onClose() }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.35f))
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerDrawerTab.entries.forEach { tab ->
                        PlayerPillButton(
                            active = tab == activeTab,
                            onClick = { onSelectTab(tab) }
                        ) {
                            Text(tab.label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup Drawer", tint = Color.White)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            PlayerDrawerTab.UP_NEXT -> QueuePanel(
                queue = playbackState.queue,
                currentIndex = playbackState.currentIndex,
                onSelectIndex = {
                    onJumpToQueueIndex(it)
                    onClose()
                },
                onRemoveIndex = onRemoveFromQueue
            )

            PlayerDrawerTab.LYRICS -> KineticLyricsPanel(
                track = track,
                positionMs = playbackState.positionMs,
                lyricsState = lyricsState,
                showRomaji = showRomaji,
                showTranslation = showTranslation,
                onToggleRomaji = onToggleRomaji,
                onToggleTranslation = onToggleTranslation,
                onSeekTo = onSeekTo
            )
        }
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

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (lyricsState.isTranslating) "ML Kit menerjemahkan offline..." else (doc?.provider ?: "LRCLIB + ML Kit"),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlayerPillButton(active = showRomaji, onClick = onToggleRomaji) {
                    Text("Romaji", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                PlayerPillButton(active = showTranslation, onClick = onToggleTranslation) {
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
                    contentPadding = PaddingValues(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(doc.lines) { idx, line ->
                        val isActive = idx == activeIdx
                        val alpha = when {
                            !doc.isSynced -> 0.92f
                            isActive -> 1f
                            idx < activeIdx -> 0.38f
                            else -> 0.54f
                        }
                        val nextTs = doc.lines.getOrNull(idx + 1)?.timestampMs

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { if (doc.isSynced) onSeekTo(line.timestampMs) }
                                .alpha(alpha)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            if (isActive && line.words.isNotEmpty()) {
                                val wordProgress = line.activeWordProgressAt(positionMs, nextTs)
                                val annotated = buildAnnotatedString {
                                    line.words.forEachIndexed { wIdx, word ->
                                        val prog = wordProgress.getOrElse(wIdx) { 0f }
                                        val wordColor = when {
                                            prog >= 0.99f -> Color.White
                                            prog > 0f -> Color(0xFFF5D0FE)
                                            else -> Color.White.copy(alpha = 0.44f)
                                        }
                                        withStyle(
                                            SpanStyle(
                                                color = wordColor,
                                                fontWeight = if (prog > 0f) FontWeight.ExtraBold else FontWeight.Bold
                                            )
                                        ) {
                                            append(word.text)
                                        }
                                        if (wIdx < line.words.lastIndex && !word.text.endsWith(" ")) {
                                            append(" ")
                                        }
                                    }
                                }
                                Text(
                                    text = annotated,
                                    fontSize = 23.sp,
                                    lineHeight = 30.sp
                                )
                            } else {
                                Text(
                                    text = line.text,
                                    fontSize = if (isActive) 23.sp else 17.sp,
                                    lineHeight = if (isActive) 30.sp else 23.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }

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
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Antrean Putar (${queue.size})",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            itemsIndexed(queue) { idx, item ->
                val active = idx == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                        .clickable { onSelectIndex(idx) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(artworkUri = item.artworkUri, title = item.title, size = 42.dp, cornerRadius = 9.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = Color.White,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.artist} • ${item.audioFormat.uppercase()}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!active && queue.size > 1) {
                        IconButton(onClick = { onRemoveIndex(idx) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus dari antrean",
                                tint = Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerPillButton(
    active: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides if (active) Color.Black else Color.White
        ) {
            content()
        }
    }
}
