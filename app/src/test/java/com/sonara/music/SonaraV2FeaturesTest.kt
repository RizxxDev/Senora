package com.sonara.music

import androidx.compose.ui.graphics.Color
import com.sonara.music.alarm.MusicAlarm
import com.sonara.music.alarm.MusicAlarmCalculator
import com.sonara.music.data.lyrics.LyricLine
import com.sonara.music.data.lyrics.findInstrumentalInterludeProgress
import com.sonara.music.domain.model.ListeningInsightsCalculator
import com.sonara.music.domain.model.ListeningStats
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.TopArtistStat
import com.sonara.music.domain.model.TopTrackStat
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.theme.buildDynamicColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Calendar
import java.util.TimeZone

class SonaraV2FeaturesTest {

    @Test
    fun calculatesCurrentAndLongestListeningStreaksAccurately() {
        val zone = ZoneId.of("Asia/Jakarta")
        fun ts(year: Int, month: Int, day: Int, hour: Int = 12): Long =
            LocalDateTime.of(year, month, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

        val empty = ListeningInsightsCalculator.calculateStreak(emptyList(), ts(2026, 12, 3), zone)
        assertEquals(0, empty.currentStreakDays)
        assertEquals(0, empty.longestStreakDays)
        assertFalse(empty.activeToday)

        // Historical 4-day streak (Nov 10..13), gap, then current 3-day streak (Dec 1..3)
        val timestamps = listOf(
            ts(2026, 11, 10), ts(2026, 11, 11), ts(2026, 11, 12), ts(2026, 11, 13),
            ts(2026, 12, 1, 9), ts(2026, 12, 1, 21),
            ts(2026, 12, 2),
            ts(2026, 12, 3)
        )
        val streak = ListeningInsightsCalculator.calculateStreak(timestamps, ts(2026, 12, 3, 20), zone)
        assertEquals(3, streak.currentStreakDays)
        assertEquals(4, streak.longestStreakDays)
        assertTrue(streak.activeToday)

        // Broken streak if now is Dec 5
        val broken = ListeningInsightsCalculator.calculateStreak(timestamps, ts(2026, 12, 5, 10), zone)
        assertEquals(0, broken.currentStreakDays)
        assertEquals(4, broken.longestStreakDays)
        assertFalse(broken.activeToday)
    }

    @Test
    fun buildsRecapPersonaFromStatsAndStreak() {
        val sampleTrack = Track(
            id = "local:1",
            sourceType = SourceType.LOCAL,
            externalId = "1",
            title = "Nights",
            artist = "Frank Ocean",
            durationMs = 307_000L,
            audioFormat = "FLAC"
        )
        val stats = ListeningStats(
            totalListenedMs = 7_200_000L,
            totalPlays = 20,
            localPlays = 18,
            streamingPlays = 2,
            topTracks = listOf(TopTrackStat(sampleTrack, 12, 3_600_000L)),
            topArtists = listOf(TopArtistStat("Frank Ocean", 15, 4_500_000L))
        )
        val streak = ListeningInsightsCalculator.calculateStreak(emptyList())
        val recap = ListeningInsightsCalculator.buildRecap(stats, streak)
        assertEquals(90, recap.localPercent)
        assertEquals("Audiophile Lokal", recap.personaTitle)
        assertEquals("Frank Ocean", recap.topArtist)
        assertEquals("Nights", recap.topTrack?.title)
    }

    @Test
    fun detectsInstrumentalInterludeBreaksProperly() {
        val lines = listOf(
            LyricLine(timestampMs = 6_000L, text = "Intro ended"),
            LyricLine(timestampMs = 9_000L, text = "Short gap next"),
            LyricLine(timestampMs = 17_000L, text = "After long instrumental break")
        )

        // Intro interlude before 6s
        val intro = findInstrumentalInterludeProgress(lines, 3_000L)
        assertNotNull(intro)
        assertEquals(0.5f, intro!!, 0.01f)

        // Short 3s gap between 6s and 9s -> should NOT trigger dots
        assertNull(findInstrumentalInterludeProgress(lines, 7_500L))

        // Long 8s gap between 9s and 17s -> dots appear after 9s + 2.5s = 11.5s
        assertNull(findInstrumentalInterludeProgress(lines, 10_000L))
        val midBreak = findInstrumentalInterludeProgress(lines, 14_000L)
        assertNotNull(midBreak)
        assertTrue(midBreak!! in 0f..1f)
    }

    @Test
    fun computesNextMusicAlarmTriggerCorrectly() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 3, 10, 0, 0) // Thursday
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // One-shot later today (11:30)
        val laterToday = MusicAlarm("a1", hour = 11, minute = 30, daysOfWeek = emptySet(), playlistId = "p1", playlistName = "Morning")
        val trigLater = MusicAlarmCalculator.computeNextTriggerMillis(laterToday, now, tz)
        val calLater = Calendar.getInstance(tz).apply { timeInMillis = trigLater }
        assertEquals(Calendar.DECEMBER, calLater.get(Calendar.MONTH))
        assertEquals(3, calLater.get(Calendar.DAY_OF_MONTH))
        assertEquals(11, calLater.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, calLater.get(Calendar.MINUTE))

        // One-shot earlier time (07:00) -> rolls to tomorrow Dec 4
        val tomorrow = MusicAlarm("a2", hour = 7, minute = 0, daysOfWeek = emptySet(), playlistId = "p1", playlistName = "Morning")
        val trigTomorrow = MusicAlarmCalculator.computeNextTriggerMillis(tomorrow, now, tz)
        val calTomorrow = Calendar.getInstance(tz).apply { timeInMillis = trigTomorrow }
        assertEquals(4, calTomorrow.get(Calendar.DAY_OF_MONTH))

        // Weekly alarm only on Saturday (Dec 5)
        val saturdayOnly = MusicAlarm("a3", hour = 8, minute = 15, daysOfWeek = setOf(Calendar.SATURDAY), playlistId = "p1", playlistName = "Weekend")
        val trigSat = MusicAlarmCalculator.computeNextTriggerMillis(saturdayOnly, now, tz)
        val calSat = Calendar.getInstance(tz).apply { timeInMillis = trigSat }
        assertEquals(Calendar.SATURDAY, calSat.get(Calendar.DAY_OF_WEEK))
        assertEquals(5, calSat.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun dynamicColorSchemeHonorsAmoledAndLightModes() {
        val amoled = buildDynamicColorScheme(
            seedColor = Color(0xFF38BDF8),
            isDark = true,
            isAmoled = true,
            isNeutral = false
        )
        assertEquals(Color.Black, amoled.background)
        assertEquals(Color.Black, amoled.surface)

        val light = buildDynamicColorScheme(
            seedColor = Color(0xFFE879F9),
            isDark = false,
            isAmoled = false,
            isNeutral = false
        )
        assertTrue(light.background.red > 0.9f)
        assertEquals(Color.White, light.surface)
    }
}
