package com.moontv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moontv.app.data.ChartGenre
import com.moontv.app.data.MovieCategory
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.MovieRegion
import com.moontv.app.data.RecommendationItem
import com.moontv.app.data.RecommendationTab
import com.moontv.app.data.ShowType
import com.moontv.app.data.TvType
import com.moontv.app.ui.HomeViewModel
import com.moontv.app.ui.RecommendationUiState
import com.moontv.app.ui.components.AppCard
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonButton
import com.moontv.app.ui.components.MoonButtonVariant
import com.moontv.app.ui.components.MoonChip
import com.moontv.app.ui.components.PosterImage
import com.moontv.app.ui.components.ShimmerBox
import com.moontv.app.ui.theme.CardSurface
import com.moontv.app.ui.theme.CinemaAmber
import com.moontv.app.ui.theme.CinemaAmberSoft
import com.moontv.app.ui.theme.CinemaError
import com.moontv.app.ui.theme.CinemaErrorSoft
import com.moontv.app.ui.theme.CinemaRed
import com.moontv.app.ui.theme.CinemaRedDark
import com.moontv.app.ui.theme.CinemaRedSoft
import com.moontv.app.ui.theme.Hairline
import com.moontv.app.ui.theme.InkPrimary
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.InkTertiary
import com.moontv.app.ui.theme.SoftSurface

@Composable
fun HomeRecommendationSection(
    viewModel: HomeViewModel,
    onOpenDetail: (MovieGroup) -> Unit,
    onFallbackSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val openItem: (RecommendationItem) -> Unit = { item ->
        viewModel.openRecommendation(item, onOpenDetail, onFallbackSearch)
    }
    val retryResolve: () -> Unit = {
        viewModel.retryResolve(onOpenDetail, onFallbackSearch)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        RecommendationHeader(
            refreshing = state.refreshing,
            enabled = state.items.isNotEmpty() && !state.loading && !state.refreshing,
            onRefresh = viewModel::loadNext
        )
        Spacer(Modifier.height(11.dp))
        RecommendationTabs(
            selected = state.tab,
            onSelect = viewModel::selectTab
        )
        Spacer(Modifier.height(10.dp))
        RecommendationFilters(
            state = state,
            onMovieCategory = viewModel::selectMovieCategory,
            onMovieRegion = viewModel::selectMovieRegion,
            onTvType = viewModel::selectTvType,
            onShowType = viewModel::selectShowType,
            onChartGenre = viewModel::selectChartGenre
        )
        Spacer(Modifier.height(12.dp))

        state.resolveError?.let { message ->
            ResolveErrorBanner(
                message = message,
                onRetry = retryResolve,
                onDismiss = viewModel::dismissResolveError
            )
            Spacer(Modifier.height(10.dp))
        }

        val refreshError = state.error
        if (refreshError != null && state.items.isNotEmpty()) {
            RefreshErrorBanner(
                message = refreshError,
                onRetry = viewModel::retry
            )
            Spacer(Modifier.height(10.dp))
        }

        when {
            state.items.isEmpty() && (state.loading || state.refreshing) ->
                RecommendationSkeleton()

            state.items.isEmpty() && refreshError != null ->
                RecommendationError(
                    message = refreshError,
                    onRetry = viewModel::retry
                )

            state.items.isEmpty() ->
                RecommendationEmpty(onRefresh = viewModel::retry)

            else ->
                RecommendationContent(
                    state = state,
                    onOpen = openItem
                )
        }
    }
}

@Composable
private fun RecommendationHeader(
    refreshing: Boolean,
    enabled: Boolean,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "豆瓣推荐",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = InkPrimary
                )
                Spacer(Modifier.width(8.dp))
                InfoPill(
                    text = "每日精选",
                    color = CinemaRedDark,
                    background = CinemaRedSoft
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = "热门、口碑与分类榜单，点选自动匹配片源",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        val actionShape = CircleShape
        Row(
            modifier = Modifier
                .clip(actionShape)
                .background(
                    CinemaRedSoft.copy(alpha = if (enabled || refreshing) 1f else 0.55f)
                )
                .border(1.dp, CinemaRed.copy(alpha = 0.16f), actionShape)
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onRefresh
                )
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    color = CinemaRedDark,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (enabled) CinemaRedDark else InkTertiary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (refreshing) "加载中" else "换一批",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (enabled || refreshing) CinemaRedDark else InkTertiary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecommendationTabs(
    selected: RecommendationTab,
    onSelect: (RecommendationTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SoftSurface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        RecommendationTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(shape)
                    .background(if (isSelected) CardSurface else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) Hairline else Color.Transparent,
                        shape = shape
                    )
                    .clickable(
                        role = Role.Tab,
                        onClick = { onSelect(tab) }
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = tabIcon(tab),
                    contentDescription = null,
                    tint = if (isSelected) CinemaRed else InkSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) CinemaRedDark else InkSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

private fun tabIcon(tab: RecommendationTab): ImageVector = when (tab) {
    RecommendationTab.MOVIE -> Icons.Rounded.Movie
    RecommendationTab.TV -> Icons.Rounded.Tv
    RecommendationTab.SHOW -> Icons.Rounded.AutoAwesome
    RecommendationTab.CHART -> Icons.Rounded.FormatListNumbered
}

@Composable
private fun RecommendationFilters(
    state: RecommendationUiState,
    onMovieCategory: (MovieCategory) -> Unit,
    onMovieRegion: (MovieRegion) -> Unit,
    onTvType: (TvType) -> Unit,
    onShowType: (ShowType) -> Unit,
    onChartGenre: (ChartGenre) -> Unit
) {
    key(state.tab) {
        when (state.tab) {
            RecommendationTab.MOVIE -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipRow(
                    items = MovieCategory.entries,
                    selected = state.movieCategory,
                    label = { it.label },
                    onSelect = onMovieCategory
                )
                FilterChipRow(
                    items = MovieRegion.entries,
                    selected = state.movieRegion,
                    label = { it.label },
                    onSelect = onMovieRegion
                )
            }

            RecommendationTab.TV -> FilterChipRow(
                items = TvType.entries,
                selected = state.tvType,
                label = { it.label },
                onSelect = onTvType
            )

            RecommendationTab.SHOW -> FilterChipRow(
                items = ShowType.entries,
                selected = state.showType,
                label = { it.label },
                onSelect = onShowType
            )

            RecommendationTab.CHART -> FilterChipRow(
                items = ChartGenre.entries,
                selected = state.chartGenre,
                label = { it.label },
                onSelect = onChartGenre
            )
        }
    }
}

@Composable
private fun <T> FilterChipRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            MoonChip(
                text = label(item),
                selected = item == selected,
                onClick = { onSelect(item) }
            )
        }
    }
}

@Composable
private fun RecommendationContent(
    state: RecommendationUiState,
    onOpen: (RecommendationItem) -> Unit
) {
    val featured = state.featured ?: return
    Column(Modifier.fillMaxWidth()) {
        FeaturedRecommendationCard(
            item = featured,
            resolving = state.resolvingId == featured.stableKey,
            onClick = { onOpen(featured) }
        )
        if (state.moreItems.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "更多精选",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "左右滑动浏览",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary,
                    modifier = Modifier.weight(1f)
                )
                if (state.fromCache) {
                    InfoPill(
                        text = "最近缓存",
                        color = CinemaAmber,
                        background = CinemaAmberSoft
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(state.moreItems, key = { it.stableKey }) { item ->
                    RecommendationPosterCard(
                        item = item,
                        resolving = state.resolvingId == item.stableKey,
                        onClick = { onOpen(item) }
                    )
                }
            }
        } else if (state.fromCache) {
            Spacer(Modifier.height(8.dp))
            InfoPill(
                text = "网络不可用，展示最近缓存",
                color = CinemaAmber,
                background = CinemaAmberSoft
            )
        }
    }
}

@Composable
private fun FeaturedRecommendationCard(
    item: RecommendationItem,
    resolving: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        CardSurface,
                        Color(0xFFFFF5EF),
                        CardSurface
                    )
                )
            )
            .border(1.dp, Hairline, shape)
            .clickable(
                enabled = !resolving,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 34.dp, y = (-34).dp)
                .size(112.dp)
                .clip(CircleShape)
                .background(CinemaRed.copy(alpha = 0.055f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(94.dp)
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                PosterImage(
                    url = item.poster,
                    title = item.title,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(16.dp)
                )
                if (resolving) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = CinemaRed,
                            strokeWidth = 2.5.dp
                        )
                    }
                }
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                val hasPills = item.ratingText != null || item.badge != null
                if (hasPills) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item.ratingText?.let { RatingPill(text = it) }
                        item.badge?.let { badge ->
                            InfoPill(
                                text = badge,
                                color = CinemaRedDark,
                                background = CinemaRedSoft
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        lineHeight = 22.sp
                    ),
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = item.metaLine,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (resolving) "正在匹配片源…" else "查找片源",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = CinemaRedDark
                    )
                    Spacer(Modifier.width(5.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(CinemaRed),
                        contentAlignment = Alignment.Center
                    ) {
                        if (resolving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                color = Color.White,
                                strokeWidth = 1.8.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationPosterCard(
    item: RecommendationItem,
    resolving: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                enabled = !resolving,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Hairline, RoundedCornerShape(16.dp))
        ) {
            PosterImage(
                url = item.poster,
                title = item.title,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(16.dp)
            )
            item.ratingText?.let { rating ->
                RatingPill(
                    text = rating,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }
            item.badge?.let { badge ->
                InfoPill(
                    text = badge,
                    color = CinemaRedDark,
                    background = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                )
            }
            if (resolving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = CinemaRed,
                        strokeWidth = 2.5.dp
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 17.sp
            ),
            color = InkPrimary,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.shortMeta,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 14.sp
            ),
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun RatingPill(
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(CinemaAmberSoft)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = CinemaAmber,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = CinemaAmber,
            maxLines = 1
        )
    }
}

@Composable
private fun RecommendationSkeleton() {
    val featuredShape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(featuredShape)
                .background(CardSurface)
                .border(1.dp, Hairline, featuredShape)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShimmerBox(
                modifier = Modifier
                    .width(94.dp)
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBlock(Modifier.width(46.dp).height(22.dp))
                    SkeletonBlock(Modifier.width(54.dp).height(22.dp))
                }
                Spacer(Modifier.height(16.dp))
                SkeletonBlock(Modifier.fillMaxWidth(0.94f).height(16.dp))
                Spacer(Modifier.height(8.dp))
                SkeletonBlock(Modifier.fillMaxWidth(0.68f).height(16.dp))
                Spacer(Modifier.height(14.dp))
                SkeletonBlock(Modifier.fillMaxWidth(0.42f).height(14.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        SkeletonBlock(Modifier.width(66.dp).height(14.dp))
        Spacer(Modifier.height(10.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false
        ) {
            items(count = 3) {
                Column(Modifier.width(116.dp)) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.68f)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.height(7.dp))
                    SkeletonBlock(Modifier.fillMaxWidth(0.92f).height(13.dp))
                    Spacer(Modifier.height(5.dp))
                    SkeletonBlock(Modifier.fillMaxWidth(0.68f).height(13.dp))
                    Spacer(Modifier.height(7.dp))
                    SkeletonBlock(Modifier.fillMaxWidth(0.52f).height(11.dp))
                }
            }
        }
    }
}

@Composable
private fun SkeletonBlock(modifier: Modifier = Modifier) {
    ShimmerBox(
        modifier = modifier.clip(RoundedCornerShape(6.dp))
    )
}

@Composable
private fun RecommendationError(
    message: String,
    onRetry: () -> Unit
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        corner = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(CinemaRedSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = CinemaRed,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "推荐加载失败",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = InkSecondary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            MoonButton(
                text = "重新加载",
                onClick = onRetry,
                icon = Icons.Rounded.Refresh,
                variant = MoonButtonVariant.SOFT
            )
        }
    }
}

@Composable
private fun RecommendationEmpty(onRefresh: () -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        corner = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(CinemaRedSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = CinemaRed,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "暂无推荐内容",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "换个筛选条件，或稍后再来看看",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            MoonButton(
                text = "重新加载",
                onClick = onRefresh,
                icon = Icons.Rounded.Refresh,
                variant = MoonButtonVariant.SOFT
            )
        }
    }
}

@Composable
private fun RefreshErrorBanner(
    message: String,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CinemaAmberSoft)
            .padding(start = 11.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = CinemaAmber,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "换一批失败：$message",
            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
            color = CinemaAmber,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "重试",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = CinemaAmber,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ResolveErrorBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CinemaErrorSoft)
            .border(1.dp, CinemaError.copy(alpha = 0.16f), shape)
            .padding(start = 11.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = CinemaError,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
            color = CinemaError,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "重试",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = CinemaError,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = 7.dp, vertical = 6.dp)
        )
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "关闭提示",
            tint = CinemaError,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onDismiss)
                .padding(6.dp)
        )
    }
}
