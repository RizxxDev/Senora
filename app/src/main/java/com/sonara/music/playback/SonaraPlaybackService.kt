package com.sonara.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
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
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * Foreground Media3 MediaSessionService powering background playback,
 * lockscreen/Bluetooth controls, gapless audio, SimpleCache auto-caching,
 * on-demand NewPipe stream URL resolution, and 10-band DynamicsProcessing DSP.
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

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val settings = runBlocking { settingsRepository.getSnapshot() }
        val cache = audioCacheManager.getCache(settings.autoCacheMaxMb)

        val okHttpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:132.0) Gecko/20100101 Firefox/132.0")

        val baseUpstreamFactory = DefaultDataSource.Factory(this, okHttpFactory)

        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(baseUpstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        // Resolves `sonara://track?id=...` lazily at playback time so expiring YouTube URLs are always fresh.
        val resolvingFactory = ResolvingDataSource.Factory(cacheDataSourceFactory) { dataSpec ->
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

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                dspController.attachToAudioSession(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    dspController.attachToAudioSession(exoPlayer.audioSessionId)
                }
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
            // If track is local or already downloaded offline, play directly from local file URI!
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
            dspController.updateTrackLoudnessDb(stream.loudnessDb)
            Pair(Uri.parse(stream.url), stream.headers)
        }

        val builder = dataSpec.buildUpon()
            .setUri(resolved.first)
            .setKey(trackId) // Stable cache key independent of expiring stream URL parameters
        if (resolved.second.isNotEmpty()) {
            builder.setHttpRequestHeaders(resolved.second)
        }
        return builder.build()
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
