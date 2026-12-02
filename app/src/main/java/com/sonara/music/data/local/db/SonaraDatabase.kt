package com.sonara.music.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        LyricsCacheEntity::class,
        PlayHistoryEntity::class,
        EqPresetEntity::class,
        AudioDeviceProfileEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class SonaraDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun historyDao(): HistoryDao
    abstract fun eqDao(): EqDao
}
