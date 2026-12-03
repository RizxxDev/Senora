package com.sonara.music.ui.alarm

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonara.music.alarm.MusicAlarm
import com.sonara.music.domain.model.Playlist
import com.sonara.music.ui.components.ContinuousSquircleShape
import com.sonara.music.ui.components.EmptyStateCard
import com.sonara.music.ui.components.sonaraGlassSurface
import java.util.Calendar
import java.util.UUID

private val DAY_OPTIONS = listOf(
    Calendar.MONDAY to "Sen",
    Calendar.TUESDAY to "Sel",
    Calendar.WEDNESDAY to "Rab",
    Calendar.THURSDAY to "Kam",
    Calendar.FRIDAY to "Jum",
    Calendar.SATURDAY to "Sab",
    Calendar.SUNDAY to "Min"
)

@Composable
fun AlarmScreen(
    alarms: List<MusicAlarm>,
    playlists: List<Playlist>,
    onBack: () -> Unit,
    onAddAlarm: (MusicAlarm) -> Unit,
    onToggleAlarm: (String) -> Unit,
    onDeleteAlarm: (String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                    Column {
                        Text("Alarm Musik", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Bangun pagi dengan playlist pilihan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(
                    onClick = { showCreateDialog = true },
                    enabled = playlists.isNotEmpty(),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah", fontSize = 12.sp)
                }
            }
        }

        if (playlists.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Belum ada playlist",
                    subtitle = "Buat atau impor minimal 1 playlist di Pustaka terlebih dahulu untuk dipakai sebagai nada alarm."
                )
            }
        } else if (alarms.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Belum ada alarm musik",
                    subtitle = "Ketuk Tambah untuk mengatur waktu bangun dan playlist yang akan diputar.",
                    actionLabel = "Buat Alarm",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(alarms, key = { it.id }) { alarm ->
                val daySummary = if (alarm.daysOfWeek.isEmpty()) {
                    "Sekali saja"
                } else {
                    DAY_OPTIONS.filter { it.first in alarm.daysOfWeek }.joinToString(", ") { it.second }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sonaraGlassSurface(shape = ContinuousSquircleShape(20.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(ContinuousSquircleShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "%02d:%02d".format(alarm.hour, alarm.minute),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${alarm.playlistName} • $daySummary${if (alarm.shuffle) " • Acak" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = alarm.enabled, onCheckedChange = { onToggleAlarm(alarm.id) })
                        IconButton(onClick = { onDeleteAlarm(alarm.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus Alarm", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && playlists.isNotEmpty()) {
        var hour by remember { mutableIntStateOf(7) }
        var minute by remember { mutableIntStateOf(0) }
        var selectedPlaylist by remember { mutableStateOf(playlists.first()) }
        var shuffle by remember { mutableStateOf(false) }
        val selectedDays = remember { mutableStateListOf<Int>() }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Alarm Musik Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TimeStepper(value = hour, onInc = { hour = (hour + 1) % 24 }, onDec = { hour = (hour + 23) % 24 })
                        Text(":", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
                        TimeStepper(value = minute, onInc = { minute = (minute + 5) % 60 }, onDec = { minute = (minute + 55) % 60 })
                    }

                    Text("Hari Pengulangan (kosong = sekali)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DAY_OPTIONS) { (dayVal, label) ->
                            val active = dayVal in selectedDays
                            FilterChip(
                                selected = active,
                                onClick = {
                                    if (active) selectedDays.remove(dayVal) else selectedDays.add(dayVal)
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Pilih Playlist", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            FilterChip(
                                selected = selectedPlaylist.id == pl.id,
                                onClick = { selectedPlaylist = pl },
                                label = { Text(pl.name) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { shuffle = !shuffle },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Putar Acak (Shuffle)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = shuffle, onCheckedChange = { shuffle = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddAlarm(
                        MusicAlarm(
                            id = "alarm_${UUID.randomUUID().toString().take(8)}",
                            hour = hour,
                            minute = minute,
                            daysOfWeek = selectedDays.toSet(),
                            playlistId = selectedPlaylist.id,
                            playlistName = selectedPlaylist.name,
                            enabled = true,
                            shuffle = shuffle
                        )
                    )
                    showCreateDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun TimeStepper(value: Int, onInc: () -> Unit, onDec: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onInc, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Naik")
        }
        Text(
            text = "%02d".format(value),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = onDec, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Turun")
        }
    }
}
