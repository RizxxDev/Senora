package com.sonara.music.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.sonara.music.data.local.SonaraSettings
import com.sonara.music.data.local.SurfaceStyle
import com.sonara.music.domain.model.Track
import com.sonara.music.playback.DspState
import com.sonara.music.playback.PlaybackUiState
import com.sonara.music.playback.SleepTimerMode
import com.sonara.music.ui.LyricsUiState
import com.sonara.music.ui.components.ContinuousSquircleShape
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.rememberArtworkPalette
import com.sonara.music.ui.components.sonaraGlassSurface
import kotlinx.coroutines.launch
import kotlin.math.abs

@Stable
class SonaraPlayerSheetState {
    val progressAnim = Animatable(0f)

    val progress: Float
        get() = progressAnim.value

    val isExpanded: Boolean
        get() = progress > 0.5f

    suspend fun expand() {
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f)
        )
    }

    suspend fun collapse() {
        progressAnim.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f)
        )
    }

    suspend fun snapDrag(velocityY: Float) {
        val target = when {
            velocityY < -450f -> 1f
            velocityY > 450f -> 0f
            progress >= 0.42f -> 1f
            else -> 0f
        }
        progressAnim.animateTo(
            targetValue = target,
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f)
        )
    }
}

@Composable
fun rememberSonaraPlayerSheetState(): SonaraPlayerSheetState = remember {
    SonaraPlayerSheetState()
}

@Composable
fun ExpandablePlayerSheet(
    sheetState: SonaraPlayerSheetState,
    playbackState: PlaybackUiState,
    lyricsState: LyricsUiState,
    dspState: DspState,
    settings: SonaraSettings,
    downloadProgress: Float?,
    dockCollapseFraction: Float,
    drawerTab: PlayerDrawerTab?,
    onDrawerTabChange: (PlayerDrawerTab?) -> Unit,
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
    onSaveQueueAsPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val baseDockClearance = lerp(84.dp + navBottomDp, 12.dp + navBottomDp, dockCollapseFraction.coerceIn(0f, 1f))
    val palette = rememberArtworkPalette(track.artworkUri, track.title)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullHeightDp = maxHeight
        val collapsedHeightDp = 70.dp
        val fullRangePx = with(density) { (fullHeightDp - collapsedHeightDp - baseDockClearance).toPx().coerceAtLeast(1f) }

        val progress = sheetState.progress.coerceIn(0f, 1f)
        val currentHeightDp = lerp(collapsedHeightDp, fullHeightDp, progress)
        val currentBottomOffsetDp = lerp(baseDockClearance, 0.dp, progress)
        val horizontalPadDp = lerp(14.dp, 0.dp, progress)
        val cornerRadiusDp = lerp(22.dp, 0.dp, progress)
        val containerShape = if (cornerRadiusDp > 0.dp) ContinuousSquircleShape(cornerRadiusDp) else RoundedCornerShape(0.dp)

        val collapseDragModifier = if (drawerTab == null) {
            Modifier.pointerInput(fullRangePx) {
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val deltaProgress = -dragAmount / fullRangePx
                        scope.launch {
                            sheetState.progressAnim.snapTo(
                                (sheetState.progress + deltaProgress).coerceIn(0f, 1f)
                            )
                        }
                    },
                    onDragEnd = {
                        val velY = tracker.calculateVelocity().y
                        scope.launch { sheetState.snapDrag(velY) }
                    },
                    onDragCancel = {
                        scope.launch { sheetState.snapDrag(0f) }
                    }
                )
            }
        } else {
            Modifier
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, -with(density) { currentBottomOffsetDp.roundToPx() }) }
                .padding(horizontal = horizontalPadDp)
                .fillMaxWidth()
                .height(currentHeightDp)
                .clip(containerShape),
            shape = containerShape,
            color = Color(0xFF0A0A0F),
            shadowElevation = if (progress < 0.98f) 14.dp else 0.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val fullAlpha = ((progress - 0.12f) / 0.88f).coerceIn(0f, 1f)
                if (progress > 0.04f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(fullAlpha)
                    ) {
                        NowPlayingFullContent(
                            playbackState = playbackState,
                            lyricsState = lyricsState,
                            dspState = dspState,
                            settings = settings,
                            downloadProgress = downloadProgress,
                            drawerTab = drawerTab,
                            collapseDragModifier = collapseDragModifier,
                            onDrawerTabChange = onDrawerTabChange,
                            onDismiss = { scope.launch { sheetState.collapse() } },
                            onTogglePlay = onTogglePlay,
                            onSeekTo = onSeekTo,
                            onSkipPrev = onSkipPrev,
                            onSkipNext = onSkipNext,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleFavorite = onToggleFavorite,
                            onToggleDownload = onToggleDownload,
                            onOpenTrackMenu = onOpenTrackMenu,
                            onToggleAutoplay = onToggleAutoplay,
                            onToggleRomaji = onToggleRomaji,
                            onToggleTranslation = onToggleTranslation,
                            onToggleFloatingLyrics = onToggleFloatingLyrics,
                            onOpenShareLyrics = onOpenShareLyrics,
                            onOpenEq = onOpenEq,
                            onSelectSleepTimer = onSelectSleepTimer,
                            onSetSpeedPitch = onSetSpeedPitch,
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

                // Collapsed Floating MiniPlayer Layer (Sonara Signature Liquid Glass + album tint)
                val miniAlpha = (1f - progress * 2.8f).coerceIn(0f, 1f)
                if (miniAlpha > 0.01f) {
                    val touchSlop = LocalViewConfiguration.current.touchSlop
                    var swipeOffsetX by remember(track.id) { mutableFloatStateOf(0f) }
                    val animatedSwipeX by animateFloatAsState(
                        targetValue = swipeOffsetX,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "miniSwipeX"
                    )
                    val swipeThresholdPx = with(density) { 74.dp.toPx() }
                    val songProgress = if (playbackState.durationMs > 0L) {
                        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    val isGlass = settings.surfaceStyle == SurfaceStyle.GLASS
                    val miniBrush = if (isGlass) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                palette.primary.copy(alpha = 0.44f),
                                Color(0xEB16161F),
                                palette.secondary.copy(alpha = 0.36f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xFF1A1A22), Color(0xFF1A1A22)))
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(miniAlpha)
                            .sonaraGlassSurface(shape = containerShape, tint = Color.Transparent, borderAlpha = 0.22f)
                            .background(miniBrush)
                            .pointerInput(track.id, fullRangePx) {
                                val velocityTracker = VelocityTracker()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    velocityTracker.resetTracking()
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    var axis = 0

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            if (axis == 0) {
                                                scope.launch { sheetState.expand() }
                                            } else if (axis == 1) {
                                                if (totalDx <= -swipeThresholdPx) onSkipNext()
                                                else if (totalDx >= swipeThresholdPx) onSkipPrev()
                                                swipeOffsetX = 0f
                                            } else if (axis == 2) {
                                                val velY = velocityTracker.calculateVelocity().y
                                                scope.launch { sheetState.snapDrag(velY) }
                                            }
                                            break
                                        }

                                        val delta = change.positionChange()
                                        totalDx += delta.x
                                        totalDy += delta.y

                                        if (axis == 0 && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                                            axis = if (abs(totalDx) > abs(totalDy)) 1 else 2
                                        }

                                        if (axis == 1) {
                                            change.consume()
                                            swipeOffsetX = totalDx.coerceIn(-swipeThresholdPx * 1.4f, swipeThresholdPx * 1.4f)
                                        } else if (axis == 2) {
                                            change.consume()
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            val deltaProgress = -delta.y / fullRangePx
                                            scope.launch {
                                                sheetState.progressAnim.snapTo(
                                                    (sheetState.progress + deltaProgress).coerceIn(0f, 1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer { translationX = animatedSwipeX },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtwork(
                                        artworkUri = track.artworkUri,
                                        title = track.title,
                                        size = 44.dp,
                                        cornerRadius = 11.dp
                                    )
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
                                            text = "${track.artist} • ${track.audioFormat.uppercase()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { onToggleFavorite(track) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorit",
                                        tint = if (track.isFavorite) Color(0xFFFB7185) else Color.White.copy(alpha = 0.84f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable(onClick = onTogglePlay),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (playbackState.isBuffering) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.Black,
                                            strokeWidth = 2.2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Play/Pause",
                                            tint = Color.Black,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { songProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.2f)
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}
