package com.sonara.music.data.importer

import com.sonara.music.domain.model.ImportedPlaylist
import com.sonara.music.domain.model.ImportedTrackStub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parses public Spotify playlist URLs via the lightweight embed endpoint (`__NEXT_DATA__`)
 * without requiring a Spotify developer API key or login.
 */
@Singleton
class SpotifyPublicParser @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val playlistIdRegex = Regex("""playlist/([a-zA-Z0-9]+)""")
    private val nextDataRegex = Regex(
        """<script id="__NEXT_DATA__" type="application/json">(.*?)</script>""",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )

    fun isSpotifyPlaylistUrl(url: String): Boolean =
        url.contains("spotify.com/playlist/", ignoreCase = true)

    suspend fun fetchPublicPlaylist(url: String): ImportedPlaylist = withContext(Dispatchers.IO) {
        val playlistId = playlistIdRegex.find(url)?.groupValues?.get(1)
            ?: throw IllegalArgumentException("URL playlist Spotify tidak valid.")
        val embedUrl = "https://open.spotify.com/embed/playlist/$playlistId"
        val req = Request.Builder()
            .url(embedUrl)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            )
            .build()

        val html = okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gagal membaca playlist Spotify (HTTP ${resp.code}). Pastikan playlist bersifat publik.")
            }
            resp.body?.string().orEmpty()
        }

        parseEmbedHtml(html, url)
    }

    internal fun parseEmbedHtml(html: String, originUrl: String): ImportedPlaylist {
        val nextDataJson = nextDataRegex.find(html)?.groupValues?.get(1)
            ?: throw IllegalStateException("Struktur playlist Spotify tidak ditemukan.")

        val root = json.parseToJsonElement(nextDataJson).jsonObject
        val entity = root["props"]
            ?.jsonObject?.get("pageProps")
            ?.jsonObject?.get("state")
            ?.jsonObject?.get("data")
            ?.jsonObject?.get("entity")
            ?.jsonObject
            ?: throw IllegalStateException("Data entity playlist Spotify tidak ditemukan.")

        val name = entity["name"]?.jsonPrimitive?.contentOrNull
            ?: entity["title"]?.jsonPrimitive?.contentOrNull
            ?: "Spotify Playlist"

        val trackList = entity["trackList"]?.jsonArray ?: emptyList()
        val items = trackList.mapNotNull { elem ->
            val obj = elem.jsonObject
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val subtitle = obj["subtitle"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val durationMs = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            if (title.isBlank()) null
            else ImportedTrackStub(
                title = title,
                artist = subtitle.replace("\u00A0", " "),
                durationMs = durationMs
            )
        }

        return ImportedPlaylist(
            name = name,
            description = "Diimpor dari Spotify (${items.size} lagu)",
            originUrl = originUrl,
            items = items
        )
    }
}
