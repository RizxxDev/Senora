package com.sonara.music.data.local

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class FolderFilterMode {
    BLACKLIST,
    WHITELIST
}

data class LocalScanConfig(
    val minDurationMs: Long = 30_000L,
    val filterMode: FolderFilterMode = FolderFilterMode.BLACKLIST,
    val folders: Set<String> = DEFAULT_BLACKLIST_FOLDERS
) {
    companion object {
        val DEFAULT_BLACKLIST_FOLDERS = setOf(
            "WhatsApp Voice Notes",
            "WhatsApp Audio",
            "Recordings",
            "CallRecordings",
            "Notifications",
            "Alarms",
            "Ringtones"
        )
    }
}

@Singleton
class LocalMediaStoreScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun scan(config: LocalScanConfig = LocalScanConfig()): List<Track> =
        withContext(Dispatchers.IO) {
            val tracks = mutableListOf<Track>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.MIME_TYPE)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    add(MediaStore.Audio.Media.DATA)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    add(MediaStore.Audio.Media.BITRATE)
                }
            }.toTypedArray()

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
            val selectionArgs = arrayOf(config.minDurationMs.toString())
            val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

            runCatching {
                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val folderCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                    } else {
                        @Suppress("DEPRECATION")
                        cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    }
                    val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                    } else -1

                    while (cursor.moveToNext()) {
                        val mediaId = cursor.getLong(idCol)
                        val rawFolder = if (folderCol >= 0) cursor.getString(folderCol).orEmpty() else ""
                        val folderPath = normalizeFolderPath(rawFolder)

                        if (!passesFolderFilter(folderPath, config)) continue

                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            mediaId
                        )
                        val albumId = cursor.getLong(albumIdCol)
                        val artworkUri = ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        ).toString()

                        val mime = cursor.getString(mimeCol).orEmpty()
                        val displayName = cursor.getString(displayNameCol).orEmpty()
                        val bitrateBps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0
                        val artist = cursor.getString(artistCol)
                            ?.takeUnless { it.equals("<unknown>", ignoreCase = true) }
                            ?: "Unknown Artist"

                        tracks += Track(
                            id = Track.buildId(SourceType.LOCAL, mediaId.toString()),
                            sourceType = SourceType.LOCAL,
                            externalId = mediaId.toString(),
                            title = cursor.getString(titleCol).orEmpty().ifBlank {
                                displayName.substringBeforeLast('.')
                            },
                            artist = artist,
                            album = cursor.getString(albumCol).orEmpty(),
                            durationMs = cursor.getLong(durationCol),
                            artworkUri = artworkUri,
                            localFileUri = contentUri.toString(),
                            folderPath = folderPath,
                            downloadState = DownloadState.COMPLETED,
                            audioFormat = detectAudioFormat(mime, displayName),
                            bitrateKbps = (bitrateBps / 1000).coerceAtLeast(0)
                        )
                    }
                }
            }
            tracks
        }

    companion object {
        fun normalizeFolderPath(raw: String): String {
            if (raw.isBlank()) return "Music"
            val cleaned = if (raw.contains('.') && !raw.endsWith('/')) {
                File(raw).parent.orEmpty()
            } else {
                raw
            }
            return cleaned.trim('/').ifBlank { "Music" }
        }

        fun passesFolderFilter(folderPath: String, config: LocalScanConfig): Boolean {
            if (config.folders.isEmpty()) return true
            val lowerPath = folderPath.lowercase()
            val matched = config.folders.any { rule ->
                val cleanRule = rule.trim('/').lowercase()
                cleanRule.isNotBlank() && lowerPath.contains(cleanRule)
            }
            return when (config.filterMode) {
                FolderFilterMode.BLACKLIST -> !matched
                FolderFilterMode.WHITELIST -> matched
            }
        }

        fun detectAudioFormat(mimeType: String, fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").uppercase()
            return when {
                ext in setOf("FLAC", "WAV", "ALAC", "OPUS", "M4A", "MP3", "AAC", "OGG") -> ext
                mimeType.contains("flac", ignoreCase = true) -> "FLAC"
                mimeType.contains("wav", ignoreCase = true) || mimeType.contains("x-wav", ignoreCase = true) -> "WAV"
                mimeType.contains("opus", ignoreCase = true) -> "OPUS"
                mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) -> "M4A"
                mimeType.contains("ogg", ignoreCase = true) -> "OGG"
                mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
                else -> "AUDIO"
            }
        }
    }
}
