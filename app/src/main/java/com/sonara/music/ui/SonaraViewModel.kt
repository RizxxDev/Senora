package com.sonara.music.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonara.music.alarm.MusicAlarm
import com.sonara.music.alarm.MusicAlarmCalculator
import com.sonara.music.alarm.MusicAlarmScheduler
import com.sonara.music.data.importer.ImportPreviewResult
import com.sonara.music.data.importer.M3uCsvParser
import com.sonara.music.data.importer.PlaylistImportEngine
import com.sonara.music.data.local.AppFontStyle
import com.sonara.music.data.local.AppThemeMode
import com.sonara.music.data.local.ColorSource
import com.sonara.music.data.local.FolderFilterMode
import com.sonara.music.data.local.LibraryGridSize
import com.sonara.music.data.local.LyricsAlignment
import com.sonara.music.data.local.OfflineDownloadManager
import com.sonara.music.data.local.PlayerBackgroundStyle
import com.sonara.music.data.local.PlayerSliderStyle
import com.sonara.music.data.local.SettingsRepository
import com.sonara.music.data.local.SonaraSettings
import com.sonara.music.data.local.SurfaceStyle
import com.sonara.music.data.local.backup.BackupZipManager
import com.sonara.music.data.local.db.AudioDeviceProfileEntity
import com.sonara.music.data.local.db.EqDao
import com.sonara.music.data.local.db.EqPresetEntity
import com.sonara.music.data.lyrics.LyricsDocument
import com.sonara.music.data.lyrics.LyricsRepository
import com.sonara.music.data.provider.ProviderRegistry
import com.sonara.music.data.repository.LibraryRepository
import com.sonara.music.domain.model.AudioQuality
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.ListeningInsightsCalculator
import com.sonara.music.domain.model.ListeningStats
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.RecapSummary
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.StreakInfo
import com.sonara.music.domain.model.Track
import com.sonara.music.lyrics.FloatingLyricSnapshot
import com.sonara.music.lyrics.FloatingLyricsBus
import com.sonara.music.playback.AudioCacheManager
import com.sonara.music.playback.DspController
import com.sonara.music.playback.DspState
import com.sonara.music.playback.PlaybackController
import com.sonara.music.playback.PlaybackUiState
import com.sonara.music.playback.SleepTimerMode
import com.sonara.music.ui.library.AlbumGroup
import com.sonara.music.ui.library.ArtistGroup
import com.sonara.music.ui.library.FolderGroup
import com.sonara.music.ui.library.LibraryCategory
import com.sonara.music.ui.library.LibraryGrouper
import com.sonara.music.ui.library.LibrarySortOption
import com.sonara.music.ui.library.LibrarySourceFilter
import com.sonara.music.ui.library.LibraryViewMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class LibraryFilterChip(val label: String) {
    ALL("Semua"),
    LOCAL("Lokal"),
    DOWNLOADED("Downloaded"),
    STREAMING("Streaming")
}

data class SearchUiState(
    val query: String = "",
    val selectedSource: SourceType? = null, // null = All sources
    val isLoading: Boolean = false,
    val results: List<Track> = emptyList(),
    val error: String? = null
)

data class LyricsUiState(
    val isLoading: Boolean = false,
    val isTranslating: Boolean = false,
    val document: LyricsDocument? = null,
    val error: String? = null
)

data class ImporterUiState(
    val urlInput: String = "",
    val isProcessing: Boolean = false,
    val progressText: String = "",
    val preview: ImportPreviewResult? = null,
    val error: String? = null
)

@HiltViewModel
class SonaraViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryRepository: LibraryRepository,
    private val providerRegistry: ProviderRegistry,
    private val settingsRepository: SettingsRepository,
    private val lyricsRepository: LyricsRepository,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val playlistImportEngine: PlaylistImportEngine,
    private val backupZipManager: BackupZipManager,
    private val audioCacheManager: AudioCacheManager,
    private val eqDao: EqDao,
    private val alarmScheduler: MusicAlarmScheduler,
    val playbackController: PlaybackController,
    val dspController: DspController
) : ViewModel() {

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    val settings: StateFlow<SonaraSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SonaraSettings())

    val playbackState: StateFlow<PlaybackUiState> = playbackController.uiState
    val dspState: StateFlow<DspState> = dspController.state
    val downloadProgress: StateFlow<Map<String, Float>> = offlineDownloadManager.downloadProgress

    val allTracks: StateFlow<List<Track>> = libraryRepository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localTracks: StateFlow<List<Track>> = libraryRepository.localTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedTracks: StateFlow<List<Track>> = libraryRepository.downloadedStreamingTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteTracks: StateFlow<List<Track>> = libraryRepository.favoriteTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = libraryRepository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<Track>> = libraryRepository.recentlyPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val listeningStats: StateFlow<ListeningStats> = libraryRepository.listeningStats
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ListeningStats(0L, 0, 0, 0, emptyList(), emptyList())
        )

    val streakInfo: StateFlow<StreakInfo> = libraryRepository.playTimestamps
        .map { ListeningInsightsCalculator.calculateStreak(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            StreakInfo(0, 0, false)
        )

    val recapSummary: StateFlow<RecapSummary> = combine(listeningStats, streakInfo) { st, streak ->
        ListeningInsightsCalculator.buildRecap(st, streak)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ListeningInsightsCalculator.buildRecap(
            ListeningStats(0L, 0, 0, 0, emptyList(), emptyList()),
            StreakInfo(0, 0, false)
        )
    )

    val alarms: StateFlow<List<MusicAlarm>> = settings
        .map { MusicAlarmCalculator.decodeList(it.alarmsJson) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eqPresets: StateFlow<List<EqPresetEntity>> = eqDao.observePresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EqPresetEntity.BUILT_IN_PRESETS)

    val deviceProfiles: StateFlow<List<AudioDeviceProfileEntity>> = eqDao.observeDeviceProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _trendingTracks = MutableStateFlow<List<Track>>(emptyList())
    val trendingTracks: StateFlow<List<Track>> = _trendingTracks.asStateFlow()

    private val _isScanningLocal = MutableStateFlow(false)
    val isScanningLocal: StateFlow<Boolean> = _isScanningLocal.asStateFlow()

    private val _libraryCategory = MutableStateFlow(LibraryCategory.ALL)
    val libraryCategory: StateFlow<LibraryCategory> = _libraryCategory.asStateFlow()

    private val _librarySourceFilter = MutableStateFlow(LibrarySourceFilter.ALL)
    val librarySourceFilter: StateFlow<LibrarySourceFilter> = _librarySourceFilter.asStateFlow()

    private val _librarySort = MutableStateFlow(LibrarySortOption.RECENT)
    val librarySort: StateFlow<LibrarySortOption> = _librarySort.asStateFlow()

    private val _libraryViewMode = MutableStateFlow(LibraryViewMode.LIST)
    val libraryViewMode: StateFlow<LibraryViewMode> = _libraryViewMode.asStateFlow()

    val filteredLibraryTracks: StateFlow<List<Track>> = combine(
        allTracks,
        favoriteTracks,
        downloadedTracks,
        _libraryCategory,
        _librarySourceFilter,
        _librarySort
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val favs = values[1] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val downloads = values[2] as List<Track>
        val category = values[3] as LibraryCategory
        val source = values[4] as LibrarySourceFilter
        val sort = values[5] as LibrarySortOption

        val base = when (category) {
            LibraryCategory.FAVORITES -> favs
            LibraryCategory.DOWNLOADED -> downloads
            LibraryCategory.ALL, LibraryCategory.SONGS -> LibraryGrouper.filterBySource(all, source)
            else -> all
        }
        LibraryGrouper.sortTracks(base, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folderGroups: StateFlow<List<FolderGroup>> = localTracks
        .map { LibraryGrouper.groupByFolder(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artistGroups: StateFlow<List<ArtistGroup>> = allTracks
        .map { LibraryGrouper.groupByArtist(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albumGroups: StateFlow<List<AlbumGroup>> = allTracks
        .map { LibraryGrouper.groupByAlbum(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _libraryFilter = MutableStateFlow(LibraryFilterChip.ALL)
    val libraryFilter: StateFlow<LibraryFilterChip> = _libraryFilter.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _importerState = MutableStateFlow(ImporterUiState())
    val importerState: StateFlow<ImporterUiState> = _importerState.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _downloadsSizeBytes = MutableStateFlow(0L)
    val downloadsSizeBytes: StateFlow<Long> = _downloadsSizeBytes.asStateFlow()

    init {
        playbackController.connect()
        refreshStorageStats()
        loadTrending()
        observeCurrentTrackForLyrics()
        observePlaybackErrors()
        observeFloatingLyricsSync()
    }

    private fun observeFloatingLyricsSync() {
        viewModelScope.launch {
            combine(playbackState, _lyricsState, settings) { pb, lyr, st ->
                Triple(pb, lyr.document, st)
            }.collectLatest { (pb, doc, st) ->
                if (!st.floatingLyricsEnabled) return@collectLatest
                val track = pb.currentTrack
                if (track == null) {
                    FloatingLyricsBus.update(FloatingLyricSnapshot())
                    return@collectLatest
                }
                val idx = doc?.activeLineIndexAt(pb.positionMs) ?: -1
                val line = if (idx >= 0) doc?.lines?.getOrNull(idx) else null
                FloatingLyricsBus.update(
                    FloatingLyricSnapshot(
                        title = "${track.title} — ${track.artist}",
                        lineText = line?.text ?: track.title,
                        romanizedText = if (st.showRomanization) line?.romanized else null,
                        isPlaying = pb.isPlaying
                    )
                )
            }
        }
    }

    private fun observePlaybackErrors() {
        viewModelScope.launch {
            playbackState
                .map { it.errorMessage }
                .distinctUntilChanged()
                .collectLatest { err ->
                    if (!err.isNullOrBlank()) emitToast(err)
                }
        }
    }

    private fun observeCurrentTrackForLyrics() {
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { a, b -> a?.id == b?.id }
                .collectLatest { track ->
                    if (track == null) {
                        _lyricsState.value = LyricsUiState()
                    } else {
                        loadLyricsForTrack(track)
                    }
                }
        }
    }

    // ==================== LOCAL LIBRARY & HOME ====================
    fun syncLocalLibrary(showFeedback: Boolean = true) {
        if (_isScanningLocal.value) return
        viewModelScope.launch {
            _isScanningLocal.value = true
            val count = runCatching { libraryRepository.syncLocalLibrary() }.getOrDefault(0)
            _isScanningLocal.value = false
            refreshStorageStats()
            if (showFeedback) emitToast("Scan selesai: $count lagu lokal ditemukan")
        }
    }

    fun loadTrending() {
        viewModelScope.launch {
            val items = runCatching { providerRegistry.getTrendingTracks() }.getOrDefault(emptyList())
            _trendingTracks.value = items
        }
    }

    fun setLibraryFilter(filter: LibraryFilterChip) {
        _libraryFilter.value = filter
    }

    fun setLibraryCategory(category: LibraryCategory) {
        _libraryCategory.value = category
    }

    fun setLibrarySourceFilter(filter: LibrarySourceFilter) {
        _librarySourceFilter.value = filter
    }

    fun setLibrarySort(sort: LibrarySortOption) {
        _librarySort.value = sort
    }

    fun toggleLibraryViewMode() {
        _libraryViewMode.value = if (_libraryViewMode.value == LibraryViewMode.LIST) {
            LibraryViewMode.GRID
        } else {
            LibraryViewMode.LIST
        }
    }

    fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        libraryRepository.observePlaylistTracks(playlistId)

    // ==================== PLAYBACK & QUEUE ====================
    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        playbackController.playTrack(track, queue)
    }

    fun playShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        playbackController.playTrack(shuffled.first(), shuffled)
    }

    fun playNext(track: Track) {
        playbackController.addToQueueNext(track)
        emitToast("Ditambahkan ke antrean berikutnya")
    }

    fun removeFromQueue(index: Int) {
        playbackController.removeFromQueue(index)
    }

    fun toggleQueueLock() {
        playbackController.toggleQueueLock()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playbackController.moveQueueItem(fromIndex, toIndex)
    }

    fun removePlayedFromQueue() {
        playbackController.removePlayedFromQueue()
        emitToast("Lagu yang sudah diputar dihapus dari antrean")
    }

    fun clearUpcomingQueue() {
        playbackController.clearUpcomingQueue()
        emitToast("Antrean dikosongkan")
    }

    fun saveQueueAsPlaylist() {
        val queue = playbackState.value.queue
        if (queue.isEmpty()) return
        viewModelScope.launch {
            val name = "Antrean (${queue.size} lagu)"
            val created = libraryRepository.createPlaylist(name = name, tracks = queue)
            emitToast("Disimpan ke playlist \"${created.name}\"")
        }
    }

    fun batchPlayNext(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        tracks.asReversed().forEach { playbackController.addToQueueNext(it) }
        emitToast("${tracks.size} lagu akan diputar berikutnya")
    }

    fun batchFavorite(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            tracks.forEach { t ->
                if (!t.isFavorite) {
                    libraryRepository.toggleFavorite(t)
                    playbackController.refreshTrackInQueue(t.copy(isFavorite = true))
                }
            }
            emitToast("${tracks.size} lagu ditandai Favorit")
        }
    }

    fun batchDownload(tracks: List<Track>) {
        val streamable = tracks.filter { it.sourceType != SourceType.LOCAL && it.downloadState != DownloadState.COMPLETED }
        if (streamable.isEmpty()) {
            emitToast("Semua lagu pilihan sudah offline")
            return
        }
        viewModelScope.launch {
            emitToast("Mengunduh ${streamable.size} lagu...")
            var ok = 0
            streamable.forEach { t ->
                val res = offlineDownloadManager.downloadTrack(t)
                res.onSuccess { updated ->
                    playbackController.refreshTrackInQueue(updated)
                    ok++
                }
            }
            refreshStorageStats()
            emitToast("Selesai mengunduh $ok/${streamable.size} lagu")
        }
    }

    fun batchAddToPlaylist(playlistId: String, tracks: List<Track>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            tracks.forEach { libraryRepository.addTrackToPlaylist(playlistId, it) }
            emitToast("${tracks.size} lagu ditambahkan ke playlist")
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            val isNowFav = libraryRepository.toggleFavorite(track)
            playbackController.refreshTrackInQueue(track.copy(isFavorite = isNowFav))
            emitToast(if (isNowFav) "Disimpan ke Favorit" else "Dihapus dari Favorit")
        }
    }

    fun setSleepTimer(mode: SleepTimerMode) {
        playbackController.setSleepTimer(mode)
        emitToast("Sleep Timer: ${mode.label}")
    }

    // ==================== OFFLINE DOWNLOAD & EXPORT ====================
    fun toggleDownload(track: Track) {
        viewModelScope.launch {
            if (track.sourceType == SourceType.LOCAL) {
                emitToast("Lagu ini sudah tersimpan lokal di HP")
                return@launch
            }
            if (track.downloadState == DownloadState.COMPLETED) {
                offlineDownloadManager.removeDownload(track)
                playbackController.refreshTrackInQueue(
                    track.copy(downloadState = DownloadState.NONE, localFileUri = null)
                )
                refreshStorageStats()
                emitToast("Unduhan offline dihapus")
            } else {
                emitToast("Mengunduh ${track.title}...")
                val res = offlineDownloadManager.downloadTrack(track)
                res.onSuccess { updated ->
                    playbackController.refreshTrackInQueue(updated)
                    refreshStorageStats()
                    emitToast("Tersimpan offline (+ cover & lirik)")
                }.onFailure { err ->
                    emitToast("Gagal mengunduh: ${err.localizedMessage ?: "error"}")
                }
            }
        }
    }

    fun exportTrackToPublicMusic(track: Track) {
        viewModelScope.launch {
            val res = offlineDownloadManager.exportToPublicMusic(track)
            res.onSuccess { path ->
                emitToast("Diekspor ke $path")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Gagal mengekspor file")
            }
        }
    }

    fun redownloadPendingTracks() {
        viewModelScope.launch {
            val queued = allTracks.value.filter {
                it.sourceType != SourceType.LOCAL && it.downloadState == DownloadState.QUEUED
            }
            if (queued.isEmpty()) {
                emitToast("Tidak ada antrean unduh ulang")
                return@launch
            }
            emitToast("Mengunduh ulang ${queued.size} lagu...")
            var success = 0
            queued.forEach { track ->
                if (offlineDownloadManager.downloadTrack(track).isSuccess) success++
            }
            refreshStorageStats()
            emitToast("Selesai unduh ulang $success/${queued.size} lagu")
        }
    }

    // ==================== MULTI-SOURCE SEARCH ====================
    fun updateSearchQuery(query: String) {
        _searchState.update { it.copy(query = query) }
    }

    fun selectSearchSource(source: SourceType?) {
        _searchState.update { it.copy(selectedSource = source) }
        if (_searchState.value.query.isNotBlank()) {
            executeSearch()
        }
    }

    fun executeSearch(explicitQuery: String? = null) {
        val q = (explicitQuery ?: _searchState.value.query).trim()
        if (q.isBlank()) return
        viewModelScope.launch {
            _searchState.update { it.copy(query = q, isLoading = true, error = null) }
            settingsRepository.addRecentSearch(q)
            val sources = _searchState.value.selectedSource?.let { setOf(it) }
                ?: SourceType.entries.toSet()
            runCatching {
                providerRegistry.searchAcross(q, sources)
            }.onSuccess { list ->
                _searchState.update { it.copy(isLoading = false, results = list) }
            }.onFailure { err ->
                _searchState.update {
                    it.copy(isLoading = false, error = err.localizedMessage ?: "Gagal mencari")
                }
            }
        }
    }

    // ==================== LYRICS, ROMANIZATION & ML KIT ====================
    fun loadLyricsForTrack(track: Track) {
        viewModelScope.launch {
            _lyricsState.value = LyricsUiState(isLoading = true)
            val doc = runCatching { lyricsRepository.getLyrics(track) }.getOrNull()
            _lyricsState.value = LyricsUiState(
                isLoading = false,
                document = doc,
                error = if (doc == null) "Lirik tidak ditemukan di lokal maupun LRCLIB." else null
            )
            if (doc != null && settings.value.showTranslation && doc.translatedLang != settings.value.translationTargetLang) {
                translateCurrentLyrics()
            }
        }
    }

    fun translateCurrentLyrics() {
        val track = playbackState.value.currentTrack ?: return
        viewModelScope.launch {
            _lyricsState.update { it.copy(isTranslating = true) }
            val targetLang = settings.value.translationTargetLang
            val res = lyricsRepository.ensureTranslation(track, targetLang)
            res.onSuccess { translatedDoc ->
                _lyricsState.update { it.copy(isTranslating = false, document = translatedDoc) }
            }.onFailure { err ->
                _lyricsState.update { it.copy(isTranslating = false) }
                emitToast("ML Kit: ${err.localizedMessage ?: "Gagal mengunduh model terjemahan"}")
            }
        }
    }

    fun toggleShowRomanization() {
        viewModelScope.launch {
            settingsRepository.setShowRomanization(!settings.value.showRomanization)
        }
    }

    fun toggleShowTranslation() {
        viewModelScope.launch {
            val next = !settings.value.showTranslation
            settingsRepository.setShowTranslation(next)
            if (next) translateCurrentLyrics()
        }
    }

    // ==================== PLAYLIST CRUD & IMPORTER ====================
    fun createPlaylist(name: String, initialTrack: Track? = null) {
        viewModelScope.launch {
            val created = libraryRepository.createPlaylist(
                name = name,
                tracks = listOfNotNull(initialTrack)
            )
            emitToast("Playlist \"${created.name}\" dibuat")
        }
    }

    fun createPlaylistWithTracks(name: String, tracks: List<Track>) {
        viewModelScope.launch {
            val created = libraryRepository.createPlaylist(name = name, tracks = tracks)
            emitToast("Playlist \"${created.name}\" (${created.trackCount} lagu) dibuat")
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            libraryRepository.addTrackToPlaylist(playlistId, track)
            emitToast("Ditambahkan ke playlist")
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            libraryRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun togglePinPlaylist(playlist: Playlist) {
        viewModelScope.launch { libraryRepository.togglePinPlaylist(playlist) }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
            emitToast("Playlist dihapus")
        }
    }

    fun updateImportUrl(url: String) {
        _importerState.update { it.copy(urlInput = url, error = null) }
    }

    fun scanImportUrl() {
        val url = _importerState.value.urlInput.trim()
        if (url.isBlank()) return
        viewModelScope.launch {
            _importerState.update {
                it.copy(isProcessing = true, progressText = "Mengambil daftar lagu...", error = null, preview = null)
            }
            runCatching {
                val imported = playlistImportEngine.parseUrl(url)
                playlistImportEngine.matchPlaylist(imported) { done, total ->
                    _importerState.update {
                        it.copy(progressText = "Mencocokkan lagu $done / $total (Lokal → Streaming)...")
                    }
                }
            }.onSuccess { preview ->
                _importerState.update {
                    it.copy(isProcessing = false, progressText = "", preview = preview)
                }
            }.onFailure { err ->
                _importerState.update {
                    it.copy(isProcessing = false, progressText = "", error = err.localizedMessage ?: "Gagal impor")
                }
            }
        }
    }

    fun importFromLocalFile(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _importerState.update {
                it.copy(isProcessing = true, progressText = "Membaca file $displayName...", error = null, preview = null)
            }
            runCatching {
                val content = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("Tidak bisa membaca file")
                }
                val baseName = displayName.substringBeforeLast('.').ifBlank { "Imported Playlist" }
                val imported = if (displayName.endsWith(".csv", ignoreCase = true)) {
                    M3uCsvParser.parseCsv(content, baseName)
                } else {
                    M3uCsvParser.parseM3u(content, baseName)
                }
                playlistImportEngine.matchPlaylist(imported) { done, total ->
                    _importerState.update {
                        it.copy(progressText = "Mencocokkan lagu $done / $total...")
                    }
                }
            }.onSuccess { preview ->
                _importerState.update {
                    it.copy(isProcessing = false, progressText = "", preview = preview)
                }
            }.onFailure { err ->
                _importerState.update {
                    it.copy(isProcessing = false, progressText = "", error = err.localizedMessage ?: "Gagal membaca file")
                }
            }
        }
    }

    fun selectImportAlternative(index: Int, track: Track) {
        _importerState.update { state ->
            val preview = state.preview ?: return@update state
            val updated = preview.matches.mapIndexed { i, item ->
                if (i == index) item.copy(selectedTrack = track, included = true) else item
            }
            state.copy(preview = preview.copy(matches = updated))
        }
    }

    fun toggleImportItemIncluded(index: Int) {
        _importerState.update { state ->
            val preview = state.preview ?: return@update state
            val updated = preview.matches.mapIndexed { i, item ->
                if (i == index) item.copy(included = !item.included) else item
            }
            state.copy(preview = preview.copy(matches = updated))
        }
    }

    fun saveImportedPlaylist(customName: String? = null) {
        val preview = _importerState.value.preview ?: return
        val selectedTracks = preview.matches
            .filter { it.included && it.selectedTrack != null }
            .mapNotNull { it.selectedTrack }
        if (selectedTracks.isEmpty()) {
            emitToast("Pilih minimal 1 lagu untuk disimpan")
            return
        }
        viewModelScope.launch {
            val saved = libraryRepository.createPlaylist(
                name = customName?.takeIf { it.isNotBlank() } ?: preview.playlistName,
                description = preview.description,
                originUrl = preview.originUrl,
                tracks = selectedTracks
            )
            _importerState.value = ImporterUiState()
            emitToast("Playlist \"${saved.name}\" (${saved.trackCount} lagu) disimpan!")
        }
    }

    // ==================== SETTINGS & BACKUP .ZIP ====================
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setFontStyle(style: AppFontStyle) {
        viewModelScope.launch { settingsRepository.setFontStyle(style) }
    }

    fun setSurfaceStyle(style: SurfaceStyle) {
        viewModelScope.launch { settingsRepository.setSurfaceStyle(style) }
    }

    fun setColorSource(source: ColorSource) {
        viewModelScope.launch { settingsRepository.setColorSource(source) }
    }

    fun setCustomAccentArgb(argb: Long) {
        viewModelScope.launch { settingsRepository.setCustomAccentArgb(argb) }
    }

    fun setPlayerBackgroundStyle(style: PlayerBackgroundStyle) {
        viewModelScope.launch { settingsRepository.setPlayerBackgroundStyle(style) }
    }

    fun setSliderStyle(style: PlayerSliderStyle) {
        viewModelScope.launch { settingsRepository.setSliderStyle(style) }
    }

    fun setLyricsBlurInactive(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLyricsBlurInactive(enabled) }
    }

    fun setLyricsIntervalDots(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLyricsIntervalDots(enabled) }
    }

    fun setLyricsAlignment(alignment: LyricsAlignment) {
        viewModelScope.launch { settingsRepository.setLyricsAlignment(alignment) }
    }

    fun setLyricsTextScale(scale: Float) {
        viewModelScope.launch { settingsRepository.setLyricsTextScale(scale) }
    }

    fun setCollapseDockOnScroll(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCollapseDockOnScroll(enabled) }
    }

    fun toggleLibraryGridSize() {
        val next = if (settings.value.libraryGridSize == LibraryGridSize.LARGE) {
            LibraryGridSize.SMALL
        } else {
            LibraryGridSize.LARGE
        }
        viewModelScope.launch { settingsRepository.setLibraryGridSize(next) }
    }

    fun setFloatingLyricsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setFloatingLyricsEnabled(enabled) }
    }

    // ==================== MUSIC ALARMS ====================
    fun addOrUpdateAlarm(alarm: MusicAlarm) {
        viewModelScope.launch {
            val current = alarms.value.filterNot { it.id == alarm.id } + alarm
            settingsRepository.setAlarmsJson(MusicAlarmCalculator.encodeList(current))
            alarmScheduler.schedule(alarm)
            emitToast("Alarm ${"%02d:%02d".format(alarm.hour, alarm.minute)} disimpan")
        }
    }

    fun toggleAlarm(alarmId: String) {
        viewModelScope.launch {
            val updated = alarms.value.map {
                if (it.id == alarmId) it.copy(enabled = !it.enabled) else it
            }
            settingsRepository.setAlarmsJson(MusicAlarmCalculator.encodeList(updated))
            updated.firstOrNull { it.id == alarmId }?.let { alarmScheduler.schedule(it) }
        }
    }

    fun deleteAlarm(alarmId: String) {
        viewModelScope.launch {
            alarmScheduler.cancel(alarmId)
            val updated = alarms.value.filterNot { it.id == alarmId }
            settingsRepository.setAlarmsJson(MusicAlarmCalculator.encodeList(updated))
            emitToast("Alarm dihapus")
        }
    }

    fun triggerAlarmPlayback(playlistId: String, shuffle: Boolean) {
        viewModelScope.launch {
            val tracks = libraryRepository.getPlaylistTracksSnapshot(playlistId)
            if (tracks.isNotEmpty()) {
                val ordered = if (shuffle) tracks.shuffled() else tracks
                playbackController.playTrack(ordered.first(), ordered)
            } else {
                emitToast("Playlist alarm kosong")
            }
        }
    }

    fun setAudioQuality(quality: AudioQuality) {
        viewModelScope.launch { settingsRepository.setAudioQuality(quality) }
    }

    fun setAutoCacheMaxMb(mb: Int) {
        viewModelScope.launch { settingsRepository.setAutoCacheMaxMb(mb) }
    }

    fun setLocalMinDurationSec(sec: Int) {
        viewModelScope.launch {
            settingsRepository.setLocalMinDurationSec(sec)
            syncLocalLibrary(showFeedback = false)
        }
    }

    fun setFolderFilterMode(mode: FolderFilterMode) {
        viewModelScope.launch {
            settingsRepository.setFolderFilterMode(mode)
            syncLocalLibrary(showFeedback = false)
        }
    }

    fun addFolderRule(folder: String) {
        val clean = folder.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            settingsRepository.updateFolderRules(settings.value.folderRules + clean)
            syncLocalLibrary(showFeedback = false)
        }
    }

    fun removeFolderRule(folder: String) {
        viewModelScope.launch {
            settingsRepository.updateFolderRules(settings.value.folderRules - folder)
            syncLocalLibrary(showFeedback = false)
        }
    }

    fun setCrossfadeSeconds(sec: Int) {
        viewModelScope.launch { settingsRepository.setCrossfadeSeconds(sec) }
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoplayEnabled(enabled) }
    }

    fun clearAudioCache() {
        viewModelScope.launch {
            audioCacheManager.clearCache()
            refreshStorageStats()
            emitToast("Auto-cache streaming dibersihkan")
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val res = backupZipManager.exportToUri(uri)
            res.onSuccess {
                emitToast("Backup .zip berhasil diekspor!")
            }.onFailure { err ->
                emitToast("Gagal export backup: ${err.localizedMessage ?: "error"}")
            }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            val res = backupZipManager.restoreFromUri(uri)
            res.onSuccess { summary ->
                dspController.refreshActiveDeviceAndApplyProfile()
                val msg = buildString {
                    append("Restore berhasil: ${summary.playlistsRestored} playlist, ${summary.tracksRestored} lagu")
                    if (summary.pendingRedownloadCount > 0) {
                        append(" (${summary.pendingRedownloadCount} siap diunduh ulang)")
                    }
                }
                emitToast(msg)
            }.onFailure { err ->
                emitToast("Gagal restore backup: ${err.localizedMessage ?: "error"}")
            }
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheSizeBytes.value = audioCacheManager.currentCacheBytes()
            _downloadsSizeBytes.value = offlineDownloadManager.totalDownloadedBytes()
        }
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }
}
