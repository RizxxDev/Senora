package com.sonara.music.data.lyrics

import com.sonara.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class LrcLibResponse(
    val id: Long = 0,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

data class FetchedLyrics(
    val provider: String,
    val content: String,
    val isSynced: Boolean
)

@Singleton
class LrcLibClient @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchLyrics(track: Track): FetchedLyrics? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQuery(track.title)
        val cleanArtist = cleanQuery(track.artist)

        // 1. Exact lookup via /api/get
        fetchExact(cleanTitle, cleanArtist, track.album, (track.durationMs / 1000L).toInt())
            ?.let { return@withContext it }

        // 2. Fallback fuzzy search via /api/search
        fetchSearch(cleanTitle, cleanArtist)
    }

    private fun fetchExact(
        title: String,
        artist: String,
        album: String,
        durationSec: Int
    ): FetchedLyrics? = runCatching {
        val urlBuilder = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
        if (album.isNotBlank()) urlBuilder.addQueryParameter("album_name", album)
        if (durationSec > 0) urlBuilder.addQueryParameter("duration", durationSec.toString())

        val req = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", "Sonara/1.0 (Android Hybrid Music Player)")
            .build()

        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val item = json.decodeFromString<LrcLibResponse>(body)
            item.toFetchedLyrics()
        }
    }.getOrNull()

    private fun fetchSearch(title: String, artist: String): FetchedLyrics? = runCatching {
        val query = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .build()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Sonara/1.0 (Android Hybrid Music Player)")
            .build()

        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val items = json.decodeFromString<List<LrcLibResponse>>(body)
            val best = items.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
                ?: items.firstOrNull { !it.plainLyrics.isNullOrBlank() }
            best?.toFetchedLyrics()
        }
    }.getOrNull()

    private fun LrcLibResponse.toFetchedLyrics(): FetchedLyrics? = when {
        !syncedLyrics.isNullOrBlank() -> FetchedLyrics("LRCLIB", syncedLyrics, isSynced = true)
        !plainLyrics.isNullOrBlank() -> FetchedLyrics("LRCLIB", plainLyrics, isSynced = false)
        else -> null
    }

    private fun cleanQuery(raw: String): String = raw
        .replace(Regex("""\s*[\(\[](?:official|lyric|audio|mv|hd|4k|video|live|remaster)[^\)\]]*[\)\]]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+-\s+Topic$""", RegexOption.IGNORE_CASE), "")
        .trim()
}
