package com.moontv.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.MovieResult
import com.moontv.app.data.WatchHistory
import com.moontv.app.data.WatchRecord
import com.moontv.app.ui.DetailViewModel
import com.moontv.app.ui.components.AppCard
import com.moontv.app.ui.components.FastScrollBar
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonButton
import com.moontv.app.ui.components.PosterImage
import com.moontv.app.ui.components.SectionHeader
import com.moontv.app.ui.components.appBackground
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
import com.moontv.app.ui.theme.SoftSurfaceStrong
import com.moontv.app.util.episodeDisplayIndices
import com.moontv.app.util.formatDuration
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    group: MovieGroup,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val records by WatchHistory.records.collectAsStateWithLifecycle()
    val watch = records.firstOrNull { it.groupKey == group.key }
    val resolvedWatchVariant = watch?.resolveVariantIndex(group)
    val initialVariant = resolvedWatchVariant ?: 0
    val viewModel: DetailViewModel = viewModel(
        key = "detail-${group.key}",
        factory = viewModelFactory {
            initializer { DetailViewModel(group, initialVariant) }
        }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val variant = group.variants.getOrElse(state.variantIndex) { group.variants.first() }
    val episodes = variant.episodes
    val displayedIndices = remember(episodes.size, state.reversed) {
        episodeDisplayIndices(episodes.size, state.reversed)
    }
    // 观看记录只保留一条：切换线路后不要用旧线路的进度去续播新线路。
    val variantWatch = watch?.takeIf { resolvedWatchVariant == state.variantIndex }
    val activeWatch = variantWatch?.takeIf { !it.completed && it.positionMs > 0L }
    val currentEpisode = variantWatch
        ?.episodeIndex
        ?.coerceIn(0, (episodes.size - 1).coerceAtLeast(0))
        ?: 0
    // 详情页内从选集格、选集面板和底部按钮进入时都遵守同一套续播规则。
    val resumePositionFor: (Int) -> Long = { index ->
        variantWatch
            ?.takeIf { it.episodeIndex == index && !it.completed && it.positionMs > 0L }
            ?.positionMs
            ?: 0L
    }
    var showEpisodeSheet by remember { mutableStateOf(false) }

    LaunchedEffect(watch?.updatedAt, resolvedWatchVariant) {
        if (watch != null && resolvedWatchVariant != null) {
            viewModel.syncVariant(resolvedWatchVariant)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .appBackground(accent = false)
    ) {
        DetailTopBar(onBack = onBack)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                state = gridState,
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 28.dp,
                    top = 14.dp,
                    bottom = 20.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    DetailHeaderCard(
                        group = group,
                        variant = variant,
                        episodeCount = episodes.size
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SynopsisCard(
                        description = group.description,
                        expanded = state.descriptionExpanded,
                        onToggle = viewModel::toggleDescription
                    )
                }

                if (group.variants.size > 1) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(top = 8.dp)) {
                            SectionHeader(
                                title = "播放线路",
                                subtitle = "切换片源不会丢失已记录的观看进度"
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(end = 4.dp)
                            ) {
                                itemsIndexed(group.variants, key = { index, _ -> index }) { index, item ->
                                    VariantCard(
                                        index = index,
                                        item = item,
                                        selected = index == state.variantIndex,
                                        isSeries = group.isSeries,
                                        onClick = { viewModel.selectVariant(index) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (episodes.size > 1 || group.isSeries) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EpisodeSectionHeader(
                            episodeCount = episodes.size,
                            reversed = state.reversed,
                            watch = activeWatch,
                            onToggleReverse = viewModel::toggleReverse
                        )
                    }

                    if (episodes.size == 1) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            SingleEpisodeCard(
                                watching = activeWatch != null,
                                progressMs = activeWatch?.positionMs ?: 0L,
                                onClick = {
                                    viewModel.play(context, 0, resumePositionFor(0))
                                }
                            )
                        }
                    } else {
                        items(displayedIndices, key = { it }) { index ->
                            EpisodeCell(
                                number = index + 1,
                                selected = activeWatch != null && index == currentEpisode,
                                onClick = {
                                    viewModel.play(context, index, resumePositionFor(index))
                                }
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Spacer(Modifier.height(8.dp))
                }
            }

            FastScrollBar(
                gridState = gridState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                minItems = 20
            )
        }

        DetailBottomBar(
            episodeCount = episodes.size,
            episodeIndex = currentEpisode,
            watch = variantWatch,
            isSeries = group.isSeries,
            onPlay = {
                viewModel.play(context, currentEpisode, resumePositionFor(currentEpisode))
            },
            onPickEpisode = { showEpisodeSheet = true }
        )
    }

    if (showEpisodeSheet) {
        EpisodePickerSheet(
            variant = variant,
            episodes = episodes,
            currentEpisode = currentEpisode,
            hasProgress = activeWatch != null,
            reversed = state.reversed,
            onToggleReverse = viewModel::toggleReverse,
            onDismiss = { showEpisodeSheet = false },
            onSelect = { index ->
                showEpisodeSheet = false
                viewModel.play(context, index, resumePositionFor(index))
            }
        )
    }
}

@Composable
private fun DetailTopBar(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SoftSurface)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = InkPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "影片详情",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(thickness = 1.dp, color = Hairline)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeaderCard(
    group: MovieGroup,
    variant: MovieResult,
    episodeCount: Int
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        corner = 22.dp
    ) {
        Row(Modifier.padding(16.dp)) {
            PosterImage(
                url = group.poster,
                title = group.title,
                modifier = Modifier
                    .width(104.dp)
                    .aspectRatio(0.68f),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 153.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoPill(
                        text = if (group.isSeries) "剧集" else "电影",
                        color = if (group.isSeries) CinemaRedDark else CinemaTeal,
                        background = if (group.isSeries) CinemaRedSoft else CinemaTealSoft
                    )
                    InfoPill(
                        text = group.year.ifBlank { "年份未知" },
                        color = InkSecondary,
                        background = SoftSurface
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 29.sp
                    ),
                    color = InkPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${group.typeName.ifBlank { "影视" }} · ${variant.sourceName.ifBlank { variant.source }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoPill(
                        text = if (group.isSeries) "全 $episodeCount 集" else "正片",
                        color = CinemaTeal,
                        background = CinemaTealSoft
                    )
                    if (group.sourceCount > 1) {
                        InfoPill(
                            text = "${group.sourceCount} 个片源",
                            color = CinemaAmber,
                            background = CinemaAmberSoft
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SynopsisCard(
    description: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    var hasOverflow by remember(description) { mutableStateOf(false) }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        corner = 20.dp
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = "剧情简介",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Spacer(Modifier.height(9.dp))
            if (description.isBlank()) {
                Text(
                    text = "暂无简介",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkTertiary
                )
            } else {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                    color = InkSecondary,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (!expanded) hasOverflow = result.hasVisualOverflow
                    },
                    modifier = Modifier.animateContentSize()
                )
                if (hasOverflow || expanded) {
                    Spacer(Modifier.height(7.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onToggle)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (expanded) "收起简介" else "展开全部",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = CinemaRedDark
                        )
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = CinemaRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VariantCard(
    index: Int,
    item: MovieResult,
    selected: Boolean,
    isSeries: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .width(154.dp)
            .clip(shape)
            .background(if (selected) CinemaRedSoft else CardSurface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) CinemaRed else Hairline,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "线路 ${index + 1}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) CinemaRedDark else InkPrimary
            )
            Spacer(Modifier.weight(1f))
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "已选线路",
                    tint = CinemaRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.sourceName.ifBlank { item.source },
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = if (isSeries) "${item.episodes.size} 集可用" else "完整正片",
            style = MaterialTheme.typography.labelSmall,
            color = InkTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EpisodeSectionHeader(
    episodeCount: Int,
    reversed: Boolean,
    watch: WatchRecord?,
    onToggleReverse: () -> Unit
) {
    Column(Modifier.padding(top = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "选集",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = InkPrimary
            )
            Spacer(Modifier.width(8.dp))
            InfoPill(
                text = "共 $episodeCount 集",
                color = InkSecondary,
                background = SoftSurface
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (reversed) CinemaRedSoft else CardSurface)
                    .border(
                        width = 1.dp,
                        color = if (reversed) CinemaRed.copy(alpha = 0.25f) else HairlineStrong,
                        shape = CircleShape
                    )
                    .clickable(role = Role.Button, onClick = onToggleReverse)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = null,
                    tint = if (reversed) CinemaRed else InkSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (reversed) "倒序" else "正序",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (reversed) CinemaRedDark else InkSecondary
                )
            }
        }
        if (watch != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CinemaTealSoft)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = CinemaTeal,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "上次看到 ${watch.episodeLabel} · ${formatDuration(watch.positionMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaTeal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SingleEpisodeCard(
    watching: Boolean,
    progressMs: Long,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (watching) CinemaRedSoft else CardSurface)
            .border(
                width = 1.dp,
                color = if (watching) CinemaRed.copy(alpha = 0.25f) else Hairline,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (watching) CinemaRed else SoftSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = if (watching) Color.White else CinemaRed,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "第 1 集",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Text(
                text = if (watching) {
                    "上次看到 ${formatDuration(progressMs)}"
                } else {
                    "共 1 集"
                },
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }
        Text(
            text = if (watching) "继续播放" else "播放",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = CinemaRedDark
        )
    }
}

@Composable
private fun EpisodeCell(
    number: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(if (selected) CinemaRed else CardSurface)
            .border(
                width = 1.dp,
                color = if (selected) CinemaRed else Hairline,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else InkPrimary
            )
            if (selected) {
                Text(
                    text = "上次",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 10.sp
                    ),
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
        }
    }
}

@Composable
private fun DetailBottomBar(
    episodeCount: Int,
    episodeIndex: Int,
    watch: WatchRecord?,
    isSeries: Boolean,
    onPlay: () -> Unit,
    onPickEpisode: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardSurface)
    ) {
        HorizontalDivider(thickness = 1.dp, color = Hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val resume = watch != null && !watch.completed && watch.positionMs > 0L
            val text = when {
                isSeries && resume -> "继续播放 第${episodeIndex + 1}集"
                isSeries -> "播放第${episodeIndex + 1}集"
                episodeCount == 1 && resume -> "继续播放 · ${formatDuration(watch!!.positionMs)}"
                episodeCount == 1 -> "播放正片"
                resume -> "继续播放"
                else -> "播放"
            }
            MoonButton(
                text = text,
                onClick = onPlay,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                icon = Icons.Rounded.PlayArrow
            )
            if (episodeCount > 1) {
                val shape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(shape)
                        .background(CinemaRedSoft)
                        .border(1.dp, CinemaRed.copy(alpha = 0.16f), shape)
                        .clickable(role = Role.Button, onClick = onPickEpisode),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatListNumbered,
                        contentDescription = "选集",
                        tint = CinemaRedDark,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EpisodePickerSheet(
    variant: MovieResult,
    episodes: List<String>,
    currentEpisode: Int,
    hasProgress: Boolean,
    reversed: Boolean,
    onToggleReverse: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val displayedIndices = remember(episodes.size, reversed) {
        episodeDisplayIndices(episodes.size, reversed)
    }
    val closeAndSelect: (Int) -> Unit = { index ->
        scope.launch {
            sheetState.hide()
            onDismiss()
            onSelect(index)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardSurface,
        contentColor = InkPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(SoftSurfaceStrong)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "选择选集",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${variant.sourceName.ifBlank { variant.source }} · 共 ${episodes.size} 集",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (reversed) CinemaRedSoft else SoftSurface)
                        .border(
                            width = 1.dp,
                            color = if (reversed) CinemaRed.copy(alpha = 0.25f) else Hairline,
                            shape = CircleShape
                        )
                        .clickable(role = Role.Button, onClick = onToggleReverse)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (reversed) {
                            Icons.Rounded.KeyboardArrowDown
                        } else {
                            Icons.Rounded.KeyboardArrowUp
                        },
                        contentDescription = null,
                        tint = if (reversed) CinemaRed else InkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (reversed) "倒序" else "正序",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (reversed) CinemaRedDark else InkSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SoftSurface)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = InkSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(390.dp)
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    state = gridState,
                    contentPadding = PaddingValues(end = 30.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayedIndices, key = { it }) { index ->
                        EpisodeCell(
                            number = index + 1,
                            selected = hasProgress && index == currentEpisode,
                            onClick = { closeAndSelect(index) }
                        )
                    }
                }
                FastScrollBar(
                    gridState = gridState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight(),
                    minItems = 20
                )
            }
        }
    }
}
