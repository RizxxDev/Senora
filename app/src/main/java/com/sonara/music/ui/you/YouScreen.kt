package com.sonara.music.ui.you

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sonara.music.domain.model.ListeningStats
import com.sonara.music.domain.model.RecapSummary
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.components.ContinuousSquircleShape
import com.sonara.music.ui.components.DynamicMeshBackground
import com.sonara.music.ui.components.EmptyStateCard
import com.sonara.music.ui.components.MeshPalette
import com.sonara.music.ui.components.SectionHeader
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.TrackRowItem
import com.sonara.music.ui.components.rememberArtworkPalette
import com.sonara.music.ui.components.sonaraGlassSurface
import com.sonara.music.ui.theme.LocalSonaraIsDarkTheme

@Composable
fun YouScreen(
    recap: RecapSummary,
    stats: ListeningStats,
    recentlyPlayed: List<Track>,
    activeTrackId: String?,
    dspEnabled: Boolean,
    alarmCount: Int,
    nestedScrollConnection: NestedScrollConnection,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenTrackMenu: (Track) -> Unit,
    onOpenEq: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenImporter: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showRecapDialog by remember { mutableStateOf(false) }
    val isDark = LocalSonaraIsDarkTheme.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
        contentPadding = PaddingValues(top = 14.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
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
                Column {
                    Text(
                        text = "Pusat Pribadi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Kamu",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Pengaturan", modifier = Modifier.size(20.dp))
                }
            }
        }

        // Streak & Listening Summary Card
        item {
            val shape = remember { ContinuousSquircleShape(24.dp) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .sonaraGlassSurface(shape = shape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(ContinuousSquircleShape(14.dp))
                                .background(Color(0x28F97316)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = Color(0xFFFB923C),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "${recap.streak.currentStreakDays} Hari Streak",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Terpanjang: ${recap.streak.longestStreakDays} hari • ${if (recap.streak.activeToday) "Aktif hari ini" else "Putar lagu hari ini"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    YouMetricTile("%.1f jam".format(recap.totalHours), "Total Dengar", Modifier.weight(1f))
                    YouMetricTile("${recap.totalPlays}×", "Total Putar", Modifier.weight(1f))
                    YouMetricTile("${recap.localPercent}%", "Audio Lokal", Modifier.weight(1f))
                }
            }
        }

        // Sonara Recap Studio Card
        item {
            val shape = remember { ContinuousSquircleShape(24.dp) }
            val recapBrush = if (isDark) {
                Brush.linearGradient(listOf(Color(0xFF4A155A), Color(0xFF312E81), Color(0xFF831843)))
            } else {
                Brush.linearGradient(listOf(Color(0xFFF5D0FE), Color(0xFFE0E7FF), Color(0xFFFCE7F3)))
            }
            val fg = if (isDark) Color.White else Color(0xFF18181B)
            val subFg = if (isDark) Color.White.copy(alpha = 0.78f) else Color(0xFF3F3F46)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(shape)
                    .background(recapBrush)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .clickable { showRecapDialog = true }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                        Text("SONARA RECAP", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg)
                    }
                    Text(
                        text = recap.personaTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = fg
                    )
                    Text(
                        text = recap.personaSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = subFg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.8f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("Buka ›", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fg)
                }
            }
        }

        // Quick Hub 2x2 Grid
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(title = "Alat & Pengaturan Cepat")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubActionCard(
                        icon = Icons.Rounded.Equalizer,
                        title = "10-Band EQ",
                        subtitle = if (dspEnabled) "DSP Aktif" else "Passthrough",
                        onClick = onOpenEq,
                        modifier = Modifier.weight(1f)
                    )
                    HubActionCard(
                        icon = Icons.Rounded.Alarm,
                        title = "Alarm Musik",
                        subtitle = if (alarmCount > 0) "$alarmCount terjadwal" else "Bangun dengan lagu",
                        onClick = onOpenAlarms,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubActionCard(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        title = "Impor Playlist",
                        subtitle = "Spotify, YT, M3U, CSV",
                        onClick = onOpenImporter,
                        modifier = Modifier.weight(1f)
                    )
                    HubActionCard(
                        icon = Icons.Rounded.BarChart,
                        title = "Statistik & Backup",
                        subtitle = "Detail & export .zip",
                        onClick = onOpenStats,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Top Tracks
        item {
            SectionHeader(
                title = "Top Lagu Kamu",
                actionLabel = "Statistik",
                onActionClick = onOpenStats,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        if (stats.topTracks.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Belum ada lagu teratas",
                    subtitle = "Putar lagu favoritmu dari Beranda, Cari, atau Pustaka.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            val topList = stats.topTracks.map { it.track }
            items(stats.topTracks.take(5), key = { "you_top_${it.track.id}" }) { row ->
                TrackRowItem(
                    track = row.track,
                    isActive = row.track.id == activeTrackId,
                    trailingBadge = "${row.playCount}×",
                    onClick = { onPlayTrack(row.track, topList) },
                    onMoreClick = { onOpenTrackMenu(row.track) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }

        // Recently Played
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Riwayat Terakhir",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(recentlyPlayed.take(5), key = { "you_rec_${it.id}" }) { track ->
                TrackRowItem(
                    track = track,
                    isActive = track.id == activeTrackId,
                    onClick = { onPlayTrack(track, recentlyPlayed) },
                    onMoreClick = { onOpenTrackMenu(track) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }

    if (showRecapDialog) {
        RecapModalSheet(
            recap = recap,
            stats = stats,
            onDismiss = { showRecapDialog = false },
            onPlayTopTrack = { track ->
                onPlayTrack(track, stats.topTracks.map { it.track })
                showRecapDialog = false
            }
        )
    }
}

@Composable
private fun YouMetricTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(ContinuousSquircleShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun HubActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { ContinuousSquircleShape(18.dp) }
    Column(
        modifier = modifier
            .sonaraGlassSurface(shape = shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RecapModalSheet(
    recap: RecapSummary,
    stats: ListeningStats,
    onDismiss: () -> Unit,
    onPlayTopTrack: (Track) -> Unit
) {
    val palette = recap.topTrack?.let {
        rememberArtworkPalette(it.artworkUri, it.title)
    } ?: MeshPalette()
    val pagerState = rememberPagerState(pageCount = { 4 })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            DynamicMeshBackground(palette = palette)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SONARA RECAP", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, fontSize = 12.sp)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                    }
                }

                // Page Progress Bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (idx <= pagerState.currentPage) Color.White else Color.White.copy(alpha = 0.25f)
                                )
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (page) {
                            0 -> {
                                Text("Persona Dengar Kamu", color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = recap.personaTitle,
                                    color = Color.White,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = recap.personaSubtitle,
                                    color = Color.White.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }

                            1 -> {
                                Text("Waktu Bersama Musik", color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "%.1f Jam".format(recap.totalHours),
                                    color = Color.White,
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "${recap.totalPlays} kali pemutaran • Streak ${recap.streak.currentStreakDays} hari (Rekor ${recap.streak.longestStreakDays} hari)",
                                    color = Color.White.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center
                                )
                            }

                            2 -> {
                                Text("Artis Teratas", color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = recap.topArtist ?: "Belum Ada",
                                    color = Color.White,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(14.dp))
                                stats.topArtists.take(3).forEachIndexed { idx, art ->
                                    Text(
                                        text = "#${idx + 1} ${art.artist} (${art.playCount}×)",
                                        color = Color.White.copy(alpha = 0.86f),
                                        fontSize = 15.sp,
                                        modifier = Modifier.padding(vertical = 3.dp)
                                    )
                                }
                            }

                            3 -> {
                                val top = recap.topTrack
                                Text("Lagu Paling Sering Diputar", color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                                Spacer(Modifier.height(16.dp))
                                if (top != null) {
                                    TrackArtwork(artworkUri = top.artworkUri, title = top.title, size = 190.dp, cornerRadius = 24.dp)
                                    Spacer(Modifier.height(16.dp))
                                    Text(top.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                    Text(top.artist, color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
                                    Spacer(Modifier.height(18.dp))
                                    Button(onClick = { onPlayTopTrack(top) }) {
                                        Text("Putar Lagu Ini")
                                    }
                                } else {
                                    Text("Belum ada data lagu", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Geser kiri/kanan untuk halaman berikutnya (${pagerState.currentPage + 1}/4)",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
