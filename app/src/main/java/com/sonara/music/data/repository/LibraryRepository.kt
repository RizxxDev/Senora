package com.sonara.music.data.repository

import com.sonara.music.data.local.LocalMediaStoreScanner
import com.sonara.music.data.local.SettingsRepository
import com.sonara.music.data.local.db.HistoryDao
import com.sonara.music.data.local.db.PlayHistoryEntity
import com.sonara.music.data.local.db.PlaylistDao
import com.sonara.music.data.local.db.PlaylistEntity
import com.sonara.music.data.local.db.PlaylistTrackCrossRef
import com.sonara.music.data.local.db.TrackDao
import com.sonara.music.data.local.db.toDomain
import com.sonara.music.data.local.db.toEntity
import com.sonara.music.domain.model.ListeningStats
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.TopArtistStat
import com.sonara.music.domain.model.TopTrackStat
import com.sonara.music.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepository @Inject constructor(
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao,
    private val historyDao: HistoryDao,
    private val localScanner: LocalMediaStoreScanner,
    private val settingsRepository: SettingsRepository
) {
    val allTracks: Flow<List<Track>> = trackDao.observeAll().map { list -> list.map { it.toDomain() } }

    val localTracks: Flow<List<Track>> =
        trackDao.observeBySource(SourceType.LOCAL.name).map { list -> list.map { it.toDomain() } }

    val downloadedStreamingTracks: Flow<List<Track>> =
        trackDao.observeDownloadedStreaming().map { list -> list.map { it.toDomain() } }

    val favoriteTracks: Flow<List<Track>> =
        trackDao.observeFavorites().map { list -> list.map { it.toDomain() } }

    val playlists: Flow<List<Playlist>> =
        playlistDao.observeAllWithCount().map { list -> list.map { it.toDomain() } }

    val recentlyPlayed: Flow<List<Track>> =
        historyDao.observeRecentlyPlayed(limit = 16).map { list -> list.map { it.toDomain() } }

    val playTimestamps: Flow<List<Long>> = historyDao.observeAllPlayTimestamps()

    val listeningStats: Flow<ListeningStats> = combine(
        historyDao.observeTotalListenedMs(),
        historyDao.observeTotalPlayCount(),
        historyDao.observeLocalPlayCount(),
        historyDao.observeTopTrackRows(limit = 10),
        historyDao.observeTopArtistRows(limit = 8)
    ) { totalMs, totalPlays, localPlays, topTrackRows, topArtistRows ->
        val topTracks = topTrackRows.mapNotNull { row ->
            val track = trackDao.getById(row.trackId)?.toDomain() ?: return@mapNotNull null
            TopTrackStat(track = track, playCount = row.playCount, totalListenedMs = row.totalListenedMs)
        }
        val topArtists = topArtistRows.map { row ->
            TopArtistStat(
                artist = row.artist,
                playCount = row.playCount,
                totalListenedMs = row.totalListenedMs
            )
        }
        ListeningStats(
            totalListenedMs = totalMs,
            totalPlays = totalPlays,
            localPlays = localPlays,
            streamingPlays = (totalPlays - localPlays).coerceAtLeast(0),
            topTracks = topTracks,
            topArtists = topArtists
        )
    }

    fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        playlistDao.observeTracksInPlaylist(playlistId).map { list -> list.map { it.toDomain() } }

    suspend fun getPlaylistTracksSnapshot(playlistId: String): List<Track> =
        observePlaylistTracks(playlistId).first()

    suspend fun syncLocalLibrary(): Int {
        val scanConfig = settingsRepository.getSnapshot().toLocalScanConfig()
        val scanned = localScanner.scan(scanConfig)
        val existingFavorites = trackDao.getAllSnapshot()
            .filter { it.sourceType == SourceType.LOCAL.name && it.isFavorite }
            .map { it.id }
            .toSet()

        val entities = scanned.map { track ->
            track.copy(isFavorite = track.id in existingFavorites).toEntity()
        }
        if (entities.isNotEmpty()) {
            trackDao.upsertAll(entities)
            trackDao.deleteStaleLocalTracks(entities.map { it.id })
        } else {
            trackDao.deleteAllLocalTracks()
        }
        return entities.size
    }

    suspend fun upsertTrack(track: Track) {
        val existing = trackDao.getById(track.id)
        val merged = if (existing != null) {
            track.copy(
                isFavorite = existing.isFavorite || track.isFavorite,
                localFileUri = track.localFileUri ?: existing.localFileUri,
                downloadState = if (existing.downloadState == "COMPLETED" && track.sourceType != SourceType.LOCAL) {
                    com.sonara.music.domain.model.DownloadState.COMPLETED
                } else {
                    track.downloadState
                }
            )
        } else {
            track
        }
        trackDao.upsert(merged.toEntity())
    }

    suspend fun toggleFavorite(track: Track): Boolean {
        val existing = trackDao.getById(track.id)
        val newFav = !(existing?.isFavorite ?: track.isFavorite)
        if (existing == null) {
            trackDao.upsert(track.copy(isFavorite = newFav).toEntity())
        } else {
            trackDao.setFavorite(track.id, newFav)
        }
        return newFav
    }

    suspend fun createPlaylist(
        name: String,
        description: String = "",
        originUrl: String? = null,
        tracks: List<Track> = emptyList(),
        isPinned: Boolean = false
    ): Playlist {
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        tracks.forEach { upsertTrack(it) }
        val cover = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
        val entity = PlaylistEntity(
            id = id,
            name = name.trim().ifBlank { "Untitled Playlist" },
            description = description,
            coverUri = cover,
            isPinned = isPinned,
            originUrl = originUrl
        )
        playlistDao.createPlaylistWithTracks(entity, tracks.map { it.id })
        return Playlist(
            id = entity.id,
            name = entity.name,
            description = entity.description,
            coverUri = entity.coverUri,
            isPinned = entity.isPinned,
            originUrl = entity.originUrl,
            trackCount = tracks.distinctBy { it.id }.size,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )
    }

    suspend fun addTrackToPlaylist(playlistId: String, track: Track) {
        upsertTrack(track)
        val nextPos = playlistDao.nextPosition(playlistId)
        playlistDao.insertCrossRef(
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = track.id,
                position = nextPos
            )
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun togglePinPlaylist(playlist: Playlist) {
        playlistDao.setPinned(playlist.id, !playlist.isPinned)
    }

    suspend fun deletePlaylist(playlistId: String) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun recordPlay(track: Track, durationListenedMs: Long, completed: Boolean) {
        upsertTrack(track)
        historyDao.insert(
            PlayHistoryEntity(
                trackId = track.id,
                durationListenedMs = durationListenedMs.coerceAtLeast(0L),
                completed = completed
            )
        )
    }
}
