package com.moontv.app.data

import okhttp3.OkHttpClient
import com.moontv.app.BuildConfig
import java.util.concurrent.TimeUnit

object Network {
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 12; 22011211C Build/SP1A.210812.016; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/95.0.4638.74 " +
            "Mobile Safari/537.36"

    const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36"

    val apiBaseUrl: String get() = BuildConfig.API_BASE.trim().trimEnd('/')
    val apiReferer: String get() = "$apiBaseUrl/"

    val api: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val update: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    /** update.json 走代理/直连，单次超时更短，避免一个镜像卡住整次检查。 */
    val manifest: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    val download: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.MINUTES)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * 播放数据源复用连接池与 HTTP/2，HLS 分片请求不必反复握手；
     * 不设置 callTimeout，避免大分片在慢速网络下被整体超时打断。
     */
    val playback: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .connectionPool(okhttp3.ConnectionPool(8, 5, TimeUnit.MINUTES))
        .build()

    /** 豆瓣推荐接口无需口令，单独缩短超时，避免首页推荐长时间等待。 */
    val recommendation: OkHttpClient = api.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    val image: OkHttpClient = api.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request()
            val host = request.url.host
            val referer = when {
                host.contains("dytt") -> apiReferer
                host.contains("doubanio.com") -> "https://movie.douban.com/"
                else -> null
            }
            val builder = request.newBuilder()
            if (referer != null) builder.header("Referer", referer)
            if (host.contains("doubanio.com")) {
                builder.header("User-Agent", BROWSER_USER_AGENT)
            }
            chain.proceed(builder.build())
        }
        .build()
}
