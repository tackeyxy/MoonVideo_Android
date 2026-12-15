package com.moontv.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class SearchException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * 仅使用 API.TXT 中提供的搜索接口。
 * 接口需要通过 Cookie 传递访问口令，并且返回的是多线路聚合结果。
 */
object SearchRepository {
    private const val BASE_URL = "http://129.154.52.248:3000"
    private const val AUTH_COOKIE = "auth={\"role\":\"user\",\"password\":\"654321\"}"
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 12; 22011211C Build/SP1A.210812.016; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/95.0.4638.74 " +
            "Mobile Safari/537.36"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val cacheLock = Any()
    private val memoryCache = LinkedHashMap<String, List<MovieResult>>(8, 0.75f, true)

    private fun getCached(keyword: String): List<MovieResult>? = synchronized(cacheLock) {
        memoryCache[keyword]
    }

    private fun putCached(keyword: String, results: List<MovieResult>) = synchronized(cacheLock) {
        memoryCache[keyword] = results
        while (memoryCache.size > 10) {
            val eldest = memoryCache.entries.iterator()
            if (eldest.hasNext()) {
                eldest.next()
                eldest.remove()
            } else {
                break
            }
        }
    }

    /** 应用退出时释放内存中的搜索结果，再次启动不会残留旧数据。 */
    fun clearMemoryCache() = synchronized(cacheLock) {
        memoryCache.clear()
    }

    suspend fun search(query: String): List<MovieResult> = withContext(Dispatchers.IO) {
        val keyword = query.trim().replace(Regex("\\s+"), " ")
        if (keyword.isBlank()) return@withContext emptyList()

        getCached(keyword)?.let { return@withContext it }

        val url = BASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("api/search")
            .addQueryParameter("q", keyword)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("X-Requested-With", "com.moontv.app")
            .header("Referer", "$BASE_URL/search")
            .header("Cookie", AUTH_COOKIE)
            .header("User-Agent", USER_AGENT)
            .build()

        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val error = SearchException(
                            when (response.code) {
                                401, 403 -> "访问口令已失效（HTTP ${response.code}）"
                                in 500..599 -> "接口繁忙（HTTP ${response.code}），请稍后重试"
                                else -> "搜索失败（HTTP ${response.code}）"
                            }
                        )
                        if (response.code in 500..599 && attempt < 2) {
                            lastError = error
                            return@use
                        }
                        throw error
                    }
                    val body = response.body?.bytes()?.toString(Charsets.UTF_8)
                        ?: throw SearchException("接口返回为空")
                    val parsed = try {
                        json.decodeFromString<SearchResponse>(body)
                    } catch (e: Exception) {
                        throw SearchException("数据解析失败，请稍后重试", e)
                    }
                    val results = parsed.results.filter { it.title.isNotBlank() && it.episodes.isNotEmpty() }
                    putCached(keyword, results)
                    return@withContext results
                }
            } catch (e: SearchException) {
                if (e.message?.contains("HTTP 5") == true && attempt < 2) {
                    lastError = e
                } else {
                    throw e
                }
            } catch (e: IOException) {
                lastError = SearchException("网络连接失败，请检查网络后重试", e)
            } catch (e: Exception) {
                throw SearchException("搜索失败：${e.message ?: "未知错误"}", e)
            }
            if (attempt < 2) delay(700L * (attempt + 1))
        }
        throw lastError ?: SearchException("网络连接失败，请稍后重试")
    }
}

/**
 * 搜索历史只保存在内存中：应用进程退出后搜索框和历史都会自动清空。
 */
object SearchHistory {
    private val _items = MutableStateFlow<List<String>>(emptyList())
    val items: StateFlow<List<String>> = _items.asStateFlow()

    fun add(keyword: String) {
        val value = keyword.trim()
        if (value.isBlank()) return
        val next = buildList {
            add(value)
            addAll(_items.value.filterNot { it == value })
        }.take(10)
        _items.value = next
    }

    fun clear() {
        _items.value = emptyList()
    }
}
