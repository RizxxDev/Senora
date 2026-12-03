package com.sonara.music.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonara.music.data.local.LibraryGridSize
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.components.ContinuousSquircleShape
import com.sonara.music.ui.components.EmptyStateCard
import com.sonara.music.ui.components.MicroMetaChip
import com.sonara.music.ui.components.SectionHeader
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.TrackGridCard
import com.sonara.music.ui.components.TrackRowItem
import com.sonara.music.ui.components.sonaraGlassSurface

@Composable
fun LibraryScreen(
    selectedCategory: LibraryCategory,
    selectedSourceFilter: LibrarySourceFilter,
    selectedSort: LibrarySortOption,
    viewMode: LibraryViewMode,
    gridSize: LibraryGridSize,
    tracks: List<Track>,
    playlists: List<Playlist>,
    folderGroups: List<FolderGroup>,
    artistGroups: List<ArtistGroup>,
    albumGroups: List<AlbumGroup>,
    activeTrackId: String?,
    isScanningLocal: Boolean,
    cacheMb: Long,
    maxCacheMb: Int,
    minDurationSec: Int,
    nestedScrollConnection: NestedScrollConnection,
    onSelectCategory: (LibraryCategory) -> Unit,
    onSelectSourceFilter: (LibrarySourceFilter) -> Unit,
    onSelectSort: (LibrarySortOption) -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleGridSize: () -> Unit,
    onScanLocal: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenFolder: (FolderGroup) -> Unit,
    onOpenArtist: (ArtistGroup) -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
    onTogglePinPlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenImporter: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onSwipePlayNext: (Track) -> Unit,
    onOpenTrackMenu: (Track) -> Unit,
    onBatchPlayNext: (List<Track>) -> Unit,
    onBatchFavorite: (List<Track>) -> Unit,
    onBatchDownload: (List<Track>) -> Unit,
    onBatchAddToPlaylist: (List<Track>) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var sourceMenuOpen by remember { mutableStateOf(false) }
    var showInlineSearch by remember { mutableStateOf(false) }
    var libraryQuery by remember { mutableStateOf("") }
    var selectionMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    val filteredTracks = remember(tracks, libraryQuery) {
        val q = libraryQuery.trim()
        if (q.isBlank()) tracks
        else tracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }
    val filteredPlaylists = remember(playlists, libraryQuery) {
        val q = libraryQuery.trim()
        if (q.isBlank()) playlists else playlists.filter { it.name.contains(q, ignoreCase = true) }
    }
    val filteredFolders = remember(folderGroups, libraryQuery) {
        val q = libraryQuery.trim()
        if (q.isBlank()) folderGroups else folderGroups.filter {
            it.displayName.contains(q, ignoreCase = true) || it.folderPath.contains(q, ignoreCase = true)
        }
    }
    val filteredArtists = remember(artistGroups, libraryQuery) {
        val q = libraryQuery.trim()
        if (q.isBlank()) artistGroups else artistGroups.filter { it.name.contains(q, ignoreCase = true) }
    }
    val filteredAlbums = remember(albumGroups, libraryQuery) {
        val q = libraryQuery.trim()
        if (q.isBlank()) albumGroups else albumGroups.filter {
            it.name.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
    }

    val showTrackToolbar = selectedCategory in setOf(
        LibraryCategory.ALL,
        LibraryCategory.SONGS,
        LibraryCategory.FAVORITES,
        LibraryCategory.DOWNLOADED
    )
    val selectedTracks = remember(selectedIds.toList(), filteredTracks) {
        val idSet = selectedIds.toSet()
        filteredTracks.filter { it.id in idSet }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection),
            contentPadding = PaddingValues(top = 14.dp, bottom = 190.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pustaka", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        LibraryActionPill(
                            icon = Icons.Rounded.Search,
                            label = null,
                            active = showInlineSearch,
                            onClick = {
                                showInlineSearch = !showInlineSearch
                                if (!showInlineSearch) libraryQuery = ""
                            }
                        )
                        LibraryActionPill(
                            icon = if (isScanningLocal) null else Icons.Rounded.Sync,
                            label = if (isScanningLocal) "Scan..." else "Scan",
                            isLoading = isScanningLocal,
                            onClick = { if (!isScanningLocal) onScanLocal() }
                        )
                        LibraryActionPill(
                            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            label = "Impor",
                            onClick = onOpenImporter
                        )
                        LibraryActionPill(
                            icon = Icons.Rounded.Add,
                            label = "Baru",
                            onClick = { showCreateDialog = true }
                        )
                    }
                }
            }

            // Inline Library Search Bar
            if (showInlineSearch) {
                item {
                    OutlinedTextField(
                        value = libraryQuery,
                        onValueChange = { libraryQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        placeholder = { Text("Cari di Pustaka...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (libraryQuery.isNotEmpty()) {
                                IconButton(onClick = { libraryQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedBorderColor = Color.Transparent
                        )
                    )
                }
            }

            // Category Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LibraryCategory.entries) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = {
                                onSelectCategory(category)
                                selectionMode = false
                                selectedIds.clear()
                            },
                            label = { Text(category.label) }
                        )
                    }
                }
            }

            // Auto-Cache & Scanner Strip
            item {
                val stripShape = remember { ContinuousSquircleShape(16.dp) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .sonaraGlassSurface(shape = stripShape)
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Cache $cacheMb / $maxCacheMb MB",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Filter lokal ≥ $minDurationSec dtk • Ketuk untuk Pengaturan & Backup",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MicroMetaChip(text = "${filteredTracks.size} lagu")
                }
            }

            // Sub-Toolbar: Sort, Source Filter, Multi-Select, View Mode & Grid Size
            if (showTrackToolbar || selectedCategory == LibraryCategory.PLAYLISTS || selectedCategory == LibraryCategory.ALBUMS) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (showTrackToolbar) {
                                item {
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                .clickable { sortMenuOpen = true }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(selectedSort.label, style = MaterialTheme.typography.labelMedium)
                                        }
                                        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                            LibrarySortOption.entries.forEach { opt ->
                                                DropdownMenuItem(
                                                    text = { Text(opt.label) },
                                                    onClick = {
                                                        onSelectSort(opt)
                                                        sortMenuOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (selectedCategory == LibraryCategory.ALL || selectedCategory == LibraryCategory.SONGS) {
                                item {
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                .clickable { sourceMenuOpen = true }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Sumber: ${selectedSourceFilter.label}", style = MaterialTheme.typography.labelMedium)
                                        }
                                        DropdownMenu(expanded = sourceMenuOpen, onDismissRequest = { sourceMenuOpen = false }) {
                                            LibrarySourceFilter.entries.forEach { src ->
                                                DropdownMenuItem(
                                                    text = { Text(src.label) },
                                                    onClick = {
                                                        onSelectSourceFilter(src)
                                                        sourceMenuOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (showTrackToolbar && filteredTracks.isNotEmpty()) {
                                item {
                                    LibraryActionPill(
                                        icon = Icons.Rounded.CheckBox,
                                        label = if (selectionMode) "Batal" else "Pilih",
                                        active = selectionMode,
                                        onClick = {
                                            selectionMode = !selectionMode
                                            if (!selectionMode) selectedIds.clear()
                                        }
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (viewMode == LibraryViewMode.GRID) {
                                TextButton(
                                    onClick = onToggleGridSize,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("${gridSize.columns}×", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            IconButton(onClick = onToggleViewMode, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = if (viewMode == LibraryViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                                    contentDescription = "Ubah Tampilan"
                                )
                            }
                        }
                    }
                }
            }

            val cols = gridSize.columns

            when (selectedCategory) {
                LibraryCategory.PLAYLISTS -> {
                    if (filteredPlaylists.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Belum ada playlist",
                                subtitle = "Buat playlist campuran lokal & streaming atau impor dari Spotify/YouTube/M3U.",
                                actionLabel = "Buat Playlist",
                                onAction = { showCreateDialog = true },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else if (viewMode == LibraryViewMode.GRID) {
                        val rows = filteredPlaylists.chunked(cols)
                        items(rows) { groupRow ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                groupRow.forEach { pl ->
                                    PlaylistGridCard(
                                        playlist = pl,
                                        onClick = { onOpenPlaylist(pl) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(cols - groupRow.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    } else {
                        items(filteredPlaylists, key = { "pl_${it.id}" }) { pl ->
                            PlaylistListRow(
                                playlist = pl,
                                onClick = { onOpenPlaylist(pl) },
                                onTogglePin = { onTogglePinPlaylist(pl) },
                                onDelete = { onDeletePlaylist(pl.id) }
                            )
                        }
                    }
                }

                LibraryCategory.FOLDERS -> {
                    if (filteredFolders.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Belum ada folder lokal",
                                subtitle = "Scan penyimpanan audio lokal untuk mengelompokkan lagu FLAC/MP3 berdasarkan folder.",
                                actionLabel = "Scan Musik Lokal",
                                onAction = onScanLocal,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else {
                        items(filteredFolders, key = { "folder_${it.folderPath}" }) { group ->
                            FolderGroupRow(group = group, onClick = { onOpenFolder(group) })
                        }
                    }
                }

                LibraryCategory.ARTISTS -> {
                    if (filteredArtists.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Belum ada artis",
                                subtitle = "Scan musik lokal atau putar lagu untuk mulai menyusun daftar artis.",
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else {
                        items(filteredArtists, key = { "artist_${it.name}" }) { artist ->
                            ArtistGroupRow(artist = artist, onClick = { onOpenArtist(artist) })
                        }
                    }
                }

                LibraryCategory.ALBUMS -> {
                    if (filteredAlbums.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Belum ada album",
                                subtitle = "Lagu lokal dengan tag album akan dikelompokkan otomatis di sini.",
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else if (viewMode == LibraryViewMode.GRID) {
                        val rows = filteredAlbums.chunked(cols)
                        items(rows) { groupRow ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                groupRow.forEach { album ->
                                    AlbumGridCard(
                                        album = album,
                                        onClick = { onOpenAlbum(album) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(cols - groupRow.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    } else {
                        items(filteredAlbums, key = { "album_${it.name}_${it.artist}" }) { album ->
                            AlbumListRow(album = album, onClick = { onOpenAlbum(album) })
                        }
                    }
                }

                LibraryCategory.ALL,
                LibraryCategory.SONGS,
                LibraryCategory.FAVORITES,
                LibraryCategory.DOWNLOADED -> {
                    if (selectedCategory == LibraryCategory.ALL && filteredPlaylists.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Playlist (${filteredPlaylists.size})",
                                actionLabel = "Lihat Semua",
                                onActionClick = { onSelectCategory(LibraryCategory.PLAYLISTS) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filteredPlaylists.take(8), key = { "quick_pl_${it.id}" }) { pl ->
                                    Column(
                                        modifier = Modifier
                                            .width(122.dp)
                                            .sonaraGlassSurface(shape = ContinuousSquircleShape(16.dp))
                                            .clickable { onOpenPlaylist(pl) }
                                            .padding(8.dp)
                                    ) {
                                        TrackArtwork(artworkUri = pl.coverUri, title = pl.name, size = 106.dp, cornerRadius = 11.dp)
                                        Spacer(Modifier.height(6.dp))
                                        Text(pl.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${pl.trackCount} lagu", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "${selectedCategory.label} (${filteredTracks.size})",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    if (filteredTracks.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Belum ada lagu di kategori ini",
                                subtitle = "Ketuk Scan untuk memindai MP3/FLAC di HP, atau cari lagu di tab Cari.",
                                actionLabel = "Scan Musik Lokal",
                                onAction = onScanLocal,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else if (viewMode == LibraryViewMode.GRID) {
                        val rows = filteredTracks.chunked(cols)
                        items(rows) { groupRow ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                groupRow.forEach { track ->
                                    val selected = track.id in selectedIds
                                    TrackGridCard(
                                        track = track,
                                        isActive = track.id == activeTrackId,
                                        isSelectionMode = selectionMode,
                                        isSelected = selected,
                                        onClick = {
                                            if (selectionMode) {
                                                if (selected) selectedIds.remove(track.id) else selectedIds.add(track.id)
                                            } else {
                                                onPlayTrack(track, filteredTracks)
                                            }
                                        },
                                        onMoreClick = {
                                            if (!selectionMode) {
                                                selectionMode = true
                                                selectedIds.add(track.id)
                                            } else {
                                                onOpenTrackMenu(track)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(cols - groupRow.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    } else {
                        items(filteredTracks, key = { it.id }) { track ->
                            val selected = track.id in selectedIds
                            TrackRowItem(
                                track = track,
                                isActive = track.id == activeTrackId,
                                isSelectionMode = selectionMode,
                                isSelected = selected,
                                onSwipePlayNext = { onSwipePlayNext(track) },
                                onClick = {
                                    if (selectionMode) {
                                        if (selected) selectedIds.remove(track.id) else selectedIds.add(track.id)
                                    } else {
                                        onPlayTrack(track, filteredTracks)
                                    }
                                },
                                onMoreClick = { onOpenTrackMenu(track) },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Sticky Multi-Select Batch Action Bar
        AnimatedVisibility(
            visible = selectionMode && selectedTracks.isNotEmpty(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sonaraGlassSurface(shape = ContinuousSquircleShape(20.dp), borderAlpha = 0.25f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedTracks.size} dipilih",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = {
                        onBatchPlayNext(selectedTracks)
                        selectionMode = false
                        selectedIds.clear()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = "Putar Berikutnya")
                    }
                    IconButton(onClick = {
                        onBatchAddToPlaylist(selectedTracks)
                        selectionMode = false
                        selectedIds.clear()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Ke Playlist")
                    }
                    IconButton(onClick = {
                        onBatchFavorite(selectedTracks)
                        selectionMode = false
                        selectedIds.clear()
                    }) {
                        Icon(Icons.Rounded.Favorite, contentDescription = "Sukai")
                    }
                    IconButton(onClick = {
                        onBatchDownload(selectedTracks)
                        selectionMode = false
                        selectedIds.clear()
                    }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Unduh")
                    }
                    IconButton(onClick = {
                        selectionMode = false
                        selectedIds.clear()
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Buat Playlist Baru") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Nama Playlist") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPlaylistName.isNotBlank()) {
                        onCreatePlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreateDialog = false
                    }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun LibraryActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    label: String?,
    isLoading: Boolean = false,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = if (label == null) 9.dp else 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
        } else if (icon != null) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
        }
        if (!label.isNullOrBlank()) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = fg)
        }
    }
}

@Composable
private fun PlaylistListRow(
    playlist: Playlist,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .sonaraGlassSurface(shape = ContinuousSquircleShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(artworkUri = playlist.coverUri, title = playlist.name, size = 50.dp, cornerRadius = 11.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(playlist.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${playlist.trackCount} lagu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onTogglePin) {
            Icon(
                Icons.Rounded.PushPin,
                contentDescription = "Pin",
                tint = if (playlist.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlaylistGridCard(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .sonaraGlassSurface(shape = ContinuousSquircleShape(18.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        TrackArtwork(
            artworkUri = playlist.coverUri,
            title = playlist.name,
            size = 140.dp,
            cornerRadius = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(Modifier.height(8.dp))
        Text(playlist.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${playlist.trackCount} lagu", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FolderGroupRow(group: FolderGroup, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .sonaraGlassSurface(shape = ContinuousSquircleShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(ContinuousSquircleShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(group.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(group.folderPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            MicroMetaChip(text = group.dominantFormat)
            Text("${group.tracks.size} lagu", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ArtistGroupRow(artist: ArtistGroup, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .sonaraGlassSurface(shape = ContinuousSquircleShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(
            artworkUri = artist.artworkUri,
            title = artist.name,
            size = 50.dp,
            cornerRadius = 25.dp,
            modifier = Modifier.clip(CircleShape)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(artist.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${artist.tracks.size} lagu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AlbumListRow(album: AlbumGroup, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .sonaraGlassSurface(shape = ContinuousSquircleShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(artworkUri = album.artworkUri, title = album.name, size = 52.dp, cornerRadius = 11.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(album.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${album.artist} • ${album.tracks.size} lagu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AlbumGridCard(
    album: AlbumGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .sonaraGlassSurface(shape = ContinuousSquircleShape(18.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        TrackArtwork(
            artworkUri = album.artworkUri,
            title = album.name,
            size = 140.dp,
            cornerRadius = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(Modifier.height(8.dp))
        Text(album.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${album.artist} • ${album.tracks.size} lagu", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CollectionDetailScreen(
    title: String,
    subtitle: String,
    coverUri: String?,
    tracks: List<Track>,
    activeTrackId: String?,
    playlistId: String? = null,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayShuffled: (List<Track>) -> Unit,
    onSwipePlayNext: (Track) -> Unit,
    onOpenTrackMenu: (Track, String?) -> Unit
) {
    val totalMinutes = remember(tracks) {
        (tracks.sumOf { it.durationMs } / 60_000L).coerceAtLeast(0L)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 8.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(10.dp))

                TrackArtwork(
                    artworkUri = coverUri ?: tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                    title = title,
                    size = 152.dp,
                    cornerRadius = 22.dp
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${tracks.size} lagu • $totalMinutes menit",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (tracks.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onPlayTrack(tracks.first(), tracks) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Putar Semua", fontSize = 13.sp)
                        }
                        FilledTonalButton(
                            onClick = { onPlayShuffled(tracks) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Acak", fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        if (tracks.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Koleksi masih kosong",
                    subtitle = "Tambahkan lagu dari tab Cari atau Pustaka.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(tracks, key = { it.id }) { track ->
                TrackRowItem(
                    track = track,
                    isActive = track.id == activeTrackId,
                    onSwipePlayNext = { onSwipePlayNext(track) },
                    onClick = { onPlayTrack(track, tracks) },
                    onMoreClick = { onOpenTrackMenu(track, playlistId) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}
