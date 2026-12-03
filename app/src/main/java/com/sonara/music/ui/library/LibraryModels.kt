package com.sonara.music.ui.library

import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track

enum class LibraryCategory(val label: String) {
    ALL("Semua"),
    PLAYLISTS("Playlist"),
    SONGS("Lagu"),
    FOLDERS("Folder"),
    ARTISTS("Artis"),
    ALBUMS("Album"),
    FAVORITES("Favorit"),
    DOWNLOADED("Unduhan")
}

enum class LibrarySourceFilter(val label: String) {
    ALL("Semua"),
    LOCAL("Lokal"),
    STREAMING("Streaming")
}

enum class LibrarySortOption(val label: String) {
    RECENT("Terbaru"),
    TITLE("Judul A–Z"),
    ARTIST("Artis A–Z"),
    DURATION("Durasi")
}

enum class LibraryViewMode {
    LIST,
    GRID
}

data class FolderGroup(
    val folderPath: String,
    val displayName: String,
    val tracks: List<Track>,
    val dominantFormat: String,
    val coverUri: String?
)

data class ArtistGroup(
    val name: String,
    val tracks: List<Track>,
    val artworkUri: String?
)

data class AlbumGroup(
    val name: String,
    val artist: String,
    val tracks: List<Track>,
    val artworkUri: String?
)

object LibraryGrouper {

    fun filterBySource(tracks: List<Track>, filter: LibrarySourceFilter): List<Track> = when (filter) {
        LibrarySourceFilter.ALL -> tracks
        LibrarySourceFilter.LOCAL -> tracks.filter { it.sourceType == SourceType.LOCAL }
        LibrarySourceFilter.STREAMING -> tracks.filter { it.sourceType != SourceType.LOCAL }
    }

    fun sortTracks(tracks: List<Track>, sort: LibrarySortOption): List<Track> = when (sort) {
        LibrarySortOption.RECENT -> tracks.sortedByDescending { it.addedAt }
        LibrarySortOption.TITLE -> tracks.sortedBy { it.title.lowercase() }
        LibrarySortOption.ARTIST -> tracks.sortedWith(
            compareBy<Track> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
        )
        LibrarySortOption.DURATION -> tracks.sortedByDescending { it.durationMs }
    }

    fun groupByFolder(localTracks: List<Track>): List<FolderGroup> =
        localTracks
            .filter { it.sourceType == SourceType.LOCAL }
            .groupBy { it.folderPath?.trim('/')?.ifBlank { "Music" } ?: "Music" }
            .map { (path, list) ->
                val displayName = path.substringAfterLast('/').ifBlank { path }
                val dominant = list.groupingBy { it.audioFormat.uppercase() }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key ?: "AUDIO"
                val cover = list.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                FolderGroup(
                    folderPath = path,
                    displayName = displayName,
                    tracks = list.sortedBy { it.title.lowercase() },
                    dominantFormat = dominant,
                    coverUri = cover
                )
            }
            .sortedBy { it.displayName.lowercase() }

    fun groupByArtist(tracks: List<Track>): List<ArtistGroup> =
        tracks
            .groupBy { it.artist.trim().ifBlank { "Unknown Artist" }.lowercase() }
            .map { (_, list) ->
                val displayArtist = list.first().artist.trim().ifBlank { "Unknown Artist" }
                val artwork = list.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                ArtistGroup(
                    name = displayArtist,
                    tracks = list.sortedBy { it.title.lowercase() },
                    artworkUri = artwork
                )
            }
            .sortedWith(compareByDescending<ArtistGroup> { it.tracks.size }.thenBy { it.name.lowercase() })

    fun groupByAlbum(tracks: List<Track>): List<AlbumGroup> =
        tracks
            .filter { it.album.isNotBlank() && !it.album.equals("<unknown>", ignoreCase = true) }
            .groupBy { it.album.trim().lowercase() }
            .map { (_, list) ->
                val albumTitle = list.first().album.trim()
                val primaryArtist = list.groupingBy { it.artist.trim().ifBlank { "Unknown Artist" } }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key ?: list.first().artist
                val artwork = list.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                AlbumGroup(
                    name = albumTitle,
                    artist = primaryArtist,
                    tracks = list.sortedBy { it.title.lowercase() },
                    artworkUri = artwork
                )
            }
            .sortedWith(compareByDescending<AlbumGroup> { it.tracks.size }.thenBy { it.name.lowercase() })
}
