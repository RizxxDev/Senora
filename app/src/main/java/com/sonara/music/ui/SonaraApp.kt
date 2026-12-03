package com.sonara.music.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonara.music.PendingAlarmLaunch
import com.sonara.music.data.local.AppThemeMode
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.Track
import com.sonara.music.lyrics.FloatingLyricsService
import com.sonara.music.ui.alarm.AlarmScreen
import com.sonara.music.ui.components.AddToPlaylistBottomSheet
import com.sonara.music.ui.components.DockTab
import com.sonara.music.ui.components.FloatingGlassPillDock
import com.sonara.music.ui.components.TrackActionBottomSheet
import com.sonara.music.ui.components.rememberArtworkPalette
import com.sonara.music.ui.equalizer.EqualizerScreen
import com.sonara.music.ui.home.HomeScreen
import com.sonara.music.ui.importer.ImporterScreen
import com.sonara.music.ui.library.CollectionDetailScreen
import com.sonara.music.ui.library.LibraryScreen
import com.sonara.music.ui.lyrics.LyricsShareCardSheet
import com.sonara.music.ui.player.ExpandablePlayerSheet
import com.sonara.music.ui.player.PlayerDrawerTab
import com.sonara.music.ui.player.rememberSonaraPlayerSheetState
import com.sonara.music.ui.search.SearchScreen
import com.sonara.music.ui.settings.SettingsScreen
import com.sonara.music.ui.settings.StatsScreen
import com.sonara.music.ui.theme.SonaraTheme
import com.sonara.music.ui.you.YouScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data object Eq : OverlayRoute
    data object Importer : OverlayRoute
    data object Stats : OverlayRoute
    data object Settings : OverlayRoute
    data object Alarms : OverlayRoute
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
fun SonaraApp(
    pendingAlarmLaunch: PendingAlarmLaunch? = null,
    onAlarmLaunchConsumed: () -> Unit = {},
    viewModel: SonaraViewModel = hiltViewModel()
) {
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
    val streakInfo by viewModel.streakInfo.collectAsStateWithLifecycle()
    val recapSummary by viewModel.recapSummary.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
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
    var tracksForPlaylistPicker by remember { mutableStateOf<List<Track>>(emptyList()) }
    var playerDrawerTab by remember { mutableStateOf<PlayerDrawerTab?>(null) }
    var shareLyricsInitialLine by remember { mutableStateOf<Int?>(null) }

    val playerSheetState = rememberSonaraPlayerSheetState()

    // Handle Music Alarm playback trigger when MainActivity launches from AlarmReceiver
    LaunchedEffect(pendingAlarmLaunch?.nonce) {
        val alarm = pendingAlarmLaunch ?: return@LaunchedEffect
        viewModel.triggerAlarmPlayback(alarm.playlistId, alarm.shuffle)
        onAlarmLaunchConsumed()
    }

    // Sync Floating Lyrics overlay service lifecycle with permission check
    val toggleFloatingLyrics: (Boolean) -> Unit = { desired ->
        if (desired) {
            if (Settings.canDrawOverlays(context)) {
                viewModel.setFloatingLyricsEnabled(true)
                runCatching { context.startService(Intent(context, FloatingLyricsService::class.java)) }
            } else {
                viewModel.setFloatingLyricsEnabled(false)
                viewModel.emitToast("Izinkan \"Tampilkan di atas aplikasi lain\" untuk Lirik Mengambang")
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
        } else {
            viewModel.setFloatingLyricsEnabled(false)
            runCatching { context.stopService(Intent(context, FloatingLyricsService::class.java)) }
        }
    }

    LaunchedEffect(settings.floatingLyricsEnabled) {
        if (settings.floatingLyricsEnabled && Settings.canDrawOverlays(context)) {
            runCatching { context.startService(Intent(context, FloatingLyricsService::class.java)) }
        } else if (!settings.floatingLyricsEnabled) {
            runCatching { context.stopService(Intent(context, FloatingLyricsService::class.java)) }
        }
    }

    // Auto-collapsing Pill Dock on Scroll
    var rawDockCollapse by remember { mutableFloatStateOf(0f) }
    val dockCollapseFraction by animateFloatAsState(
        targetValue = if (settings.collapseDockOnScroll) rawDockCollapse else 0f,
        animationSpec = tween(180),
        label = "dockCollapse"
    )
    LaunchedEffect(activeTab, settings.collapseDockOnScroll) {
        rawDockCollapse = 0f
    }
    val dockNestedScrollConnection = remember(settings.collapseDockOnScroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!settings.collapseDockOnScroll) return Offset.Zero
                val dy = available.y
                if (dy < -8f) {
                    rawDockCollapse = (rawDockCollapse - dy / 140f).coerceIn(0f, 1f)
                } else if (dy > 8f) {
                    rawDockCollapse = (rawDockCollapse - dy / 140f).coerceIn(0f, 1f)
                }
                return Offset.Zero
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.toastEvents.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Extract active track palette to tint the entire app dynamically when ColorSource == COVER
    val activeTrack = playbackState.currentTrack
    val activePalette = rememberArtworkPalette(
        artworkUri = activeTrack?.artworkUri,
        fallbackKey = activeTrack?.title ?: "Sonara"
    )

    val systemDark = isSystemInDarkTheme()
    val effectiveIsLightBg = when (settings.themeMode) {
        AppThemeMode.LIGHT -> true
        AppThemeMode.SYSTEM -> !systemDark
        else -> false
    }
    val useDarkSystemBarIcons = effectiveIsLightBg && !playerSheetState.isExpanded
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = useDarkSystemBarIcons
        controller.isAppearanceLightNavigationBars = useDarkSystemBarIcons
    }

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
        enabled = shareLyricsInitialLine != null ||
            trackMenuTarget != null ||
            tracksForPlaylistPicker.isNotEmpty() ||
            playerDrawerTab != null ||
            playerSheetState.isExpanded ||
            overlayRoute != OverlayRoute.None
    ) {
        when {
            shareLyricsInitialLine != null -> shareLyricsInitialLine = null
            trackMenuTarget != null -> trackMenuTarget = null
            tracksForPlaylistPicker.isNotEmpty() -> tracksForPlaylistPicker = emptyList()
            playerDrawerTab != null -> playerDrawerTab = null
            playerSheetState.isExpanded -> scope.launch { playerSheetState.collapse() }
            overlayRoute != OverlayRoute.None -> overlayRoute = OverlayRoute.None
        }
    }

    SonaraTheme(
        themeMode = settings.themeMode,
        fontStyle = settings.fontStyle,
        surfaceStyle = settings.surfaceStyle,
        colorSource = settings.colorSource,
        customAccentArgb = settings.customAccentArgb,
        dynamicSeedColor = if (activeTrack != null) activePalette.primary else null
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Main 4-Tab Content Layer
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
                        streakDays = streakInfo.currentStreakDays,
                        activeTrackId = playbackState.currentTrack?.id,
                        dspEnabled = dspState.enabled,
                        nestedScrollConnection = dockNestedScrollConnection,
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
                        nestedScrollConnection = dockNestedScrollConnection,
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
                        gridSize = settings.libraryGridSize,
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
                        nestedScrollConnection = dockNestedScrollConnection,
                        onSelectCategory = viewModel::setLibraryCategory,
                        onSelectSourceFilter = viewModel::setLibrarySourceFilter,
                        onSelectSort = viewModel::setLibrarySort,
                        onToggleViewMode = viewModel::toggleLibraryViewMode,
                        onToggleGridSize = viewModel::toggleLibraryGridSize,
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
                        onSwipePlayNext = viewModel::playNext,
                        onOpenTrackMenu = { trackMenuTarget = TrackMenuTarget(it) },
                        onBatchPlayNext = viewModel::batchPlayNext,
                        onBatchFavorite = viewModel::batchFavorite,
                        onBatchDownload = viewModel::batchDownload,
                        onBatchAddToPlaylist = { tracks -> tracksForPlaylistPicker = tracks }
                    )

                    DockTab.YOU -> YouScreen(
                        recap = recapSummary,
                        stats = stats,
                        recentlyPlayed = recentlyPlayed,
                        activeTrackId = playbackState.currentTrack?.id,
                        dspEnabled = dspState.enabled,
                        alarmCount = alarms.count { it.enabled },
                        nestedScrollConnection = dockNestedScrollConnection,
                        onPlayTrack = viewModel::playTrack,
                        onOpenTrackMenu = { trackMenuTarget = TrackMenuTarget(it) },
                        onOpenEq = { overlayRoute = OverlayRoute.Eq },
                        onOpenAlarms = { overlayRoute = OverlayRoute.Alarms },
                        onOpenImporter = { overlayRoute = OverlayRoute.Importer },
                        onOpenStats = { overlayRoute = OverlayRoute.Stats },
                        onOpenSettings = {
                            viewModel.refreshStorageStats()
                            overlayRoute = OverlayRoute.Settings
                        }
                    )
                }
            }

            // Secondary Overlay Screens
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

                        OverlayRoute.Alarms -> AlarmScreen(
                            alarms = alarms,
                            playlists = playlists,
                            onBack = { overlayRoute = OverlayRoute.None },
                            onAddAlarm = viewModel::addOrUpdateAlarm,
                            onToggleAlarm = viewModel::toggleAlarm,
                            onDeleteAlarm = viewModel::deleteAlarm
                        )

                        OverlayRoute.Settings -> SettingsScreen(
                            settings = settings,
                            cacheBytes = cacheBytes,
                            downloadsBytes = downloadsBytes,
                            onBack = { overlayRoute = OverlayRoute.None },
                            onSelectTheme = viewModel::setThemeMode,
                            onSelectFont = viewModel::setFontStyle,
                            onSelectSurfaceStyle = viewModel::setSurfaceStyle,
                            onSelectColorSource = viewModel::setColorSource,
                            onSelectCustomAccent = viewModel::setCustomAccentArgb,
                            onToggleCollapseDockOnScroll = viewModel::setCollapseDockOnScroll,
                            onSelectPlayerBg = viewModel::setPlayerBackgroundStyle,
                            onSelectSliderStyle = viewModel::setSliderStyle,
                            onToggleLyricsBlur = viewModel::setLyricsBlurInactive,
                            onToggleLyricsIntervalDots = viewModel::setLyricsIntervalDots,
                            onSelectLyricsAlignment = viewModel::setLyricsAlignment,
                            onSelectLyricsTextScale = viewModel::setLyricsTextScale,
                            onToggleFloatingLyrics = toggleFloatingLyrics,
                            onOpenAlarms = { overlayRoute = OverlayRoute.Alarms },
                            onFeedback = viewModel::emitToast,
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
                                onSwipePlayNext = viewModel::playNext,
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
                                onSwipePlayNext = viewModel::playNext,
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
                                onSwipePlayNext = viewModel::playNext,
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
                                onSwipePlayNext = viewModel::playNext,
                                onOpenTrackMenu = { track, _ ->
                                    trackMenuTarget = TrackMenuTarget(track)
                                }
                            )
                        }
                    }
                }
            }

            // Floating Glass Pill Navigation Dock (hides on scroll & as player expands)
            val dockVisibility = ((1f - playerSheetState.progress * 2.5f) * (1f - dockCollapseFraction)).coerceIn(0f, 1f)
            if (overlayRoute == OverlayRoute.None && dockVisibility > 0.02f) {
                val combinedOffsetY = (playerSheetState.progress * 150f + dockCollapseFraction * 120f).roundToInt()
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                        .offset { IntOffset(0, combinedOffsetY) }
                        .alpha(dockVisibility)
                ) {
                    FloatingGlassPillDock(
                        selectedTab = activeTab,
                        onSelectTab = { activeTab = it }
                    )
                }
            }

            // Draggable Expandable Player Sheet
            val currentTrack = playbackState.currentTrack
            if (currentTrack != null) {
                ExpandablePlayerSheet(
                    sheetState = playerSheetState,
                    playbackState = playbackState,
                    lyricsState = lyricsState,
                    dspState = dspState,
                    settings = settings,
                    downloadProgress = downloadProgress[currentTrack.id],
                    dockCollapseFraction = dockCollapseFraction,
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
                    onToggleFloatingLyrics = { toggleFloatingLyrics(!settings.floatingLyricsEnabled) },
                    onOpenShareLyrics = { lineIdx -> shareLyricsInitialLine = lineIdx },
                    onOpenEq = {
                        scope.launch { playerSheetState.collapse() }
                        overlayRoute = OverlayRoute.Eq
                    },
                    onSelectSleepTimer = viewModel::setSleepTimer,
                    onSetSpeedPitch = { s, p -> viewModel.playbackController.setSpeedAndPitch(s, p) },
                    onJumpToQueueIndex = { viewModel.playbackController.jumpToQueueIndex(it) },
                    onRemoveFromQueue = viewModel::removeFromQueue,
                    onMoveQueueItem = viewModel::moveQueueItem,
                    onToggleQueueLock = viewModel::toggleQueueLock,
                    onRemovePlayedFromQueue = viewModel::removePlayedFromQueue,
                    onClearUpcomingQueue = viewModel::clearUpcomingQueue,
                    onSaveQueueAsPlaylist = viewModel::saveQueueAsPlaylist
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
                    onAddToPlaylist = { tracksForPlaylistPicker = listOf(targetMenu.track) },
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

            // Add-to-Playlist BottomSheet (supports single or multi-select batch tracks)
            if (tracksForPlaylistPicker.isNotEmpty()) {
                val leadTrack = tracksForPlaylistPicker.first()
                AddToPlaylistBottomSheet(
                    track = if (tracksForPlaylistPicker.size > 1) {
                        leadTrack.copy(title = "${tracksForPlaylistPicker.size} lagu dipilih")
                    } else leadTrack,
                    playlists = playlists,
                    onDismiss = { tracksForPlaylistPicker = emptyList() },
                    onSelectPlaylist = { pl ->
                        if (tracksForPlaylistPicker.size == 1) {
                            viewModel.addTrackToPlaylist(pl.id, tracksForPlaylistPicker.first())
                        } else {
                            viewModel.batchAddToPlaylist(pl.id, tracksForPlaylistPicker)
                        }
                    },
                    onCreatePlaylist = { name ->
                        viewModel.createPlaylistWithTracks(name, tracksForPlaylistPicker)
                    }
                )
            }

            // Lyrics Share Card Studio Sheet
            val shareIdx = shareLyricsInitialLine
            val doc = lyricsState.document
            if (shareIdx != null && currentTrack != null && doc != null && doc.lines.isNotEmpty()) {
                LyricsShareCardSheet(
                    track = currentTrack,
                    document = doc,
                    initialLineIndex = shareIdx,
                    palette = activePalette,
                    showRomajiDefault = settings.showRomanization,
                    showTranslationDefault = settings.showTranslation,
                    onDismiss = { shareLyricsInitialLine = null },
                    onFeedback = viewModel::emitToast
                )
            }
        }
    }
}
