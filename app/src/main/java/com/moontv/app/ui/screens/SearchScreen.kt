package com.moontv.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.SearchHistory
import com.moontv.app.ui.SearchIntents
import com.moontv.app.ui.SearchUiState
import com.moontv.app.ui.SearchViewModel
import com.moontv.app.ui.TrendingKeywords
import com.moontv.app.ui.TypeFilter
import com.moontv.app.ui.components.EmptyState
import com.moontv.app.ui.components.FastScrollBar
import com.moontv.app.ui.components.GlowCard
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonChip
import com.moontv.app.ui.components.PosterImage
import com.moontv.app.ui.components.SectionHeader
import com.moontv.app.ui.components.ShimmerBox
import com.moontv.app.ui.components.moonBackground
import com.moontv.app.ui.components.shimmer
import com.moontv.app.ui.theme.GlassBorder
import com.moontv.app.ui.theme.GlassBorderStrong
import com.moontv.app.ui.theme.MoonCyan
import com.moontv.app.ui.theme.MoonGold
import com.moontv.app.ui.theme.MoonViolet
import com.moontv.app.ui.theme.MoonVioletLight
import com.moontv.app.ui.theme.SpaceBlack
import com.moontv.app.ui.theme.SpaceSurface
import com.moontv.app.ui.theme.SpaceSurfaceHigh
import com.moontv.app.ui.theme.TextPrimary
import com.moontv.app.ui.theme.TextSecondary
import com.moontv.app.ui.theme.TextTertiary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
            delay(280)
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(state.submittedQuery, state.loading) {
        // 新搜索开始时列表会被骨架屏替换；结果返回后必须主动回到顶部，
        // 否则会停留在上一次搜索的滚动位置。
        if (!state.loading && state.allGroups.isNotEmpty()) gridState.scrollToItem(0)
    }
    LaunchedEffect(state.typeFilter, state.showAll) {
        if (state.allGroups.isNotEmpty()) gridState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .moonBackground()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "搜索",
            style = MaterialTheme.typography.headlineLarge
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "一次搜索，聚合多个片源",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )
        Spacer(Modifier.height(16.dp))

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

        if (!state.hasSearched) {
            DiscoverContent(
                history = history,
                onSearchKeyword = {
                    viewModel.searchKeyword(it)
                    keyboard?.hide()
                    focusManager.clearFocus()
                },
                onClearHistory = SearchHistory::clear
            )
        } else {
            Spacer(Modifier.height(16.dp))
            ResultsContent(
                state = state,
                gridState = gridState,
                onOpenDetail = onOpenDetail,
                onFilter = viewModel::setTypeFilter,
                onToggleShowAll = viewModel::toggleShowAll,
                onRetry = viewModel::retry,
                onClear = {
                    viewModel.clearQuery()
                    focusRequester.requestFocus()
                }
            )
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
    val borderColor = if (focused) MoonViolet.copy(alpha = 0.85f) else GlassBorder
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp)),
        placeholder = {
            Text(
                text = "搜索电影、剧集、关键词",
                style = MaterialTheme.typography.bodyMedium,
                color = TextTertiary
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (focused) MoonVioletLight else TextTertiary,
                modifier = Modifier.size(21.dp)
            )
        },
        trailingIcon = {
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                IconButton(onClick = onClear) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清除搜索",
                            tint = TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(18.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = SpaceSurface,
            unfocusedContainerColor = SpaceSurface,
            disabledContainerColor = SpaceSurface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = MoonCyan,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedPlaceholderColor = TextTertiary,
            unfocusedPlaceholderColor = TextTertiary
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() })
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoverContent(
    history: List<String>,
    onSearchKeyword: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp)
    ) {
        if (history.isNotEmpty()) {
            Spacer(Modifier.height(26.dp))
            SectionHeader(
                title = "最近搜索",
                action = "清空",
                onAction = onClearHistory,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                history.forEach { keyword ->
                    MoonChip(
                        text = keyword,
                        icon = Icons.Rounded.History,
                        onClick = { onSearchKeyword(keyword) }
                    )
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        SectionHeader(
            title = "大家都在搜",
            subtitle = "点击关键词快速开始",
            modifier = Modifier.padding(bottom = 12.dp)
        )
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            TrendingKeywords.items.forEachIndexed { index, keyword ->
                MoonChip(
                    text = keyword,
                    icon = if (index < 4) Icons.Rounded.LocalFireDepartment else null,
                    onClick = { onSearchKeyword(keyword) }
                )
            }
        }

        Spacer(Modifier.height(30.dp))
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MoonViolet.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = MoonVioletLight,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Spacer(Modifier.width(13.dp))
                    Column {
                        Text(
                            text = "搜索小贴士",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "片名、演员、关键词都可以搜索",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                TipsRow("01", "多线路自动聚合", "同一影片的不同片源会合并展示")
                TipsRow("02", "退出即清空", "搜索框内容不会写入本地存储")
                TipsRow("03", "倍速优化", "保持原始画质，按倍速动态增加预缓冲，减少卡顿")
            }
        }
    }
}

@Composable
private fun TipsRow(index: String, title: String, subtitle: String) {
    Row(
        modifier = Modifier.padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = index,
            style = MaterialTheme.typography.labelSmall.copy(
                color = MoonCyan,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            modifier = Modifier.width(28.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.ResultsContent(
    state: SearchUiState,
    gridState: LazyGridState,
    onOpenDetail: (MovieGroup) -> Unit,
    onFilter: (TypeFilter) -> Unit,
    onToggleShowAll: () -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "“${state.submittedQuery}”",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (state.loading) "正在聚合多条线路…" else "找到 ${state.displayedGroups.size} 个结果 · ${state.rawCount} 条线路数据",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
        if (state.loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MoonCyan,
                strokeWidth = 2.dp
            )
        }
    }

    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.showAll) {
                    "正在显示全部 ${state.allGroups.size} 个结果"
                } else {
                    "已过滤 ${state.allGroups.size - state.relevantGroups.size} 个弱相关结果"
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (state.showAll) "仅看相关" else "显示全部",
                style = MaterialTheme.typography.labelMedium,
                color = MoonCyan,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onToggleShowAll)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }

    Spacer(Modifier.height(12.dp))

    when {
        state.loading -> SkeletonGrid()
        state.error != null -> EmptyState(
            icon = Icons.Rounded.ErrorOutline,
            title = "搜索失败",
            subtitle = state.error,
            modifier = Modifier.weight(1f),
            action = {
                MoonChip(text = "重新搜索", icon = Icons.Rounded.Search, onClick = onRetry)
            }
        )
        state.displayedGroups.isEmpty() -> {
            val onlyWeak = state.hasRelevantFilter && !state.showAll
            EmptyState(
                icon = Icons.Rounded.SearchOff,
                title = if (onlyWeak) "没有找到高度相关的结果" else "没有找到相关影片",
                subtitle = if (onlyWeak) {
                    "已过滤 ${state.allGroups.size - state.relevantGroups.size} 个弱相关结果，可查看全部或更换关键词"
                } else {
                    "换一个片名、演员或更短的关键词试试"
                },
                modifier = Modifier.weight(1f),
                action = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onlyWeak) {
                            MoonChip(
                                text = "显示全部 ${state.allGroups.size} 条",
                                onClick = onToggleShowAll
                            )
                        }
                        MoonChip(
                            text = "清空搜索",
                            icon = Icons.Rounded.Close,
                            onClick = onClear
                        )
                    }
                }
            )
        }
        else -> {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = gridState,
                    contentPadding = PaddingValues(top = 2.dp, bottom = 130.dp, end = 36.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.displayedGroups, key = { it.key }) { group ->
                        SearchResultCard(
                            group = group,
                            onClick = { onOpenDetail(group) }
                        )
                    }
                }
                FastScrollBar(
                    gridState = gridState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(top = 8.dp, bottom = 120.dp),
                    minItems = 20
                )
            }
        }
    }
}

@Composable
private fun SearchResultCard(group: MovieGroup, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        label = "poster-scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(20.dp))
            .background(SpaceSurface)
            .clickable(
                interactionSource = interaction,
                indication = null,                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
        ) {
            PosterImage(
                url = group.poster,
                title = group.title,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(20.dp)
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Transparent,
                                SpaceBlack.copy(alpha = 0.30f),
                                SpaceBlack.copy(alpha = 0.94f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                InfoPill(
                    text = group.year,
                    color = Color.White,
                    background = Color.Black.copy(alpha = 0.46f)
                )
                if (group.hasMultipleSources) {
                    InfoPill(
                        text = "${group.sourceCount} 源",
                        color = MoonCyan,
                        background = Color.Black.copy(alpha = 0.55f)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfoPill(
                        text = if (group.isSeries) "剧集" else "电影",
                        color = if (group.isSeries) MoonVioletLight else MoonGold,
                        background = Color.Black.copy(alpha = 0.36f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = group.typeName,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (group.isSeries) "${group.episodeCount} 集" else "正片",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun SkeletonGrid() {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 130.dp, end = 36.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        userScrollEnabled = false
    ) {
        items(6) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.68f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.045f))
                        .shimmer()
                )
                Spacer(Modifier.height(9.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.72f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.42f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                )
            }
        }
    }
}


