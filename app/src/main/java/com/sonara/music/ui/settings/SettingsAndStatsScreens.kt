package com.sonara.music.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonara.music.data.local.AppFontStyle
import com.sonara.music.data.local.AppThemeMode
import com.sonara.music.data.local.ColorSource
import com.sonara.music.data.local.FolderFilterMode
import com.sonara.music.data.local.LyricsAlignment
import com.sonara.music.data.local.PlayerBackgroundStyle
import com.sonara.music.data.local.PlayerSliderStyle
import com.sonara.music.data.local.SonaraSettings
import com.sonara.music.data.local.SurfaceStyle
import com.sonara.music.domain.model.AudioQuality
import com.sonara.music.domain.model.ListeningStats
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.components.ContinuousSquircleShape
import com.sonara.music.ui.components.EmptyStateCard
import com.sonara.music.ui.components.TrackArtwork
import com.sonara.music.ui.components.sonaraGlassSurface
import com.sonara.music.ui.theme.SonaraAccentPresets
import com.sonara.music.widget.SonaraWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    stats: ListeningStats,
    onBack: () -> Unit,
    onPlayTrack: (Track) -> Unit
) {
    val totalHours = stats.totalListenedMs / 3_600_000.0
    val localPct = if (stats.totalPlays > 0) (stats.localPlays * 100) / stats.totalPlays else 0
    val localFraction = if (stats.totalPlays > 0) (stats.localPlays.toFloat() / stats.totalPlays).coerceIn(0f, 1f) else 0.5f

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                }
                Column {
                    Text("Statistik Dengar Lokal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("100% privat di perangkatmu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(
                    title = "Total Durasi",
                    value = "%.1f jam".format(totalHours),
                    subtitle = "${stats.totalPlays} kali putar",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Lokal vs Stream",
                    value = "$localPct% Lokal",
                    subtitle = "${stats.localPlays} lokal • ${stats.streamingPlays} stream",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (stats.totalPlays > 0) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sonaraGlassSurface(shape = ContinuousSquircleShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rasio Lokal ($localPct%)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Streaming (${100 - localPct}%)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f))
                    ) {
                        if (localFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(localFraction)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("TOP LAGU", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
        }

        if (stats.topTracks.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Belum ada riwayat putar",
                    subtitle = "Mulai putar musik lokal atau streaming untuk membangun statistik pribadimu."
                )
            }
        } else {
            itemsIndexed(stats.topTracks) { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sonaraGlassSurface(shape = ContinuousSquircleShape(16.dp))
                        .clickable { onPlayTrack(row.track) }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "#${idx + 1}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(30.dp)
                        )
                        TrackArtwork(
                            artworkUri = row.track.artworkUri,
                            title = row.track.title,
                            size = 44.dp,
                            cornerRadius = 10.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(row.track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(row.track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    FilledTonalButton(onClick = { onPlayTrack(row.track) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("${row.playCount}×")
                    }
                }
            }
        }

        if (stats.topArtists.isNotEmpty()) {
            item {
                Text("TOP ARTIS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            }
            itemsIndexed(stats.topArtists) { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sonaraGlassSurface(shape = ContinuousSquircleShape(16.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("#${idx + 1}  ${row.artist}", fontWeight = FontWeight.Medium)
                    Text("${row.playCount}×", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .sonaraGlassSurface(shape = ContinuousSquircleShape(20.dp))
            .padding(14.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun SettingsScreen(
    settings: SonaraSettings,
    cacheBytes: Long,
    downloadsBytes: Long,
    onBack: () -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectFont: (AppFontStyle) -> Unit,
    onSelectSurfaceStyle: (SurfaceStyle) -> Unit,
    onSelectColorSource: (ColorSource) -> Unit,
    onSelectCustomAccent: (Long) -> Unit,
    onToggleCollapseDockOnScroll: (Boolean) -> Unit,
    onSelectPlayerBg: (PlayerBackgroundStyle) -> Unit,
    onSelectSliderStyle: (PlayerSliderStyle) -> Unit,
    onToggleLyricsBlur: (Boolean) -> Unit,
    onToggleLyricsIntervalDots: (Boolean) -> Unit,
    onSelectLyricsAlignment: (LyricsAlignment) -> Unit,
    onSelectLyricsTextScale: (Float) -> Unit,
    onToggleFloatingLyrics: (Boolean) -> Unit,
    onOpenAlarms: () -> Unit,
    onFeedback: (String) -> Unit,
    onSelectQuality: (AudioQuality) -> Unit,
    onSelectCacheLimitMb: (Int) -> Unit,
    onClearCache: () -> Unit,
    onSelectMinDurationSec: (Int) -> Unit,
    onSelectFolderMode: (FolderFilterMode) -> Unit,
    onAddFolderRule: (String) -> Unit,
    onRemoveFolderRule: (String) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onRestoreBackup: (Uri) -> Unit,
    onRedownloadPending: () -> Unit
) {
    val context = LocalContext.current
    var folderInput by remember { mutableStateOf("") }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackup(uri)
    }

    val currentFilterMode = runCatching { FolderFilterMode.valueOf(settings.folderFilterMode) }
        .getOrDefault(FolderFilterMode.BLACKLIST)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                }
                Column {
                    Text("Pengaturan & Tampilan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Liquid Glass, Warna Dinamis, Pemutar, Widget & Backup", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Appearance, Surface Style, Dynamic Color & Bundled Fonts
        item {
            SettingsCard("Tampilan, Liquid Glass & Warna") {
                Text("Mode Tema", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppThemeMode.entries) { mode ->
                        val swatchColor = when (mode) {
                            AppThemeMode.AMOLED -> Color(0xFF000000)
                            AppThemeMode.SOFT_DARK -> Color(0xFF14161D)
                            AppThemeMode.MATERIAL_YOU -> Color(0xFF6750A4)
                            AppThemeMode.LIGHT -> Color(0xFFF7F7FA)
                            AppThemeMode.SYSTEM -> Color(0xFF52525B)
                        }
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Gaya Permukaan", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SurfaceStyle.entries.forEach { st ->
                        FilterChip(
                            selected = settings.surfaceStyle == st,
                            onClick = { onSelectSurfaceStyle(st) },
                            label = { Text(st.label) }
                        )
                    }
                }

                Text("Sumber Warna Aksen", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ColorSource.entries) { src ->
                        FilterChip(
                            selected = settings.colorSource == src,
                            onClick = { onSelectColorSource(src) },
                            label = { Text(src.label) }
                        )
                    }
                }

                if (settings.colorSource == ColorSource.CUSTOM) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(SonaraAccentPresets.ALL) { preset ->
                            val selected = settings.customAccentArgb == preset.argb
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.argb))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectCustomAccent(preset.argb) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = preset.name, tint = Color.Black, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Text("Font Aplikasi", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppFontStyle.entries) { style ->
                        FilterChip(
                            selected = settings.fontStyle == style,
                            onClick = { onSelectFont(style) },
                            label = { Text(style.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ciutkan Bilah Bawah saat Scroll", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Bilah navigasi Pill Dock turun otomatis saat menggulir daftar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.collapseDockOnScroll, onCheckedChange = onToggleCollapseDockOnScroll)
                }
            }
        }

        // Player & Lyrics Customization
        item {
            SettingsCard("Pemutar & Lirik") {
                Text("Latar Belakang Pemutar", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PlayerBackgroundStyle.entries) { bg ->
                        FilterChip(
                            selected = settings.playerBackgroundStyle == bg,
                            onClick = { onSelectPlayerBg(bg) },
                            label = { Text(bg.label) }
                        )
                    }
                }

                Text("Gaya Slider Seekbar", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PlayerSliderStyle.entries) { sl ->
                        FilterChip(
                            selected = settings.sliderStyle == sl,
                            onClick = { onSelectSliderStyle(sl) },
                            label = { Text(sl.label) }
                        )
                    }
                }

                Text("Posisi Teks Lirik", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LyricsAlignment.entries.forEach { align ->
                        FilterChip(
                            selected = settings.lyricsAlignment == align,
                            onClick = { onSelectLyricsAlignment(align) },
                            label = { Text(align.label) }
                        )
                    }
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ukuran Teks Lirik", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("${(settings.lyricsTextScale * 100).roundToInt()}%", color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.lyricsTextScale,
                        onValueChange = onSelectLyricsTextScale,
                        valueRange = 0.8f..1.35f
                    )
                }

                SettingsToggleRow(
                    title = "Buramkan Baris Lirik Lain",
                    subtitle = "Efek kedalaman ala Apple Music pada baris tidak aktif",
                    checked = settings.lyricsBlurInactive,
                    onCheckedChange = onToggleLyricsBlur
                )

                SettingsToggleRow(
                    title = "Titik Jeda Instrumen (•••)",
                    subtitle = "Tampilkan indikator animasi saat jeda vokal panjang",
                    checked = settings.lyricsIntervalDots,
                    onCheckedChange = onToggleLyricsIntervalDots
                )

                SettingsToggleRow(
                    title = "Lirik Mengambang (Floating Overlay)",
                    subtitle = "Tampilkan baris lirik di atas aplikasi lain",
                    checked = settings.floatingLyricsEnabled,
                    onCheckedChange = onToggleFloatingLyrics
                )
            }
        }

        // Widget & Alarm
        item {
            SettingsCard("Widget & Alarm Musik") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val mgr = AppWidgetManager.getInstance(context)
                                val provider = ComponentName(context, SonaraWidgetProvider::class.java)
                                if (mgr.isRequestPinAppWidgetSupported) {
                                    mgr.requestPinAppWidget(provider, null, null)
                                } else {
                                    onFeedback("Tambahkan widget Sonara dari daftar widget layar utama HP")
                                }
                            } else {
                                onFeedback("Tambahkan widget Sonara dari layar utama HP")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pasang Widget")
                    }
                    FilledTonalButton(
                        onClick = onOpenAlarms,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Alarm Musik")
                    }
                }
            }
        }

        // Streaming Quality & Auto-Cache
        item {
            SettingsCard("Streaming & Penyimpanan Offline") {
                Text("Kualitas Stream NewPipe", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AudioQuality.entries) { q ->
                        FilterChip(
                            selected = settings.audioQuality == q,
                            onClick = { onSelectQuality(q) },
                            label = { Text(q.label) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Batas Auto-Cache (${cacheBytes / (1024 * 1024)} MB terpakai)", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(512, 1024, 2048, 5120)) { mb ->
                        FilterChip(
                            selected = settings.autoCacheMaxMb == mb,
                            onClick = { onSelectCacheLimitMb(mb) },
                            label = { Text(if (mb >= 1024) "${mb / 1024} GB" else "$mb MB") }
                        )
                    }
                }
                Text(
                    text = "Perubahan batas cache berlaku setelah layanan pemutar dimulai ulang.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Unduhan permanen: ${downloadsBytes / (1024 * 1024)} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onClearCache) { Text("Bersihkan Cache") }
                }
                SettingsToggleRow(
                    title = "Smart Autoplay / Radio",
                    subtitle = "Otomatis tambah lagu terkait saat antrean habis",
                    checked = settings.autoplayEnabled,
                    onCheckedChange = onToggleAutoplay
                )
            }
        }

        // Local Scanner Filters
        item {
            SettingsCard("Filter Pemindaian Musik Lokal (MediaStore)") {
                Text("Durasi minimum: ${settings.localMinDurationSec} detik (lewati voice note pendek)")
                Slider(
                    value = settings.localMinDurationSec.toFloat(),
                    onValueChange = { onSelectMinDurationSec(it.roundToInt()) },
                    valueRange = 0f..120f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = currentFilterMode == FolderFilterMode.BLACKLIST,
                        onClick = { onSelectFolderMode(FolderFilterMode.BLACKLIST) },
                        label = { Text("Blacklist Folder") }
                    )
                    FilterChip(
                        selected = currentFilterMode == FolderFilterMode.WHITELIST,
                        onClick = { onSelectFolderMode(FolderFilterMode.WHITELIST) },
                        label = { Text("Whitelist Folder") }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = folderInput,
                        onValueChange = { folderInput = it },
                        placeholder = { Text("Nama folder, misal Music/FLAC") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        onAddFolderRule(folderInput)
                        folderInput = ""
                    }) { Text("Tambah") }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(settings.folderRules.toList().sorted()) { rule ->
                        InputChip(
                            selected = true,
                            onClick = { onRemoveFolderRule(rule) },
                            label = { Text(rule) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Hapus") }
                        )
                    }
                }
            }
        }

        // Backup & Restore .zip
        item {
            SettingsCard("Backup & Restore Lokal (.zip)") {
                Text(
                    "Simpan seluruh playlist, favorit, riwayat statistik, preset EQ, dan pengaturan ke 1 file .zip via file picker HP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val date = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                            exportBackupLauncher.launch("sonara_backup_$date.zip")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Export .zip")
                    }
                    FilledTonalButton(
                        onClick = { restoreBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Restore .zip")
                    }
                }
                OutlinedButton(
                    onClick = onRedownloadPending,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Unduh Ulang Semua Lagu Offline Hasil Restore")
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sonaraGlassSurface(shape = ContinuousSquircleShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        content()
    }
}
