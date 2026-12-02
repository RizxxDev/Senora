package com.sonara.music.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonara.music.data.local.AppFontStyle
import com.sonara.music.data.local.AppThemeMode
import com.sonara.music.data.local.FolderFilterMode
import com.sonara.music.data.local.SonaraSettings
import com.sonara.music.domain.model.AudioQuality
import com.sonara.music.domain.model.ListeningStats
import com.sonara.music.domain.model.Track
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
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

        item {
            Text("TOP LAGU", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
        }

        if (stats.topTracks.isEmpty()) {
            item {
                Text("Mulai putar musik untuk membangun statistik pribadimu.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            itemsIndexed(stats.topTracks) { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text("#${idx + 1}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(row.track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(row.track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(onClick = { onPlayTrack(row.track) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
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
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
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
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Column {
                    Text("Pengaturan & Backup", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Tema, Audio, Filter Lokal, Cache & Backup .zip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Theme & Typography
        item {
            SettingsCard("Tampilan & Tipografi") {
                Text("Tema Aplikasi", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppThemeMode.entries) { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Gaya Font", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppFontStyle.entries) { style ->
                        FilterChip(
                            selected = settings.fontStyle == style,
                            onClick = { onSelectFont(style) },
                            label = { Text(style.label) }
                        )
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
                Spacer(Modifier.height(6.dp))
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Smart Autoplay / Radio", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Otomatis tambah lagu terkait saat antrean habis", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.autoplayEnabled, onCheckedChange = onToggleAutoplay)
                }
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
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Hapus") }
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
                    OutlinedButton(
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
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        content()
    }
}
