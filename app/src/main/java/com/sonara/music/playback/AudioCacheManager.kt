package com.sonara.music.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class AudioCacheManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cacheDir: File
        get() = File(context.cacheDir, "sonara_audio_cache").apply { mkdirs() }

    @Volatile
    private var simpleCache: SimpleCache? = null

    @Synchronized
    fun getCache(maxCacheMb: Int = 2048): SimpleCache {
        simpleCache?.let { return it }
        val evictor = LeastRecentlyUsedCacheEvictor(maxCacheMb.toLong() * 1024L * 1024L)
        val dbProvider = StandaloneDatabaseProvider(context)
        return SimpleCache(cacheDir, evictor, dbProvider).also { simpleCache = it }
    }

    fun currentCacheBytes(): Long =
        cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    suspend fun removeCachedResource(key: String) = withContext(Dispatchers.IO) {
        synchronized(this@AudioCacheManager) {
            runCatching { simpleCache?.removeResource(key) }
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        synchronized(this@AudioCacheManager) {
            runCatching {
                simpleCache?.keys?.toList()?.forEach { key ->
                    simpleCache?.removeResource(key)
                }
            }
        }
    }

    @Synchronized
    fun release() {
        runCatching { simpleCache?.release() }
        simpleCache = null
    }
}
