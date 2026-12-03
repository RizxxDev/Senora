package com.sonara.music.domain.model

import java.time.Instant
import java.time.ZoneId

data class StreakInfo(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val activeToday: Boolean
)

data class RecapSummary(
    val totalHours: Double,
    val totalPlays: Int,
    val localPercent: Int,
    val topArtist: String?,
    val topTrack: Track?,
    val personaTitle: String,
    val personaSubtitle: String,
    val streak: StreakInfo
)

object ListeningInsightsCalculator {

    fun calculateStreak(
        timestampsMs: List<Long>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StreakInfo {
        if (timestampsMs.isEmpty()) {
            return StreakInfo(currentStreakDays = 0, longestStreakDays = 0, activeToday = false)
        }

        val todayEpochDay = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate().toEpochDay()
        val activeDays = timestampsMs
            .map { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().toEpochDay() }
            .distinct()
            .sorted()

        val activeToday = todayEpochDay in activeDays

        // Longest consecutive day run
        var longest = 0
        var run = 0
        var prevDay: Long? = null
        for (day in activeDays) {
            run = if (prevDay != null && day == prevDay + 1L) run + 1 else 1
            if (run > longest) longest = run
            prevDay = day
        }

        // Current streak anchored at today (if active today) or yesterday (grace until end of today)
        val anchorDay = when {
            activeToday -> todayEpochDay
            (todayEpochDay - 1L) in activeDays -> todayEpochDay - 1L
            else -> null
        }

        val current = if (anchorDay == null) {
            0
        } else {
            val daySet = activeDays.toHashSet()
            var count = 0
            var cursor = anchorDay
            while (cursor in daySet) {
                count++
                cursor -= 1L
            }
            count
        }

        return StreakInfo(
            currentStreakDays = current,
            longestStreakDays = longest,
            activeToday = activeToday
        )
    }

    fun buildRecap(stats: ListeningStats, streak: StreakInfo): RecapSummary {
        val totalHours = stats.totalListenedMs / 3_600_000.0
        val localPct = if (stats.totalPlays > 0) {
            ((stats.localPlays * 100) / stats.totalPlays).coerceIn(0, 100)
        } else 0

        val (personaTitle, personaSubtitle) = when {
            stats.totalPlays < 5 -> "Pendengar Baru" to "Mulai putar musik favoritmu untuk membentuk profil dengar."
            localPct >= 75 -> "Audiophile Lokal" to "Kamu lebih memilih koleksi lossless & file pribadi di HP."
            localPct <= 25 -> "Penjelajah Streaming" to "Selalu menemukan musik baru lintas YouTube, SoundCloud, & Bandcamp."
            streak.currentStreakDays >= 7 -> "Pendengar Konsisten" to "Musik jadi bagian tak terpisahkan dari rutinitas harianmu."
            else -> "Kolektor Hybrid" to "Seimbang antara pustaka lokal dan eksplorasi streaming."
        }

        return RecapSummary(
            totalHours = totalHours,
            totalPlays = stats.totalPlays,
            localPercent = localPct,
            topArtist = stats.topArtists.firstOrNull()?.artist,
            topTrack = stats.topTracks.firstOrNull()?.track,
            personaTitle = personaTitle,
            personaSubtitle = personaSubtitle,
            streak = streak
        )
    }
}
