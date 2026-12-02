package com.sonara.music.data.local

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.sonara.music.data.local.db.TrackDao
import com.sonara.music.data.local.db.toEntity
import com.sonara.music.data.lyrics.LyricsRepository
import com.sonara.music.data.provider.ProviderRegistry
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val providerRegistry: ProviderRegistry,
    private val trackDao: TrackDao,
    private val lyricsRepository: LyricsRepository,
    private val settingsRepository: SettingsRepository
) {
    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val downloadsRoot: File
        get() = File(context.filesDir, "downloads").apply { mkdirs() }

    /**
     * Permanently downloads audio stream + high-res cover art + synced lyrics snapshot
     * into app-private storage.
     */
    suspend fun downloadTrack(track: Track): Result<Track> = withContext(Dispatchers.IO) {
        if (track.sourceType == SourceType.LOCAL) {
            return@withContext Result.success(track)
        }
        runCatching {
            trackDao.upsert(track.copy(downloadState = DownloadState.DOWNLOADING).toEntity())
            updateProgress(track.id, 0.05f)

            val quality = settingsRepository.getSnapshot().audioQuality
            val resolved = providerRegistry.resolveStream(track.sourceType, track.externalId, quality)

            val trackDir = File(downloadsRoot, sha256Short(track.id)).apply { mkdirs() }
            val ext = extensionForMime(resolved.mimeType, resolved.formatLabel)
            val audioFile = File(trackDir, "audio.$ext")

            val reqBuilder = Request.Builder().url(resolved.url)
            resolved.headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }

            okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Download HTTP ${response.code}")
                }
                val body = response.body ?: throw IllegalStateException("Empty stream body")
                val totalBytes = body.contentLength()
                var copied = 0L

                body.byteStream().use { input ->
                    audioFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0) {
                                updateProgress(track.id, (copied.toFloat() / totalBytes).coerceIn(0.05f, 0.9f))
                            }
                        }
                    }
                }
            }

            // Snapshot cover art offline
            var localCoverUri: String? = track.artworkUri
            if (!track.artworkUri.isNullOrBlank() && track.artworkUri.startsWith("http")) {
                runCatching {
                    val coverFile = File(trackDir, "cover.jpg")
                    okHttpClient.newCall(Request.Builder().url(track.artworkUri).build()).execute().use { resp ->
                        if (resp.isSuccessful) {
                            resp.body?.byteStream()?.use { input ->
                                coverFile.outputStream().use { output -> input.copyTo(output) }
                            }
                            localCoverUri = Uri.fromFile(coverFile).toString()
                        }
                    }
                }
            }

            // Snapshot lyrics into Room cache so lyrics stay readable offline
            runCatching { lyricsRepository.getLyrics(track) }

            val localUri = Uri.fromFile(audioFile).toString()
            val updated = track.copy(
                localFileUri = localUri,
                artworkUri = localCoverUri,
                downloadState = DownloadState.COMPLETED,
                audioFormat = resolved.formatLabel,
                bitrateKbps = resolved.bitrateKbps.takeIf { it > 0 } ?: track.bitrateKbps
            )
            trackDao.upsert(updated.toEntity())
            clearProgress(track.id)
            updated
        }.onFailure {
            trackDao.updateDownloadState(track.id, DownloadState.FAILED.name, null)
            clearProgress(track.id)
        }
    }

    suspend fun removeDownload(track: Track) = withContext(Dispatchers.IO) {
        if (track.sourceType == SourceType.LOCAL) return@withContext
        val trackDir = File(downloadsRoot, sha256Short(track.id))
        if (trackDir.exists()) trackDir.deleteRecursively()
        trackDao.updateDownloadState(track.id, DownloadState.NONE.name, null)
    }

    /**
     * Copies a downloaded or local track into the public `Music/Sonara/` directory via MediaStore
     * Scoped Storage so it can be accessed outside the app without requiring All Files Access.
     */
    suspend fun exportToPublicMusic(track: Track): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceUriString = track.localFileUri
                ?: throw IllegalStateException("Unduh lagu terlebih dahulu sebelum mengekspor ke folder Music.")
            val sourceUri = Uri.parse(sourceUriString)

            val ext = when {
                track.audioFormat.equals("FLAC", true) -> "flac"
                track.audioFormat.equals("MP3", true) -> "mp3"
                track.audioFormat.equals("M4A", true) -> "m4a"
                track.audioFormat.equals("WAV", true) -> "wav"
                else -> "opus"
            }
            val mimeType = when (ext) {
                "flac" -> "audio/flac"
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "wav" -> "audio/wav"
                else -> "audio/ogg"
            }

            val safeName = "${track.artist} - ${track.title}"
                .replace(Regex("[^a-zA-Z0-9\\s\\-_]"), "")
                .trim()
                .ifBlank { "sonara_track" }
                .take(80)
            val fileName = "$safeName.$ext"

            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.TITLE, track.title)
                put(MediaStore.Audio.Media.ARTIST, track.artist)
                put(MediaStore.Audio.Media.ALBUM, track.album.ifBlank { "Sonara" })
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Sonara")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val destUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file tujuan di Music/Sonara")

            val inputStream = if (sourceUri.scheme == "file") {
                File(requireNotNull(sourceUri.path)).inputStream()
            } else {
                resolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("Tidak bisa membuka sumber audio")
            }

            inputStream.use { input ->
                resolver.openOutputStream(destUri)?.use { output ->
                    input.copyTo(output)
                } ?: throw IllegalStateException("Tidak bisa menulis ke folder Music")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(destUri, finalizeValues, null, null)
            }
            "Music/Sonara/$fileName"
        }
    }

    fun totalDownloadedBytes(): Long =
        downloadsRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun updateProgress(trackId: String, progress: Float) {
        _downloadProgress.value = _downloadProgress.value + (trackId to progress)
    }

    private fun clearProgress(trackId: String) {
        _downloadProgress.value = _downloadProgress.value - trackId
    }

    private fun extensionForMime(mimeType: String, formatLabel: String): String = when {
        formatLabel.equals("M4A", true) || mimeType.contains("mp4", true) -> "m4a"
        formatLabel.equals("MP3", true) || mimeType.contains("mpeg", true) -> "mp3"
        formatLabel.equals("WEBM", true) || mimeType.contains("webm", true) -> "webm"
        else -> "opus"
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
