package com.sonara.music.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.components.EmptyStateCard
import com.sonara.music.ui.components.MicroMetaChip
import com.sonara.music.ui.components.SectionHeader
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.TrackGridCard
import com.sonara.music.ui.components.TrackRowItem

@Composable
fun LibraryScreen(
    selectedCategory: LibraryCategory,
    selectedSourceFilter: LibrarySourceFilter,
    selectedSort: LibrarySortOption,
    viewMode: LibraryViewMode,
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
    onSelectCategory: (LibraryCategory) -> Unit,
    onSelectSourceFilter: (LibrarySourceFilter) -> Unit,
    onSelectSort: (LibrarySortOption) -> Unit,
    onToggleViewMode: () -> Unit,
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
    onOpenTrackMenu: (Track) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var sourceMenuOpen by remember { mutableStateOf(false) }

    val showTrackToolbar = selectedCategory in setOf(
        LibraryCategory.ALL,
        LibraryCategory.SONGS,
        LibraryCategory.FAVORITES,
        LibraryCategory.DOWNLOADED
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 180.dp),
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
                Text("Library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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

        // OuterTune + Metrolist 8 Category Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryCategory.entries) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.label) }
                    )
                }
            }
        }

        // Compact Auto-Cache & Scanner Status Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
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
                MicroMetaChip(text = "${tracks.size} item")
            }
        }

        // Sub-Toolbar: Sort, Source Filter & List/Grid Toggle
        if (showTrackToolbar || selectedCategory == LibraryCategory.PLAYLISTS || selectedCategory == LibraryCategory.ALBUMS) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (showTrackToolbar) {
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

                        if (selectedCategory == LibraryCategory.ALL || selectedCategory == LibraryCategory.SONGS) {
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

                    IconButton(onClick = onToggleViewMode, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = if (viewMode == LibraryViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                            contentDescription = "Ubah Tampilan"
                        )
                    }
                }
            }
        }

        // Dynamic Body per Category
        when (selectedCategory) {
            LibraryCategory.PLAYLISTS -> {
                if (playlists.isEmpty()) {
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
                    val rows = playlists.chunked(2)
                    items(rows) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { pl ->
                                PlaylistGridCard(
                                    playlist = pl,
                                    onClick = { onOpenPlaylist(pl) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    items(playlists, key = { "pl_${it.id}" }) { pl ->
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
                if (folderGroups.isEmpty()) {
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
                    items(folderGroups, key = { "folder_${it.folderPath}" }) { group ->
                        FolderGroupRow(group = group, onClick = { onOpenFolder(group) })
                    }
                }
            }

            LibraryCategory.ARTISTS -> {
                if (artistGroups.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum ada artis",
                            subtitle = "Scan musik lokal atau putar lagu untuk mulai menyusun daftar artis.",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    items(artistGroups, key = { "artist_${it.name}" }) { artist ->
                        ArtistGroupRow(artist = artist, onClick = { onOpenArtist(artist) })
                    }
                }
            }

            LibraryCategory.ALBUMS -> {
                if (albumGroups.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum ada album",
                            subtitle = "Lagu lokal dengan tag album akan dikelompokkan otomatis di sini.",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else if (viewMode == LibraryViewMode.GRID) {
                    val rows = albumGroups.chunked(2)
                    items(rows) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { album ->
                                AlbumGridCard(
                                    album = album,
                                    onClick = { onOpenAlbum(album) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    items(albumGroups, key = { "album_${it.name}_${it.artist}" }) { album ->
                        AlbumListRow(album = album, onClick = { onOpenAlbum(album) })
                    }
                }
            }

            LibraryCategory.ALL,
            LibraryCategory.SONGS,
            LibraryCategory.FAVORITES,
            LibraryCategory.DOWNLOADED -> {
                if (selectedCategory == LibraryCategory.ALL && playlists.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Playlist (${playlists.size})",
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
                            items(playlists.take(8), key = { "quick_pl_${it.id}" }) { pl ->
                                Column(
                                    modifier = Modifier
                                        .width(122.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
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
                        title = "${selectedCategory.label} (${tracks.size})",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                if (tracks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum ada lagu di kategori ini",
                            subtitle = "Ketuk Scan untuk memindai MP3/FLAC di HP, atau cari lagu di tab Search.",
                            actionLabel = "Scan Musik Lokal",
                            onAction = onScanLocal,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else if (viewMode == LibraryViewMode.GRID) {
                    val rows = tracks.chunked(2)
                    items(rows) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { track ->
                                TrackGridCard(
                                    track = track,
                                    isActive = track.id == activeTrackId,
                                    onClick = { onPlayTrack(track, tracks) },
                                    onMoreClick = { onOpenTrackMenu(track) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    items(tracks, key = { it.id }) { track ->
                        TrackRowItem(
                            track = track,
                            isActive = track.id == activeTrackId,
                            onClick = { onPlayTrack(track, tracks) },
                            onMoreClick = { onOpenTrackMenu(track) },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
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
    label: String,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
        } else if (icon != null) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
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
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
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
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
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
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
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
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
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
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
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

/**
 * Unified Metrolist/OuterTune hero detail screen serving Playlist, Folder, Artist, and Album views.
 */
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
                    subtitle = "Tambahkan lagu dari tab Search atau Library.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(tracks, key = { it.id }) { track ->
                TrackRowItem(
                    track = track,
                    isActive = track.id == activeTrackId,
                    onClick = { onPlayTrack(track, tracks) },
                    onMoreClick = { onOpenTrackMenu(track, playlistId) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}
