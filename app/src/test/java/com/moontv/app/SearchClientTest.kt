package com.moontv.app

import com.moontv.app.data.SearchClient
import com.moontv.app.data.SearchException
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class SearchClientTest {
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

    private fun client(
        cookie: String = "auth=test",
        retryDelayMs: (Int) -> Long = { 0L }
    ) = SearchClient(
        baseUrl = server.url("/").toString(),
        authCookie = cookie,
        client = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build(),
        retryDelayMs = retryDelayMs
    )

    @Test
    fun `search sends configured cookie and parses results`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "results": [
                    {
                      "id": "1",
                      "title": "庆余年",
                      "poster": "https://example.com/1.jpg",
                      "episodes": ["https://example.com/1.m3u8"],
                      "source": "a",
                      "source_name": "线路A",
                      "year": "2019",
                      "type_name": "国产剧"
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val results = client(cookie = "auth=custom-token").search("  庆余年  ")

        assertEquals(1, results.size)
        assertEquals("庆余年", results.single().title)
        val request = server.takeRequest()
        assertEquals("/api/search", request.requestUrl?.encodedPath)
        assertEquals("庆余年", request.requestUrl?.queryParameter("q"))
        assertEquals("auth=custom-token", request.getHeader("Cookie"))
        assertEquals("com.moontv.app", request.getHeader("X-Requested-With"))
    }

    @Test
    fun `search retries transient server failure then succeeds`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "results": [
                    {
                      "id": "1",
                      "title": "庆余年",
                      "episodes": ["https://example.com/1.m3u8"],
                      "source": "a"
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val results = client(retryDelayMs = { 0L }).search("庆余年")

        assertEquals(1, results.size)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `missing cookie fails before sending network request`() = runBlocking {
        val error = runCatching { client(cookie = "").search("庆余年") }.exceptionOrNull()

        assertTrue(error is SearchException)
        assertTrue(error?.message.orEmpty().contains("apiCookie"))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `cancelling coroutine cancels slow http request`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setBody("""{"results":[]}""")
                .setHeadersDelay(5, TimeUnit.SECONDS)
        )
        val job = launch(Dispatchers.Default) {
            client().search("slow")
        }
        server.takeRequest(2, TimeUnit.SECONDS)
        delay(50)
        withTimeout(2_000) {
            job.cancelAndJoin()
        }
        assertTrue(job.isCancelled)
    }
}
