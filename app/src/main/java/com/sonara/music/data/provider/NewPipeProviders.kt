package com.sonara.music.data.provider

import com.sonara.music.domain.model.AudioQuality
import com.sonara.music.domain.model.ImportedPlaylist
import com.sonara.music.domain.model.ImportedTrackStub
import com.sonara.music.domain.model.ResolvedStream
import com.sonara.music.domain.model.SearchFilter
import com.sonara.music.domain.model.SearchPage
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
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

    protected open fun preferredFormatLabel(stream: AudioStream): String =
        stream.format?.suffix?.uppercase() ?: "OPUS"

    override suspend fun search(
        query: String,
        filter: SearchFilter,
        pageToken: String?
    ): SearchPage = withContext(Dispatchers.IO) {
        val searchQueryHandler = service.searchQHFactory.fromQuery(
            query,
            contentFiltersFor(filter),
            ""
        )
        val info = SearchInfo.getInfo(service, searchQueryHandler)
        val tracks = info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.duration > 0 }
            .map { it.toDomainTrack(sourceType) }
        SearchPage(tracks = tracks, nextPageToken = info.nextPage?.url)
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
        quality: AudioQuality
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val url = toCanonicalUrl(externalId)
        val info = StreamInfo.getInfo(service, url)
        val audioStream = selectAudioStream(info.audioStreams, quality)
            ?: throw IllegalStateException("No playable audio stream found for $url")
        val streamUrl = audioStream.content
            ?: throw IllegalStateException("Resolved audio stream URL is empty for $url")

        ResolvedStream(
            url = streamUrl,
            mimeType = audioStream.format?.mimeType ?: "audio/webm",
            bitrateKbps = audioStream.averageBitrate.coerceAtLeast(0),
            formatLabel = preferredFormatLabel(audioStream),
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
        val usable = streams.filter { !it.content.isNullOrBlank() }
        if (usable.isEmpty()) return null

        return when (quality) {
            AudioQuality.HIGH -> usable.sortedWith(
                compareByDescending<AudioStream> {
                    it.format?.suffix.equals("opus", ignoreCase = true) ||
                        it.format?.suffix.equals("webm", ignoreCase = true) ||
                        it.format?.suffix.equals("m4a", ignoreCase = true)
                }.thenByDescending { it.averageBitrate }
            ).firstOrNull()

            AudioQuality.MEDIUM -> usable.minByOrNull {
                kotlin.math.abs(it.averageBitrate - quality.targetBitrateKbps)
            }

            AudioQuality.LOW -> usable.minByOrNull {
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
                SourceType.SOUNDCLOUD -> "OPUS"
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
    }
}

@Singleton
class NewPipeYouTubeProvider @Inject constructor() :
    NewPipeProviderBase(ServiceList.YouTube, SourceType.YOUTUBE) {

    override fun contentFiltersFor(filter: SearchFilter): List<String> = when (filter) {
        SearchFilter.SONGS -> listOf("music_songs")
        SearchFilter.ALL -> listOf("videos")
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

    override fun contentFiltersFor(filter: SearchFilter): List<String> = listOf("tracks")

    override suspend fun getTrendingTracks(): List<Track> = emptyList()
}
