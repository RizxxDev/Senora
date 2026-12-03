package com.sonara.music.ui.lyrics

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.sonara.music.data.lyrics.LyricLine
import com.sonara.music.data.lyrics.LyricsDocument
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.components.ContinuousSquircleShape
import com.sonara.music.ui.components.MeshPalette
import com.sonara.music.ui.components.TrackArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class ShareCardRatio(val label: String, val widthPx: Int, val heightPx: Int) {
    SQUARE("1:1", 1080, 1080),
    PORTRAIT("4:5", 1080, 1350),
    STORY("9:16", 1080, 1920)
}

enum class ShareCardStyle(val label: String) {
    GLASS("Kaca"),
    MESH("Gradasi"),
    DARK("Hitam Pekat"),
    LIGHT("Terang")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsShareCardSheet(
    track: Track,
    document: LyricsDocument,
    initialLineIndex: Int,
    palette: MeshPalette,
    showRomajiDefault: Boolean,
    showTranslationDefault: Boolean,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val selectedIndices = remember(document.trackId) {
        mutableStateListOf<Int>().apply {
            val start = initialLineIndex.coerceAtLeast(0).coerceAtMost((document.lines.size - 1).coerceAtLeast(0))
            for (i in start until minOf(start + 3, document.lines.size)) {
                add(i)
            }
        }
    }
    var ratio by remember { mutableStateOf(ShareCardRatio.PORTRAIT) }
    var style by remember { mutableStateOf(ShareCardStyle.GLASS) }
    var includeRomaji by remember { mutableStateOf(showRomajiDefault) }
    var includeTranslation by remember { mutableStateOf(showTranslationDefault) }
    var isExporting by remember { mutableStateOf(false) }

    val selectedLines = selectedIndices.sorted().mapNotNull { document.lines.getOrNull(it) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Bagikan Kartu Lirik", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Pilih 1–5 baris untuk dijadikan gambar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                }
            }

            // Live Card Preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                LyricsCardPreview(
                    track = track,
                    lines = selectedLines,
                    palette = palette,
                    ratio = ratio,
                    style = style,
                    includeRomaji = includeRomaji,
                    includeTranslation = includeTranslation
                )
            }

            // Controls: Ratio & Style
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ShareCardRatio.entries) { r ->
                    FilterChip(
                        selected = ratio == r,
                        onClick = { ratio = r },
                        label = { Text(r.label) }
                    )
                }
                items(ShareCardStyle.entries) { s ->
                    FilterChip(
                        selected = style == s,
                        onClick = { style = s },
                        label = { Text(s.label) }
                    )
                }
                item {
                    FilterChip(
                        selected = includeRomaji,
                        onClick = { includeRomaji = !includeRomaji },
                        label = { Text("Romaji") }
                    )
                }
                item {
                    FilterChip(
                        selected = includeTranslation,
                        onClick = { includeTranslation = !includeTranslation },
                        label = { Text("Terjemahan") }
                    )
                }
            }

            // Line Picker (max 5 lines)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(document.lines) { idx, line ->
                    val checked = idx in selectedIndices
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else Color.Transparent
                            )
                            .clickable {
                                if (checked) {
                                    if (selectedIndices.size > 1) selectedIndices.remove(idx)
                                } else if (selectedIndices.size < 5) {
                                    selectedIndices.add(idx)
                                } else {
                                    onFeedback("Maksimal 5 baris lirik")
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Export Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    enabled = !isExporting && selectedLines.isNotEmpty(),
                    onClick = {
                        isExporting = true
                        scope.launch {
                            val res = saveLyricsCardToGallery(
                                context = context,
                                track = track,
                                lines = selectedLines,
                                palette = palette,
                                ratio = ratio,
                                style = style,
                                includeRomaji = includeRomaji,
                                includeTranslation = includeTranslation
                            )
                            isExporting = false
                            res.onSuccess { path -> onFeedback("Disimpan ke $path") }
                                .onFailure { err -> onFeedback(err.localizedMessage ?: "Gagal menyimpan gambar") }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan")
                }

                Button(
                    enabled = !isExporting && selectedLines.isNotEmpty(),
                    onClick = {
                        isExporting = true
                        scope.launch {
                            val res = shareLyricsCard(
                                context = context,
                                track = track,
                                lines = selectedLines,
                                palette = palette,
                                ratio = ratio,
                                style = style,
                                includeRomaji = includeRomaji,
                                includeTranslation = includeTranslation
                            )
                            isExporting = false
                            res.onFailure { err -> onFeedback(err.localizedMessage ?: "Gagal membagikan gambar") }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bagikan")
                }
            }
        }
    }
}

@Composable
private fun LyricsCardPreview(
    track: Track,
    lines: List<LyricLine>,
    palette: MeshPalette,
    ratio: ShareCardRatio,
    style: ShareCardStyle,
    includeRomaji: Boolean,
    includeTranslation: Boolean
) {
    val isLight = style == ShareCardStyle.LIGHT
    val textColor = if (isLight) Color(0xFF121216) else Color.White
    val subColor = if (isLight) Color(0xFF52525B) else Color.White.copy(alpha = 0.72f)
    val bgBrush = when (style) {
        ShareCardStyle.GLASS -> Brush.linearGradient(
            listOf(palette.primary.copy(alpha = 0.85f), Color(0xFF14141D), palette.secondary.copy(alpha = 0.85f))
        )
        ShareCardStyle.MESH -> Brush.linearGradient(listOf(palette.primary, palette.secondary, palette.accent))
        ShareCardStyle.DARK -> Brush.verticalGradient(listOf(Color(0xFF0A0A0E), Color(0xFF16161F)))
        ShareCardStyle.LIGHT -> Brush.verticalGradient(listOf(Color(0xFFFAFAFC), Color(0xFFEDEDF5)))
    }
    val previewHeight = when (ratio) {
        ShareCardRatio.SQUARE -> 186.dp
        ShareCardRatio.PORTRAIT -> 210.dp
        ShareCardRatio.STORY -> 225.dp
    }

    Box(
        modifier = Modifier
            .height(previewHeight)
            .aspectRatio(ratio.widthPx.toFloat() / ratio.heightPx.toFloat())
            .clip(ContinuousSquircleShape(22.dp))
            .background(bgBrush)
            .border(1.dp, Color.White.copy(alpha = 0.22f), ContinuousSquircleShape(22.dp))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.matchParentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(artworkUri = track.artworkUri, title = track.title, size = 34.dp, cornerRadius = 9.dp)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, fontSize = 10.sp, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                lines.forEach { line ->
                    Text(line.text, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold, color = textColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (includeRomaji && !line.romanized.isNullOrBlank()) {
                        Text(line.romanized, fontSize = 9.5.sp, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (includeTranslation && !line.translated.isNullOrBlank()) {
                        Text(line.translated, fontSize = 9.5.sp, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Text("Sonara", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = subColor)
        }
    }
}

private suspend fun renderLyricsCardBitmap(
    context: Context,
    track: Track,
    lines: List<LyricLine>,
    palette: MeshPalette,
    ratio: ShareCardRatio,
    style: ShareCardStyle,
    includeRomaji: Boolean,
    includeTranslation: Boolean
): Bitmap = withContext(Dispatchers.IO) {
    val w = ratio.widthPx
    val h = ratio.heightPx
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val isLight = style == ShareCardStyle.LIGHT

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val (cStart, cEnd) = when (style) {
        ShareCardStyle.GLASS -> palette.primary.toArgb() to palette.secondary.toArgb()
        ShareCardStyle.MESH -> palette.primary.toArgb() to palette.accent.toArgb()
        ShareCardStyle.DARK -> android.graphics.Color.parseColor("#0A0A0F") to android.graphics.Color.parseColor("#181822")
        ShareCardStyle.LIGHT -> android.graphics.Color.parseColor("#FAFAFC") to android.graphics.Color.parseColor("#E9E9F2")
    }
    bgPaint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), cStart, cEnd, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    if (style == ShareCardStyle.GLASS) {
        val glassCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 12, 12, 18)
        }
        canvas.drawRoundRect(RectF(48f, 48f, w - 48f, h - 48f), 56f, 56f, glassCardPaint)
    }

    val pad = 96f
    val artSize = 152f
    val artBmp: Bitmap? = if (!track.artworkUri.isNullOrBlank()) {
        runCatching {
            val req = ImageRequest.Builder(context)
                .data(track.artworkUri)
                .allowHardware(false)
                .size(256)
                .build()
            val result = context.imageLoader.execute(req) as? SuccessResult
            (result?.drawable as? BitmapDrawable)?.bitmap
        }.getOrNull()
    } else null

    val artRect = RectF(pad, pad, pad + artSize, pad + artSize)
    if (artBmp != null) {
        val path = android.graphics.Path().apply {
            addRoundRect(artRect, 32f, 32f, android.graphics.Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(artBmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    } else {
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.secondary.toArgb() }
        canvas.drawRoundRect(artRect, 32f, 32f, placeholderPaint)
    }

    val fgColor = if (isLight) android.graphics.Color.parseColor("#111115") else android.graphics.Color.WHITE
    val mutedColor = if (isLight) android.graphics.Color.parseColor("#52525B") else android.graphics.Color.argb(190, 255, 255, 255)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fgColor
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 34f
    }

    val metaX = pad + artSize + 36f
    canvas.drawText(
        android.text.TextUtils.ellipsize(track.title, titlePaint, w - metaX - pad, android.text.TextUtils.TruncateAt.END).toString(),
        metaX,
        pad + 64f,
        titlePaint
    )
    canvas.drawText(
        android.text.TextUtils.ellipsize(track.artist, artistPaint, w - metaX - pad, android.text.TextUtils.TruncateAt.END).toString(),
        metaX,
        pad + 114f,
        artistPaint
    )

    val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fgColor
        textSize = if (lines.size <= 2) 60f else 48f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 32f
    }

    val textWidth = (w - pad * 2).toInt().coerceAtLeast(100)
    var curY = pad + artSize + 108f
    val maxY = h - 130f

    for (line in lines) {
        if (curY >= maxY) break
        val layout = StaticLayout.Builder.obtain(line.text, 0, line.text.length, lyricPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.05f)
            .build()
        canvas.save()
        canvas.translate(pad, curY)
        layout.draw(canvas)
        canvas.restore()
        curY += layout.height + 14f

        if (includeRomaji && !line.romanized.isNullOrBlank() && curY < maxY) {
            val rLayout = StaticLayout.Builder.obtain(line.romanized, 0, line.romanized.length, subPaint, textWidth).build()
            canvas.save()
            canvas.translate(pad, curY)
            rLayout.draw(canvas)
            canvas.restore()
            curY += rLayout.height + 8f
        }
        if (includeTranslation && !line.translated.isNullOrBlank() && curY < maxY) {
            val tLayout = StaticLayout.Builder.obtain(line.translated, 0, line.translated.length, subPaint, textWidth).build()
            canvas.save()
            canvas.translate(pad, curY)
            tLayout.draw(canvas)
            canvas.restore()
            curY += tLayout.height + 8f
        }
        curY += 22f
    }

    val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 32f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("Sonara Music", pad, h - 76f, footerPaint)
    bmp
}

private suspend fun saveLyricsCardToGallery(
    context: Context,
    track: Track,
    lines: List<LyricLine>,
    palette: MeshPalette,
    ratio: ShareCardRatio,
    style: ShareCardStyle,
    includeRomaji: Boolean,
    includeTranslation: Boolean
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val bmp = renderLyricsCardBitmap(context, track, lines, palette, ratio, style, includeRomaji, includeTranslation)
        val fileName = "sonara_lyrics_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Sonara")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val destUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Gagal membuat file gambar")
        resolver.openOutputStream(destUri)?.use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: throw IllegalStateException("Gagal menulis gambar")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            resolver.update(destUri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }
        "Pictures/Sonara/$fileName"
    }
}

private suspend fun shareLyricsCard(
    context: Context,
    track: Track,
    lines: List<LyricLine>,
    palette: MeshPalette,
    ratio: ShareCardRatio,
    style: ShareCardStyle,
    includeRomaji: Boolean,
    includeTranslation: Boolean
): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
        val bmp = renderLyricsCardBitmap(context, track, lines, palette, ratio, style, includeRomaji, includeTranslation)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val outFile = File(dir, "sonara_lyrics.png")
        outFile.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Bagikan Kartu Lirik").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(chooser)
        }
    }
}
