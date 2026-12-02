package com.sonara.music.data.importer

import com.sonara.music.domain.model.ImportedPlaylist
import com.sonara.music.domain.model.ImportedTrackStub

object M3uCsvParser {

    fun parseM3u(content: String, playlistName: String = "Imported M3U"): ImportedPlaylist {
        val items = mutableListOf<ImportedTrackStub>()
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var pendingDurationMs = 0L
        var pendingTitle = ""
        var pendingArtist = ""

        for (line in lines) {
            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> Unit
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val payload = line.substringAfter(":")
                    val secPart = payload.substringBefore(",").trim().toLongOrNull() ?: 0L
                    pendingDurationMs = secPart.coerceAtLeast(0L) * 1000L
                    val meta = payload.substringAfter(",", "").trim()
                    if (meta.contains(" - ")) {
                        pendingArtist = meta.substringBefore(" - ").trim()
                        pendingTitle = meta.substringAfter(" - ").trim()
                    } else {
                        pendingArtist = ""
                        pendingTitle = meta
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    val fallbackTitle = line.substringAfterLast('/').substringAfterLast('\\')
                        .substringBeforeLast('.')
                    val title = pendingTitle.ifBlank { fallbackTitle }
                    if (title.isNotBlank()) {
                        items += ImportedTrackStub(
                            title = title,
                            artist = pendingArtist,
                            durationMs = pendingDurationMs
                        )
                    }
                    pendingDurationMs = 0L
                    pendingTitle = ""
                    pendingArtist = ""
                }
            }
        }

        // Handle M3U with only #EXTINF lines if trailing entry has no path
        if (pendingTitle.isNotBlank()) {
            items += ImportedTrackStub(
                title = pendingTitle,
                artist = pendingArtist,
                durationMs = pendingDurationMs
            )
        }

        return ImportedPlaylist(
            name = playlistName,
            description = "Diimpor dari file M3U (${items.size} lagu)",
            items = items
        )
    }

    fun parseCsv(content: String, playlistName: String = "Imported CSV"): ImportedPlaylist {
        val rows = content.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map(::splitCsvRow)

        if (rows.isEmpty()) {
            return ImportedPlaylist(name = playlistName, items = emptyList())
        }

        val header = rows.first().map { it.lowercase().trim() }
        val hasHeader = header.any {
            it.contains("track") || it.contains("title") || it.contains("song") || it.contains("artist")
        }

        val titleCol = if (hasHeader) {
            header.indexOfFirst { it.contains("track name") || it == "title" || it == "track" || it == "song" }
                .takeIf { it >= 0 } ?: 0
        } else 0

        val artistCol = if (hasHeader) {
            header.indexOfFirst { it.contains("artist") }.takeIf { it >= 0 } ?: 1
        } else 1

        val albumCol = if (hasHeader) {
            header.indexOfFirst { it.contains("album") }
        } else -1

        val durationCol = if (hasHeader) {
            header.indexOfFirst { it.contains("duration") }
        } else -1

        val dataRows = if (hasHeader) rows.drop(1) else rows
        val items = dataRows.mapNotNull { cols ->
            val title = cols.getOrNull(titleCol)?.trim().orEmpty()
            if (title.isBlank()) return@mapNotNull null
            val artist = cols.getOrNull(artistCol)?.trim().orEmpty()
            val album = if (albumCol >= 0) cols.getOrNull(albumCol)?.trim().orEmpty() else ""
            val rawDuration = if (durationCol >= 0) cols.getOrNull(durationCol)?.trim().orEmpty() else ""
            val durationMs = parseDurationMs(rawDuration)
            ImportedTrackStub(
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs
            )
        }

        return ImportedPlaylist(
            name = playlistName,
            description = "Diimpor dari file CSV (${items.size} lagu)",
            items = items
        )
    }

    internal fun splitCsvRow(row: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < row.length) {
            val ch = row[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < row.length && row[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result += current.toString()
        return result
    }

    private fun parseDurationMs(raw: String): Long {
        if (raw.isBlank()) return 0L
        raw.toLongOrNull()?.let { value ->
            return if (value > 10_000L) value else value * 1000L
        }
        if (raw.contains(":")) {
            val parts = raw.split(":").mapNotNull { it.toLongOrNull() }
            if (parts.size == 2) return (parts[0] * 60 + parts[1]) * 1000L
            if (parts.size == 3) return (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
        }
        return 0L
    }
}
