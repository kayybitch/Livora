package com.example.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(UnstableApi::class)
class LivoraMediaCache(context: Context) {

    private val cacheDir = File(context.cacheDir, "livora_media_cache")
    private val maxCacheBytes = 250L * 1024L * 1024L // 250 MB LRU stream cache
    private val databaseProvider = StandaloneDatabaseProvider(context.applicationContext)

    val simpleCache: SimpleCache by lazy {
        SimpleCache(
            cacheDir,
            LeastRecentlyUsedCacheEvictor(maxCacheBytes),
            databaseProvider
        )
    }

    fun createCacheDataSourceFactory(upstreamFactory: DataSource.Factory): DataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        runCatching { simpleCache.cacheSpace }.getOrDefault(0L)
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        runCatching {
            simpleCache.keys.toList().forEach { key ->
                simpleCache.removeResource(key)
            }
        }
    }
}
