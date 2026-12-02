package com.sonara.music.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class SourceType {
    LOCAL,
    YOUTUBE,
    SOUNDCLOUD,
    BANDCAMP
    // Designed for future modular providers: NAVIDROME, JELLYFIN, INNERTUBE
}

@Serializable
enum class DownloadState {
    NONE,
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

@Serializable
enum class AudioQuality(val label: String, val targetBitrateKbps: Int) {
    LOW("Hemat Kuota (~64 kbps)", 64),
    MEDIUM("Seimbang (~128 kbps)", 128),
    HIGH("Tertinggi (Opus/M4A)", 320)
}

@Serializable
enum class SearchFilter {
    ALL,
    SONGS
}

@Serializable
data class Track(
    val id: String,
    val sourceType: SourceType,
    val externalId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val localFileUri: String? = null,
    val folderPath: String? = null,
    val downloadState: DownloadState = DownloadState.NONE,
    val audioFormat: String = "AUDIO",
    val bitrateKbps: Int = 0,
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
) {
    val isPlayableOffline: Boolean
        get() = sourceType == SourceType.LOCAL ||
            (downloadState == DownloadState.COMPLETED && !localFileUri.isNullOrBlank())

    val displayQuality: String
        get() = buildString {
            append(audioFormat.uppercase())
            if (bitrateKbps > 0) {
                append(" • ")
                append(bitrateKbps)
                append(" kbps")
            }
        }

    companion object {
        fun buildId(sourceType: SourceType, externalId: String): String =
            "${sourceType.name.lowercase()}:$externalId"
    }
}

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val coverUri: String? = null,
    val isPinned: Boolean = false,
    val originUrl: String? = null,
    val trackCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class StreamDelivery {
    PROGRESSIVE,
    HLS,
    DASH
}

data class ResolvedStream(
    val url: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val formatLabel: String = "OPUS",
    val delivery: StreamDelivery = StreamDelivery.PROGRESSIVE,
    val headers: Map<String, String> = emptyMap(),
    val loudnessDb: Float? = null,
    val expiresAtEpochMs: Long? = null
)

data class SearchPage(
    val tracks: List<Track>,
    val nextPageToken: String? = null
)

data class ImportedTrackStub(
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val directTrack: Track? = null
)

data class ImportedPlaylist(
    val name: String,
    val description: String = "",
    val originUrl: String? = null,
    val items: List<ImportedTrackStub>
)

enum class MatchConfidence {
    HIGH,
    LOW,
    NOT_FOUND
}

data class ImportMatchItem(
    val stub: ImportedTrackStub,
    val selectedTrack: Track?,
    val alternatives: List<Track>,
    val confidence: MatchConfidence,
    val included: Boolean = selectedTrack != null
)

data class TopTrackStat(
    val track: Track,
    val playCount: Int,
    val totalListenedMs: Long
)

data class TopArtistStat(
    val artist: String,
    val playCount: Int,
    val totalListenedMs: Long
)

data class ListeningStats(
    val totalListenedMs: Long,
    val totalPlays: Int,
    val localPlays: Int,
    val streamingPlays: Int,
    val topTracks: List<TopTrackStat>,
    val topArtists: List<TopArtistStat>
)
