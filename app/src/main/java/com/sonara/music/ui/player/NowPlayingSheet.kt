package com.sonara.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.sonara.music.data.local.LyricsAlignment
import com.sonara.music.data.local.PlayerBackgroundStyle
import com.sonara.music.data.local.SonaraSettings
import com.sonara.music.data.lyrics.findInstrumentalInterludeProgress
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import com.sonara.music.playback.DspState
import com.sonara.music.playback.PlaybackUiState
import com.sonara.music.playback.SleepTimerMode
import com.sonara.music.ui.LyricsUiState
import com.sonara.music.ui.components.ContinuousSquircleShape
import com.sonara.music.ui.components.DynamicMeshBackground
import com.sonara.music.ui.components.MeshPalette
import com.sonara.music.ui.components.MorphingPlayPauseButton
import com.sonara.music.ui.components.SonaraSeekBar
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.formatDurationMs
import com.sonara.music.ui.components.rememberArtworkPalette
import kotlin.math.PI
import kotlin.math.sin

enum class PlayerDrawerTab(val label: String) {
    UP_NEXT("Up Next"),
    LYRICS("Lirik")
}

@Composable
fun NowPlayingFullContent(
    playbackState: PlaybackUiState,
    lyricsState: LyricsUiState,
    dspState: DspState,
    settings: SonaraSettings,
    downloadProgress: Float?,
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
    onToggleFloatingLyrics: () -> Unit,
    onOpenShareLyrics: (Int) -> Unit,
    onOpenEq: () -> Unit,
    onSelectSleepTimer: (SleepTimerMode) -> Unit,
    onSetSpeedPitch: (Float, Float) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onToggleQueueLock: () -> Unit,
    onRemovePlayedFromQueue: () -> Unit,
    onClearUpcomingQueue: () -> Unit,
    onSaveQueueAsPlaylist: () -> Unit
) {
    val track = playbackState.currentTrack ?: return
    val palette = rememberArtworkPalette(track.artworkUri, track.title)
    val density = LocalDensity.current

    var showSleepDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var previewSeekFraction by remember { mutableStateOf<Float?>(null) }
    var lyricsFullscreen by remember { mutableStateOf(false) }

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
        PlayerBackgroundLayer(
            style = settings.playerBackgroundStyle,
            artworkUri = track.artworkUri,
            palette = palette
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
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
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup", tint = Color.White)
                }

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
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi Lagu", tint = Color.White)
                }
            }

            // Center Artwork Stage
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
                        val artShape = remember { ContinuousSquircleShape(28.dp) }
                        TrackArtwork(
                            artworkUri = track.artworkUri,
                            title = track.title,
                            size = 286.dp,
                            cornerRadius = 28.dp,
                            modifier = Modifier
                                .scale(artScale)
                                .border(1.dp, Color.White.copy(alpha = 0.24f), artShape)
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

            // Dynamic 5-Style Seekbar + Duration Row
            val duration = playbackState.durationMs.coerceAtLeast(1L)
            val actualProgress = (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            val shownPosMs = previewSeekFraction?.let { (it * duration).toLong() } ?: playbackState.positionMs

            SonaraSeekBar(
                progress = actualProgress,
                isPlaying = playbackState.isPlaying,
                style = settings.sliderStyle,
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

            // Transport Controls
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

            // Bottom Drawer Strip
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
                    PlayerPillButton(active = settings.autoplayEnabled, onClick = onToggleAutoplay) {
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

        // Expandable Frosted Drawer (Up Next Queue + Apple Music Lyrics)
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
                    settings = settings,
                    isFullscreen = lyricsFullscreen && drawerTab == PlayerDrawerTab.LYRICS,
                    onToggleFullscreen = { lyricsFullscreen = !lyricsFullscreen },
                    onSelectTab = onDrawerTabChange,
                    onClose = {
                        lyricsFullscreen = false
                        onDrawerTabChange(null)
                    },
                    onSeekTo = onSeekTo,
                    onToggleRomaji = onToggleRomaji,
                    onToggleTranslation = onToggleTranslation,
                    onToggleFloatingLyrics = onToggleFloatingLyrics,
                    onOpenShareLyrics = onOpenShareLyrics,
                    onJumpToQueueIndex = onJumpToQueueIndex,
                    onRemoveFromQueue = onRemoveFromQueue,
                    onMoveQueueItem = onMoveQueueItem,
                    onToggleQueueLock = onToggleQueueLock,
                    onRemovePlayedFromQueue = onRemovePlayedFromQueue,
                    onClearUpcomingQueue = onClearUpcomingQueue,
                    onSaveQueueAsPlaylist = onSaveQueueAsPlaylist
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
private fun PlayerBackgroundLayer(
    style: PlayerBackgroundStyle,
    artworkUri: String?,
    palette: MeshPalette
) {
    val context = LocalContext.current
    when (style) {
        PlayerBackgroundStyle.DYNAMIC_MESH -> DynamicMeshBackground(palette = palette)

        PlayerBackgroundStyle.AMOLED_SOLID -> {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black))
        }

        PlayerBackgroundStyle.GRADIENT -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(palette.primary, palette.secondary, Color(0xFF07070B))
                        )
                    )
            )
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        }

        PlayerBackgroundStyle.FULL_COVER -> {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF08080D)))
            if (!artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(artworkUri).crossfade(true).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Black.copy(alpha = 0.38f),
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )
        }

        PlayerBackgroundStyle.BLURRED_COVER -> {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF08080D)))
            if (!artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(artworkUri).crossfade(true).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(46.dp)
                )
            }
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
        }
    }
}

@Composable
private fun ExpandablePlayerDrawer(
    activeTab: PlayerDrawerTab,
    track: Track,
    playbackState: PlaybackUiState,
    lyricsState: LyricsUiState,
    settings: SonaraSettings,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onSelectTab: (PlayerDrawerTab) -> Unit,
    onClose: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleRomaji: () -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleFloatingLyrics: () -> Unit,
    onOpenShareLyrics: (Int) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onToggleQueueLock: () -> Unit,
    onRemovePlayedFromQueue: () -> Unit,
    onClearUpcomingQueue: () -> Unit,
    onSaveQueueAsPlaylist: () -> Unit
) {
    val heightFraction by animateFloatAsState(
        targetValue = if (isFullscreen) 1.0f else 0.84f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "drawerHeight"
    )
    val drawerShape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(heightFraction)
            .clip(drawerShape)
            .background(Color(0xF20D0D13))
            .border(1.dp, Color.White.copy(alpha = 0.14f), drawerShape)
            .let { if (isFullscreen) it.statusBarsPadding() else it }
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (activeTab == PlayerDrawerTab.LYRICS) {
                        IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = "Layar Penuh",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup Drawer", tint = Color.White)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            PlayerDrawerTab.UP_NEXT -> QueuePanel(
                queue = playbackState.queue,
                currentIndex = playbackState.currentIndex,
                queueLocked = playbackState.queueLocked,
                onSelectIndex = {
                    onJumpToQueueIndex(it)
                    onClose()
                },
                onRemoveIndex = onRemoveFromQueue,
                onMoveItem = onMoveQueueItem,
                onToggleLock = onToggleQueueLock,
                onRemovePlayed = onRemovePlayedFromQueue,
                onClearUpcoming = onClearUpcomingQueue,
                onSaveAsPlaylist = onSaveQueueAsPlaylist
            )

            PlayerDrawerTab.LYRICS -> KineticLyricsPanel(
                track = track,
                positionMs = playbackState.positionMs,
                lyricsState = lyricsState,
                settings = settings,
                onToggleRomaji = onToggleRomaji,
                onToggleTranslation = onToggleTranslation,
                onToggleFloatingLyrics = onToggleFloatingLyrics,
                onOpenShareLyrics = onOpenShareLyrics,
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
    settings: SonaraSettings,
    onToggleRomaji: () -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleFloatingLyrics: () -> Unit,
    onOpenShareLyrics: (Int) -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    val doc = lyricsState.document
    val activeIdx = doc?.activeLineIndexAt(positionMs) ?: -1
    val interludeProgress = if (settings.lyricsIntervalDots && doc != null && doc.isSynced) {
        findInstrumentalInterludeProgress(doc.lines, positionMs)
    } else null

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    val textAlign = when (settings.lyricsAlignment) {
        LyricsAlignment.LEFT -> TextAlign.Start
        LyricsAlignment.CENTER -> TextAlign.Center
        LyricsAlignment.RIGHT -> TextAlign.End
    }
    val colAlign = when (settings.lyricsAlignment) {
        LyricsAlignment.LEFT -> Alignment.Start
        LyricsAlignment.CENTER -> Alignment.CenterHorizontally
        LyricsAlignment.RIGHT -> Alignment.End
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (doc != null && doc.lines.isNotEmpty()) {
                    item {
                        PlayerPillButton(active = false, onClick = { onOpenShareLyrics(activeIdx.coerceAtLeast(0)) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Bagikan Lirik", modifier = Modifier.size(14.dp))
                        }
                    }
                }
                item {
                    PlayerPillButton(active = settings.floatingLyricsEnabled, onClick = onToggleFloatingLyrics) {
                        Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Lirik Mengambang", modifier = Modifier.size(14.dp))
                    }
                }
                item {
                    PlayerPillButton(active = settings.showRomanization, onClick = onToggleRomaji) {
                        Text("Romaji", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                item {
                    PlayerPillButton(active = settings.showTranslation, onClick = onToggleTranslation) {
                        Text("ID", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (interludeProgress != null) {
            Spacer(Modifier.height(8.dp))
            InstrumentalInterludeDots(alignment = colAlign)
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
                            idx < activeIdx -> 0.36f
                            else -> 0.52f
                        }
                        val inactiveBlur = if (settings.lyricsBlurInactive && doc.isSynced && !isActive) 2.2.dp else 0.dp
                        val nextTs = doc.lines.getOrNull(idx + 1)?.timestampMs
                        val activeSizeSp = (23f * settings.lyricsTextScale).sp
                        val inactiveSizeSp = (17.5f * settings.lyricsTextScale).sp

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { if (doc.isSynced) onSeekTo(line.timestampMs) }
                                .alpha(alpha)
                                .let { if (inactiveBlur > 0.dp) it.blur(inactiveBlur) else it }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalAlignment = colAlign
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
                                    fontSize = activeSizeSp,
                                    lineHeight = (30f * settings.lyricsTextScale).sp,
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    text = line.text,
                                    fontSize = if (isActive) activeSizeSp else inactiveSizeSp,
                                    lineHeight = ((if (isActive) 30f else 23f) * settings.lyricsTextScale).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (settings.showRomanization && !line.romanized.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = line.romanized,
                                    fontSize = (13f * settings.lyricsTextScale).sp,
                                    color = Color(0xFFF5D0FE),
                                    fontWeight = FontWeight.Medium,
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (settings.showTranslation && !line.translated.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = line.translated,
                                    fontSize = (13f * settings.lyricsTextScale).sp,
                                    color = Color.White.copy(alpha = 0.82f),
                                    fontStyle = FontStyle.Italic,
                                    textAlign = textAlign,
                                    modifier = Modifier.fillMaxWidth()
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
private fun InstrumentalInterludeDots(alignment: Alignment.Horizontal) {
    val inf = rememberInfiniteTransition(label = "interludeDots")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "dotsPhase"
    )
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { idx ->
                val pulse = 0.55f + 0.45f * sin(phase - idx * 0.9f)
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.45f + 0.5f * pulse.coerceIn(0f, 1f)))
                )
            }
        }
    }
}

@Composable
private fun QueuePanel(
    queue: List<Track>,
    currentIndex: Int,
    queueLocked: Boolean,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onToggleLock: () -> Unit,
    onRemovePlayed: () -> Unit,
    onClearUpcoming: () -> Unit,
    onSaveAsPlaylist: () -> Unit
) {
    val totalDurationMs = remember(queue) { queue.sumOf { it.durationMs.coerceAtLeast(0L) } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Antrean Putar",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${queue.size} lagu · ${formatDurationMs(totalDurationMs)}",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.5.sp
                )
            }
            PlayerPillButton(active = queueLocked, onClick = onToggleLock) {
                Icon(
                    imageVector = if (queueLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = "Kunci Antrean",
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (queueLocked) "Terkunci" else "Kunci", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                PlayerPillButton(active = false, onClick = onSaveAsPlaylist) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Simpan Playlist", fontSize = 11.sp)
                }
            }
            if (!queueLocked && currentIndex > 0) {
                item {
                    PlayerPillButton(active = false, onClick = onRemovePlayed) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hapus Terputar", fontSize = 11.sp)
                    }
                }
            }
            if (!queueLocked && queue.size > 1) {
                item {
                    PlayerPillButton(active = false, onClick = onClearUpcoming) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kosongkan", fontSize = 11.sp)
                    }
                }
            }
        }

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
                    if (!queueLocked) {
                        if (idx > 0) {
                            IconButton(onClick = { onMoveItem(idx, idx - 1) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Naik", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                            }
                        }
                        if (idx < queue.lastIndex) {
                            IconButton(onClick = { onMoveItem(idx, idx + 1) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Turun", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                            }
                        }
                        if (!active && queue.size > 1) {
                            IconButton(onClick = { onRemoveIndex(idx) }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hapus dari antrean",
                                    tint = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(17.dp)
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
