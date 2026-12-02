package com.sonara.music

import com.sonara.music.data.importer.M3uCsvParser
import com.sonara.music.data.importer.SpotifyPublicParser
import com.sonara.music.data.importer.TrackMatcher
import com.sonara.music.domain.model.ImportedTrackStub
import com.sonara.music.domain.model.MatchConfidence
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImporterAndMatcherTest {

    @Test
    fun parsesM3uPlaylistEntries() {
        val m3u = """
            #EXTM3U
            #EXTINF:307,Frank Ocean - Nights
            /storage/Music/Frank Ocean - Nights.flac
            #EXTINF:185,Fujii Kaze - Shinunoga E-Wa
            /storage/Music/shinunoga.mp3
        """.trimIndent()

        val pl = M3uCsvParser.parseM3u(m3u, "My Mix")
        assertEquals("My Mix", pl.name)
        assertEquals(2, pl.items.size)
        assertEquals("Frank Ocean", pl.items[0].artist)
        assertEquals("Nights", pl.items[0].title)
        assertEquals(307_000L, pl.items[0].durationMs)
    }

    @Test
    fun parsesExportifyStyleCsvWithQuotes() {
        val csv = """
            Track Name,Artist Name(s),Album Name,Duration (ms)
            "Nights","Frank Ocean","Blonde",307151
            "Secukupnya","Hindia","Menari Dengan Bayangan",205000
        """.trimIndent()

        val pl = M3uCsvParser.parseCsv(csv, "Exportify")
        assertEquals(2, pl.items.size)
        assertEquals("Nights", pl.items[0].title)
        assertEquals("Frank Ocean", pl.items[0].artist)
        assertEquals(307_151L, pl.items[0].durationMs)
    }

    @Test
    fun parsesSpotifyEmbedHtmlNextData() {
        val html = """
            <html><body>
            <script id="__NEXT_DATA__" type="application/json">
            {"props":{"pageProps":{"state":{"data":{"entity":{"name":"Late Night Drive","trackList":[
              {"title":"Nights","subtitle":"Frank Ocean","duration":307000},
              {"title":"Shinunoga E-Wa","subtitle":"Fujii Kaze","duration":185000}
            ]}}}}}}
            </script>
            </body></html>
        """.trimIndent()

        val parser = SpotifyPublicParser(OkHttpClient())
        val pl = parser.parseEmbedHtml(html, "https://open.spotify.com/playlist/abc123")
        assertEquals("Late Night Drive", pl.name)
        assertEquals(2, pl.items.size)
        assertEquals("Fujii Kaze", pl.items[1].artist)
    }

    @Test
    fun scoresAccurateMatchHigherThanMismatch() {
        val stub = ImportedTrackStub(title = "Nights", artist = "Frank Ocean", durationMs = 307_000L)
        val exact = Track(
            id = "local:1",
            sourceType = SourceType.LOCAL,
            externalId = "1",
            title = "Nights (Official Audio)",
            artist = "Frank Ocean",
            durationMs = 307_500L
        )
        val unrelated = Track(
            id = "yt:9",
            sourceType = SourceType.YOUTUBE,
            externalId = "9",
            title = "Completely Different Song",
            artist = "Other Band",
            durationMs = 120_000L
        )

        val exactScore = TrackMatcher.scoreCandidate(stub, exact)
        val wrongScore = TrackMatcher.scoreCandidate(stub, unrelated)

        assertTrue("Expected exactScore ($exactScore) >= 75", exactScore >= 75)
        assertEquals(MatchConfidence.HIGH, TrackMatcher.confidenceFor(exactScore))
        assertEquals(MatchConfidence.NOT_FOUND, TrackMatcher.confidenceFor(wrongScore))
    }
}
