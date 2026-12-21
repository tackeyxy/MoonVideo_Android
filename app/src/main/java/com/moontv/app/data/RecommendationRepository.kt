package com.moontv.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class RecommendationException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal class RecommendationClient(
    private val client: OkHttpClient = Network.recommendation,
    recentHotBaseUrl: String = "https://m.douban.com/rexxar/api/v2/subject/recent_hot",
    chartUrl: String = "https://movie.douban.com/j/chart/top_list",
    private val retryDelayMs: (Int) -> Long = { attempt -> 500L * (attempt + 1) },
    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }
) {
    private val normalizedRecentHotBase = recentHotBaseUrl.trim().trimEnd('/')
    private val normalizedChartUrl = chartUrl.trim()

    suspend fun fetch(query: RecommendationQuery): RecommendationPage = withContext(Dispatchers.IO) {
        val request = buildRequest(query)
        var lastFailure: RecommendationException? = null

        for (attempt in 0..2) {
            coroutineContext.ensureActive()
            try {
                executeCancellable(request).use { response ->
                    if (!response.isSuccessful) {
                        val code = response.code
                        val error = RecommendationException(
                            when (code) {
                                429 -> "推荐服务请求过于频繁（HTTP 429），请稍后重试"
                                in 500..599 -> "推荐服务暂时不可用（HTTP $code），请稍后重试"
                                else -> "推荐加载失败（HTTP $code）"
                            }
                        )
                        if (code in 500..599 && attempt < 2) {
                            lastFailure = error
                        } else {
                            throw error
                        }
                    } else {
                        val body = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty()
                        if (body.isBlank()) throw RecommendationException("推荐接口返回为空")
                        return@withContext parseResponse(query, body)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RecommendationException) {
                if (e !== lastFailure) throw e
            } catch (e: IOException) {
                val error = RecommendationException("网络连接失败，请检查网络后重试", e)
                if (attempt == 2) throw error
                lastFailure = error
            } catch (e: Exception) {
                throw RecommendationException("推荐加载失败：${e.message ?: "未知错误"}", e)
            }
            coroutineContext.ensureActive()
            if (attempt < 2) delay(retryDelayMs(attempt))
        }
        throw lastFailure ?: RecommendationException("推荐加载失败，请稍后重试")
    }

    private fun parseResponse(query: RecommendationQuery, body: String): RecommendationPage =
        when (val feed = query.feed) {
            is RecommendationFeed.Movie -> parseRecentHot(query, body) { item ->
                item.toRecommendationItem(isSeries = false, kindLabel = "电影")
            }

            is RecommendationFeed.Tv -> parseRecentHot(query, body) { item ->
                item.toRecommendationItem(isSeries = true, kindLabel = "剧集")
            }

            is RecommendationFeed.Show -> parseRecentHot(query, body) { item ->
                item.toRecommendationItem(isSeries = true, kindLabel = "综艺")
            }

            is RecommendationFeed.Chart -> {
                val raw = try {
                    json.decodeFromString<List<DoubanChartItem>>(body)
                } catch (e: Exception) {
                    throw RecommendationException("推荐数据解析失败，请稍后重试", e)
                }
                val items = raw.mapNotNull { it.toRecommendationItem() }
                    .distinctBy { it.stableKey }
                RecommendationPage(
                    items = items.take(query.safeLimit),
                    start = query.safeStart,
                    limit = query.safeLimit,
                    total = 0,
                    hasMore = raw.size >= query.safeLimit
                )
            }
        }

    private fun parseRecentHot(
        query: RecommendationQuery,
        body: String,
        mapper: (DoubanRecentHotItem) -> RecommendationItem?
    ): RecommendationPage {
        val parsed = try {
            json.decodeFromString<DoubanRecentHotResponse>(body)
        } catch (e: Exception) {
            throw RecommendationException("推荐数据解析失败，请稍后重试", e)
        }
        val fetched = parsed.items.size
        val items = parsed.items.mapNotNull(mapper).distinctBy { it.stableKey }
        return RecommendationPage(
            items = items.take(query.safeLimit),
            start = query.safeStart,
            limit = query.safeLimit,
            total = parsed.total.coerceAtLeast(fetched),
            hasMore = fetched >= query.safeLimit &&
                (parsed.total <= 0 || query.safeStart + fetched < parsed.total)
        )
    }

    private fun buildRequest(query: RecommendationQuery): Request =
        when (val feed = query.feed) {
            is RecommendationFeed.Movie -> recentHotRequest(
                path = "movie",
                start = query.safeStart,
                limit = query.safeLimit,
                category = feed.category.apiValue,
                type = feed.region.apiValue,
                referer = "https://movie.douban.com/explore"
            )

            is RecommendationFeed.Tv -> recentHotRequest(
                path = "tv",
                start = query.safeStart,
                limit = query.safeLimit,
                category = "tv",
                type = feed.type.apiValue,
                referer = "https://movie.douban.com/tv/"
            )

            is RecommendationFeed.Show -> recentHotRequest(
                path = "tv",
                start = query.safeStart,
                limit = query.safeLimit,
                category = "show",
                type = feed.type.apiValue,
                referer = "https://movie.douban.com/tv/"
            )

            is RecommendationFeed.Chart -> {
                val url = normalizedChartUrl.toHttpUrl().newBuilder()
                    .addQueryParameter("type", feed.genre.id)
                    .addQueryParameter("interval_id", "100:90")
                    .addQueryParameter("action", "")
                    .addQueryParameter("start", query.safeStart.toString())
                    .addQueryParameter("limit", query.safeLimit.toString())
                    .build()
                val typeName = URLEncoder.encode(feed.genre.label, "UTF-8")
                Request.Builder()
                    .url(url)
                    .header("Accept", "*/*")
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .header(
                        "Referer",
                        "https://movie.douban.com/typerank?type_name=$typeName" +
                            "&type=${feed.genre.id}&interval_id=100:90&action="
                    )
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("User-Agent", Network.BROWSER_USER_AGENT)
                    .build()
            }
        }

    private fun recentHotRequest(
        path: String,
        start: Int,
        limit: Int,
        category: String,
        type: String,
        referer: String
    ): Request {
        val url = "$normalizedRecentHotBase/$path".toHttpUrl().newBuilder()
            .addQueryParameter("start", start.toString())
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("category", category)
            .addQueryParameter("type", type)
            .build()
        return Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .header("Origin", "https://movie.douban.com")
            .header("Referer", referer)
            .header("User-Agent", Network.BROWSER_USER_AGENT)
            .build()
    }

    private suspend fun executeCancellable(request: Request): Response =
        suspendCancellableCoroutine { continuation ->
            val call: Call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resume(response)
                    } else {
                        response.close()
                    }
                }
            })
        }
}

internal class RecommendationCache(
    private val ttlMs: Long = 5 * 60 * 1000L,
    private val maxEntries: Int = 24
) {
    private data class Entry(val page: RecommendationPage, val savedAt: Long)

    private val lock = Any()
    private val entries = object : LinkedHashMap<String, Entry>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > maxEntries
    }

    fun getFresh(key: String, now: Long): RecommendationPage? = synchronized(lock) {
        entries[key]?.takeIf { now - it.savedAt <= ttlMs }?.page
    }

    fun getAny(key: String): RecommendationPage? = synchronized(lock) {
        entries[key]?.page
    }

    fun put(key: String, page: RecommendationPage, now: Long) = synchronized(lock) {
        entries[key] = Entry(page, now)
    }

    fun clear() = synchronized(lock) {
        entries.clear()
    }
}

/**
 * 首页豆瓣推荐入口：内存 LRU + 5 分钟 TTL；网络失败时回退到同筛选条件的旧缓存。
 */
object RecommendationRepository {
    private val client = RecommendationClient()
    private val cache = RecommendationCache()

    suspend fun load(
        query: RecommendationQuery,
        forceRefresh: Boolean = false
    ): RecommendationPage {
        val key = query.cacheKey
        if (!forceRefresh) {
            cache.getFresh(key, System.currentTimeMillis())?.let { return it }
        }
        return try {
            val page = client.fetch(query)
            cache.put(key, page.copy(fromCache = false), System.currentTimeMillis())
            page
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            cache.getAny(key)?.copy(fromCache = true) ?: throw e
        }
    }

    fun clearMemoryCache() = cache.clear()
}
