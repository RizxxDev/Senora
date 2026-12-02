package com.sonara.music.data.local.backup

import android.content.Context
import android.net.Uri
import com.sonara.music.BuildConfig
import com.sonara.music.data.local.SettingsRepository
import com.sonara.music.data.local.SonaraSettings
import com.sonara.music.data.local.db.AudioDeviceProfileEntity
import com.sonara.music.data.local.db.EqDao
import com.sonara.music.data.local.db.EqPresetEntity
import com.sonara.music.data.local.db.HistoryDao
import com.sonara.music.data.local.db.PlayHistoryEntity
import com.sonara.music.data.local.db.PlaylistDao
import com.sonara.music.data.local.db.PlaylistEntity
import com.sonara.music.data.local.db.PlaylistTrackCrossRef
import com.sonara.music.data.local.db.TrackDao
import com.sonara.music.data.local.db.TrackEntity
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.SourceType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupManifest(
    val schemaVersion: Int = 1,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val exportedAt: Long = System.currentTimeMillis()
)

@Serializable
data class BackupLibraryPayload(
    val tracks: List<TrackEntity>,
    val playlists: List<PlaylistEntity>,
    val playlistTracks: List<PlaylistTrackCrossRef>
)

@Serializable
data class BackupEqPayload(
    val presets: List<EqPresetEntity>,
    val deviceProfiles: List<AudioDeviceProfileEntity>
)

data class RestoreSummary(
    val tracksRestored: Int,
    val playlistsRestored: Int,
    val historyRestored: Int,
    val pendingRedownloadCount: Int
)

@Singleton
class BackupZipManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao,
    private val historyDao: HistoryDao,
    private val eqDao: EqDao,
    private val settingsRepository: SettingsRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Tidak dapat membuka file backup tujuan")
            out.use { exportToStream(it) }
        }
    }

    suspend fun exportToStream(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val manifest = BackupManifest()
        val library = BackupLibraryPayload(
            tracks = trackDao.getAllSnapshot(),
            playlists = playlistDao.getAllPlaylistsSnapshot(),
            playlistTracks = playlistDao.getAllCrossRefsSnapshot()
        )
        val history = historyDao.getAllSnapshot()
        val eqPayload = BackupEqPayload(
            presets = eqDao.getAllPresetsSnapshot(),
            deviceProfiles = eqDao.getAllDeviceProfilesSnapshot()
        )
        val preferences = settingsRepository.getSnapshot()

        ZipOutputStream(outputStream).use { zip ->
            zip.writeJsonEntry("manifest.json", json.encodeToString(manifest))
            zip.writeJsonEntry("library.json", json.encodeToString(library))
            zip.writeJsonEntry("history.json", json.encodeToString(history))
            zip.writeJsonEntry("eq_profiles.json", json.encodeToString(eqPayload))
            zip.writeJsonEntry("preferences.json", json.encodeToString(preferences))
        }
    }

    suspend fun restoreFromUri(uri: Uri): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Tidak dapat membuka file backup")
            input.use { restoreFromStream(it) }
        }
    }

    suspend fun restoreFromStream(inputStream: InputStream): RestoreSummary =
        withContext(Dispatchers.IO) {
            val entries = mutableMapOf<String, String>()
            ZipInputStream(inputStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val library = entries["library.json"]?.let {
                json.decodeFromString<BackupLibraryPayload>(it)
            }
            val history = entries["history.json"]?.let {
                json.decodeFromString<List<PlayHistoryEntity>>(it)
            } ?: emptyList()
            val eqPayload = entries["eq_profiles.json"]?.let {
                json.decodeFromString<BackupEqPayload>(it)
            }
            val preferences = entries["preferences.json"]?.let {
                json.decodeFromString<SonaraSettings>(it)
            }

            var pendingRedownload = 0
            if (library != null) {
                val sanitizedTracks = library.tracks.map { track ->
                    if (track.sourceType != SourceType.LOCAL.name &&
                        track.downloadState == DownloadState.COMPLETED.name
                    ) {
                        pendingRedownload++
                        track.copy(downloadState = DownloadState.QUEUED.name, localFileUri = null)
                    } else {
                        track
                    }
                }
                trackDao.upsertAll(sanitizedTracks)
                playlistDao.upsertPlaylists(library.playlists)
                playlistDao.insertCrossRefs(library.playlistTracks)
            }

            if (history.isNotEmpty()) {
                historyDao.insertAll(history)
            }

            if (eqPayload != null) {
                eqDao.upsertPresets(eqPayload.presets)
                eqDao.upsertDeviceProfiles(eqPayload.deviceProfiles)
            }

            if (preferences != null) {
                settingsRepository.restoreFromBackup(preferences)
            }

            RestoreSummary(
                tracksRestored = library?.tracks?.size ?: 0,
                playlistsRestored = library?.playlists?.size ?: 0,
                historyRestored = history.size,
                pendingRedownloadCount = pendingRedownload
            )
        }

    private fun ZipOutputStream.writeJsonEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }
}
