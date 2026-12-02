package com.sonara.music.ui.equalizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonara.music.data.local.db.EqPresetEntity
import com.sonara.music.playback.DspController
import com.sonara.music.playback.DspState
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
    dspState: DspState,
    presets: List<EqPresetEntity>,
    crossfadeSeconds: Int,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPresetEntity) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBassBoost: (Float) -> Unit,
    onUpdatePreamp: (Float) -> Unit,
    onToggleLoudness: (Boolean) -> Unit,
    onUpdateCrossfade: (Int) -> Unit,
    onBindPresetToDevice: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                    Column {
                        Text("DynamicsProcessing DSP", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("10-Band EQ • Auto-Preset per Perangkat", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = dspState.enabled, onCheckedChange = onToggleEnabled)
            }
        }

        // Active Output Device Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f))
                    .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Output Aktif (Auto-Detected)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(dspState.activeDevice.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Button(onClick = onBindPresetToDevice, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("Tautkan", fontSize = 12.sp)
                }
            }
        }

        // Presets Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets, key = { it.id }) { preset ->
                    FilterChip(
                        selected = dspState.activePresetId == preset.id,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.name) }
                    )
                }
            }
        }

        // 10-Band Equalizer Sliders
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("10-Band Equalizer (-12 dB s/d +12 dB)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(dspState.activePresetName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }

                DspController.BAND_LABELS.forEachIndexed { idx, label ->
                    val gain = dspState.bandGainsDb.getOrElse(idx) { 0f }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${label}Hz",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.width(46.dp)
                        )
                        Slider(
                            value = gain,
                            onValueChange = { onUpdateBand(idx, it) },
                            valueRange = -12f..12f,
                            enabled = dspState.enabled,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "%+.1f".format(gain),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(40.dp)
                        )
                    }
                }
            }
        }

        // Bass Boost, Preamp, Loudness, Crossfade
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Bass Boost (+ Anti-Clip Limiter)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("${(dspState.bassBoostStrength * 100).roundToInt()}%", color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = dspState.bassBoostStrength,
                        onValueChange = onUpdateBassBoost,
                        valueRange = 0f..1f,
                        enabled = dspState.enabled
                    )
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pre-Amp Gain", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("%+.1f dB".format(dspState.preampDb), color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = dspState.preampDb,
                        onValueChange = onUpdatePreamp,
                        valueRange = -6f..6f,
                        enabled = dspState.enabled
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Loudness Normalization", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Samakan volume antar lagu lokal & streaming", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = dspState.loudnessEnabled, onCheckedChange = onToggleLoudness)
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Crossfade Antar Lagu", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(if (crossfadeSeconds == 0) "Mati (Gapless)" else "$crossfadeSeconds dtk", color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = crossfadeSeconds.toFloat(),
                        onValueChange = { onUpdateCrossfade(it.roundToInt()) },
                        valueRange = 0f..12f,
                        steps = 11
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.25f))
                        .padding(10.dp)
                ) {
                    Text(
                        text = when {
                            !dspState.enabled -> "Status DSP: Nonaktif (Pure Audio Passthrough — nyalakan sakelar di kanan atas untuk EQ)"
                            dspState.isAttachedToAudioSession -> "Status DSP: 10-Band EQ aktif di audio session ExoPlayer."
                            else -> "Status DSP: Siap — akan aktif otomatis saat audio mulai diputar."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
