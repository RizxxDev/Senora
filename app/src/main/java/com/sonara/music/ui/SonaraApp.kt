package com.sonara.music.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonara.music.data.local.AppThemeMode
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.components.AddToPlaylistBottomSheet
import com.sonara.music.ui.components.DockTab
import com.sonara.music.ui.components.FloatingGlassPillDock
import com.sonara.music.ui.components.TrackActionBottomSheet
import com.sonara.music.ui.equalizer.EqualizerScreen
import com.sonara.music.ui.home.HomeScreen
import com.sonara.music.ui.importer.ImporterScreen
import com.sonara.music.ui.library.CollectionDetailScreen
import com.sonara.music.ui.library.LibraryScreen
import com.sonara.music.ui.player.ExpandablePlayerSheet
import com.sonara.music.ui.player.PlayerDrawerTab
import com.sonara.music.ui.player.rememberSonaraPlayerSheetState
import com.sonara.music.ui.search.SearchScreen
import com.sonara.music.ui.settings.SettingsScreen
import com.sonara.music.ui.settings.StatsScreen
import com.sonara.music.ui.theme.SonaraTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data object Eq : OverlayRoute
    data object Importer : OverlayRoute
    data object Stats : OverlayRoute
    data object Settings : OverlayRoute
    data class PlaylistDetail(val playlist: Playlist) : OverlayRoute
    data class FolderDetail(val folderPath: String, val displayName: String) : OverlayRoute
    data class ArtistDetail(val artistName: String) : OverlayRoute
    data class AlbumDetail(val albumName: String, val artistName: String) : OverlayRoute
}

private data class TrackMenuTarget(
    val track: Track,
    val playlistContextId: String? = null
)

@Composable
fun SonaraApp(viewModel: SonaraViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val dspState by viewModel.dspState.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val trendingTracks by viewModel.trendingTracks.collectAsStateWithLifecycle()
    val stats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val importerState by viewModel.importerState.collectAsStateWithLifecycle()
    val eqPresets by viewModel.eqPresets.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val downloadsBytes by viewModel.downloadsSizeBytes.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()

    val libraryCategory by viewModel.libraryCategory.collectAsStateWithLifecycle()
    val librarySourceFilter by viewModel.librarySourceFilter.collectAsStateWithLifecycle()
    val librarySort by viewModel.librarySort.collectAsStateWithLifecycle()
    val libraryViewMode by viewModel.libraryViewMode.collectAsStateWithLifecycle()
    val filteredLibraryTracks by viewModel.filteredLibraryTracks.collectAsStateWithLifecycle()
    val folderGroups by viewModel.folderGroups.collectAsStateWithLifecycle()
    val artistGroups by viewModel.artistGroups.collectAsStateWithLifecycle()
    val albumGroups by viewModel.albumGroups.collectAsStateWithLifecycle()
    val isScanningLocal by viewModel.isScanningLocal.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(DockTab.HOME) }
    var overlayRoute by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    var trackMenuTarget by remember { mutableStateOf<TrackMenuTarget?>(null) }
    var trackForPlaylistPicker by remember { mutableStateOf<Track?>(null) }
    var playerDrawerTab by remember { mutableStateOf<PlayerDrawerTab?>(null) }

    val playerSheetState = rememberSonaraPlayerSheetState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.toastEvents.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Dynamic system bar icon contrast based on theme + player expansion
    val useDarkSystemBarIcons = settings.themeMode == AppThemeMode.LIGHT && !playerSheetState.isExpanded
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = useDarkSystemBarIcons
        controller.isAppearanceLightNavigationBars = useDarkSystemBarIcons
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

    BackHandler(
        enabled = trackMenuTarget != null ||
            trackForPlaylistPicker != null ||
            playerDrawerTab != null ||
            playerSheetState.isExpanded ||
            overlayRoute != OverlayRoute.None
    ) {
        when {
            trackMenuTarget != null -> trackMenuTarget = null
            trackForPlaylistPicker != null -> trackForPlaylistPicker = null
            playerDrawerTab != null -> playerDrawerTab = null
            playerSheetState.isExpanded -> scope.launch { playerSheetState.collapse() }
            overlayRoute != OverlayRoute.None -> overlayRoute = OverlayRoute.None
        }
    }

    SonaraTheme(themeMode = settings.themeMode, fontStyle = settings.fontStyle) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Main 3-Tab Content Layer
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
            ) {
                if (!hasAudioPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Izinkan akses audio agar lagu MP3/FLAC lokal terbaca.",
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
                    DockTab.HOME -> HomeScreen(
                        allTracks = allTracks,
                        recentlyPlayed = recentlyPlayed,
                        pinnedPlaylists = playlists.filter { it.isPinned }.ifEmpty { playlists.take(6) },
                        trendingTracks = trendingTracks,
                        stats = stats,
                        activeTrackId = playbackState.currentTrack?.id,
                        dspEnabled = dspState.enabled,
                        onPlayTrack = viewModel::playTrack,
                        onOpenTrackMenu = { trackMenuTarget = TrackMenuTarget(it) },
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

                    DockTab.SEARCH -> SearchScreen(
                        state = searchState,
                        localTracks = localTracks,
                        recentSearches = settings.recentSearches,
                        activeTrackId = playbackState.currentTrack?.id,
                        onQueryChange = viewModel::updateSearchQuery,
                        onSearchSubmit = viewModel::executeSearch,
                        onSelectSource = viewModel::selectSearchSource,
                        onPlayTrack = viewModel::playTrack,
                        onOpenTrackMenu = { trackMenuTarget = TrackMenuTarget(it) }
                    )

                    DockTab.LIBRARY -> LibraryScreen(
                        selectedCategory = libraryCategory,
                        selectedSourceFilter = librarySourceFilter,
                        selectedSort = librarySort,
                        viewMode = libraryViewMode,
                        tracks = filteredLibraryTracks,
                        playlists = playlists,
                        folderGroups = folderGroups,
                        artistGroups = artistGroups,
                        albumGroups = albumGroups,
                        activeTrackId = playbackState.currentTrack?.id,
                        isScanningLocal = isScanningLocal,
                        cacheMb = cacheBytes / (1024L * 1024L),
                        maxCacheMb = settings.autoCacheMaxMb,
                        minDurationSec = settings.localMinDurationSec,
                        onSelectCategory = viewModel::setLibraryCategory,
                        onSelectSourceFilter = viewModel::setLibrarySourceFilter,
                        onSelectSort = viewModel::setLibrarySort,
                        onToggleViewMode = viewModel::toggleLibraryViewMode,
                        onScanLocal = { viewModel.syncLocalLibrary(showFeedback = true) },
                        onCreatePlaylist = { viewModel.createPlaylist(it) },
                        onOpenPlaylist = { overlayRoute = OverlayRoute.PlaylistDetail(it) },
                        onOpenFolder = { overlayRoute = OverlayRoute.FolderDetail(it.folderPath, it.displayName) },
                        onOpenArtist = { overlayRoute = OverlayRoute.ArtistDetail(it.name) },
                        onOpenAlbum = { overlayRoute = OverlayRoute.AlbumDetail(it.name, it.artist) },
                        onTogglePinPlaylist = viewModel::togglePinPlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onOpenImporter = { overlayRoute = OverlayRoute.Importer },
                        onOpenSettings = {
                            viewModel.refreshStorageStats()
                            overlayRoute = OverlayRoute.Settings
                        },
                        onPlayTrack = viewModel::playTrack,
                        onOpenTrackMenu = { trackMenuTarget = TrackMenuTarget(it) }
                    )
                }
            }

            // Secondary Overlay Screens with Smooth Slide Transition
            AnimatedVisibility(
                visible = overlayRoute != OverlayRoute.None,
                enter = slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    when (val route = overlayRoute) {
                        OverlayRoute.None -> Unit

                        OverlayRoute.Eq -> EqualizerScreen(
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

                        OverlayRoute.Importer -> ImporterScreen(
                            state = importerState,
                            onBack = { overlayRoute = OverlayRoute.None },
                            onUrlChange = viewModel::updateImportUrl,
                            onScanUrl = viewModel::scanImportUrl,
                            onPickFile = viewModel::importFromLocalFile,
                            onSelectAlternative = viewModel::selectImportAlternative,
                            onToggleIncluded = viewModel::toggleImportItemIncluded,
                            onSavePlaylist = viewModel::saveImportedPlaylist
                        )

                        OverlayRoute.Stats -> StatsScreen(
                            stats = stats,
                            onBack = { overlayRoute = OverlayRoute.None },
                            onPlayTrack = { track ->
                                viewModel.playTrack(track)
                                overlayRoute = OverlayRoute.None
                                scope.launch { playerSheetState.expand() }
                            }
                        )

                        OverlayRoute.Settings -> SettingsScreen(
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

                        is OverlayRoute.PlaylistDetail -> {
                            val plTracks by viewModel.observePlaylistTracks(route.playlist.id)
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                            CollectionDetailScreen(
                                title = route.playlist.name,
                                subtitle = "Playlist",
                                coverUri = route.playlist.coverUri,
                                tracks = plTracks,
                                activeTrackId = playbackState.currentTrack?.id,
                                playlistId = route.playlist.id,
                                onBack = { overlayRoute = OverlayRoute.None },
                                onPlayTrack = viewModel::playTrack,
                                onPlayShuffled = viewModel::playShuffled,
                                onOpenTrackMenu = { track, plId ->
                                    trackMenuTarget = TrackMenuTarget(track, plId)
                                }
                            )
                        }

                        is OverlayRoute.FolderDetail -> {
                            val folderTracks = remember(folderGroups, route.folderPath) {
                                folderGroups.firstOrNull { it.folderPath == route.folderPath }?.tracks.orEmpty()
                            }
                            CollectionDetailScreen(
                                title = route.displayName,
                                subtitle = "Folder • ${route.folderPath}",
                                coverUri = folderTracks.firstOrNull()?.artworkUri,
                                tracks = folderTracks,
                                activeTrackId = playbackState.currentTrack?.id,
                                onBack = { overlayRoute = OverlayRoute.None },
                                onPlayTrack = viewModel::playTrack,
                                onPlayShuffled = viewModel::playShuffled,
                                onOpenTrackMenu = { track, _ ->
                                    trackMenuTarget = TrackMenuTarget(track)
                                }
                            )
                        }

                        is OverlayRoute.ArtistDetail -> {
                            val artistTracks = remember(allTracks, route.artistName) {
                                allTracks.filter { it.artist.equals(route.artistName, ignoreCase = true) }
                            }
                            CollectionDetailScreen(
                                title = route.artistName,
                                subtitle = "Artis",
                                coverUri = artistTracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                                tracks = artistTracks,
                                activeTrackId = playbackState.currentTrack?.id,
                                onBack = { overlayRoute = OverlayRoute.None },
                                onPlayTrack = viewModel::playTrack,
                                onPlayShuffled = viewModel::playShuffled,
                                onOpenTrackMenu = { track, _ ->
                                    trackMenuTarget = TrackMenuTarget(track)
                                }
                            )
                        }

                        is OverlayRoute.AlbumDetail -> {
                            val albumTracks = remember(allTracks, route.albumName) {
                                allTracks.filter { it.album.equals(route.albumName, ignoreCase = true) }
                            }
                            CollectionDetailScreen(
                                title = route.albumName,
                                subtitle = "Album • ${route.artistName}",
                                coverUri = albumTracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                                tracks = albumTracks,
                                activeTrackId = playbackState.currentTrack?.id,
                                onBack = { overlayRoute = OverlayRoute.None },
                                onPlayTrack = viewModel::playTrack,
                                onPlayShuffled = viewModel::playShuffled,
                                onOpenTrackMenu = { track, _ ->
                                    trackMenuTarget = TrackMenuTarget(track)
                                }
                            )
                        }
                    }
                }
            }

            // Floating Glass Pill Navigation Dock (hides smoothly as Player expands)
            val dockAlpha = (1f - playerSheetState.progress * 2.5f).coerceIn(0f, 1f)
            if (overlayRoute == OverlayRoute.None && dockAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                        .offset { IntOffset(0, (playerSheetState.progress * 140f).roundToInt()) }
                        .alpha(dockAlpha)
                ) {
                    FloatingGlassPillDock(
                        selectedTab = activeTab,
                        onSelectTab = { activeTab = it }
                    )
                }
            }

            // Draggable Expandable Player Sheet (MiniPlayer <-> Full NowPlaying + Drawer)
            val currentTrack = playbackState.currentTrack
            if (currentTrack != null) {
                ExpandablePlayerSheet(
                    sheetState = playerSheetState,
                    playbackState = playbackState,
                    lyricsState = lyricsState,
                    dspState = dspState,
                    downloadProgress = downloadProgress[currentTrack.id],
                    showRomaji = settings.showRomanization,
                    showTranslation = settings.showTranslation,
                    autoplayEnabled = settings.autoplayEnabled,
                    drawerTab = playerDrawerTab,
                    onDrawerTabChange = { playerDrawerTab = it },
                    onTogglePlay = { viewModel.playbackController.togglePlayPause() },
                    onSeekTo = { viewModel.playbackController.seekTo(it) },
                    onSkipPrev = { viewModel.playbackController.skipPrevious() },
                    onSkipNext = { viewModel.playbackController.skipNext() },
                    onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                    onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleDownload = viewModel::toggleDownload,
                    onOpenTrackMenu = { trackMenuTarget = TrackMenuTarget(it) },
                    onToggleAutoplay = { viewModel.setAutoplayEnabled(!settings.autoplayEnabled) },
                    onToggleRomaji = viewModel::toggleShowRomanization,
                    onToggleTranslation = viewModel::toggleShowTranslation,
                    onOpenEq = {
                        scope.launch { playerSheetState.collapse() }
                        overlayRoute = OverlayRoute.Eq
                    },
                    onSelectSleepTimer = viewModel::setSleepTimer,
                    onSetSpeedPitch = { s, p -> viewModel.playbackController.setSpeedAndPitch(s, p) },
                    onJumpToQueueIndex = { viewModel.playbackController.jumpToQueueIndex(it) },
                    onRemoveFromQueue = viewModel::removeFromQueue
                )
            }

            // Toast Snackbar Host
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (currentTrack != null) 164.dp else 88.dp)
            )

            // Metrolist-style Track Action ModalBottomSheet
            val targetMenu = trackMenuTarget
            if (targetMenu != null) {
                TrackActionBottomSheet(
                    track = targetMenu.track,
                    downloadProgress = downloadProgress[targetMenu.track.id],
                    playlistContextId = targetMenu.playlistContextId,
                    onDismiss = { trackMenuTarget = null },
                    onPlayNext = { viewModel.playNext(targetMenu.track) },
                    onAddToPlaylist = { trackForPlaylistPicker = targetMenu.track },
                    onToggleFavorite = { viewModel.toggleFavorite(targetMenu.track) },
                    onToggleDownload = { viewModel.toggleDownload(targetMenu.track) },
                    onExportToMusic = { viewModel.exportTrackToPublicMusic(targetMenu.track) },
                    onOpenArtist = { artist ->
                        scope.launch { playerSheetState.collapse() }
                        overlayRoute = OverlayRoute.ArtistDetail(artist)
                    },
                    onOpenAlbum = { album, artist ->
                        scope.launch { playerSheetState.collapse() }
                        overlayRoute = OverlayRoute.AlbumDetail(album, artist)
                    },
                    onOpenEq = {
                        scope.launch { playerSheetState.collapse() }
                        overlayRoute = OverlayRoute.Eq
                    },
                    onRemoveFromPlaylist = targetMenu.playlistContextId?.let { plId ->
                        { viewModel.removeTrackFromPlaylist(plId, targetMenu.track.id) }
                    }
                )
            }

            // Add-to-Playlist BottomSheet
            val pickerTrack = trackForPlaylistPicker
            if (pickerTrack != null) {
                AddToPlaylistBottomSheet(
                    track = pickerTrack,
                    playlists = playlists,
                    onDismiss = { trackForPlaylistPicker = null },
                    onSelectPlaylist = { pl ->
                        viewModel.addTrackToPlaylist(pl.id, pickerTrack)
                    },
                    onCreatePlaylist = { name ->
                        viewModel.createPlaylist(name, pickerTrack)
                    }
                )
            }
        }
    }
}
