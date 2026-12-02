package com.sonara.music.data.importer

import com.sonara.music.domain.model.ImportedTrackStub
import com.sonara.music.domain.model.MatchConfidence
import com.sonara.music.domain.model.Track
import kotlin.math.abs

object TrackMatcher {

    fun normalize(raw: String): String = raw
        .lowercase()
        .replace(Regex("""[\(\[](?:official|lyric|lyrics|audio|video|mv|hd|4k|remaster(?:ed)?|live|explicit)[^\)\]]*[\)\]]"""), " ")
        .replace(Regex("""\b(?:feat\.?|ft\.?|featuring)\b.*$"""), " ")
        .replace(Regex("""[^a-z0-9\u3040-\u30ff\u4e00-\u9fff\uac00-\ud7a3\s]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    fun scoreCandidate(stub: ImportedTrackStub, candidate: Track): Int {
        val targetTitle = normalize(stub.title)
        val candTitle = normalize(candidate.title)
        val targetArtist = normalize(stub.artist)
        val candArtist = normalize(candidate.artist)

        val titleSim = tokenJaccard(targetTitle, candTitle)
        val artistSim = if (targetArtist.isBlank()) {
            0.5
        } else {
            maxOf(
                tokenJaccard(targetArtist, candArtist),
                if (candTitle.contains(targetArtist) || candArtist.contains(targetArtist)) 0.85 else 0.0
            )
        }

        val durationBonus = if (stub.durationMs > 0L && candidate.durationMs > 0L) {
            val diffSec = abs(stub.durationMs - candidate.durationMs) / 1000L
            when {
                diffSec <= 4 -> 15
                diffSec <= 10 -> 8
                diffSec <= 20 -> 0
                else -> -12
            }
        } else 0

        val base = (titleSim * 60.0 + artistSim * 25.0).toInt() + durationBonus
        return base.coerceIn(0, 100)
    }

    fun confidenceFor(score: Int): MatchConfidence = when {
        score >= 65 -> MatchConfidence.HIGH
        score >= 35 -> MatchConfidence.LOW
        else -> MatchConfidence.NOT_FOUND
    }

    private fun tokenJaccard(a: String, b: String): Double {
        if (a.isBlank() || b.isBlank()) return 0.0
        if (a == b) return 1.0
        val setA = a.split(" ").filter { it.isNotBlank() }.toSet()
        val setB = b.split(" ").filter { it.isNotBlank() }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val intersection = setA.intersect(setB).size.toDouble()
        val union = setA.union(setB).size.toDouble()
        val jaccard = intersection / union
        val containsBoost = if (a.contains(b) || b.contains(a)) 0.2 else 0.0
        return (jaccard + containsBoost).coerceAtMost(1.0)
    }
}
