package com.sonara.music.data.lyrics

/**
 * Detects instrumental breaks (intro or mid-song gaps >= 5 seconds between synced lines)
 * and returns normalized progress (0f..1f) for Apple Music-style pulsing interlude dots.
 */
fun findInstrumentalInterludeProgress(
    lines: List<LyricLine>,
    positionMs: Long
): Float? {
    if (lines.isEmpty()) return null

    val firstTs = lines.first().timestampMs
    if (positionMs < firstTs && firstTs >= 4_000L) {
        return (positionMs.coerceAtLeast(0L).toFloat() / firstTs.toFloat()).coerceIn(0f, 1f)
    }

    for (i in 0 until lines.lastIndex) {
        val currentTs = lines[i].timestampMs
        val nextTs = lines[i + 1].timestampMs
        val gap = nextTs - currentTs
        val interludeStart = currentTs + 2_500L
        if (gap >= 5_000L && positionMs in interludeStart until nextTs) {
            val denom = (nextTs - interludeStart).coerceAtLeast(1L)
            return ((positionMs - interludeStart).toFloat() / denom.toFloat()).coerceIn(0f, 1f)
        }
    }
    return null
}
