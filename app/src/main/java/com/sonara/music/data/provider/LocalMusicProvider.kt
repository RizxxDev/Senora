package com.sonara.music.data.provider

import com.sonara.music.data.local.db.TrackDao
import com.sonara.music.data.local.db.toDomain
import com.sonara.music.domain.model.AudioQuality
import com.sonara.music.domain.model.ResolvedStream
import com.sonara.music.domain.model.SearchFilter
import com.sonara.music.domain.model.SearchPage
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalMusicProvider @Inject constructor(
    private val trackDao: TrackDao
) : MusicProvider {

    override val sourceType: SourceType = SourceType.LOCAL
    override val supportsStreaming: Boolean = false
    override val supportsRadio: Boolean = true

    override suspend fun search(
        query: String,
        filter: SearchFilter,
        pageToken: String?
    ): SearchPage {
        val matches = trackDao.searchBySource(SourceType.LOCAL.name, "%$query%")
            .map { it.toDomain() }
        return SearchPage(tracks = matches)
    }

    override suspend fun getTrackDetails(externalId: String): Track? =
        trackDao.getById(Track.buildId(SourceType.LOCAL, externalId))?.toDomain()

    override suspend fun resolveStream(
        externalId: String,
        quality: AudioQuality,
        preferHlsFallback: Boolean
    ): ResolvedStream {
        val track = getTrackDetails(externalId)
            ?: throw IllegalStateException("Local track not found: $externalId")
        val uri = track.localFileUri
            ?: throw IllegalStateException("Local track missing file URI: $externalId")
        return ResolvedStream(
            url = uri,
            mimeType = "audio/*",
            bitrateKbps = track.bitrateKbps,
            formatLabel = track.audioFormat
        )
    }

    override suspend fun getRelatedTracks(externalId: String): List<Track> {
        val seed = getTrackDetails(externalId) ?: return emptyList()
        val sameArtist = trackDao.findByArtist(seed.artist)
            .map { it.toDomain() }
            .filter { it.id != seed.id }
        val others = trackDao.getRandomLocalTracks(limit = 12)
            .map { it.toDomain() }
            .filter { it.id != seed.id && sameArtist.none { s -> s.id == it.id } }
        return (sameArtist + others).take(12)
    }
}
