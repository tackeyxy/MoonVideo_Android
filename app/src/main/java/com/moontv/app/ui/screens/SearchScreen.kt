package com.moontv.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.SearchHistory
import com.moontv.app.ui.SearchIntents
import com.moontv.app.ui.SearchUiState
import com.moontv.app.ui.SearchViewModel
import com.moontv.app.ui.TrendingKeywords
import com.moontv.app.ui.TypeFilter
import com.moontv.app.ui.components.AppCard
import com.moontv.app.ui.components.EmptyState
import com.moontv.app.ui.components.FastScrollBar
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonButton
import com.moontv.app.ui.components.MoonButtonVariant
import com.moontv.app.ui.components.MoonChip
import com.moontv.app.ui.components.PosterImage
import com.moontv.app.ui.components.SectionHeader
import com.moontv.app.ui.components.ShimmerBox
import com.moontv.app.ui.components.SoftDivider
import com.moontv.app.ui.components.appBackground
import com.moontv.app.ui.components.shimmer
import com.moontv.app.ui.theme.CardSurface
import com.moontv.app.ui.theme.CinemaAmber
import com.moontv.app.ui.theme.CinemaAmberSoft
import com.moontv.app.ui.theme.CinemaRed
import com.moontv.app.ui.theme.CinemaRedDark
import com.moontv.app.ui.theme.CinemaRedSoft
import com.moontv.app.ui.theme.CinemaTeal
import com.moontv.app.ui.theme.CinemaTealSoft
import com.moontv.app.ui.theme.Hairline
import com.moontv.app.ui.theme.HairlineStrong
import com.moontv.app.ui.theme.InkPrimary
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.InkTertiary
import com.moontv.app.ui.theme.SoftSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun SearchScreen(onOpenDetail: (MovieGroup) -> Unit) {
    val viewModel: SearchViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by SearchHistory.items.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyGridState()

    LaunchedEffect(Unit) {
        val pending = SearchIntents.consumeQuery()
        val shouldFocus = SearchIntents.consumeFocus()
        if (pending != null) {
            viewModel.searchKeyword(pending)
            keyboard?.hide()
            focusManager.clearFocus()
        } else if (shouldFocus) {
            delay(260)
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(state.submittedQuery, state.loading) {
        if (!state.loading && state.allGroups.isNotEmpty()) gridState.scrollToItem(0)
    }
    LaunchedEffect(state.typeFilter, state.showAll) {
        if (state.allGroups.isNotEmpty()) gridState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .appBackground()
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "搜索",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = InkPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "一条搜索，聚合多个片源",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
            Spacer(Modifier.height(14.dp))

            SearchInput(
                query = state.query,
                onQueryChange = viewModel::onQueryChange,
                onSubmit = {
                    viewModel.submit()
                    keyboard?.hide()
                    focusManager.clearFocus()
                },
                onClear = {
                    viewModel.clearQuery()
                    focusRequester.requestFocus()
                },
                focusRequester = focusRequester
            )
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (!state.hasSearched) {
                DiscoverContent(
                    history = history,
                    onSearchKeyword = {
                        viewModel.searchKeyword(it)
                        keyboard?.hide()
                        focusManager.clearFocus()
                    },
                    onClearHistory = SearchHistory::clear,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                )
            } else {
                ResultsContent(
                    state = state,
                    gridState = gridState,
                    onOpenDetail = onOpenDetail,
                    onFilter = viewModel::setTypeFilter,
                    onToggleShowAll = viewModel::toggleShowAll,
                    onRetry = viewModel::retry,
                    onLoadMore = viewModel::loadMore,
                    onClear = {
                        viewModel.clearQuery()
                        focusRequester.requestFocus()
                    }
                )
            }
        }
    }
}

@Composable
private fun SearchInput(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    focusRequester: FocusRequester
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val canSubmit = query.isNotBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(CardSurface)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) CinemaRed else HairlineStrong,
                shape = shape
            )
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = if (focused) CinemaRed else InkTertiary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(9.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "搜索电影、剧集、关键词",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focused = it.isFocused },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = InkPrimary,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(CinemaRed),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() })
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut()
        ) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(36.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(SoftSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除搜索",
                        tint = InkSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (canSubmit) CinemaRed else SoftSurface)
                .clickable(
                    enabled = canSubmit,
                    role = Role.Button,
                    onClick = onSubmit
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "搜索",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (canSubmit) Color.White else InkTertiary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoverContent(
    history: List<String>,
    onSearchKeyword: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        if (history.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            SectionHeader(
                title = "最近搜索",
                action = "清空",
                onAction = onClearHistory
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                history.forEach { keyword ->
                    MoonChip(
                        text = keyword,
                        icon = Icons.Rounded.History,
                        onClick = { onSearchKeyword(keyword) }
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
        } else {
            Spacer(Modifier.height(14.dp))
        }

        SectionHeader(
            title = "热门搜索",
            subtitle = "点击关键词，快速聚合多线路结果"
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TrendingKeywords.items.forEachIndexed { index, keyword ->
                MoonChip(
                    text = keyword,
                    icon = if (index < 4) Icons.Rounded.LocalFireDepartment else null,
                    iconTint = if (index < 4) CinemaAmber else null,
                    onClick = { onSearchKeyword(keyword) }
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CinemaRedSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = CinemaRed,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "搜索小贴士",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Text(
                            text = "片名、演员、关键词都可以搜",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                TipRow("01", "多线路自动聚合", "同一影片的不同片源会合并展示")
                SoftDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    startInset = 34.dp
                )
                TipRow("02", "退出即清空", "搜索框内容不会写入本地存储")
                SoftDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    startInset = 34.dp
                )
                TipRow("03", "倍速也流畅", "保持原始画质，按倍速动态增加预缓冲")
            }
        }
    }
}

@Composable
private fun TipRow(index: String, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .width(26.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(SoftSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = index,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = CinemaRedDark
            )
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultsContent(
    state: SearchUiState,
    gridState: LazyGridState,
    onOpenDetail: (MovieGroup) -> Unit,
    onFilter: (TypeFilter) -> Unit,
    onToggleShowAll: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onClear: () -> Unit
) {
    val latestState by rememberUpdatedState(state)
    val latestOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to info.totalItemsCount
        }
            .distinctUntilChanged()
            .collect { (lastVisible, totalItems) ->
                val current = latestState
                if (
                    current.hasMore &&
                    totalItems > 0 &&
                    lastVisible >= totalItems - 4
                ) {
                    latestOnLoadMore()
                }
            }
    }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            contentPadding = PaddingValues(
                top = 2.dp,
                start = 20.dp,
                end = 28.dp,
                bottom = 20.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(
                span = { GridItemSpan(maxLineSpan) },
                key = "results-header"
            ) {
                ResultsHeader(
                    state = state,
                    onFilter = onFilter,
                    onToggleShowAll = onToggleShowAll
                )
            }

            when {
                state.loading -> items(
                    count = 6,
                    key = { "skeleton-$it" }
                ) {
                    SearchResultSkeleton()
                }
                state.error != null -> item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "results-error"
                ) {
                    EmptyState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "搜索失败",
                        subtitle = state.error,
                        action = {
                            MoonButton(
                                text = "重新搜索",
                                onClick = onRetry,
                                icon = Icons.Rounded.Search
                            )
                        }
                    )
                }
                state.displayedGroups.isEmpty() -> {
                    val onlyWeak = state.hasRelevantFilter && !state.showAll
                    item(
                        span = { GridItemSpan(maxLineSpan) },
                        key = "results-empty"
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = if (onlyWeak) "没有找到高度相关的结果" else "没有找到相关影片",
                            subtitle = if (onlyWeak) {
                                "已隐藏 ${state.allGroups.size - state.relevantGroups.size} 个弱相关结果，可查看全部或更换关键词"
                            } else {
                                "换一个片名、演员或更短的关键词试试"
                            },
                            action = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (onlyWeak) {
                                        MoonButton(
                                            text = "显示全部 ${state.allGroups.size} 条",
                                            onClick = onToggleShowAll,
                                            icon = null,
                                            variant = MoonButtonVariant.SOFT
                                        )
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    MoonButton(
                                        text = "清空搜索",
                                        onClick = onClear,
                                        icon = Icons.Rounded.Close,
                                        variant = if (onlyWeak) {
                                            MoonButtonVariant.OUTLINE
                                        } else {
                                            MoonButtonVariant.PRIMARY
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
                else -> {
                    items(state.visibleGroups, key = { it.key }) { group ->
                        SearchResultCard(
                            group = group,
                            onClick = { onOpenDetail(group) }
                        )
                    }
                    item(
                        span = { GridItemSpan(maxLineSpan) },
                        key = "results-auto-load-footer"
                    ) {
                        AutoLoadFooter(
                            text = if (state.hasMore) {
                                "继续上滑自动加载更多"
                            } else {
                                "已加载全部 ${state.displayedGroups.size} 个结果"
                            }
                        )
                    }
                }
            }
        }

        FastScrollBar(
            gridState = gridState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(vertical = 4.dp),
            minItems = 22
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultsHeader(
    state: SearchUiState,
    onFilter: (TypeFilter) -> Unit,
    onToggleShowAll: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "“${state.submittedQuery}”",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (state.loading) {
                        "正在聚合多条线路…"
                    } else {
                        "找到 ${state.displayedGroups.size} 个结果 · ${state.rawCount} 条线路数据"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
            if (state.loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = CinemaRed,
                    strokeWidth = 2.5.dp
                )
            }
        }

        Spacer(Modifier.height(11.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MoonChip(
                text = "全部 ${state.baseCount}",
                selected = state.typeFilter == TypeFilter.ALL,
                onClick = { onFilter(TypeFilter.ALL) }
            )
            MoonChip(
                text = "电影 ${state.movieCount}",
                icon = Icons.Rounded.Movie,
                selected = state.typeFilter == TypeFilter.MOVIE,
                onClick = { onFilter(TypeFilter.MOVIE) }
            )
            MoonChip(
                text = "剧集 ${state.seriesCount}",
                icon = Icons.Rounded.Tv,
                selected = state.typeFilter == TypeFilter.SERIES,
                onClick = { onFilter(TypeFilter.SERIES) }
            )
        }

        if (state.hasRelevantFilter) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CinemaAmberSoft)
                    .padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = CinemaAmber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (state.showAll) {
                        "正在显示全部 ${state.allGroups.size} 个结果"
                    } else {
                        "已隐藏 ${state.allGroups.size - state.relevantGroups.size} 个弱相关结果"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaAmber,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (state.showAll) "仅看相关" else "显示全部",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = CinemaAmber,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onToggleShowAll)
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun SearchResultCard(group: MovieGroup, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        label = "poster-scale"
    )
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(shape)
            .background(CardSurface)
            .border(1.dp, Hairline, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
        ) {
            PosterImage(
                url = group.poster,
                title = group.title,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InfoPill(
                    text = group.year.ifBlank { "影视" },
                    color = InkPrimary,
                    background = Color.White.copy(alpha = 0.94f)
                )
                if (group.hasMultipleSources) {
                    InfoPill(
                        text = "${group.sourceCount} 个片源",
                        color = CinemaTeal,
                        background = Color.White.copy(alpha = 0.94f)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(start = 11.dp, end = 11.dp, top = 10.dp, bottom = 11.dp)
        ) {
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
                maxLines = 2,
                minLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 38.dp)
            )
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                InfoPill(
                    text = if (group.isSeries) "剧集" else "电影",
                    color = if (group.isSeries) CinemaRedDark else CinemaTeal,
                    background = if (group.isSeries) CinemaRedSoft else CinemaTealSoft
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (group.isSeries) {
                        "${group.episodeCount} 集 · ${group.typeName.ifBlank { "剧集" }}"
                    } else {
                        group.typeName.ifBlank { "电影" }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SearchResultSkeleton() {
    val cardShape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(CardSurface)
            .border(1.dp, Hairline, cardShape)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
        )
        Column(Modifier.padding(11.dp)) {
            SkeletonLine(Modifier.fillMaxWidth(0.86f))
            Spacer(Modifier.height(7.dp))
            SkeletonLine(Modifier.fillMaxWidth(0.58f))
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.48f)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(SoftSurface)
                    .shimmer()
            )
        }
    }
}

@Composable
private fun SkeletonLine(modifier: Modifier = Modifier, height: Dp = 13.dp) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(SoftSurface)
            .shimmer()
    )
}
