package com.sonara.music.playback

import com.sonara.music.data.provider.NewPipeProviderBase
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Supplies matching HTTP client headers (User-Agent, Origin, Referer) per streaming URL
 * to ExoPlayer's OkHttpDataSource, including HLS playlists and media segments.
 */
@Singleton
class StreamHeaderRegistry @Inject constructor() {
    private val headersByUrl = ConcurrentHashMap<String, Map<String, String>>()

    fun register(url: String, headers: Map<String, String>) {
        if (headers.isNotEmpty()) {
            headersByUrl[url] = headers
        }
    }

    fun headersFor(url: String): Map<String, String> {
        headersByUrl[url]?.let { return it }
        return when {
            YoutubeParsingHelper.isVisionOsStreamingUrl(url) -> mapOf(
                "User-Agent" to YoutubeParsingHelper.getVisionOsUserAgent(Localization.DEFAULT)
            )
            YoutubeParsingHelper.isWebStreamingUrl(url) -> mapOf(
                "User-Agent" to NewPipeProviderBase.DEFAULT_BROWSER_UA,
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/"
            )
            else -> mapOf("User-Agent" to NewPipeProviderBase.DEFAULT_BROWSER_UA)
        }
    }
}
