package com.moontv.app

import com.moontv.app.data.ChartGenre
import com.moontv.app.data.MovieCategory
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.MovieRegion
import com.moontv.app.data.MovieResult
import com.moontv.app.data.RECOMMENDATION_PAGE_SIZE
import com.moontv.app.data.RecommendationFeed
import com.moontv.app.data.RecommendationItem
import com.moontv.app.data.RecommendationPage
import com.moontv.app.data.RecommendationQuery
import com.moontv.app.data.RecommendationTab
import com.moontv.app.data.ShowType
import com.moontv.app.data.TvType
import com.moontv.app.data.buildMovieGroups
import com.moontv.app.ui.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial load uses default hot movie feed and loads first batch`() = runTest(dispatcher) {
        val queries = mutableListOf<Pair<RecommendationQuery, Boolean>>()
        val viewModel = HomeViewModel(
            loadPage = { query, forceRefresh ->
                queries += query to forceRefresh
                page(start = query.start, hasMore = true, count = 3, fromCache = true)
            },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()

        assertEquals(1, queries.size)
        assertEquals(
            RecommendationFeed.Movie(MovieCategory.HOT, MovieRegion.ALL),
            queries.single().first.feed
        )
        assertFalse(queries.single().second)
        val state = viewModel.state.value
        assertFalse(state.loading)
        assertEquals(3, state.items.size)
        assertEquals(12, state.nextStart)
        assertTrue(state.hasMore)
        assertEquals("item-0-0", state.items.first().id)
        assertTrue(state.fromCache)
    }

    @Test
    fun `selecting tabs and filters loads matching feed`() = runTest(dispatcher) {
        val queries = mutableListOf<RecommendationQuery>()
        val viewModel = HomeViewModel(
            loadPage = { query, _ ->
                queries += query
                page(start = query.start, count = 2)
            },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()

        viewModel.selectTab(RecommendationTab.TV)
        advanceUntilIdle()
        assertEquals(RecommendationFeed.Tv(TvType.ALL), queries.last().feed)

        viewModel.selectTvType(TvType.ANIMATION)
        advanceUntilIdle()
        assertEquals(RecommendationFeed.Tv(TvType.ANIMATION), queries.last().feed)

        viewModel.selectTab(RecommendationTab.SHOW)
        viewModel.selectShowType(ShowType.DOMESTIC)
        advanceUntilIdle()
        assertEquals(RecommendationFeed.Show(ShowType.DOMESTIC), queries.last().feed)

        viewModel.selectTab(RecommendationTab.CHART)
        viewModel.selectChartGenre(ChartGenre.SUSPENSE)
        advanceUntilIdle()
        assertEquals(RecommendationFeed.Chart(ChartGenre.SUSPENSE), queries.last().feed)

        viewModel.selectTab(RecommendationTab.MOVIE)
        viewModel.selectMovieCategory(MovieCategory.HIGH_RATED)
        viewModel.selectMovieRegion(MovieRegion.CHINESE)
        advanceUntilIdle()
        assertEquals(
            RecommendationFeed.Movie(MovieCategory.HIGH_RATED, MovieRegion.CHINESE),
            queries.last().feed
        )
        assertEquals(RecommendationTab.MOVIE, viewModel.state.value.tab)
    }

    @Test
    fun `loadMore appends next batch and advances start`() = runTest(dispatcher) {
        val queries = mutableListOf<RecommendationQuery>()
        val viewModel = HomeViewModel(
            loadPage = { query, _ ->
                queries += query
                page(start = query.start, hasMore = query.start < 24, count = 3)
            },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(12, queries.last().start)
        assertEquals(6, viewModel.state.value.items.size)
        assertEquals(24, viewModel.state.value.nextStart)
        assertTrue(viewModel.state.value.hasMore)

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(24, queries.last().start)
        assertEquals(9, viewModel.state.value.items.size)
        assertEquals(36, viewModel.state.value.nextStart)
        assertFalse(viewModel.state.value.hasMore)
        assertEquals(
            listOf("item-0-0", "item-12-0", "item-24-0"),
            viewModel.state.value.items
                .filterIndexed { index, _ -> index % 3 == 0 }
                .map { it.id }
        )
    }

    @Test
    fun `loadMore is ignored when no more items exist`() = runTest(dispatcher) {
        val queries = mutableListOf<RecommendationQuery>()
        val viewModel = HomeViewModel(
            loadPage = { query, _ ->
                queries += query
                page(start = query.start, hasMore = false, count = 2)
            },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(1, queries.size)
        assertEquals(2, viewModel.state.value.items.size)
        assertFalse(viewModel.state.value.hasMore)
    }

    @Test
    fun `loadMore deduplicates overlapping items`() = runTest(dispatcher) {
        val viewModel = HomeViewModel(
            loadPage = { query, _ ->
                if (query.start == 0) {
                    page(start = 0, hasMore = true, count = 2)
                } else {
                    RecommendationPage(
                        items = listOf(
                            RecommendationItem(
                                id = "item-0-1",
                                title = "重复影片",
                                poster = ""
                            ),
                            RecommendationItem(
                                id = "item-12-1",
                                title = "新增影片",
                                poster = ""
                            )
                        ),
                        start = query.start,
                        limit = RECOMMENDATION_PAGE_SIZE,
                        total = 30,
                        hasMore = false
                    )
                }
            },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(
            listOf("item-0-0", "item-0-1", "item-12-1"),
            viewModel.state.value.items.map { it.id }
        )
        assertFalse(viewModel.state.value.hasMore)
    }

    @Test
    fun `failed loadMore keeps items and retry loads failed start`() = runTest(dispatcher) {
        var calls = 0
        val queries = mutableListOf<RecommendationQuery>()
        val viewModel = HomeViewModel(
            loadPage = { query, _ ->
                calls += 1
                queries += query
                when (calls) {
                    1 -> page(start = query.start, hasMore = true, count = 2)
                    2 -> throw IllegalStateException("网络连接失败，请检查网络后重试")
                    else -> page(start = query.start, hasMore = false, count = 2)
                }
            },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()
        val initialItems = viewModel.state.value.items

        viewModel.loadMore()
        advanceUntilIdle()

        var state = viewModel.state.value
        assertEquals(initialItems, state.items)
        assertEquals(12, state.nextStart)
        assertFalse(state.loadingMore)
        assertEquals("网络连接失败，请检查网络后重试", state.error)

        viewModel.retry()
        advanceUntilIdle()

        state = viewModel.state.value
        assertEquals(12, queries.last().start)
        assertEquals(4, state.items.size)
        assertEquals("item-12-0", state.items[2].id)
        assertEquals(24, state.nextStart)
        assertFalse(state.hasMore)
        assertNull(state.error)
    }

    @Test
    fun `empty loadMore page keeps existing items and marks end of list`() = runTest(dispatcher) {
        val viewModel = HomeViewModel(
            loadPage = { query, _ ->
                if (query.start == 0) {
                    page(start = 0, hasMore = true, count = 2)
                } else {
                    page(start = query.start, count = 0)
                }
            },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()
        val initialItems = viewModel.state.value.items

        viewModel.loadMore()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(initialItems, state.items)
        assertFalse(state.hasMore)
        assertFalse(state.loadingMore)
        assertNull(state.error)
    }

    @Test
    fun `failed initial load can recover with retry`() = runTest(dispatcher) {
        var calls = 0
        val viewModel = HomeViewModel(
            loadPage = { query, _ ->
                calls += 1
                if (calls == 1) {
                    throw IllegalStateException("推荐服务暂时不可用")
                }
                page(start = query.start, count = 2)
            },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()
        assertEquals("推荐服务暂时不可用", viewModel.state.value.error)
        assertTrue(viewModel.state.value.items.isEmpty())

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(2, viewModel.state.value.items.size)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `openRecommendation opens best matching group directly`() = runTest(dispatcher) {
        val viewModel = HomeViewModel(
            loadPage = { query, _ -> page(start = query.start, count = 2) },
            searchByTitle = { title ->
                listOf(
                    movieResult(title = title, year = "2026", episodes = 1),
                    movieResult(title = "$title[电影解说]", year = "2026", episodes = 1),
                    movieResult(title = title, year = "2020", episodes = 1)
                )
            },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()
        val item = RecommendationItem(
            id = "rec-1",
            title = "以他人之名",
            poster = "",
            year = "2026",
            isSeries = false
        )
        var opened: MovieGroup? = null
        var fallback: String? = null

        viewModel.openRecommendation(
            item = item,
            onOpenDetail = { opened = it },
            onFallbackSearch = { fallback = it }
        )
        advanceUntilIdle()

        assertNotNull(opened)
        assertEquals("以他人之名", opened?.title)
        assertEquals(2026, opened?.yearValue)
        assertNull(fallback)
        assertNull(viewModel.state.value.resolvingId)
        assertNull(viewModel.state.value.resolveError)
    }

    @Test
    fun `openRecommendation falls back to search when nothing matches`() = runTest(dispatcher) {
        val viewModel = HomeViewModel(
            loadPage = { query, _ -> page(start = query.start, count = 2) },
            searchByTitle = { emptyList() },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()
        val item = RecommendationItem(
            id = "rec-1",
            title = "尚未收录的电影",
            poster = "",
            year = "2026"
        )
        var opened: MovieGroup? = null
        var fallback: String? = null

        viewModel.openRecommendation(
            item = item,
            onOpenDetail = { opened = it },
            onFallbackSearch = { fallback = it }
        )
        advanceUntilIdle()

        assertNull(opened)
        assertEquals("尚未收录的电影", fallback)
        assertNull(viewModel.state.value.resolvingId)
    }

    @Test
    fun `openRecommendation failure exposes error and retry succeeds`() = runTest(dispatcher) {
        var shouldFail = true
        val viewModel = HomeViewModel(
            loadPage = { query, _ -> page(start = query.start, count = 2) },
            searchByTitle = { title ->
                if (shouldFail) throw IllegalStateException("网络连接失败，请检查网络后重试")
                listOf(movieResult(title = title, year = "2026", episodes = 1))
            },
            computeDispatcher = dispatcher
        )
        advanceUntilIdle()
        val item = RecommendationItem(
            id = "rec-1",
            title = "云初令",
            poster = "",
            year = "2026",
            isSeries = true
        )
        var opened: MovieGroup? = null

        viewModel.openRecommendation(
            item = item,
            onOpenDetail = { opened = it },
            onFallbackSearch = {}
        )
        advanceUntilIdle()
        assertTrue(viewModel.state.value.resolveError.orEmpty().contains("云初令"))
        assertNull(opened)

        shouldFail = false
        viewModel.retryResolve(
            onOpenDetail = { opened = it },
            onFallbackSearch = {}
        )
        advanceUntilIdle()

        assertNotNull(opened)
        assertNull(viewModel.state.value.resolveError)
    }

    private fun page(
        start: Int,
        hasMore: Boolean = false,
        count: Int = 2,
        fromCache: Boolean = false
    ): RecommendationPage = RecommendationPage(
        items = (0 until count).map { index ->
            RecommendationItem(
                id = "item-$start-$index",
                title = "影片$start-$index",
                poster = "https://example.com/$start-$index.jpg",
                year = "2026"
            )
        },
        start = start,
        limit = RECOMMENDATION_PAGE_SIZE,
        total = 30,
        hasMore = hasMore,
        fromCache = fromCache
    )

    private fun movieResult(title: String, year: String, episodes: Int): MovieResult =
        MovieResult(
            id = "id-$title-$year",
            title = title,
            poster = "https://example.com/poster.jpg",
            episodes = (1..episodes).map { "https://example.com/$it.m3u8" },
            source = "a",
            sourceName = "线路A",
            year = year,
            typeName = "剧情片"
        )
}
