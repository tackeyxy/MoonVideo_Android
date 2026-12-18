@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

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

    /**
     * 缓存初始化失败（索引损坏、数据库被占用等）时返回 null，播放器自动降级为无缓存直连，
     * 不让一次缓存异常演变成整个播放页崩溃。
     */
    @Synchronized
    fun getOrNull(context: Context): SimpleCache? {
        cache?.let { return it }
        val appContext = context.applicationContext
        val dir = File(appContext.cacheDir, "media_cache")
        val created = runCatching {
            val databaseProvider = StandaloneDatabaseProvider(appContext)
            SimpleCache(
                dir,
                LeastRecentlyUsedCacheEvictor(MAX_BYTES),
                databaseProvider
            )
        }.recoverCatching {
            // 缓存索引在 databases/ 下，单纯删除缓存目录清不掉它；必须走 SimpleCache.delete。
            val databaseProvider = StandaloneDatabaseProvider(appContext)
            runCatching { SimpleCache.delete(dir, databaseProvider) }
            SimpleCache(
                dir,
                LeastRecentlyUsedCacheEvictor(MAX_BYTES),
                databaseProvider
            )
        }.getOrNull()
        if (created != null) cache = created
        return created
    }

    fun get(context: Context): SimpleCache =
        getOrNull(context) ?: error("播放缓存暂不可用")

    fun sizeBytes(context: Context): Long {
        return runCatching { getOrNull(context)?.cacheSpace ?: 0L }.getOrDefault(0L)
    }

    fun clear(context: Context) {
        runCatching {
            val simpleCache = getOrNull(context) ?: return
            simpleCache.keys.toList().forEach { simpleCache.removeResource(it) }
        }
    }
}
