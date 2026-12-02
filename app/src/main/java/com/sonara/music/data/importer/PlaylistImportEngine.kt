package com.sonara.music.data.importer

import com.sonara.music.data.local.db.TrackDao
import com.sonara.music.data.local.db.toDomain
import com.sonara.music.data.provider.ProviderRegistry
import com.sonara.music.domain.model.ImportMatchItem
import com.sonara.music.domain.model.ImportedPlaylist
import com.sonara.music.domain.model.ImportedTrackStub
import com.sonara.music.domain.model.MatchConfidence
import com.sonara.music.domain.model.SearchFilter
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class ImportPreviewResult(
    val playlistName: String,
    val description: String,
    val originUrl: String?,
    val matches: List<ImportMatchItem>
)

@Singleton
class PlaylistImportEngine @Inject constructor(
    private val spotifyPublicParser: SpotifyPublicParser,
    private val providerRegistry: ProviderRegistry,
    private val trackDao: TrackDao
) {
    suspend fun parseUrl(url: String): ImportedPlaylist = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        when {
            spotifyPublicParser.isSpotifyPlaylistUrl(trimmed) ->
                spotifyPublicParser.fetchPublicPlaylist(trimmed)

            trimmed.contains("youtube.com", ignoreCase = true) ||
                trimmed.contains("youtu.be", ignoreCase = true) ||
                trimmed.contains("music.youtube.com", ignoreCase = true) ->
                providerRegistry.get(SourceType.YOUTUBE).getPlaylistTracks(trimmed)
                    ?: throw IllegalStateException("Gagal memuat playlist YouTube")

            trimmed.contains("soundcloud.com", ignoreCase = true) ->
                providerRegistry.get(SourceType.SOUNDCLOUD).getPlaylistTracks(trimmed)
                    ?: throw IllegalStateException("Gagal memuat playlist SoundCloud")

            else -> throw IllegalArgumentException("URL belum didukung. Gunakan link Spotify, YouTube/YT Music, atau SoundCloud.")
        }
    }

    suspend fun matchPlaylist(
        imported: ImportedPlaylist,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): ImportPreviewResult = withContext(Dispatchers.IO) {
        val localTracks = trackDao.getAllSnapshot()
            .filter { it.sourceType == SourceType.LOCAL.name }
            .map { it.toDomain() }

        val total = imported.items.size
        val results = imported.items.mapIndexed { index, stub ->
            val matchItem = matchSingleStub(stub, localTracks)
            onProgress(index + 1, total)
            matchItem
        }

        ImportPreviewResult(
            playlistName = imported.name,
            description = imported.description,
            originUrl = imported.originUrl,
            matches = results
        )
    }

    private suspend fun matchSingleStub(
        stub: ImportedTrackStub,
        localTracks: List<Track>
    ): ImportMatchItem {
        // Direct match (e.g. YouTube/SoundCloud playlist already resolved concrete tracks)
        if (stub.directTrack != null) {
            val localBest = findBestLocalMatch(stub, localTracks)
            return if (localBest != null && localBest.second >= 78) {
                ImportMatchItem(
                    stub = stub,
                    selectedTrack = localBest.first,
                    alternatives = listOf(localBest.first, stub.directTrack),
                    confidence = MatchConfidence.HIGH
                )
            } else {
                val alts = buildList {
                    add(stub.directTrack)
                    if (localBest != null) add(localBest.first)
                }
                ImportMatchItem(
                    stub = stub,
                    selectedTrack = stub.directTrack,
                    alternatives = alts,
                    confidence = MatchConfidence.HIGH
                )
            }
        }

        // Step 1: Prefer matching Local Library first (FLAC/MP3 offline!)
        val scoredLocal = localTracks
            .map { it to TrackMatcher.scoreCandidate(stub, it) }
            .filter { it.second >= 40 }
            .sortedByDescending { it.second }
            .take(3)

        val bestLocal = scoredLocal.firstOrNull()
        if (bestLocal != null && bestLocal.second >= 75) {
            return ImportMatchItem(
                stub = stub,
                selectedTrack = bestLocal.first,
                alternatives = scoredLocal.map { it.first },
                confidence = MatchConfidence.HIGH
            )
        }

        // Step 2: Search YouTube via NewPipeExtractor for streaming fallback & manual alternatives
        val query = listOf(stub.title, stub.artist).filter { it.isNotBlank() }.joinToString(" ")
        val remoteCandidates = runCatching {
            providerRegistry.get(SourceType.YOUTUBE)
                .search(query, SearchFilter.SONGS)
                .tracks
                .take(5)
        }.getOrDefault(emptyList())

        val combined = (scoredLocal.map { it.first } + remoteCandidates)
            .distinctBy { it.id }
            .map { it to TrackMatcher.scoreCandidate(stub, it) }
            .sortedByDescending { it.second }

        val top = combined.firstOrNull()
        val confidence = top?.let { TrackMatcher.confidenceFor(it.second) } ?: MatchConfidence.NOT_FOUND

        return ImportMatchItem(
            stub = stub,
            selectedTrack = top?.first,
            alternatives = combined.map { it.first }.take(5),
            confidence = confidence,
            included = top != null
        )
    }

    private fun findBestLocalMatch(
        stub: ImportedTrackStub,
        localTracks: List<Track>
    ): Pair<Track, Int>? = localTracks
        .map { it to TrackMatcher.scoreCandidate(stub, it) }
        .maxByOrNull { it.second }
}
