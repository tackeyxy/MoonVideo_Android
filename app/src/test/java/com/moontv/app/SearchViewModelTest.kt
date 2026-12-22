package com.moontv.app

import com.moontv.app.data.MovieResult
import com.moontv.app.ui.SEARCH_RESULT_BATCH_SIZE
import com.moontv.app.ui.SearchViewModel
import com.moontv.app.ui.TypeFilter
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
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
    fun `results reveal first batch and loadMore appends next batches`() = runTest(dispatcher) {
        val viewModel = SearchViewModel(
            search = { query -> movieResults(query, count = 45) },
            computeDispatcher = dispatcher
        )

        viewModel.submit("测试")
        advanceUntilIdle()

        var state = viewModel.state.value
        assertEquals(45, state.displayedGroups.size)
        assertEquals(SEARCH_RESULT_BATCH_SIZE, state.visibleGroups.size)
        assertTrue(state.hasMore)

        viewModel.loadMore()
        state = viewModel.state.value
        assertEquals(40, state.visibleGroups.size)
        assertTrue(state.hasMore)

        viewModel.loadMore()
        state = viewModel.state.value
        assertEquals(45, state.visibleGroups.size)
        assertFalse(state.hasMore)

        viewModel.loadMore()
        assertEquals(45, viewModel.state.value.visibleGroups.size)
    }

    @Test
    fun `filter and show all reset loaded batch`() = runTest(dispatcher) {
        val shared = (0 until 25).flatMap { index ->
            listOf(
                movie("测试电影${index.toString().padStart(2, '0')}", index),
                series("测试剧集${index.toString().padStart(2, '0')}", index)
            )
        }
        val viewModel = SearchViewModel(
            search = { shared },
            computeDispatcher = dispatcher
        )

        viewModel.submit("测试")
        advanceUntilIdle()
        viewModel.loadMore()
        assertEquals(40, viewModel.state.value.visibleGroups.size)

        viewModel.setTypeFilter(TypeFilter.SERIES)

        var state = viewModel.state.value
        assertEquals(25, state.displayedGroups.size)
        assertEquals(SEARCH_RESULT_BATCH_SIZE, state.visibleGroups.size)
        assertTrue(state.hasMore)

        viewModel.loadMore()
        state = viewModel.state.value
        assertEquals(25, state.visibleGroups.size)
        assertFalse(state.hasMore)

        viewModel.toggleShowAll()
        state = viewModel.state.value
        assertTrue(state.showAll)
        assertEquals(TypeFilter.ALL, state.typeFilter)
        assertEquals(50, state.displayedGroups.size)
        assertEquals(SEARCH_RESULT_BATCH_SIZE, state.visibleGroups.size)
        assertTrue(state.hasMore)
    }

    @Test
    fun `new search resets loaded batch`() = runTest(dispatcher) {
        val viewModel = SearchViewModel(
            search = { query ->
                val count = if (query == "甲") 45 else 30
                movieResults(query, count)
            },
            computeDispatcher = dispatcher
        )

        viewModel.submit("甲")
        advanceUntilIdle()
        viewModel.loadMore()
        assertEquals(40, viewModel.state.value.visibleGroups.size)

        viewModel.submit("乙")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(30, state.displayedGroups.size)
        assertEquals(SEARCH_RESULT_BATCH_SIZE, state.visibleGroups.size)
        assertTrue(state.hasMore)
    }

    private fun movieResults(query: String, count: Int): List<MovieResult> =
        (0 until count).map { index ->
            movie("${query}电影${index.toString().padStart(2, '0')}", index)
        }

    private fun movie(title: String, index: Int): MovieResult = MovieResult(
        id = "movie-$index",
        title = title,
        poster = "https://example.com/$index.jpg",
        episodes = listOf("https://example.com/movie-$index.m3u8"),
        source = "a",
        sourceName = "线路A",
        year = "2024",
        typeName = "剧情片"
    )

    private fun series(title: String, index: Int): MovieResult = MovieResult(
        id = "series-$index",
        title = title,
        poster = "https://example.com/series-$index.jpg",
        episodes = listOf(
            "https://example.com/series-$index-1.m3u8",
            "https://example.com/series-$index-2.m3u8"
        ),
        source = "a",
        sourceName = "线路A",
        year = "2024",
        typeName = "国产剧"
    )
}
