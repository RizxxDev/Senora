package com.sonara.music.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonara.music.domain.model.DownloadState
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.components.FloatingMiniPlayer
import com.sonara.music.ui.equalizer.EqualizerScreen
import com.sonara.music.ui.home.HomeScreen
import com.sonara.music.ui.importer.ImporterScreen
import com.sonara.music.ui.library.LibraryScreen
import com.sonara.music.ui.library.PlaylistDetailScreen
import com.sonara.music.ui.player.NowPlayingSheet
import com.sonara.music.ui.search.SearchScreen
import com.sonara.music.ui.settings.SettingsScreen
import com.sonara.music.ui.settings.StatsScreen
import com.sonara.music.ui.theme.SonaraTheme
import kotlinx.coroutines.flow.collectLatest

private enum class MainTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    LIBRARY("Library")
}

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data object Eq : OverlayRoute
    data object Importer : OverlayRoute
    data object Stats : OverlayRoute
    data object Settings : OverlayRoute
    data class PlaylistDetail(val playlist: Playlist) : OverlayRoute
}

@Composable
fun SonaraApp(viewModel: SonaraViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val dspState by viewModel.dspState.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val downloadedTracks by viewModel.downloadedTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val trendingTracks by viewModel.trendingTracks.collectAsStateWithLifecycle()
    val stats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val libraryFilter by viewModel.libraryFilter.collectAsStateWithLifecycle()
    val isScanningLocal by viewModel.isScanningLocal.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val importerState by viewModel.importerState.collectAsStateWithLifecycle()
    val eqPresets by viewModel.eqPresets.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val downloadsBytes by viewModel.downloadsSizeBytes.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var nowPlayingOpen by remember { mutableStateOf(false) }
    var overlayRoute by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    var trackForPlaylistPicker by remember { mutableStateOf<Track?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.toastEvents.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Request scoped audio & notification permissions once
    val requiredAudioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, requiredAudioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasAudioPermission = results[requiredAudioPermission] == true
        if (hasAudioPermission) {
            viewModel.syncLocalLibrary(showFeedback = true)
        }
    }

    LaunchedEffect(hasAudioPermission) {
        if (hasAudioPermission) {
            viewModel.syncLocalLibrary(showFeedback = false)
        }
    }

    BackHandler(enabled = overlayRoute != OverlayRoute.None || nowPlayingOpen) {
        when {
            overlayRoute != OverlayRoute.None -> overlayRoute = OverlayRoute.None
            nowPlayingOpen -> nowPlayingOpen = false
        }
    }

    val filteredLibraryTracks = remember(libraryFilter, allTracks, localTracks, downloadedTracks) {
        when (libraryFilter) {
            LibraryFilterChip.ALL -> allTracks
            LibraryFilterChip.LOCAL -> localTracks
            LibraryFilterChip.DOWNLOADED -> downloadedTracks
            LibraryFilterChip.STREAMING -> allTracks.filter { it.sourceType != SourceType.LOCAL }
        }
    }

    val quickPicks = remember(recentlyPlayed, localTracks, allTracks) {
        (recentlyPlayed + localTracks + allTracks).distinctBy { it.id }.take(8)
    }

    SonaraTheme(themeMode = settings.themeMode, fontStyle = settings.fontStyle) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        val activeTrack = playbackState.currentTrack
                        if (activeTrack != null) {
                            val progress = if (playbackState.durationMs > 0L) {
                                playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()
                            } else 0f
                            FloatingMiniPlayer(
                                track = activeTrack,
                                isPlaying = playbackState.isPlaying,
                                progress = progress,
                                onTogglePlay = { viewModel.playbackController.togglePlayPause() },
                                onToggleFavorite = { viewModel.toggleFavorite(activeTrack) },
                                onClick = { nowPlayingOpen = true }
                            )
                        }
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationBarItem(
                                selected = activeTab == MainTab.HOME,
                                onClick = { activeTab = MainTab.HOME },
                                icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                                label = { Text("Home") }
                            )
                            NavigationBarItem(
                                selected = activeTab == MainTab.SEARCH,
                                onClick = { activeTab = MainTab.SEARCH },
                                icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                                label = { Text("Search") }
                            )
                            NavigationBarItem(
                                selected = activeTab == MainTab.LIBRARY,
                                onClick = { activeTab = MainTab.LIBRARY },
                                icon = { Icon(Icons.Default.LibraryMusic, contentDescription = "Library") },
                                label = { Text("Library") }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (!hasAudioPermission) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Izinkan akses audio agar lagu MP3/FLAC lokal terbaca.",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                val perms = buildList {
                                    add(requiredAudioPermission)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                permissionLauncher.launch(perms)
                            }) {
                                Text("Izinkan")
                            }
                        }
                    }

                    when (activeTab) {
                        MainTab.HOME -> HomeScreen(
                            quickPicks = quickPicks,
                            recentlyPlayed = recentlyPlayed,
                            pinnedPlaylists = playlists.filter { it.isPinned }.ifEmpty { playlists.take(5) },
                            trendingTracks = trendingTracks,
                            stats = stats,
                            activeTrackId = playbackState.currentTrack?.id,
                            onPlayTrack = viewModel::playTrack,
                            onPlayNext = viewModel::playNext,
                            onAddToPlaylist = { trackForPlaylistPicker = it },
                            onToggleDownload = viewModel::toggleDownload,
                            onExportTrack = viewModel::exportTrackToPublicMusic,
                            onOpenPlaylist = { overlayRoute = OverlayRoute.PlaylistDetail(it) },
                            onOpenEq = { overlayRoute = OverlayRoute.Eq },
                            onOpenStats = { overlayRoute = OverlayRoute.Stats },
                            onOpenImporter = { overlayRoute = OverlayRoute.Importer },
                            onOpenSettings = {
                                viewModel.refreshStorageStats()
                                overlayRoute = OverlayRoute.Settings
                            },
                            onRefreshTrending = viewModel::loadTrending
                        )

                        MainTab.SEARCH -> SearchScreen(
                            state = searchState,
                            recentSearches = settings.recentSearches,
                            activeTrackId = playbackState.currentTrack?.id,
                            onQueryChange = viewModel::updateSearchQuery,
                            onSearchSubmit = viewModel::executeSearch,
                            onSelectSource = viewModel::selectSearchSource,
                            onPlayTrack = viewModel::playTrack,
                            onPlayNext = viewModel::playNext,
                            onAddToPlaylist = { trackForPlaylistPicker = it },
                            onToggleDownload = viewModel::toggleDownload,
                            onExportTrack = viewModel::exportTrackToPublicMusic
                        )

                        MainTab.LIBRARY -> LibraryScreen(
                            selectedFilter = libraryFilter,
                            tracks = filteredLibraryTracks,
                            playlists = playlists,
                            activeTrackId = playbackState.currentTrack?.id,
                            isScanningLocal = isScanningLocal,
                            cacheMb = cacheBytes / (1024L * 1024L),
                            maxCacheMb = settings.autoCacheMaxMb,
                            minDurationSec = settings.localMinDurationSec,
                            onSelectFilter = viewModel::setLibraryFilter,
                            onScanLocal = { viewModel.syncLocalLibrary(showFeedback = true) },
                            onCreatePlaylist = { viewModel.createPlaylist(it) },
                            onOpenPlaylist = { overlayRoute = OverlayRoute.PlaylistDetail(it) },
                            onTogglePinPlaylist = viewModel::togglePinPlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onOpenImporter = { overlayRoute = OverlayRoute.Importer },
                            onOpenSettings = {
                                viewModel.refreshStorageStats()
                                overlayRoute = OverlayRoute.Settings
                            },
                            onPlayTrack = viewModel::playTrack,
                            onPlayNext = viewModel::playNext,
                            onAddToPlaylist = { trackForPlaylistPicker = it },
                            onToggleDownload = viewModel::toggleDownload,
                            onExportTrack = viewModel::exportTrackToPublicMusic
                        )
                    }
                }
            }

            // Fullscreen Now Playing Sheet (Dynamic Mesh + Kinetic Lyrics)
            AnimatedVisibility(
                visible = nowPlayingOpen && playbackState.currentTrack != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    lyricsState = lyricsState,
                    dspState = dspState,
                    showRomaji = settings.showRomanization,
                    showTranslation = settings.showTranslation,
                    autoplayEnabled = settings.autoplayEnabled,
                    onDismiss = { nowPlayingOpen = false },
                    onTogglePlay = { viewModel.playbackController.togglePlayPause() },
                    onSeekTo = { viewModel.playbackController.seekTo(it) },
                    onSkipPrev = { viewModel.playbackController.skipPrevious() },
                    onSkipNext = { viewModel.playbackController.skipNext() },
                    onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                    onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleDownload = viewModel::toggleDownload,
                    onExportTrack = viewModel::exportTrackToPublicMusic,
                    onToggleAutoplay = { viewModel.setAutoplayEnabled(!settings.autoplayEnabled) },
                    onToggleRomaji = viewModel::toggleShowRomanization,
                    onToggleTranslation = viewModel::toggleShowTranslation,
                    onOpenEq = { overlayRoute = OverlayRoute.Eq },
                    onSelectSleepTimer = viewModel::setSleepTimer,
                    onSetSpeedPitch = { s, p -> viewModel.playbackController.setSpeedAndPitch(s, p) },
                    onJumpToQueueIndex = { viewModel.playbackController.jumpToQueueIndex(it) }
                )
            }

            // Secondary Overlay Screens (EQ, Importer, Stats, Settings, Playlist Detail)
            when (val route = overlayRoute) {
                OverlayRoute.None -> Unit

                OverlayRoute.Eq -> Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    EqualizerScreen(
                        dspState = dspState,
                        presets = eqPresets,
                        crossfadeSeconds = settings.crossfadeSeconds,
                        onBack = { overlayRoute = OverlayRoute.None },
                        onToggleEnabled = viewModel.dspController::setEnabled,
                        onSelectPreset = viewModel.dspController::applyPreset,
                        onUpdateBand = viewModel.dspController::updateBandGain,
                        onUpdateBassBoost = viewModel.dspController::updateBassBoost,
                        onUpdatePreamp = viewModel.dspController::updatePreamp,
                        onToggleLoudness = viewModel.dspController::setLoudnessEnabled,
                        onUpdateCrossfade = viewModel::setCrossfadeSeconds,
                        onBindPresetToDevice = {
                            viewModel.dspController.bindCurrentPresetToActiveDevice()
                            viewModel.emitToast("Preset ditautkan ke ${dspState.activeDevice.displayName}")
                        }
                    )
                }

                OverlayRoute.Importer -> Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    ImporterScreen(
                        state = importerState,
                        onBack = { overlayRoute = OverlayRoute.None },
                        onUrlChange = viewModel::updateImportUrl,
                        onScanUrl = viewModel::scanImportUrl,
                        onPickFile = viewModel::importFromLocalFile,
                        onSelectAlternative = viewModel::selectImportAlternative,
                        onToggleIncluded = viewModel::toggleImportItemIncluded,
                        onSavePlaylist = viewModel::saveImportedPlaylist
                    )
                }

                OverlayRoute.Stats -> Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    StatsScreen(
                        stats = stats,
                        onBack = { overlayRoute = OverlayRoute.None },
                        onPlayTrack = { track ->
                            viewModel.playTrack(track)
                            overlayRoute = OverlayRoute.None
                            nowPlayingOpen = true
                        }
                    )
                }

                OverlayRoute.Settings -> Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    SettingsScreen(
                        settings = settings,
                        cacheBytes = cacheBytes,
                        downloadsBytes = downloadsBytes,
                        onBack = { overlayRoute = OverlayRoute.None },
                        onSelectTheme = viewModel::setThemeMode,
                        onSelectFont = viewModel::setFontStyle,
                        onSelectQuality = viewModel::setAudioQuality,
                        onSelectCacheLimitMb = viewModel::setAutoCacheMaxMb,
                        onClearCache = viewModel::clearAudioCache,
                        onSelectMinDurationSec = viewModel::setLocalMinDurationSec,
                        onSelectFolderMode = viewModel::setFolderFilterMode,
                        onAddFolderRule = viewModel::addFolderRule,
                        onRemoveFolderRule = viewModel::removeFolderRule,
                        onToggleAutoplay = viewModel::setAutoplayEnabled,
                        onExportBackup = viewModel::exportBackup,
                        onRestoreBackup = viewModel::restoreBackup,
                        onRedownloadPending = viewModel::redownloadPendingTracks
                    )
                }

                is OverlayRoute.PlaylistDetail -> {
                    val plTracks by viewModel.observePlaylistTracks(route.playlist.id)
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        PlaylistDetailScreen(
                            playlist = route.playlist,
                            tracks = plTracks,
                            activeTrackId = playbackState.currentTrack?.id,
                            onBack = { overlayRoute = OverlayRoute.None },
                            onPlayTrack = viewModel::playTrack,
                            onPlayNext = viewModel::playNext,
                            onRemoveFromPlaylist = { trackId ->
                                viewModel.removeTrackFromPlaylist(route.playlist.id, trackId)
                            },
                            onToggleDownload = viewModel::toggleDownload,
                            onExportTrack = viewModel::exportTrackToPublicMusic
                        )
                    }
                }
            }

            // Add-to-Playlist Picker Dialog
            val targetTrack = trackForPlaylistPicker
            if (targetTrack != null) {
                AlertDialog(
                    onDismissRequest = { trackForPlaylistPicker = null },
                    title = { Text("Tambah ke Playlist") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (playlists.isEmpty()) {
                                Text("Belum ada playlist. Buat playlist \"Favoritku\" sekarang?")
                            } else {
                                playlists.forEach { pl ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                viewModel.addTrackToPlaylist(pl.id, targetTrack)
                                                trackForPlaylistPicker = null
                                            }
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(pl.name, fontWeight = FontWeight.Medium)
                                        Text("${pl.trackCount} lagu", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        if (playlists.isEmpty()) {
                            Button(onClick = {
                                viewModel.createPlaylist("Favoritku", targetTrack)
                                trackForPlaylistPicker = null
                            }) { Text("Buat & Simpan") }
                        } else {
                            TextButton(onClick = { trackForPlaylistPicker = null }) { Text("Tutup") }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { trackForPlaylistPicker = null }) { Text("Batal") }
                    }
                )
            }
        }
    }
}
