package com.sonara.music.data.provider

import androidx.media3.common.MimeTypes
import com.sonara.music.domain.model.AudioQuality
import com.sonara.music.domain.model.ImportedPlaylist
import com.sonara.music.domain.model.ImportedTrackStub
import com.sonara.music.domain.model.ResolvedStream
import com.sonara.music.domain.model.SearchFilter
import com.sonara.music.domain.model.SearchPage
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.StreamDelivery
import com.sonara.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import javax.inject.Inject
import javax.inject.Singleton

abstract class NewPipeProviderBase(
    protected val service: StreamingService,
    override val sourceType: SourceType
) : MusicProvider {

    override val supportsStreaming: Boolean = true
    override val supportsRadio: Boolean = true

    protected open fun contentFiltersFor(filter: SearchFilter): List<String> = emptyList()

    protected open fun fallbackContentFilters(): List<String>? = null

    protected open fun headersForStreamUrl(url: String): Map<String, String> = mapOf(
        "User-Agent" to DEFAULT_BROWSER_UA
    )

    protected open fun preferredFormatLabel(stream: AudioStream): String =
        stream.format?.suffix?.uppercase() ?: "OPUS"

    override suspend fun search(
        query: String,
        filter: SearchFilter,
        pageToken: String?
    ): SearchPage = withContext(Dispatchers.IO) {
        val primaryFilters = contentFiltersFor(filter)
        var page = executeSearch(query, primaryFilters)
        if (page.tracks.isEmpty()) {
            val fallback = fallbackContentFilters()
            if (fallback != null && fallback != primaryFilters) {
                page = executeSearch(query, fallback)
            }
        }
        page
    }

    private fun executeSearch(query: String, filters: List<String>): SearchPage {
        val searchQueryHandler = service.searchQHFactory.fromQuery(query, filters, "")
        val info = SearchInfo.getInfo(service, searchQueryHandler)
        val tracks = info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.duration > 0 }
            .map { it.toDomainTrack(sourceType) }
        return SearchPage(tracks = tracks, nextPageToken = info.nextPage?.url)
    }

    override suspend fun getTrackDetails(externalId: String): Track? = withContext(Dispatchers.IO) {
        val url = toCanonicalUrl(externalId)
        val info = StreamInfo.getInfo(service, url)
        val bestAudio = selectAudioStream(info.audioStreams, AudioQuality.HIGH)
        Track(
            id = Track.buildId(sourceType, url),
            sourceType = sourceType,
            externalId = url,
            title = info.name.orEmpty(),
            artist = info.uploaderName.orEmpty(),
            album = info.category.orEmpty(),
            durationMs = (info.duration.coerceAtLeast(0L)) * 1000L,
            artworkUri = info.thumbnails.maxByOrNull { it.width }?.url,
            audioFormat = bestAudio?.let(::preferredFormatLabel) ?: "OPUS",
            bitrateKbps = bestAudio?.averageBitrate?.coerceAtLeast(0) ?: 0
        )
    }

    override suspend fun resolveStream(
        externalId: String,
        quality: AudioQuality,
        preferHlsFallback: Boolean
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val url = toCanonicalUrl(externalId)
        val info = StreamInfo.getInfo(service, url)

        // If caller explicitly requests HLS fallback (e.g. after a 403 on progressive), use HLS manifest if available
        if (preferHlsFallback && !info.hlsUrl.isNullOrBlank()) {
            val hlsUrl = info.hlsUrl
            return@withContext ResolvedStream(
                url = hlsUrl,
                mimeType = MimeTypes.APPLICATION_M3U8,
                bitrateKbps = 128,
                formatLabel = "HLS",
                delivery = StreamDelivery.HLS,
                headers = headersForStreamUrl(hlsUrl),
                expiresAtEpochMs = System.currentTimeMillis() + STREAM_URL_TTL_MS
            )
        }

        val audioStream = selectAudioStream(info.audioStreams, quality)
        if (audioStream != null && audioStream.isUrl && !audioStream.content.isNullOrBlank()) {
            val streamUrl = audioStream.content
            val delivery = when (audioStream.deliveryMethod) {
                DeliveryMethod.HLS -> StreamDelivery.HLS
                DeliveryMethod.DASH -> StreamDelivery.DASH
                else -> StreamDelivery.PROGRESSIVE
            }
            val mimeType = when (delivery) {
                StreamDelivery.HLS -> MimeTypes.APPLICATION_M3U8
                StreamDelivery.DASH -> MimeTypes.APPLICATION_MPD
                StreamDelivery.PROGRESSIVE -> audioStream.format?.mimeType ?: "audio/mp4"
            }
            return@withContext ResolvedStream(
                url = streamUrl,
                mimeType = mimeType,
                bitrateKbps = audioStream.averageBitrate.coerceAtLeast(0),
                formatLabel = preferredFormatLabel(audioStream),
                delivery = delivery,
                headers = headersForStreamUrl(streamUrl),
                expiresAtEpochMs = System.currentTimeMillis() + STREAM_URL_TTL_MS
            )
        }

        // Last resort: HLS manifest or muxed video stream (ExoPlayer extracts audio cleanly)
        if (!info.hlsUrl.isNullOrBlank()) {
            val hlsUrl = info.hlsUrl
            return@withContext ResolvedStream(
                url = hlsUrl,
                mimeType = MimeTypes.APPLICATION_M3U8,
                bitrateKbps = 128,
                formatLabel = "HLS",
                delivery = StreamDelivery.HLS,
                headers = headersForStreamUrl(hlsUrl),
                expiresAtEpochMs = System.currentTimeMillis() + STREAM_URL_TTL_MS
            )
        }

        val fallbackVideo = info.videoStreams.firstOrNull { it.isUrl && !it.content.isNullOrBlank() }
            ?: throw IllegalStateException("Tidak ditemukan stream audio yang bisa diputar untuk $url")

        ResolvedStream(
            url = fallbackVideo.content,
            mimeType = fallbackVideo.format?.mimeType ?: "video/mp4",
            bitrateKbps = 128,
            formatLabel = fallbackVideo.format?.suffix?.uppercase() ?: "MP4",
            delivery = if (fallbackVideo.deliveryMethod == DeliveryMethod.HLS) StreamDelivery.HLS else StreamDelivery.PROGRESSIVE,
            headers = headersForStreamUrl(fallbackVideo.content),
            expiresAtEpochMs = System.currentTimeMillis() + STREAM_URL_TTL_MS
        )
    }

    override suspend fun getRelatedTracks(externalId: String): List<Track> =
        withContext(Dispatchers.IO) {
            val url = toCanonicalUrl(externalId)
            val info = StreamInfo.getInfo(service, url)
            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter { it.duration in 30..900 }
                .map { it.toDomainTrack(sourceType) }
                .take(15)
        }

    override suspend fun getPlaylistTracks(urlOrId: String): ImportedPlaylist? =
        withContext(Dispatchers.IO) {
            val playlistInfo = PlaylistInfo.getInfo(service, urlOrId)
            val items = playlistInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .map { item ->
                    val domainTrack = item.toDomainTrack(sourceType)
                    ImportedTrackStub(
                        title = domainTrack.title,
                        artist = domainTrack.artist,
                        durationMs = domainTrack.durationMs,
                        directTrack = domainTrack
                    )
                }
            ImportedPlaylist(
                name = playlistInfo.name.orEmpty().ifBlank { "Imported Playlist" },
                description = playlistInfo.description?.content.orEmpty(),
                originUrl = urlOrId,
                items = items
            )
        }

    override suspend fun getTrendingTracks(): List<Track> = withContext(Dispatchers.IO) {
        val kioskList = service.kioskList
        val kioskId = kioskList.defaultKioskId ?: return@withContext emptyList()
        val kioskUrl = kioskList.getListLinkHandlerFactoryByType(kioskId).fromId(kioskId).url
        val info = KioskInfo.getInfo(service, kioskUrl)
        info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.duration in 60..600 }
            .map { it.toDomainTrack(sourceType) }
            .take(10)
    }

    protected open fun toCanonicalUrl(externalId: String): String = externalId

    protected fun selectAudioStream(
        streams: List<AudioStream>,
        quality: AudioQuality
    ): AudioStream? {
        val usable = streams.filter { it.isUrl && !it.content.isNullOrBlank() }
        if (usable.isEmpty()) return null

        // Always prefer PROGRESSIVE_HTTP over HLS/DASH when available, then pick by quality
        val progressive = usable.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
        val pool = progressive.ifEmpty {
            usable.filter { it.deliveryMethod == DeliveryMethod.HLS }.ifEmpty { usable }
        }

        return when (quality) {
            AudioQuality.HIGH -> pool.sortedWith(
                compareByDescending<AudioStream> {
                    it.format?.suffix.equals("m4a", ignoreCase = true) ||
                        it.format?.suffix.equals("opus", ignoreCase = true) ||
                        it.format?.suffix.equals("webm", ignoreCase = true)
                }.thenByDescending { it.averageBitrate }
            ).firstOrNull()

            AudioQuality.MEDIUM -> pool.minByOrNull {
                kotlin.math.abs(it.averageBitrate - quality.targetBitrateKbps)
            }

            AudioQuality.LOW -> pool.minByOrNull {
                if (it.averageBitrate <= 0) Int.MAX_VALUE else it.averageBitrate
            }
        }
    }

    private fun StreamInfoItem.toDomainTrack(type: SourceType): Track {
        val itemUrl = url.orEmpty()
        return Track(
            id = Track.buildId(type, itemUrl),
            sourceType = type,
            externalId = itemUrl,
            title = name.orEmpty(),
            artist = uploaderName.orEmpty().ifBlank { "Unknown Artist" },
            durationMs = duration.coerceAtLeast(0L) * 1000L,
            artworkUri = thumbnails.maxByOrNull { it.width }?.url,
            audioFormat = when (type) {
                SourceType.YOUTUBE -> "OPUS"
                SourceType.SOUNDCLOUD -> "HLS"
                SourceType.BANDCAMP -> "MP3"
                SourceType.LOCAL -> "AUDIO"
            },
            bitrateKbps = when (type) {
                SourceType.YOUTUBE -> 160
                SourceType.SOUNDCLOUD -> 128
                SourceType.BANDCAMP -> 128
                SourceType.LOCAL -> 0
            }
        )
    }

    companion object {
        private const val STREAM_URL_TTL_MS = 4L * 60L * 60L * 1000L
        const val DEFAULT_BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:132.0) Gecko/20100101 Firefox/132.0"
    }
}

@Singleton
class NewPipeYouTubeProvider @Inject constructor() :
    NewPipeProviderBase(ServiceList.YouTube, SourceType.YOUTUBE) {

    // YouTube's `music_songs` filter can return empty depending on region/session; fall back to `videos`.
    override fun contentFiltersFor(filter: SearchFilter): List<String> = when (filter) {
        SearchFilter.SONGS -> listOf("music_songs")
        SearchFilter.ALL -> listOf("videos")
    }

    override fun fallbackContentFilters(): List<String> = listOf("videos")

    override fun headersForStreamUrl(url: String): Map<String, String> = when {
        YoutubeParsingHelper.isVisionOsStreamingUrl(url) -> mapOf(
            "User-Agent" to YoutubeParsingHelper.getVisionOsUserAgent(Localization.DEFAULT)
        )
        YoutubeParsingHelper.isWebStreamingUrl(url) -> mapOf(
            "User-Agent" to DEFAULT_BROWSER_UA,
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/"
        )
        else -> mapOf("User-Agent" to DEFAULT_BROWSER_UA)
    }

    override fun toCanonicalUrl(externalId: String): String =
        if (externalId.startsWith("http")) externalId
        else "https://www.youtube.com/watch?v=$externalId"
}

@Singleton
class NewPipeSoundCloudProvider @Inject constructor() :
    NewPipeProviderBase(ServiceList.SoundCloud, SourceType.SOUNDCLOUD) {

    override fun contentFiltersFor(filter: SearchFilter): List<String> = listOf("tracks")
}

@Singleton
class NewPipeBandcampProvider @Inject constructor() :
    NewPipeProviderBase(ServiceList.Bandcamp, SourceType.BANDCAMP) {

    // Bandcamp's NewPipe extractor has no content filters (empty list).
    override fun contentFiltersFor(filter: SearchFilter): List<String> = emptyList()

    override suspend fun getTrendingTracks(): List<Track> = emptyList()
}
