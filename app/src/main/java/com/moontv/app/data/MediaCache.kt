package com.moontv.app.data

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * 播放缓存：对 HLS 分片与普通视频统一使用 320MB LRU 缓存。
 * 倍速播放、回看和切换集数时可以直接命中缓存，明显减少卡顿。
 */
object MediaCache {
    private const val MAX_BYTES = 320L * 1024L * 1024L
    private var cache: SimpleCache? = null

    @Synchronized
    fun get(context: Context): SimpleCache {
        cache?.let { return it }
        val appContext = context.applicationContext
        val dir = File(appContext.cacheDir, "media_cache")
        val created = runCatching {
            SimpleCache(
                dir,
                LeastRecentlyUsedCacheEvictor(MAX_BYTES),
                StandaloneDatabaseProvider(appContext)
            )
        }.getOrElse {
            dir.deleteRecursively()
            SimpleCache(
                dir,
                LeastRecentlyUsedCacheEvictor(MAX_BYTES),
                StandaloneDatabaseProvider(appContext)
            )
        }
        cache = created
        return created
    }

    fun sizeBytes(context: Context): Long {
        return runCatching { get(context).cacheSpace }.getOrDefault(0L)
    }

    fun clear(context: Context) {
        runCatching {
            val simpleCache = get(context)
            simpleCache.keys.toList().forEach { simpleCache.removeResource(it) }
        }
    }
}
