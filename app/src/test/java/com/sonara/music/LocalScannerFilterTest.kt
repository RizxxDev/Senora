package com.sonara.music

import com.sonara.music.data.local.FolderFilterMode
import com.sonara.music.data.local.LocalMediaStoreScanner
import com.sonara.music.data.local.LocalScanConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalScannerFilterTest {

    @Test
    fun filtersVoiceNotesInBlacklistModeAndHonorsWhitelistMode() {
        val blacklistConfig = LocalScanConfig(
            filterMode = FolderFilterMode.BLACKLIST,
            folders = LocalScanConfig.DEFAULT_BLACKLIST_FOLDERS
        )
        assertFalse(
            LocalMediaStoreScanner.passesFolderFilter(
                "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes",
                blacklistConfig
            )
        )
        assertTrue(LocalMediaStoreScanner.passesFolderFilter("Music/FLAC/Frank Ocean", blacklistConfig))

        val whitelistConfig = LocalScanConfig(
            filterMode = FolderFilterMode.WHITELIST,
            folders = setOf("Music/FLAC")
        )
        assertTrue(LocalMediaStoreScanner.passesFolderFilter("Music/FLAC/Blonde", whitelistConfig))
        assertFalse(LocalMediaStoreScanner.passesFolderFilter("Download/Random", whitelistConfig))
    }

    @Test
    fun detectsAudioFormatsAccurately() {
        assertEquals("FLAC", LocalMediaStoreScanner.detectAudioFormat("audio/flac", "01_nights.flac"))
        assertEquals("WAV", LocalMediaStoreScanner.detectAudioFormat("audio/x-wav", "master.wav"))
        assertEquals("OPUS", LocalMediaStoreScanner.detectAudioFormat("audio/ogg", "track.opus"))
        assertEquals("M4A", LocalMediaStoreScanner.detectAudioFormat("audio/mp4", "song.m4a"))
        assertEquals("MP3", LocalMediaStoreScanner.detectAudioFormat("audio/mpeg", "classic.mp3"))
    }
}
