package com.sonara.music.di

import android.content.Context
import androidx.room.Room
import com.sonara.music.data.local.db.EqDao
import com.sonara.music.data.local.db.HistoryDao
import com.sonara.music.data.local.db.LyricsDao
import com.sonara.music.data.local.db.PlaylistDao
import com.sonara.music.data.local.db.SonaraDatabase
import com.sonara.music.data.local.db.TrackDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SonaraDatabase =
        Room.databaseBuilder(
            context,
            SonaraDatabase::class.java,
            "sonara.db"
        ).fallbackToDestructiveMigration().build()

    @Provides fun provideTrackDao(db: SonaraDatabase): TrackDao = db.trackDao()
    @Provides fun providePlaylistDao(db: SonaraDatabase): PlaylistDao = db.playlistDao()
    @Provides fun provideLyricsDao(db: SonaraDatabase): LyricsDao = db.lyricsDao()
    @Provides fun provideHistoryDao(db: SonaraDatabase): HistoryDao = db.historyDao()
    @Provides fun provideEqDao(db: SonaraDatabase): EqDao = db.eqDao()
}
