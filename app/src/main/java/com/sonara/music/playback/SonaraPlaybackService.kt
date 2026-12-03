package com.sonara.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.sonara.music.MainActivity
import com.sonara.music.data.local.SettingsRepository
import com.sonara.music.data.local.db.TrackDao
import com.sonara.music.data.provider.ProviderRegistry
import com.sonara.music.domain.model.SourceType
import com.sonara.music.widget.SonaraWidgetProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * Foreground Media3 MediaSessionService powering background playback,
 * lockscreen/Bluetooth controls, gapless audio, SimpleCache auto-caching for progressive streams,
 * direct OkHttp for HLS/DASH streams, direct DefaultDataSource for local files,
 * and optional 10-band DynamicsProcessing DSP.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class SonaraPlaybackService : MediaSessionService() {

    companion object {
        const val SCHEME_SONARA = "sonara"
        const val HOST_TRACK = "track"

        fun buildResolvableUri(trackId: String): Uri =
            Uri.Builder()
                .scheme(SCHEME_SONARA)
                .authority(HOST_TRACK)
                .appendQueryParameter("id", trackId)
                .build()
    }

    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var providerRegistry: ProviderRegistry
    @Inject lateinit var trackDao: TrackDao
    @Inject lateinit var audioCacheManager: AudioCacheManager
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var dspController: DspController
    @Inject lateinit var streamHeaderRegistry: StreamHeaderRegistry

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val settings = runBlocking { settingsRepository.getSnapshot() }
        val cache = audioCacheManager.getCache(settings.autoCacheMaxMb)

        // Attach dynamic per-URL client headers (VisionOS / Web / SoundCloud) on every stream request
        val streamOkHttpClient = okHttpClient.newBuilder()
            .addInterceptor { chain ->
                val original = chain.request()
                val url = original.url.toString()
                val headers = streamHeaderRegistry.headersFor(url)
                val builder = original.newBuilder()
                headers.forEach { (k, v) -> builder.header(k, v) }
                chain.proceed(builder.build())
            }
            .build()

        val okHttpFactory = OkHttpDataSource.Factory(streamOkHttpClient)
        val localFactory = DefaultDataSource.Factory(this, okHttpFactory)

        val progressiveCacheFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(okHttpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        // Routes:
        // - content:// and file:// -> direct DefaultDataSource (fast local FLAC/MP3, zero cache overhead)
        // - HLS (.m3u8 / hls_playlist / hls_variant) & DASH (.mpd) -> direct OkHttpDataSource (never stalls on CacheDataSource)
        // - Progressive HTTP/HTTPS -> CacheDataSource + SimpleCache auto-caching
        val smartRoutingFactory = DataSource.Factory {
            SmartRoutingDataSource(
                localSource = localFactory.createDataSource(),
                directHttpSource = okHttpFactory.createDataSource(),
                cachedHttpSource = progressiveCacheFactory.createDataSource()
            )
        }

        // Still resolves `sonara://track?id=...` lazily for queued progressive tracks.
        val resolvingFactory = ResolvingDataSource.Factory(smartRoutingFactory) { dataSpec ->
            resolveDataSpec(dataSpec)
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        exoPlayer.volume = 1f

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                dspController.attachToAudioSession(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    dspController.attachToAudioSession(exoPlayer.audioSessionId)
                }
                syncWidget(exoPlayer)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncWidget(exoPlayer)
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                syncWidget(exoPlayer)
            }
        })

        if (exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            dspController.attachToAudioSession(exoPlayer.audioSessionId)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityIntent)
            .build()
    }

    private fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val uri = dataSpec.uri
        if (uri.scheme != SCHEME_SONARA || uri.host != HOST_TRACK) {
            return dataSpec
        }

        val trackId = uri.getQueryParameter("id") ?: return dataSpec
        val resolved = runBlocking {
            val entity = trackDao.getById(trackId)
            if (entity != null && !entity.localFileUri.isNullOrBlank()) {
                dspController.updateTrackLoudnessDb(null)
                return@runBlocking Pair(Uri.parse(entity.localFileUri), emptyMap<String, String>())
            }

            val sourceType = entity?.sourceType
                ?.let { runCatching { SourceType.valueOf(it) }.getOrNull() }
                ?: runCatching { SourceType.valueOf(trackId.substringBefore(":").uppercase()) }
                    .getOrDefault(SourceType.YOUTUBE)

            val externalId = entity?.externalId ?: trackId.substringAfter(":")
            val quality = settingsRepository.getSnapshot().audioQuality
            val stream = providerRegistry.resolveStream(sourceType, externalId, quality)
            streamHeaderRegistry.register(stream.url, stream.headers)
            dspController.updateTrackLoudnessDb(stream.loudnessDb)
            Pair(Uri.parse(stream.url), stream.headers)
        }

        val builder = dataSpec.buildUpon()
            .setUri(resolved.first)
            .setKey(trackId)
        if (resolved.second.isNotEmpty()) {
            builder.setHttpRequestHeaders(resolved.second)
        }
        return builder.build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            SonaraWidgetProvider.ACTION_PLAY_PAUSE -> {
                player?.let { p ->
                    if (p.isPlaying) p.pause() else p.play()
                    syncWidget(p)
                }
            }
            SonaraWidgetProvider.ACTION_NEXT -> {
                player?.let { p ->
                    if (p.hasNextMediaItem()) p.seekToNextMediaItem()
                }
            }
            SonaraWidgetProvider.ACTION_PREV -> {
                player?.let { p ->
                    if (p.currentPosition > 3500L) p.seekTo(0L)
                    else if (p.hasPreviousMediaItem()) p.seekToPreviousMediaItem()
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun syncWidget(exoPlayer: ExoPlayer) {
        val meta = exoPlayer.currentMediaItem?.mediaMetadata
        SonaraWidgetProvider.updateAllWidgets(
            context = this,
            title = meta?.title?.toString(),
            artist = meta?.artist?.toString(),
            artworkUri = meta?.artworkUri?.toString(),
            isPlaying = exoPlayer.isPlaying
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        dspController.releaseEffect()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }
}

@OptIn(UnstableApi::class)
private class SmartRoutingDataSource(
    private val localSource: DataSource,
    private val directHttpSource: DataSource,
    private val cachedHttpSource: DataSource
) : DataSource {

    private var activeSource: DataSource? = null
    private val listeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        listeners += transferListener
        localSource.addTransferListener(transferListener)
        directHttpSource.addTransferListener(transferListener)
        cachedHttpSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        val scheme = uri.scheme?.lowercase().orEmpty()
        val urlStr = uri.toString().lowercase()

        val chosen = when {
            scheme == "content" || scheme == "file" || scheme == "asset" || scheme == "rawresource" ->
                localSource

            urlStr.contains(".m3u8") ||
                urlStr.contains("hls_playlist") ||
                urlStr.contains("hls_variant") ||
                urlStr.contains(".mpd") ||
                urlStr.contains("cf-hls-media") ||
                urlStr.contains("cf-hls-opus") ->
                directHttpSource

            else -> cachedHttpSource
        }
        activeSource = chosen
        return chosen.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        activeSource?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = activeSource?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        activeSource?.responseHeaders ?: emptyMap()

    override fun close() {
        try {
            activeSource?.close()
        } finally {
            activeSource = null
        }
    }
}
