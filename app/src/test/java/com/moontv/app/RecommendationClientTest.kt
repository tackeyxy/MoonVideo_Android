package com.moontv.app

import com.moontv.app.data.ChartGenre
import com.moontv.app.data.MovieCategory
import com.moontv.app.data.MovieRegion
import com.moontv.app.data.RecommendationCache
import com.moontv.app.data.RecommendationClient
import com.moontv.app.data.RecommendationException
import com.moontv.app.data.RecommendationFeed
import com.moontv.app.data.RecommendationItem
import com.moontv.app.data.RecommendationPage
import com.moontv.app.data.RecommendationQuery
import com.moontv.app.data.ShowType
import com.moontv.app.data.TvType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class RecommendationClientTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun client(retryDelayMs: (Int) -> Long = { 0L }) = RecommendationClient(
        client = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build(),
        recentHotBaseUrl = server.url("/rexxar/api/v2/subject/recent_hot").toString(),
        chartUrl = server.url("/j/chart/top_list").toString(),
        retryDelayMs = retryDelayMs
    )

    @Test
    fun `movie recent hot sends filters and parses items`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "category": "豆瓣高分",
                  "type": "华语",
                  "total": 25,
                  "items": [
                    {
                      "id": "35811064",
                      "title": "欢迎来龙餐馆",
                      "pic": {"large": "https://img3.doubanio.com/large.jpg"},
                      "rating": {"count": 1000, "max": 10, "star_count": 4.5, "value": 8.7},
                      "card_subtitle": "2026 / 中国大陆 / 剧情 战争 / 文牧野 / 沈腾 蒋奇明",
                      "is_new": false,
                      "episodes_info": ""
                    },
                    {
                      "id": "2",
                      "title": "新片",
                      "pic": {"normal": "https://img9.doubanio.com/normal.jpg"},
                      "rating": {"value": 0},
                      "card_subtitle": "2026 / 日本 / 动画",
                      "is_new": true,
                      "episodes_info": ""
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val page = client().fetch(
            RecommendationQuery(
                feed = RecommendationFeed.Movie(MovieCategory.HIGH_RATED, MovieRegion.CHINESE),
                start = 12,
                limit = 2
            )
        )

        val request = server.takeRequest()
        assertEquals("/rexxar/api/v2/subject/recent_hot/movie", request.requestUrl?.encodedPath)
        assertEquals("12", request.requestUrl?.queryParameter("start"))
        assertEquals("2", request.requestUrl?.queryParameter("limit"))
        assertEquals("豆瓣高分", request.requestUrl?.queryParameter("category"))
        assertEquals("华语", request.requestUrl?.queryParameter("type"))
        assertEquals("https://movie.douban.com", request.getHeader("Origin"))
        assertEquals("https://movie.douban.com/explore", request.getHeader("Referer"))
        assertTrue(request.getHeader("User-Agent").orEmpty().contains("Chrome"))

        assertEquals(25, page.total)
        assertTrue(page.hasMore)
        assertEquals(2, page.items.size)
        val first = page.items.first()
        assertEquals("欢迎来龙餐馆", first.title)
        assertEquals("8.7", first.ratingText)
        assertEquals("2026", first.year)
        assertEquals(listOf("中国大陆"), first.regions)
        assertEquals(listOf("剧情", "战争"), first.genres)
        assertFalse(first.isSeries)
        assertEquals("新片", page.items[1].badge)
    }

    @Test
    fun `tv animation uses tv category and series metadata`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "total": 34,
                  "items": [
                    {
                      "id": "35170007",
                      "title": "雪中悍刀行",
                      "pic": {"large": "https://img3.doubanio.com/large.jpg"},
                      "rating": {"value": 0},
                      "card_subtitle": "2026 / 中国大陆 / 剧情 动作 动画 / 导演 / 演员",
                      "is_new": true,
                      "episodes_info": "更新至4集"
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val page = client().fetch(
            RecommendationQuery(
                feed = RecommendationFeed.Tv(TvType.ANIMATION),
                start = 0,
                limit = 1
            )
        )

        val request = server.takeRequest()
        assertEquals("/rexxar/api/v2/subject/recent_hot/tv", request.requestUrl?.encodedPath)
        assertEquals("tv", request.requestUrl?.queryParameter("category"))
        assertEquals("tv_animation", request.requestUrl?.queryParameter("type"))
        assertEquals("https://movie.douban.com/tv/", request.getHeader("Referer"))

        val item = page.items.single()
        assertTrue(item.isSeries)
        assertEquals("剧集", item.kindLabel)
        assertEquals("更新至4集", item.badge)
        assertEquals(34, page.total)
        assertTrue(page.hasMore)
    }

    @Test
    fun `show uses show category and foreign show type`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"total": 1, "items": []}"""))

        client().fetch(
            RecommendationQuery(
                feed = RecommendationFeed.Show(ShowType.FOREIGN),
                start = 0,
                limit = 1
            )
        )

        val request = server.takeRequest()
        assertEquals("/rexxar/api/v2/subject/recent_hot/tv", request.requestUrl?.encodedPath)
        assertEquals("show", request.requestUrl?.queryParameter("category"))
        assertEquals("show_foreign", request.requestUrl?.queryParameter("type"))
    }

    @Test
    fun `chart uses genre interval and parses rank`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                [
                  {
                    "id": "1296141",
                    "title": "控方证人",
                    "cover_url": "https://img3.doubanio.com/cover.jpg",
                    "release_date": "1957-12-17",
                    "regions": ["美国"],
                    "types": ["剧情", "犯罪", "悬疑"],
                    "score": "9.6",
                    "vote_count": 500000,
                    "rank": 1
                  },
                  {
                    "id": "2",
                    "title": "第二部",
                    "cover_url": "",
                    "release_date": "2020",
                    "regions": [],
                    "types": ["悬疑"],
                    "score": "8.5",
                    "rank": 13
                  }
                ]
                """.trimIndent()
            )
        )

        val page = client().fetch(
            RecommendationQuery(
                feed = RecommendationFeed.Chart(ChartGenre.SUSPENSE),
                start = 12,
                limit = 2
            )
        )

        val request = server.takeRequest()
        assertEquals("/j/chart/top_list", request.requestUrl?.encodedPath)
        assertEquals("10", request.requestUrl?.queryParameter("type"))
        assertEquals("100:90", request.requestUrl?.queryParameter("interval_id"))
        assertEquals("", request.requestUrl?.queryParameter("action"))
        assertEquals("12", request.requestUrl?.queryParameter("start"))
        assertEquals("2", request.requestUrl?.queryParameter("limit"))
        assertEquals("XMLHttpRequest", request.getHeader("X-Requested-With"))
        assertTrue(request.getHeader("Referer").orEmpty().contains("type=10"))
        assertTrue(request.getHeader("Referer").orEmpty().contains("type_name=%E6%82%AC%E7%96%91"))

        assertEquals(2, page.items.size)
        assertEquals("TOP 1", page.items.first().badge)
        assertEquals("9.6", page.items.first().ratingText)
        assertEquals("", page.items.first().year)
        assertTrue(page.items.first().metaLine.startsWith("美国 ·"))
        assertEquals(listOf("剧情", "犯罪", "悬疑"), page.items.first().genres)
        assertTrue(page.hasMore)
    }

    @Test
    fun `chart partial page marks no more data`() = runBlocking {
        server.enqueue(MockResponse().setBody("""[{"id":"1","title":"唯一","rank":1}]"""))

        val page = client().fetch(
            RecommendationQuery(
                feed = RecommendationFeed.Chart(ChartGenre.DRAMA),
                start = 0,
                limit = 2
            )
        )

        assertEquals(1, page.items.size)
        assertFalse(page.hasMore)
    }

    @Test
    fun `server failure retries then succeeds`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(
            MockResponse().setBody(
                """{"total":1,"items":[{"id":"1","title":"重试成功","card_subtitle":"2026 / 中国大陆 / 剧情"}]}"""
            )
        )

        val page = client(retryDelayMs = { 0L }).fetch(
            RecommendationQuery(
                feed = RecommendationFeed.Movie(MovieCategory.HOT, MovieRegion.ALL),
                limit = 1
            )
        )

        assertEquals("重试成功", page.items.single().title)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `malformed payload fails with parse message`() = runBlocking {
        server.enqueue(MockResponse().setBody("not-json"))

        val error = runCatching {
            client().fetch(
                RecommendationQuery(
                    feed = RecommendationFeed.Movie(MovieCategory.HOT, MovieRegion.ALL)
                )
            )
        }.exceptionOrNull()

        assertTrue(error is RecommendationException)
        assertTrue(error?.message.orEmpty().contains("解析"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `cancelling coroutine cancels slow recommendation request`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setBody("""{"total":0,"items":[]}""")
                .setHeadersDelay(5, TimeUnit.SECONDS)
        )
        val job = launch(Dispatchers.Default) {
            client().fetch(
                RecommendationQuery(
                    feed = RecommendationFeed.Movie(MovieCategory.HOT, MovieRegion.ALL)
                )
            )
        }
        assertNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        delay(50)
        withTimeout(2_000) {
            job.cancelAndJoin()
        }
        assertTrue(job.isCancelled)
    }

    @Test
    fun `cache honors ttl exposes stale entry and evicts least recently used`() {
        val cache = RecommendationCache(ttlMs = 1_000L, maxEntries = 2)
        val page = RecommendationPage(
            items = listOf(RecommendationItem(id = "1", title = "片", poster = "")),
            total = 1
        )

        cache.put("a", page, now = 100L)
        assertEquals(page, cache.getFresh("a", now = 1_100L))
        assertEquals(null, cache.getFresh("a", now = 1_101L))
        assertEquals(page, cache.getAny("a"))

        cache.put("b", page, now = 200L)
        cache.put("c", page, now = 300L)
        assertEquals(null, cache.getAny("a"))
        assertNotNull(cache.getAny("b"))
        assertNotNull(cache.getAny("c"))
    }
}
