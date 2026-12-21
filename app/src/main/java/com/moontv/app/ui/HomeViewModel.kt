package com.moontv.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.moontv.app.data.RecommendationRepository
import com.moontv.app.data.RecommendationTab
import com.moontv.app.data.SearchRepository
import com.moontv.app.data.ShowType
import com.moontv.app.data.TvType
import com.moontv.app.data.buildMovieGroups
import com.moontv.app.data.selectRecommendationMatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecommendationUiState(
    val tab: RecommendationTab = RecommendationTab.MOVIE,
    val movieCategory: MovieCategory = MovieCategory.HOT,
    val movieRegion: MovieRegion = MovieRegion.ALL,
    val tvType: TvType = TvType.ALL,
    val showType: ShowType = ShowType.ALL,
    val chartGenre: ChartGenre = ChartGenre.DRAMA,
    val items: List<RecommendationItem> = emptyList(),
    val pageIndex: Int = 0,
    val total: Int = 0,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val fromCache: Boolean = false,
    val resolvingId: String? = null,
    val resolveError: String? = null
) {
    val feed: RecommendationFeed
        get() = when (tab) {
            RecommendationTab.MOVIE -> RecommendationFeed.Movie(movieCategory, movieRegion)
            RecommendationTab.TV -> RecommendationFeed.Tv(tvType)
            RecommendationTab.SHOW -> RecommendationFeed.Show(showType)
            RecommendationTab.CHART -> RecommendationFeed.Chart(chartGenre)
        }
}

class HomeViewModel internal constructor(
    private val loadPage: suspend (RecommendationQuery, Boolean) -> RecommendationPage,
    private val searchByTitle: suspend (String) -> List<MovieResult>,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    constructor() : this(
        loadPage = { query, forceRefresh -> RecommendationRepository.load(query, forceRefresh) },
        searchByTitle = { title -> SearchRepository.search(title) },
        computeDispatcher = Dispatchers.Default
    )

    private val _state = MutableStateFlow(RecommendationUiState())
    val state: StateFlow<RecommendationUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadToken = 0
    private var failedPage: Int? = null
    private var resolveJob: Job? = null
    private var failedResolveItem: RecommendationItem? = null

    init {
        loadFresh()
    }

    fun selectTab(tab: RecommendationTab) {
        if (_state.value.tab == tab) return
        _state.update { it.copy(tab = tab) }
        loadFresh()
    }

    fun selectMovieCategory(category: MovieCategory) {
        if (_state.value.movieCategory == category) return
        _state.update { it.copy(movieCategory = category) }
        loadFresh()
    }

    fun selectMovieRegion(region: MovieRegion) {
        if (_state.value.movieRegion == region) return
        _state.update { it.copy(movieRegion = region) }
        loadFresh()
    }

    fun selectTvType(type: TvType) {
        if (_state.value.tvType == type) return
        _state.update { it.copy(tvType = type) }
        loadFresh()
    }

    fun selectShowType(type: ShowType) {
        if (_state.value.showType == type) return
        _state.update { it.copy(showType = type) }
        loadFresh()
    }

    fun selectChartGenre(genre: ChartGenre) {
        if (_state.value.chartGenre == genre) return
        _state.update { it.copy(chartGenre = genre) }
        loadFresh()
    }

    fun nextPage() {
        val snapshot = _state.value
        if (snapshot.loading || snapshot.refreshing || !snapshot.hasMore) return
        navigateToPage(snapshot.pageIndex + 1)
    }

    fun previousPage() {
        val snapshot = _state.value
        if (snapshot.loading || snapshot.refreshing || snapshot.pageIndex <= 0) return
        navigateToPage(snapshot.pageIndex - 1)
    }

    fun retry() {
        val snapshot = _state.value
        if (snapshot.loading || snapshot.refreshing) return
        if (snapshot.items.isEmpty()) {
            loadFresh()
        } else {
            navigateToPage(failedPage ?: snapshot.pageIndex)
        }
    }

    private fun navigateToPage(targetPage: Int) {
        if (targetPage < 0) return
        val snapshot = _state.value
        val feed = snapshot.feed

        loadJob?.cancel()
        failedPage = null
        val token = ++loadToken
        _state.update { it.copy(refreshing = true, error = null, resolveError = null) }
        loadJob = viewModelScope.launch {
            try {
                val page = loadPage(
                    RecommendationQuery(
                        feed = feed,
                        start = targetPage * RECOMMENDATION_PAGE_SIZE
                    ),
                    false
                )
                if (token != loadToken || _state.value.feed != feed) return@launch
                if (page.items.isEmpty() && targetPage > 0) {
                    // 类型榜接口没有 total：翻到空尾页时保留当前页并关闭下一页。
                    val currentPage = _state.value.pageIndex
                    _state.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            hasMore = if (targetPage > currentPage) false else it.hasMore,
                            error = null
                        )
                    }
                    return@launch
                }
                _state.update {
                    it.copy(
                        pageIndex = targetPage,
                        items = page.items,
                        total = page.total,
                        hasMore = page.hasMore,
                        loading = false,
                        refreshing = false,
                        error = null,
                        fromCache = page.fromCache
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (token != loadToken || _state.value.feed != feed) return@launch
                failedPage = targetPage
                _state.update {
                    if (it.items.isEmpty()) {
                        it.copy(
                            pageIndex = 0,
                            items = emptyList(),
                            total = 0,
                            hasMore = false,
                            loading = false,
                            refreshing = false,
                            error = error.message ?: "推荐加载失败，请稍后重试",
                            fromCache = false
                        )
                    } else {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = error.message
                                ?: "加载第 ${targetPage + 1} 页失败，请稍后重试"
                        )
                    }
                }
            }
        }
    }

    private fun loadFresh() {
        loadJob?.cancel()
        failedPage = null
        failedResolveItem = null
        val token = ++loadToken
        val feed = _state.value.feed
        _state.update {
            it.copy(
                pageIndex = 0,
                items = emptyList(),
                total = 0,
                hasMore = false,
                loading = true,
                refreshing = false,
                error = null,
                fromCache = false,
                resolveError = null
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val page = loadPage(RecommendationQuery(feed, start = 0), false)
                if (token != loadToken || _state.value.feed != feed) return@launch
                _state.update {
                    it.copy(
                        pageIndex = 0,
                        items = page.items,
                        total = page.total,
                        hasMore = page.hasMore,
                        loading = false,
                        refreshing = false,
                        error = null,
                        fromCache = page.fromCache
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (token != loadToken || _state.value.feed != feed) return@launch
                failedPage = 0
                _state.update {
                    it.copy(
                        pageIndex = 0,
                        items = emptyList(),
                        total = 0,
                        hasMore = false,
                        loading = false,
                        refreshing = false,
                        error = error.message ?: "推荐加载失败，请稍后重试",
                        fromCache = false
                    )
                }
            }
        }
    }

    /**
     * 点击推荐卡片：先按片名走现有聚合搜索，匹配到同名影视后直接打开详情；
     * 没有可靠匹配则回退到搜索页展示完整结果。
     */
    fun openRecommendation(
        item: RecommendationItem,
        onOpenDetail: (MovieGroup) -> Unit,
        onFallbackSearch: (String) -> Unit
    ) {
        if (_state.value.resolvingId != null || item.title.isBlank()) return
        resolveJob?.cancel()
        failedResolveItem = null
        _state.update { it.copy(resolvingId = item.stableKey, resolveError = null) }
        resolveJob = viewModelScope.launch {
            try {
                val raw = searchByTitle(item.title)
                val match = withContext(computeDispatcher) {
                    val groups = buildMovieGroups(raw, item.title)
                    selectRecommendationMatch(groups, item)
                }
                _state.update { it.copy(resolvingId = null) }
                if (match != null) {
                    onOpenDetail(match)
                } else {
                    onFallbackSearch(item.title)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failedResolveItem = item
                _state.update {
                    it.copy(
                        resolvingId = null,
                        resolveError = "查找《${item.title}》片源失败：${error.message ?: "请稍后重试"}"
                    )
                }
            }
        }
    }

    fun retryResolve(
        onOpenDetail: (MovieGroup) -> Unit,
        onFallbackSearch: (String) -> Unit
    ) {
        val item = failedResolveItem ?: return
        openRecommendation(item, onOpenDetail, onFallbackSearch)
    }

    fun dismissResolveError() {
        failedResolveItem = null
        _state.update { it.copy(resolveError = null) }
    }
}
