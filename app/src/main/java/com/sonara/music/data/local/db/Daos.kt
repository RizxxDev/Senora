package com.sonara.music.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE sourceType = :sourceType ORDER BY title COLLATE NOCASE ASC")
    fun observeBySource(sourceType: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE downloadState = 'COMPLETED' AND sourceType != 'LOCAL' ORDER BY addedAt DESC")
    fun observeDownloadedStreaming(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isFavorite = 1 ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TrackEntity?

    @Query("SELECT * FROM tracks")
    suspend fun getAllSnapshot(): List<TrackEntity>

    @Query(
        "SELECT * FROM tracks WHERE sourceType = :sourceType AND " +
            "(title LIKE :pattern OR artist LIKE :pattern OR album LIKE :pattern) " +
            "ORDER BY title COLLATE NOCASE ASC LIMIT 50"
    )
    suspend fun searchBySource(sourceType: String, pattern: String): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE artist = :artist ORDER BY title ASC")
    suspend fun findByArtist(artist: String): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE sourceType = 'LOCAL' ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomLocalTracks(limit: Int): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: String, favorite: Boolean)

    @Query(
        "UPDATE tracks SET downloadState = :state, localFileUri = :localUri, artworkUri = COALESCE(:artworkUri, artworkUri) WHERE id = :trackId"
    )
    suspend fun updateDownloadState(
        trackId: String,
        state: String,
        localUri: String?,
        artworkUri: String? = null
    )

    @Query("DELETE FROM tracks WHERE sourceType = 'LOCAL' AND id NOT IN (:activeIds)")
    suspend fun deleteStaleLocalTracks(activeIds: List<String>)

    @Query("DELETE FROM tracks WHERE sourceType = 'LOCAL'")
    suspend fun deleteAllLocalTracks()
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.description, p.coverUri, p.isPinned, p.originUrl, p.createdAt, p.updatedAt,
               COUNT(pt.trackId) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId
        GROUP BY p.id
        ORDER BY p.isPinned DESC, p.updatedAt DESC
        """
    )
    fun observeAllWithCount(): Flow<List<PlaylistWithCountRow>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    fun observeTracksInPlaylist(playlistId: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM playlists")
    suspend fun getAllPlaylistsSnapshot(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_tracks")
    suspend fun getAllCrossRefsSnapshot(): List<PlaylistTrackCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylists(playlists: List<PlaylistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRef(ref: PlaylistTrackCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(refs: List<PlaylistTrackCrossRef>)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: String): Int

    @Query("UPDATE playlists SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun setPinned(playlistId: String, pinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Transaction
    suspend fun createPlaylistWithTracks(playlist: PlaylistEntity, trackIds: List<String>) {
        upsertPlaylist(playlist)
        val refs = trackIds.distinct().mapIndexed { index, trackId ->
            PlaylistTrackCrossRef(
                playlistId = playlist.id,
                trackId = trackId,
                position = index
            )
        }
        insertCrossRefs(refs)
    }
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getByTrackId(trackId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsCacheEntity)

    @Query("UPDATE lyrics_cache SET romanizedContent = :romanized WHERE trackId = :trackId")
    suspend fun updateRomanized(trackId: String, romanized: String)

    @Query("UPDATE lyrics_cache SET translatedLang = :lang, translatedContent = :translated WHERE trackId = :trackId")
    suspend fun updateTranslation(trackId: String, lang: String, translated: String)
}

data class TopTrackRow(
    val trackId: String,
    val playCount: Int,
    val totalListenedMs: Long
)

data class TopArtistRow(
    val artist: String,
    val playCount: Int,
    val totalListenedMs: Long
)

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(entry: PlayHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<PlayHistoryEntity>)

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC")
    suspend fun getAllSnapshot(): List<PlayHistoryEntity>

    @Query("SELECT playedAt FROM play_history ORDER BY playedAt DESC")
    fun observeAllPlayTimestamps(): Flow<List<Long>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN (
            SELECT trackId, MAX(playedAt) AS lastPlayed
            FROM play_history
            GROUP BY trackId
        ) h ON t.id = h.trackId
        ORDER BY h.lastPlayed DESC
        LIMIT :limit
        """
    )
    fun observeRecentlyPlayed(limit: Int = 12): Flow<List<TrackEntity>>

    @Query("SELECT COALESCE(SUM(durationListenedMs), 0) FROM play_history")
    fun observeTotalListenedMs(): Flow<Long>

    @Query("SELECT COUNT(*) FROM play_history")
    fun observeTotalPlayCount(): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM play_history h
        INNER JOIN tracks t ON h.trackId = t.id
        WHERE t.sourceType = 'LOCAL'
        """
    )
    fun observeLocalPlayCount(): Flow<Int>

    @Query(
        """
        SELECT trackId, COUNT(*) AS playCount, COALESCE(SUM(durationListenedMs), 0) AS totalListenedMs
        FROM play_history
        GROUP BY trackId
        ORDER BY playCount DESC, totalListenedMs DESC
        LIMIT :limit
        """
    )
    fun observeTopTrackRows(limit: Int = 10): Flow<List<TopTrackRow>>

    @Query(
        """
        SELECT t.artist AS artist, COUNT(*) AS playCount, COALESCE(SUM(h.durationListenedMs), 0) AS totalListenedMs
        FROM play_history h
        INNER JOIN tracks t ON h.trackId = t.id
        GROUP BY t.artist
        ORDER BY playCount DESC, totalListenedMs DESC
        LIMIT :limit
        """
    )
    fun observeTopArtistRows(limit: Int = 8): Flow<List<TopArtistRow>>
}

@Dao
interface EqDao {
    @Query("SELECT * FROM eq_presets ORDER BY isBuiltIn DESC, name ASC")
    fun observePresets(): Flow<List<EqPresetEntity>>

    @Query("SELECT * FROM eq_presets")
    suspend fun getAllPresetsSnapshot(): List<EqPresetEntity>

    @Query("SELECT * FROM eq_presets WHERE id = :id LIMIT 1")
    suspend fun getPresetById(id: String): EqPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(preset: EqPresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPresets(presets: List<EqPresetEntity>)

    @Query("DELETE FROM eq_presets WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomPreset(id: String)

    @Query("SELECT * FROM audio_devices")
    fun observeDeviceProfiles(): Flow<List<AudioDeviceProfileEntity>>

    @Query("SELECT * FROM audio_devices")
    suspend fun getAllDeviceProfilesSnapshot(): List<AudioDeviceProfileEntity>

    @Query("SELECT * FROM audio_devices WHERE deviceKey = :deviceKey LIMIT 1")
    suspend fun getDeviceProfile(deviceKey: String): AudioDeviceProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceProfile(profile: AudioDeviceProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceProfiles(profiles: List<AudioDeviceProfileEntity>)
}
