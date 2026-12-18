package com.moontv.app.data

import com.moontv.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class SearchException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * 搜索接口客户端。
 * 接口需要通过 Cookie 传递访问口令，并且返回的是多线路聚合结果。
 */
internal class SearchClient(
    baseUrl: String,
    authCookie: String,
    private val client: OkHttpClient = Network.api,
    private val retryDelayMs: (Int) -> Long = { attempt -> 700L * (attempt + 1) },
    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }
) {
    private val normalizedBaseUrl = baseUrl.trim().trimEnd('/')
    private val normalizedCookie = authCookie.trim()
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

        if (normalizedCookie.isBlank()) {
            throw SearchException("未配置搜索接口访问口令，请在 moonvideo.properties 中设置 apiCookie")
        }
        if (normalizedBaseUrl.isBlank()) {
            throw SearchException("未配置搜索接口地址，请在 moonvideo.properties 中设置 apiBase")
        }

        val url = normalizedBaseUrl.toHttpUrl().newBuilder()
            .addPathSegments("api/search")
            .addQueryParameter("q", keyword)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("X-Requested-With", "com.moontv.app")
            .header("Referer", "$normalizedBaseUrl/search")
            .header("Cookie", normalizedCookie)
            .header("User-Agent", Network.USER_AGENT)
            .build()

        var lastError: Exception? = null
        repeat(3) { attempt ->
            coroutineContext.ensureActive()
            try {
                executeCancellable(request).use { response ->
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
            } catch (e: CancellationException) {
                throw e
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
            coroutineContext.ensureActive()
            if (attempt < 2) delay(retryDelayMs(attempt))
        }
        throw lastError ?: SearchException("网络连接失败，请稍后重试")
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

/**
 * 应用级搜索入口：配置来自 BuildConfig，网络客户端与图片/接口层复用 [Network.api]。
 */
object SearchRepository {
    private val client = SearchClient(
        baseUrl = Network.apiBaseUrl,
        authCookie = BuildConfig.API_COOKIE,
        client = Network.api
    )

    fun clearMemoryCache() = client.clearMemoryCache()

    suspend fun search(query: String): List<MovieResult> = client.search(query)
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
