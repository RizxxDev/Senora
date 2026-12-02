package com.sonara.music.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.sonara.music.data.local.SettingsRepository
import com.sonara.music.data.provider.ProviderRegistry
import com.sonara.music.data.repository.LibraryRepository
import com.sonara.music.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class SleepTimerMode(val label: String, val minutes: Int?) {
    OFF("Mati", null),
    MIN_15("15 menit", 15),
    MIN_30("30 menit", 30),
    MIN_60("60 menit", 60),
    END_OF_TRACK("Akhir Lagu Ini", -1)
}

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.OFF,
    val sleepRemainingMs: Long? = null,
    val errorMessage: String? = null
)

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryRepository: LibraryRepository,
    private val providerRegistry: ProviderRegistry,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var connectJob: Job? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var autoplayFetchInProgress = false

    private val queueLookup = mutableMapOf<String, Track>()
    private var lastHistoryLoggedTrackId: String? = null
    private var activeTrackStartElapsedMs: Long = 0L

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    fun connect() {
        if (controller != null || connectJob?.isActive == true) return
        connectJob = scope.launch {
            runCatching {
                val token = SessionToken(context, ComponentName(context, SonaraPlaybackService::class.java))
                val mediaController = MediaController.Builder(context, token).buildAsync().await()
                controller = mediaController
                attachPlayerListener(mediaController)
                startProgressLoop()
            }
        }
    }

    private fun attachPlayerListener(player: MediaController) {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                _uiState.update {
                    it.copy(
                        isBuffering = buffering,
                        durationMs = player.duration.coerceAtLeast(0L)
                    )
                }
                if (playbackState == Player.STATE_ENDED &&
                    _uiState.value.sleepTimerMode == SleepTimerMode.END_OF_TRACK
                ) {
                    setSleepTimer(SleepTimerMode.OFF)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (_uiState.value.sleepTimerMode == SleepTimerMode.END_OF_TRACK &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                ) {
                    player.pause()
                    setSleepTimer(SleepTimerMode.OFF)
                }

                // Log previous track listening duration
                logCompletedSegmentIfNeeded()

                val newTrack = mediaItem?.mediaId?.let { queueLookup[it] }
                activeTrackStartElapsedMs = System.currentTimeMillis()
                lastHistoryLoggedTrackId = null
                player.volume = 1f

                _uiState.update {
                    it.copy(
                        currentTrack = newTrack,
                        currentIndex = player.currentMediaItemIndex,
                        durationMs = newTrack?.durationMs ?: player.duration.coerceAtLeast(0L),
                        positionMs = 0L,
                        errorMessage = null
                    )
                }

                // Trigger Smart Autoplay / Radio when reaching the last track in queue
                if (newTrack != null && player.currentMediaItemIndex >= player.mediaItemCount - 1) {
                    maybeEnqueueAutoplayRadio(newTrack)
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                _uiState.update {
                    it.copy(
                        isBuffering = false,
                        errorMessage = "Gagal memutar audio: ${error.localizedMessage ?: error.errorCodeName}"
                    )
                }
            }
        })
    }

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        scope.launch {
            val normalizedQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
            withContext(Dispatchers.IO) {
                normalizedQueue.forEach { libraryRepository.upsertTrack(it) }
            }
            ensureConnected()
            val player = controller ?: return@launch

            queueLookup.clear()
            normalizedQueue.forEach { queueLookup[it.id] = it }

            val startIndex = normalizedQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            val mediaItems = normalizedQueue.map(::toMediaItem)

            activeTrackStartElapsedMs = System.currentTimeMillis()
            lastHistoryLoggedTrackId = null

            player.setMediaItems(mediaItems, startIndex, 0L)
            player.prepare()
            player.play()

            _uiState.update {
                it.copy(
                    currentTrack = track,
                    queue = normalizedQueue,
                    currentIndex = startIndex,
                    durationMs = track.durationMs,
                    positionMs = 0L,
                    isPlaying = true,
                    errorMessage = null
                )
            }

            if (startIndex >= normalizedQueue.lastIndex) {
                maybeEnqueueAutoplayRadio(track)
            }
        }
    }

    fun addToQueueNext(track: Track) {
        scope.launch {
            withContext(Dispatchers.IO) { libraryRepository.upsertTrack(track) }
            ensureConnected()
            val player = controller ?: return@launch
            queueLookup[track.id] = track

            if (player.mediaItemCount == 0) {
                playTrack(track)
                return@launch
            }
            val insertIdx = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
            player.addMediaItem(insertIdx, toMediaItem(track))
            val updatedQueue = _uiState.value.queue.toMutableList().apply {
                add(insertIdx.coerceAtMost(size), track)
            }
            _uiState.update { it.copy(queue = updatedQueue) }
        }
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val player = controller ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val player = controller ?: return
        if (player.currentPosition > 3500L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val player = controller ?: return
        if (index in 0 until player.mediaItemCount) {
            player.seekTo(index, 0L)
            player.play()
        }
    }

    fun toggleShuffle() {
        val player = controller ?: return
        val next = !player.shuffleModeEnabled
        player.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val player = controller ?: return
        val next = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = next
        _uiState.update { it.copy(repeatMode = next) }
    }

    fun setSpeedAndPitch(speed: Float, pitch: Float) {
        val clampedSpeed = speed.coerceIn(0.5f, 2.0f)
        val clampedPitch = pitch.coerceIn(0.5f, 2.0f)
        controller?.playbackParameters = PlaybackParameters(clampedSpeed, clampedPitch)
        _uiState.update {
            it.copy(playbackSpeed = clampedSpeed, playbackPitch = clampedPitch)
        }
    }

    fun setSleepTimer(mode: SleepTimerMode) {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerMode = mode, sleepRemainingMs = null) }

        val mins = mode.minutes
        if (mins != null && mins > 0) {
            sleepTimerJob = scope.launch {
                var remaining = mins * 60_000L
                while (remaining > 0L && isActive) {
                    _uiState.update { it.copy(sleepRemainingMs = remaining) }
                    delay(1000L)
                    remaining -= 1000L
                }
                controller?.pause()
                _uiState.update { it.copy(sleepTimerMode = SleepTimerMode.OFF, sleepRemainingMs = null) }
            }
        }
    }

    fun refreshTrackInQueue(updatedTrack: Track) {
        queueLookup[updatedTrack.id] = updatedTrack
        _uiState.update { state ->
            state.copy(
                currentTrack = if (state.currentTrack?.id == updatedTrack.id) updatedTrack else state.currentTrack,
                queue = state.queue.map { if (it.id == updatedTrack.id) updatedTrack else it }
            )
        }
    }

    private fun maybeEnqueueAutoplayRadio(seedTrack: Track) {
        if (autoplayFetchInProgress) return
        autoplayFetchInProgress = true
        scope.launch {
            try {
                val enabled = withContext(Dispatchers.IO) { settingsRepository.getSnapshot().autoplayEnabled }
                if (!enabled) return@launch

                val related = withContext(Dispatchers.IO) {
                    providerRegistry.getRelatedTracks(seedTrack)
                }.filter { candidate -> !queueLookup.containsKey(candidate.id) }.take(8)

                if (related.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        related.forEach { libraryRepository.upsertTrack(it) }
                    }
                    val player = controller ?: return@launch
                    related.forEach { track ->
                        queueLookup[track.id] = track
                        player.addMediaItem(toMediaItem(track))
                    }
                    _uiState.update { it.copy(queue = it.queue + related) }
                }
            } finally {
                autoplayFetchInProgress = false
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = controller
                if (player != null && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(_uiState.value.durationMs)
                    _uiState.update { it.copy(positionMs = pos, durationMs = dur) }

                    // Smooth crossfade fade-out ramp near track end when enabled
                    val crossfadeSec = settingsRepository.getSnapshot().crossfadeSeconds
                    if (crossfadeSec > 0 && dur > 15_000L && player.hasNextMediaItem()) {
                        val remainingMs = dur - pos
                        val fadeWindowMs = crossfadeSec * 1000L
                        if (remainingMs in 1..fadeWindowMs) {
                            player.volume = (remainingMs.toFloat() / fadeWindowMs).coerceIn(0.15f, 1f)
                        } else if (pos < fadeWindowMs / 2 && player.volume < 1f) {
                            player.volume = (pos.toFloat() / (fadeWindowMs / 2f)).coerceIn(0.2f, 1f)
                        } else if (player.volume < 0.99f) {
                            player.volume = 1f
                        }
                    }

                    // Record listening history once the user passes 25s of playback
                    val current = _uiState.value.currentTrack
                    if (current != null && pos >= 25_000L && lastHistoryLoggedTrackId != current.id) {
                        lastHistoryLoggedTrackId = current.id
                        launch(Dispatchers.IO) {
                            libraryRepository.recordPlay(
                                track = current,
                                durationListenedMs = dur.coerceAtLeast(pos),
                                completed = true
                            )
                        }
                    }
                }
                delay(400L)
            }
        }
    }

    private fun logCompletedSegmentIfNeeded() {
        val current = _uiState.value.currentTrack ?: return
        if (lastHistoryLoggedTrackId == current.id) return
        val listened = (System.currentTimeMillis() - activeTrackStartElapsedMs).coerceAtLeast(0L)
        if (listened >= 10_000L) {
            lastHistoryLoggedTrackId = current.id
            scope.launch(Dispatchers.IO) {
                libraryRepository.recordPlay(current, listened, completed = false)
            }
        }
    }

    private suspend fun ensureConnected() {
        if (controller == null) {
            connect()
            connectJob?.join()
        }
    }

    private fun toMediaItem(track: Track): MediaItem {
        val uri = if (track.isPlayableOffline && !track.localFileUri.isNullOrBlank()) {
            Uri.parse(track.localFileUri)
        } else {
            SonaraPlaybackService.buildResolvableUri(track.id)
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .apply {
                if (!track.artworkUri.isNullOrBlank()) {
                    setArtworkUri(Uri.parse(track.artworkUri))
                }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }
}
