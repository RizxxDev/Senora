package com.sonara.music

import com.sonara.music.data.lyrics.LrcParser
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.library.LibraryGrouper
import com.sonara.music.ui.library.LibrarySortOption
import com.sonara.music.ui.library.LibrarySourceFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryAndKaraokeTest {

    private val sampleTracks = listOf(
        Track(
            id = "local:1",
            sourceType = SourceType.LOCAL,
            externalId = "1",
            title = "Nights",
            artist = "Frank Ocean",
            album = "Blonde",
            durationMs = 307_000L,
            folderPath = "Music/FLAC",
            audioFormat = "FLAC",
            addedAt = 300L
        ),
        Track(
            id = "local:2",
            sourceType = SourceType.LOCAL,
            externalId = "2",
            title = "Ivy",
            artist = "Frank Ocean",
            album = "Blonde",
            durationMs = 249_000L,
            folderPath = "Music/FLAC",
            audioFormat = "FLAC",
            addedAt = 200L
        ),
        Track(
            id = "yt:3",
            sourceType = SourceType.YOUTUBE,
            externalId = "3",
            title = "Shinunoga E-Wa",
            artist = "Fujii Kaze",
            album = "HELP EVER HURT NEVER",
            durationMs = 185_000L,
            audioFormat = "OPUS",
            addedAt = 500L
        ),
        Track(
            id = "sc:4",
            sourceType = SourceType.SOUNDCLOUD,
            externalId = "4",
            title = "After Hours",
            artist = "The Weeknd",
            album = "",
            durationMs = 361_000L,
            audioFormat = "HLS",
            addedAt = 100L
        )
    )

    @Test
    fun groupsFoldersArtistsAndAlbumsDeterministically() {
        val folders = LibraryGrouper.groupByFolder(sampleTracks)
        assertEquals(1, folders.size)
        assertEquals("FLAC", folders[0].displayName)
        assertEquals("Music/FLAC", folders[0].folderPath)
        assertEquals(2, folders[0].tracks.size)
        assertEquals("FLAC", folders[0].dominantFormat)

        val artists = LibraryGrouper.groupByArtist(sampleTracks)
        assertEquals(3, artists.size)
        assertEquals("Frank Ocean", artists[0].name)
        assertEquals(2, artists[0].tracks.size)

        val albums = LibraryGrouper.groupByAlbum(sampleTracks)
        assertEquals(2, albums.size)
        assertEquals("Blonde", albums[0].name)
        assertEquals("Frank Ocean", albums[0].artist)
        assertEquals(2, albums[0].tracks.size)
    }

    @Test
    fun filtersBySourceAndSortsTracksCorrectly() {
        val localOnly = LibraryGrouper.filterBySource(sampleTracks, LibrarySourceFilter.LOCAL)
        assertEquals(2, localOnly.size)
        assertTrue(localOnly.all { it.sourceType == SourceType.LOCAL })

        val streamingOnly = LibraryGrouper.filterBySource(sampleTracks, LibrarySourceFilter.STREAMING)
        assertEquals(2, streamingOnly.size)
        assertTrue(streamingOnly.none { it.sourceType == SourceType.LOCAL })

        val byRecent = LibraryGrouper.sortTracks(sampleTracks, LibrarySortOption.RECENT)
        assertEquals("yt:3", byRecent.first().id)

        val byTitle = LibraryGrouper.sortTracks(sampleTracks, LibrarySortOption.TITLE)
        assertEquals("After Hours", byTitle.first().title)

        val byArtist = LibraryGrouper.sortTracks(sampleTracks, LibrarySortOption.ARTIST)
        assertEquals("Frank Ocean", byArtist.first().artist)

        val byDuration = LibraryGrouper.sortTracks(sampleTracks, LibrarySortOption.DURATION)
        assertEquals("sc:4", byDuration.first().id)
    }

    @Test
    fun computesEnhancedKaraokeWordProgressAccurately() {
        val raw = """
            [00:10.00]<00:10.00>Hello <00:11.00>world <00:12.00>tonight
            [00:14.00]Next line
        """.trimIndent()

        val doc = LrcParser.parse("yt:99", raw, "ENHANCED")
        val firstLine = doc.lines[0]
        val nextTs = doc.lines[1].timestampMs

        // Before line starts
        assertEquals(listOf(0f, 0f, 0f), firstLine.activeWordProgressAt(9_500L, nextTs))

        // Midpoint of first word ("Hello": 10000..11000)
        val at10500 = firstLine.activeWordProgressAt(10_500L, nextTs)
        assertEquals(0.5f, at10500[0], 0.01f)
        assertEquals(0f, at10500[1], 0.01f)
        assertEquals(0f, at10500[2], 0.01f)

        // Midpoint of last word ("tonight": 12000..14000)
        val at13000 = firstLine.activeWordProgressAt(13_000L, nextTs)
        assertEquals(1f, at13000[0], 0.01f)
        assertEquals(1f, at13000[1], 0.01f)
        assertEquals(0.5f, at13000[2], 0.01f)

        // After next line starts
        assertEquals(listOf(1f, 1f, 1f), firstLine.activeWordProgressAt(14_500L, nextTs))
    }
}
