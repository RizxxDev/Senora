package com.sonara.music.data.provider

import com.sonara.music.domain.model.AudioQuality
import com.sonara.music.domain.model.ImportedPlaylist
import com.sonara.music.domain.model.ResolvedStream
import com.sonara.music.domain.model.SearchFilter
import com.sonara.music.domain.model.SearchPage
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pluggable contract for every music source in Sonara.
 * Adding Navidrome, Jellyfin, or InnerTube in v2 only requires implementing this interface
 * and registering it into [ProviderRegistry].
 */
interface MusicProvider {
    val sourceType: SourceType
    val supportsStreaming: Boolean
    val supportsRadio: Boolean

    suspend fun search(
        query: String,
        filter: SearchFilter = SearchFilter.SONGS,
        pageToken: String? = null
    ): SearchPage

    suspend fun getTrackDetails(externalId: String): Track?

    suspend fun resolveStream(
        externalId: String,
        quality: AudioQuality = AudioQuality.HIGH,
        preferHlsFallback: Boolean = false
    ): ResolvedStream

    suspend fun getRelatedTracks(externalId: String): List<Track> = emptyList()

    suspend fun getPlaylistTracks(urlOrId: String): ImportedPlaylist? = null

    suspend fun getTrendingTracks(): List<Track> = emptyList()
}

@Singleton
class ProviderRegistry @Inject constructor(
    localProvider: LocalMusicProvider,
    youtubeProvider: NewPipeYouTubeProvider,
    soundCloudProvider: NewPipeSoundCloudProvider,
    bandcampProvider: NewPipeBandcampProvider
) {
    private val providers: Map<SourceType, MusicProvider> = mapOf(
        SourceType.LOCAL to localProvider,
        SourceType.YOUTUBE to youtubeProvider,
        SourceType.SOUNDCLOUD to soundCloudProvider,
        SourceType.BANDCAMP to bandcampProvider
    )

    fun get(sourceType: SourceType): MusicProvider =
        providers[sourceType]
            ?: throw IllegalStateException("No MusicProvider registered for $sourceType")

    fun all(): Collection<MusicProvider> = providers.values

    suspend fun searchAcross(
        query: String,
        sources: Set<SourceType> = SourceType.entries.toSet(),
        filter: SearchFilter = SearchFilter.SONGS
    ): List<Track> = coroutineScope {
        sources.mapNotNull { providers[it] }
            .map { provider ->
                async {
                    runCatching { provider.search(query, filter).tracks }
                        .getOrDefault(emptyList())
                }
            }
            .awaitAll()
            .flatten()
    }

    suspend fun resolveStream(
        sourceType: SourceType,
        externalId: String,
        quality: AudioQuality = AudioQuality.HIGH,
        preferHlsFallback: Boolean = false
    ): ResolvedStream = get(sourceType).resolveStream(externalId, quality, preferHlsFallback)

    suspend fun getRelatedTracks(track: Track): List<Track> =
        runCatching { get(track.sourceType).getRelatedTracks(track.externalId) }
            .getOrDefault(emptyList())

    suspend fun getTrendingTracks(): List<Track> = coroutineScope {
        listOf(SourceType.YOUTUBE, SourceType.SOUNDCLOUD)
            .mapNotNull { providers[it] }
            .map { provider ->
                async {
                    runCatching { provider.getTrendingTracks() }.getOrDefault(emptyList())
                }
            }
            .awaitAll()
            .flatten()
            .take(16)
    }
}
