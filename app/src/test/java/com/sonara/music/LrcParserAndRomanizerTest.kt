package com.sonara.music

import com.sonara.music.data.lyrics.LrcParser
import com.sonara.music.data.lyrics.LyricsFormat
import com.sonara.music.data.lyrics.ScriptRomanizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserAndRomanizerTest {

    @Test
    fun parsesSyncedLrcAndFindsActiveLine() {
        val raw = """
            [00:05.50]First line
            [00:12.00]Second line
            [01:02.25]Third line
        """.trimIndent()

        val doc = LrcParser.parse("yt:1", raw, "LRCLIB")
        assertEquals(LyricsFormat.LRC, doc.format)
        assertEquals(3, doc.lines.size)
        assertEquals(5_500L, doc.lines[0].timestampMs)
        assertEquals(62_250L, doc.lines[2].timestampMs)
        assertEquals(-1, doc.activeLineIndexAt(1_000L))
        assertEquals(0, doc.activeLineIndexAt(6_000L))
        assertEquals(1, doc.activeLineIndexAt(20_000L))
        assertEquals(2, doc.activeLineIndexAt(90_000L))
    }

    @Test
    fun parsesEnhancedWordByWordLrc() {
        val raw = "[00:10.00]<00:10.00>Hello <00:10.50>world <00:11.00>tonight"
        val doc = LrcParser.parse("yt:2", raw, "ENHANCED")
        assertEquals(LyricsFormat.ENHANCED_LRC, doc.format)
        assertEquals("Hello world tonight", doc.lines[0].text)
        assertEquals(3, doc.lines[0].words.size)
        assertEquals(10_500L, doc.lines[0].words[1].timestampMs)
    }

    @Test
    fun romanizesKoreanHangulAndJapaneseKana() {
        val ko = ScriptRomanizer.romanizeLine("사랑해요")
        assertNotNull(ko)
        assertTrue("Expected saranghaeyo, got $ko", ko!!.contains("sarang"))

        val jp = ScriptRomanizer.romanizeLine("しぬのがいいわ")
        assertNotNull(jp)
        assertEquals("shinunogaiiwa", jp)

        val en = ScriptRomanizer.romanizeLine("Round your city round the clock")
        assertNull(en)
    }
}
