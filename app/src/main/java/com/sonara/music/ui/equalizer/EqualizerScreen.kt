package com.sonara.music.ui.equalizer

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Headphones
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                    Column {
                        Text("Equalizer & DSP", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("10-Band EQ • Auto-Preset per Output", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
                    .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Output Aktif (Auto-Detected)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(dspState.activeDevice.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Button(onClick = onBindPresetToDevice, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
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

        // Interactive Frequency Response Curve + 10-Band Sliders
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kurva Respons Frekuensi", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (dspState.enabled) dspState.activePresetName else "Passthrough",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                EqFrequencyCurveCanvas(
                    bandGainsDb = dspState.bandGainsDb,
                    enabled = dspState.enabled
                )

                DspController.BAND_LABELS.forEachIndexed { idx, label ->
                    val gain = dspState.bandGainsDb.getOrElse(idx) { 0f }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${label}Hz",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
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
                            fontFamily = FontFamily.Monospace,
                            color = if (dspState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(42.dp)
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
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Bass Boost (+ Anti-Clip Headroom)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("${(dspState.bassBoostStrength * 100).roundToInt()}%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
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
                        Text("%+.1f dB".format(dspState.preampDb), color = MaterialTheme.colorScheme.primary, fontFamily = FontFamily.Monospace)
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(12.dp)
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

@Composable
private fun EqFrequencyCurveCanvas(
    bandGainsDb: List<Float>,
    enabled: Boolean
) {
    val lineColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val w = size.width
            val h = size.height
            val padY = 10.dp.toPx()
            val usableH = h - padY * 2f

            // Reference dB grid lines (+6, 0, -6)
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                val y = padY + usableH * frac
                drawLine(
                    color = if (frac == 0.5f) gridColor.copy(alpha = 0.95f) else gridColor.copy(alpha = 0.5f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (frac == 0.5f) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }

            val count = bandGainsDb.size.coerceAtLeast(2)
            val points = bandGainsDb.mapIndexed { idx, gain ->
                val x = (idx.toFloat() / (count - 1).toFloat()) * w
                val norm = ((12f - gain.coerceIn(-12f, 12f)) / 24f)
                val y = padY + usableH * norm
                Offset(x, y)
            }

            val strokePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(strokePath)
                lineTo(points.last().x, h)
                lineTo(points.first().x, h)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = if (enabled) 0.32f else 0.12f), Color.Transparent)
                )
            )
            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )

            points.forEach { pt ->
                drawCircle(
                    color = lineColor,
                    radius = 3.5.dp.toPx(),
                    center = pt
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DspController.BAND_LABELS.forEach { label ->
                Text(
                    text = label,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
