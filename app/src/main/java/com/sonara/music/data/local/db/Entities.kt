package com.sonara.music.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val sourceType: String,
    val externalId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val localFileUri: String? = null,
    val folderPath: String? = null,
    val downloadState: String = DownloadState.NONE.name,
    val audioFormat: String = "AUDIO",
    val bitrateKbps: Int = 0,
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val coverUri: String? = null,
    val isPinned: Boolean = false,
    val originUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val trackId: String,
    val provider: String,
    val format: String,
    val rawContent: String,
    val romanizedContent: String? = null,
    val translatedLang: String? = null,
    val translatedContent: String? = null,
    val cachedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "play_history",
    indices = [Index("trackId"), Index("playedAt")]
)
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val playedAt: Long = System.currentTimeMillis(),
    val durationListenedMs: Long = 0L,
    val completed: Boolean = false
)

@Serializable
@Entity(tableName = "eq_presets")
data class EqPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val bandGainsJson: String, // JSON array of 10 Floats (-12f..+12f)
    val bassBoostStrength: Float = 0f, // 0f..1f
    val preampDb: Float = 0f, // -6f..+6f
    val loudnessEnabled: Boolean = true
) {
    fun gains(): List<Float> = runCatching {
        Json.decodeFromString<List<Float>>(bandGainsJson)
    }.getOrDefault(List(10) { 0f }).let { list ->
        if (list.size == 10) list else List(10) { idx -> list.getOrElse(idx) { 0f } }
    }

    companion object {
        fun encodeGains(gains: List<Float>): String = Json.encodeToString(gains)

        val BUILT_IN_PRESETS = listOf(
            EqPresetEntity(
                id = "preset_flat",
                name = "Flat Reference",
                isBuiltIn = true,
                bandGainsJson = encodeGains(listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
                bassBoostStrength = 0f,
                preampDb = 0f,
                loudnessEnabled = true
            ),
            EqPresetEntity(
                id = "preset_warm_bass",
                name = "Warm Bass",
                isBuiltIn = true,
                bandGainsJson = encodeGains(listOf(5f, 4f, 3f, 1f, 0f, -1f, 0f, 2f, 3f, 2f)),
                bassBoostStrength = 0.45f,
                preampDb = -1.5f,
                loudnessEnabled = true
            ),
            EqPresetEntity(
                id = "preset_vocal",
                name = "Vocal Clarity",
                isBuiltIn = true,
                bandGainsJson = encodeGains(listOf(-2f, -1f, 0f, 2f, 4f, 5f, 4f, 2f, 1f, 0f)),
                bassBoostStrength = 0.1f,
                preampDb = -1f,
                loudnessEnabled = true
            ),
            EqPresetEntity(
                id = "preset_vshape",
                name = "V-Shape Hi-Fi",
                isBuiltIn = true,
                bandGainsJson = encodeGains(listOf(6f, 5f, 2f, -1f, -2f, -1f, 1f, 4f, 6f, 5f)),
                bassBoostStrength = 0.35f,
                preampDb = -2f,
                loudnessEnabled = true
            ),
            EqPresetEntity(
                id = "preset_latenight",
                name = "Late Night",
                isBuiltIn = true,
                bandGainsJson = encodeGains(listOf(3f, 2f, 1f, 0f, -1f, 0f, 1f, -1f, -2f, -3f)),
                bassBoostStrength = 0.25f,
                preampDb = 0f,
                loudnessEnabled = true
            )
        )
    }
}

@Serializable
@Entity(tableName = "audio_devices")
data class AudioDeviceProfileEntity(
    @PrimaryKey val deviceKey: String,
    val displayName: String,
    val assignedPresetId: String
)

fun TrackEntity.toDomain(): Track = Track(
    id = id,
    sourceType = runCatching { SourceType.valueOf(sourceType) }.getOrDefault(SourceType.LOCAL),
    externalId = externalId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    artworkUri = artworkUri,
    localFileUri = localFileUri,
    folderPath = folderPath,
    downloadState = runCatching { DownloadState.valueOf(downloadState) }.getOrDefault(DownloadState.NONE),
    audioFormat = audioFormat,
    bitrateKbps = bitrateKbps,
    isFavorite = isFavorite,
    addedAt = addedAt
)

fun Track.toEntity(): TrackEntity = TrackEntity(
    id = id,
    sourceType = sourceType.name,
    externalId = externalId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    artworkUri = artworkUri,
    localFileUri = localFileUri,
    folderPath = folderPath,
    downloadState = downloadState.name,
    audioFormat = audioFormat,
    bitrateKbps = bitrateKbps,
    isFavorite = isFavorite,
    addedAt = addedAt
)

data class PlaylistWithCountRow(
    val id: String,
    val name: String,
    val description: String,
    val coverUri: String?,
    val isPinned: Boolean,
    val originUrl: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val trackCount: Int
)

fun PlaylistWithCountRow.toDomain(): Playlist = Playlist(
    id = id,
    name = name,
    description = description,
    coverUri = coverUri,
    isPinned = isPinned,
    originUrl = originUrl,
    trackCount = trackCount,
    createdAt = createdAt,
    updatedAt = updatedAt
)
