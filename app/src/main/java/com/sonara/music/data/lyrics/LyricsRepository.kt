package com.sonara.music.data.lyrics

import android.net.Uri
import com.sonara.music.data.local.db.LyricsCacheEntity
import com.sonara.music.data.local.db.LyricsDao
import com.sonara.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepository @Inject constructor(
    private val lyricsDao: LyricsDao,
    private val lrcLibClient: LrcLibClient,
    private val mlKitTranslator: MlKitLyricsTranslator
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Resolves lyrics in priority order:
     * 1) Room local cache
     * 2) Local sidecar .lrc file alongside audio file
     * 3) LRCLIB API (synced first, then plain)
     * Automatically attaches offline romanization for JP/KR tracks and caches in Room.
     */
    suspend fun getLyrics(track: Track): LyricsDocument? = withContext(Dispatchers.IO) {
        val cached = lyricsDao.getByTrackId(track.id)
        if (cached != null) {
            return@withContext entityToDocument(cached)
        }

        val fetched = readSidecarLrc(track) ?: lrcLibClient.fetchLyrics(track)
            ?: return@withContext null

        val parsed = LrcParser.parse(track.id, fetched.content, fetched.provider)
        val romanized = computeRomanization(parsed.lines)
        val entity = LyricsCacheEntity(
            trackId = track.id,
            provider = fetched.provider,
            format = parsed.format.name,
            rawContent = fetched.content,
            romanizedContent = romanized?.let { json.encodeToString(it) }
        )
        lyricsDao.upsert(entity)
        entityToDocument(entity)
    }

    /**
     * Translates cached lyrics on-device with ML Kit and persists result into Room DB
     * so subsequent views stay instant and 100% offline.
     */
    suspend fun ensureTranslation(
        track: Track,
        targetLang: String = "id"
    ): Result<LyricsDocument> = withContext(Dispatchers.IO) {
        runCatching {
            val cached = lyricsDao.getByTrackId(track.id)
                ?: run {
                    getLyrics(track)
                    lyricsDao.getByTrackId(track.id)
                }
                ?: throw IllegalStateException("Lirik belum tersedia untuk diterjemahkan.")

            if (cached.translatedLang == targetLang && !cached.translatedContent.isNullOrBlank()) {
                return@runCatching entityToDocument(cached)
            }

            val baseDoc = entityToDocument(cached)
            val translatedLines = mlKitTranslator
                .translateLines(baseDoc.lines.map { it.text }, targetLang)
                .getOrThrow()

            val encoded = json.encodeToString(translatedLines)
            lyricsDao.updateTranslation(track.id, targetLang, encoded)
            entityToDocument(
                cached.copy(translatedLang = targetLang, translatedContent = encoded)
            )
        }
    }

    private fun readSidecarLrc(track: Track): FetchedLyrics? {
        val uriString = track.localFileUri ?: return null
        val uri = Uri.parse(uriString)
        if (uri.scheme != "file") return null
        val audioFile = uri.path?.let(::File) ?: return null
        val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
        if (!lrcFile.exists() || !lrcFile.canRead()) return null
        val text = runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        return if (text.isNotBlank()) FetchedLyrics("LOCAL_LRC", text, isSynced = true) else null
    }

    private fun computeRomanization(lines: List<LyricLine>): List<String>? {
        val mapped = lines.map { ScriptRomanizer.romanizeLine(it.text).orEmpty() }
        return mapped.takeIf { list -> list.any { it.isNotBlank() } }
    }

    private fun entityToDocument(entity: LyricsCacheEntity): LyricsDocument {
        val romanized = entity.romanizedContent?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }
        val translated = entity.translatedContent?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }
        return LrcParser.parse(
            trackId = entity.trackId,
            rawContent = entity.rawContent,
            provider = entity.provider,
            romanizedLines = romanized,
            translatedLines = translated,
            translatedLang = entity.translatedLang
        )
    }
}
