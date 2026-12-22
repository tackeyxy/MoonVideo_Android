package com.moontv.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.MovieResult
import com.moontv.app.data.SearchHistory
import com.moontv.app.data.SearchRepository
import com.moontv.app.data.buildMovieGroups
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

enum class TypeFilter {
    ALL, MOVIE, SERIES
}

internal const val SEARCH_RESULT_BATCH_SIZE = 20

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val loading: Boolean = false,
    val allGroups: List<MovieGroup> = emptyList(),
    val error: String? = null,
    val typeFilter: TypeFilter = TypeFilter.ALL,
    val showAll: Boolean = false,
    val rawCount: Int = 0,
    val loadedCount: Int = SEARCH_RESULT_BATCH_SIZE
) {
    val relevantGroups: List<MovieGroup> = allGroups.filter { it.score > 0 }
    // 即使没有任何标题/简介命中，也要进入“已过滤”状态，让用户可以选择“显示全部”，
    // 而不是默认把几百条无关结果铺在页面上。
    val hasRelevantFilter: Boolean = allGroups.isNotEmpty() && relevantGroups.size < allGroups.size
    private val baseGroups: List<MovieGroup> =
        if (hasRelevantFilter && !showAll) relevantGroups else allGroups

    val baseCount: Int = baseGroups.size
    val displayedGroups: List<MovieGroup> = when (typeFilter) {
        TypeFilter.ALL -> baseGroups
        TypeFilter.MOVIE -> baseGroups.filterNot { it.isSeries }
        TypeFilter.SERIES -> baseGroups.filter { it.isSeries }
    }
    val visibleGroups: List<MovieGroup> = displayedGroups.take(
        loadedCount.coerceAtLeast(SEARCH_RESULT_BATCH_SIZE)
    )
    val hasMore: Boolean = visibleGroups.size < displayedGroups.size

    val movieCount: Int = baseGroups.count { !it.isSeries }
    val seriesCount: Int = baseGroups.count { it.isSeries }
    val hasSearched: Boolean = submittedQuery.isNotBlank()
}

class SearchViewModel internal constructor(
    private val search: suspend (String) -> List<MovieResult>,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    constructor() : this(SearchRepository::search, Dispatchers.Default)

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun submit(keyword: String = _state.value.query) {
        val normalized = keyword.trim().replace(Regex("\\s+"), " ")
        if (normalized.isBlank()) return
        SearchHistory.add(normalized)
        searchJob?.cancel()
        _state.update {
            it.copy(
                query = normalized,
                submittedQuery = normalized,
                loading = true,
                error = null,
                allGroups = emptyList(),
                typeFilter = TypeFilter.ALL,
                showAll = false,
                rawCount = 0,
                loadedCount = SEARCH_RESULT_BATCH_SIZE
            )
        }
        searchJob = viewModelScope.launch {
            try {
                val raw = search(normalized)
                val groups = withContext(computeDispatcher) {
                    buildMovieGroups(raw, normalized)
                }
                if (_state.value.submittedQuery != normalized) return@launch
                _state.update {
                    it.copy(
                        loading = false,
                        allGroups = groups,
                        rawCount = raw.size,
                        error = null
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (_state.value.submittedQuery != normalized) return@launch
                _state.update {
                    it.copy(
                        loading = false,
                        allGroups = emptyList(),
                        error = error.message ?: "搜索失败，请稍后重试"
                    )
                }
            }
        }
    }

    fun searchKeyword(keyword: String) {
        _state.update { it.copy(query = keyword) }
        submit(keyword)
    }

    fun clearQuery() {
        searchJob?.cancel()
        _state.value = SearchUiState()
    }

    fun setTypeFilter(filter: TypeFilter) {
        _state.update {
            it.copy(
                typeFilter = filter,
                loadedCount = SEARCH_RESULT_BATCH_SIZE
            )
        }
    }

    fun toggleShowAll() {
        _state.update {
            it.copy(
                showAll = !it.showAll,
                typeFilter = TypeFilter.ALL,
                loadedCount = SEARCH_RESULT_BATCH_SIZE
            )
        }
    }

    fun loadMore() {
        _state.update { state ->
            if (state.loading || !state.hasMore) {
                state
            } else {
                state.copy(
                    loadedCount = (state.loadedCount + SEARCH_RESULT_BATCH_SIZE)
                        .coerceAtMost(state.displayedGroups.size)
                )
            }
        }
    }

    fun retry() {
        val query = _state.value.submittedQuery
        if (query.isNotBlank()) submit(query)
    }
}
