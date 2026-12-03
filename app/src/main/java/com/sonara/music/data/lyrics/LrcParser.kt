package com.sonara.music.data.lyrics

data class LyricWord(
    val timestampMs: Long,
    val text: String
)

data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val romanized: String? = null,
    val translated: String? = null
) {
    /**
     * Computes deterministic word-by-word progress (0f..1f) for Enhanced LRC karaoke rendering.
     */
    fun activeWordProgressAt(positionMs: Long, nextLineTimestampMs: Long?): List<Float> {
        if (words.isEmpty()) return emptyList()
        return words.indices.map { i ->
            val start = words[i].timestampMs
            val end = if (i + 1 < words.size) {
                words[i + 1].timestampMs
            } else {
                nextLineTimestampMs?.takeIf { it > start } ?: (start + 900L)
            }
            val duration = (end - start).coerceAtLeast(1L)
            when {
                positionMs < start -> 0f
                positionMs >= end -> 1f
                else -> ((positionMs - start).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            }
        }
    }
}

enum class LyricsFormat {
    PLAIN,
    LRC,
    ENHANCED_LRC
}

data class LyricsDocument(
    val trackId: String,
    val provider: String,
    val format: LyricsFormat,
    val lines: List<LyricLine>,
    val translatedLang: String? = null
) {
    val isSynced: Boolean
        get() = format == LyricsFormat.LRC || format == LyricsFormat.ENHANCED_LRC

    fun activeLineIndexAt(positionMs: Long): Int {
        if (!isSynced || lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            if (positionMs >= lines[i].timestampMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}

object LrcParser {
    private val LINE_TIMESTAMP_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TIMESTAMP_REGEX = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>""")

    fun parse(
        trackId: String,
        rawContent: String,
        provider: String,
        romanizedLines: List<String>? = null,
        translatedLines: List<String>? = null,
        translatedLang: String? = null
    ): LyricsDocument {
        val rawLines = rawContent.lines()
        val parsedSynced = mutableListOf<LyricLine>()
        var hasWordTimings = false

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val matches = LINE_TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) continue

            val body = trimmed.replace(LINE_TIMESTAMP_REGEX, "").trim()
            if (body.isEmpty()) continue

            val wordMatches = WORD_TIMESTAMP_REGEX.findAll(body).toList()
            val words = mutableListOf<LyricWord>()
            val cleanText = if (wordMatches.isNotEmpty()) {
                hasWordTimings = true
                for (i in wordMatches.indices) {
                    val m = wordMatches[i]
                    val start = m.range.last + 1
                    val end = if (i + 1 < wordMatches.size) wordMatches[i + 1].range.first else body.length
                    val segment = body.substring(start, end)
                    if (segment.isNotBlank()) {
                        words += LyricWord(
                            timestampMs = toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3]),
                            text = segment
                        )
                    }
                }
                body.replace(WORD_TIMESTAMP_REGEX, "").replace(Regex("\\s+"), " ").trim()
            } else {
                body
            }

            for (m in matches) {
                val ts = toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                parsedSynced += LyricLine(timestampMs = ts, text = cleanText, words = words)
            }
        }

        val format: LyricsFormat
        val baseLines = if (parsedSynced.isNotEmpty()) {
            format = if (hasWordTimings) LyricsFormat.ENHANCED_LRC else LyricsFormat.LRC
            parsedSynced.sortedBy { it.timestampMs }
        } else {
            format = LyricsFormat.PLAIN
            rawLines
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, line -> LyricLine(timestampMs = idx * 3000L, text = line) }
        }

        val enriched = baseLines.mapIndexed { idx, line ->
            line.copy(
                romanized = romanizedLines?.getOrNull(idx)?.takeIf { it.isNotBlank() },
                translated = translatedLines?.getOrNull(idx)?.takeIf { it.isNotBlank() }
            )
        }

        return LyricsDocument(
            trackId = trackId,
            provider = provider,
            format = format,
            lines = enriched,
            translatedLang = translatedLang
        )
    }

    private fun toMillis(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val ms = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return min * 60_000L + sec * 1_000L + ms
    }
}
