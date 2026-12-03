package com.sonara.music.ui.importer

import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonara.music.domain.model.ImportMatchItem
import com.sonara.music.domain.model.MatchConfidence
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.ImporterUiState
import com.sonara.music.ui.components.SourceBadge

@Composable
fun ImporterScreen(
    state: ImporterUiState,
    onBack: () -> Unit,
    onUrlChange: (String) -> Unit,
    onScanUrl: () -> Unit,
    onPickFile: (Uri, String) -> Unit,
    onSelectAlternative: (Int, Track) -> Unit,
    onToggleIncluded: (Int) -> Unit,
    onSavePlaylist: (String?) -> Unit
) {
    val context = LocalContext.current
    var customPlaylistName by remember(state.preview?.playlistName) {
        mutableStateOf(state.preview?.playlistName.orEmpty())
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val col = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && col >= 0) c.getString(col) else null
            } ?: "playlist.m3u"
            onPickFile(uri, name)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
            }
            Column {
                Text("Impor Playlist", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Spotify • YouTube/YTM • SoundCloud • M3U • CSV", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = state.urlInput,
                onValueChange = onUrlChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tempel link playlist publik") },
                placeholder = { Text("https://open.spotify.com/playlist/...") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedBorderColor = Color.Transparent
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onScanUrl,
                    enabled = !state.isProcessing && state.urlInput.isNotBlank(),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Scan & Auto-Match")
                }
                FilledTonalButton(
                    onClick = { fileLauncher.launch(arrayOf("*/*")) },
                    enabled = !state.isProcessing,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text("File M3U / CSV")
                }
            }
        }

        if (state.isProcessing) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.height(6.dp))
            Text(state.progressText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (state.error != null) {
            Spacer(Modifier.height(10.dp))
            Text(state.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        val preview = state.preview
        if (preview != null) {
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = customPlaylistName,
                onValueChange = { customPlaylistName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nama Playlist Hasil Impor") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "PREVIEW MATCH (${preview.matches.count { it.included && it.selectedTrack != null }}/${preview.matches.size} dipilih)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(preview.matches) { idx, item ->
                    ImportMatchRow(
                        item = item,
                        onToggleIncluded = { onToggleIncluded(idx) },
                        onSelectAlternative = { track -> onSelectAlternative(idx, track) }
                    )
                }
            }

            Button(
                onClick = {
                    onSavePlaylist(customPlaylistName)
                    onBack()
                },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simpan Playlist ke Library")
            }
        }
    }
}

@Composable
private fun ImportMatchRow(
    item: ImportMatchItem,
    onToggleIncluded: () -> Unit,
    onSelectAlternative: (Track) -> Unit
) {
    var altMenuOpen by remember { mutableStateOf(false) }
    val borderColor = when (item.confidence) {
        MatchConfidence.HIGH -> MaterialTheme.colorScheme.outlineVariant
        MatchConfidence.LOW -> Color(0xFFF59E0B).copy(alpha = 0.7f)
        MatchConfidence.NOT_FOUND -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = item.included && item.selectedTrack != null,
                onCheckedChange = { onToggleIncluded() },
                enabled = item.selectedTrack != null
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Asli: ${item.stub.title}" + if (item.stub.artist.isNotBlank()) " — ${item.stub.artist}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.selectedTrack?.let { "${it.title} — ${it.artist}" } ?: "Tidak ditemukan kecocokan",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            item.selectedTrack?.let { SourceBadge(it.sourceType) }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val statusText = when (item.confidence) {
                MatchConfidence.HIGH -> "✓ Match akurat"
                MatchConfidence.LOW -> "⚠ Perlu cek manual"
                MatchConfidence.NOT_FOUND -> "✕ Tidak cocok"
            }
            val statusColor = when (item.confidence) {
                MatchConfidence.HIGH -> Color(0xFF34D399)
                MatchConfidence.LOW -> Color(0xFFFBBF24)
                MatchConfidence.NOT_FOUND -> MaterialTheme.colorScheme.error
            }
            Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.SemiBold)

            if (item.alternatives.size > 1) {
                Column {
                    TextButton(onClick = { altMenuOpen = true }) {
                        Text("Ganti Match (${item.alternatives.size})")
                    }
                    DropdownMenu(expanded = altMenuOpen, onDismissRequest = { altMenuOpen = false }) {
                        item.alternatives.forEach { alt ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        SourceBadge(alt.sourceType)
                                        Spacer(Modifier.width(6.dp))
                                        Text("${alt.title} — ${alt.artist}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                },
                                onClick = {
                                    altMenuOpen = false
                                    onSelectAlternative(alt)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
