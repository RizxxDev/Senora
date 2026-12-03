package com.sonara.music.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonara.music.domain.model.ListeningStats
import com.sonara.music.domain.model.Playlist
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.components.ContinuousSquircleShape
import com.sonara.music.ui.components.EmptyStateCard
import com.sonara.music.ui.components.SectionHeader
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.TrackRowItem
import com.sonara.music.ui.components.sonaraGlassSurface
import com.sonara.music.ui.theme.LocalSonaraIsDarkTheme
import java.util.Calendar

private enum class HomeQuickFilter(val label: String) {
    ALL("Semua"),
    LOCAL("Lokal"),
    STREAMING("Streaming"),
    FAVORITE("Favorit")
}

@Composable
fun HomeScreen(
    allTracks: List<Track>,
    recentlyPlayed: List<Track>,
    pinnedPlaylists: List<Playlist>,
    trendingTracks: List<Track>,
    stats: ListeningStats,
    streakDays: Int,
    activeTrackId: String?,
    dspEnabled: Boolean,
    nestedScrollConnection: NestedScrollConnection,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenTrackMenu: (Track) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenEq: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenImporter: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshTrending: () -> Unit
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..18 -> "Selamat sore"
            else -> "Selamat malam"
        }
    }

    var quickFilter by remember { mutableStateOf(HomeQuickFilter.ALL) }

    val quickPicks = remember(quickFilter, recentlyPlayed, allTracks) {
        val base = (recentlyPlayed + allTracks).distinctBy { it.id }
        when (quickFilter) {
            HomeQuickFilter.ALL -> base
            HomeQuickFilter.LOCAL -> base.filter { it.sourceType == SourceType.LOCAL }
            HomeQuickFilter.STREAMING -> base.filter { it.sourceType != SourceType.LOCAL }
            HomeQuickFilter.FAVORITE -> base.filter { it.isFavorite }
        }.take(16)
    }

    val isDark = LocalSonaraIsDarkTheme.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
        contentPadding = PaddingValues(top = 14.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Clean Top Bar + Optional Streak Pill
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Sonara",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (streakDays > 0) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x28F97316))
                                    .clickable(onClick = onOpenStats)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = Color(0xFFFB923C),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${streakDays}h",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFB923C)
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeaderIconCircle(
                        icon = Icons.Rounded.Equalizer,
                        contentDescription = "Equalizer",
                        showActiveDot = dspEnabled,
                        onClick = onOpenEq
                    )
                    HeaderIconCircle(
                        icon = Icons.Rounded.BarChart,
                        contentDescription = "Statistik",
                        onClick = onOpenStats
                    )
                    HeaderIconCircle(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Pengaturan",
                        onClick = onOpenSettings
                    )
                }
            }
        }

        // Quick Filter Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HomeQuickFilter.entries) { filter ->
                    FilterChip(
                        selected = quickFilter == filter,
                        onClick = { quickFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }
        }

        // Quick Picks — 4-Row Horizontal Pager
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Pilihan Untuk Kamu",
                    subtitle = "Koleksi cepat untuk langsung diputar",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                if (quickPicks.isEmpty()) {
                    EmptyStateCard(
                        title = "Belum ada lagu di filter ini",
                        subtitle = "Scan musik lokal atau cari lagu dari YouTube, SoundCloud, & Bandcamp.",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    val pages = remember(quickPicks) { quickPicks.chunked(4) }
                    val pagerState = rememberPagerState(pageCount = { pages.size })
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(start = 16.dp, end = 28.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { pageIndex ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            pages[pageIndex].forEach { track ->
                                TrackRowItem(
                                    track = track,
                                    isActive = track.id == activeTrackId,
                                    onClick = { onPlayTrack(track, quickPicks) },
                                    onMoreClick = { onOpenTrackMenu(track) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pinned Playlists Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Playlist Pilihan",
                    subtitle = "Campuran lokal & streaming",
                    actionLabel = "Impor",
                    onActionClick = onOpenImporter,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                if (pinnedPlaylists.isEmpty()) {
                    EmptyStateCard(
                        title = "Belum ada playlist",
                        subtitle = "Impor dari Spotify publik, YouTube, SoundCloud, M3U, atau CSV.",
                        actionLabel = "Impor Playlist",
                        onAction = onOpenImporter,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(pinnedPlaylists, key = { it.id }) { pl ->
                            PlaylistCard(playlist = pl, onClick = { onOpenPlaylist(pl) })
                        }
                    }
                }
            }
        }

        // Adaptive Listening Stats Summary Banner (Squircle + Glass)
        item {
            val hours = stats.totalListenedMs / 3_600_000.0
            val topArtist = stats.topArtists.firstOrNull()?.artist ?: "—"
            val bannerShape = remember { ContinuousSquircleShape(24.dp) }
            val bannerBrush = if (isDark) {
                Brush.linearGradient(listOf(Color(0xBB3B0764), Color(0xBB701A75), Color(0xBB1E1B4B)))
            } else {
                Brush.linearGradient(listOf(Color(0xFFF3E8FF), Color(0xFFFCE7F3), Color(0xFFE0E7FF)))
            }
            val titleTint = if (isDark) Color(0xFFF5D0FE) else Color(0xFF701A75)
            val subTint = if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF3F3F46)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .sonaraGlassSurface(shape = bannerShape)
                    .background(bannerBrush)
                    .clickable(onClick = onOpenStats)
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STATISTIK DENGAR LOKAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = titleTint,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Detail ›",
                            style = MaterialTheme.typography.labelSmall,
                            color = subTint
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniPill("%.1fj".format(hours), "Durasi", isDark, Modifier.weight(1f))
                        StatMiniPill("${stats.totalPlays}", "Putar", isDark, Modifier.weight(1f))
                        StatMiniPill(topArtist, "Top Artis", isDark, Modifier.weight(1.3f))
                    }
                }
            }
        }

        // Recently Played
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Baru Diputar",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(recentlyPlayed.take(6), key = { "recent_${it.id}" }) { track ->
                TrackRowItem(
                    track = track,
                    isActive = track.id == activeTrackId,
                    onClick = { onPlayTrack(track, recentlyPlayed) },
                    onMoreClick = { onOpenTrackMenu(track) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }

        // Trending via NewPipe
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Sedang Tren via NewPipe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("YouTube & SoundCloud", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onRefreshTrending) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Muat Ulang")
                }
            }
        }

        if (trendingTracks.isEmpty()) {
            item {
                Text(
                    text = "Ketuk muat ulang atau cari lagu di tab Cari untuk mulai streaming.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(trendingTracks, key = { "trend_${it.id}" }) { track ->
                TrackRowItem(
                    track = track,
                    isActive = track.id == activeTrackId,
                    onClick = { onPlayTrack(track, trendingTracks) },
                    onMoreClick = { onOpenTrackMenu(track) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun HeaderIconCircle(
    icon: ImageVector,
    contentDescription: String,
    showActiveDot: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(20.dp))
        if (showActiveDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun PlaylistCard(playlist: Playlist, onClick: () -> Unit) {
    val cardShape = remember { ContinuousSquircleShape(20.dp) }
    Column(
        modifier = Modifier
            .width(148.dp)
            .sonaraGlassSurface(shape = cardShape)
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        TrackArtwork(
            artworkUri = playlist.coverUri,
            title = playlist.name,
            size = 128.dp,
            cornerRadius = 13.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${playlist.trackCount} lagu",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatMiniPill(
    value: String,
    label: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (isDark) Color.Black.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.72f)
    val valueColor = if (isDark) Color.White else Color(0xFF18181B)
    val labelColor = if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF52525B)

    Column(
        modifier = modifier
            .clip(ContinuousSquircleShape(14.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor
        )
    }
}
