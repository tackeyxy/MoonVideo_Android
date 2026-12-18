package com.moontv.app.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.MovieResult
import com.moontv.app.data.WatchHistory
import com.moontv.app.data.WatchRecord
import com.moontv.app.ui.DetailViewModel
import com.moontv.app.ui.components.FastScrollBar
import com.moontv.app.ui.components.GlowCard
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonButton
import com.moontv.app.ui.components.MoonChip
import com.moontv.app.ui.components.PosterImage
import com.moontv.app.ui.components.SectionHeader
import com.moontv.app.ui.components.moonBackground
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
    val currentEpisode = variantWatch?.episodeIndex?.coerceIn(0, (episodes.size - 1).coerceAtLeast(0)) ?: 0
    // 详情页内从头像卡片、选集格、选集面板进入时都遵守同一套续播规则。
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .moonBackground()
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            state = gridState,
            contentPadding = PaddingValues(bottom = 170.dp, start = 20.dp, end = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                DetailHero(group = group, variant = variant)
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 18.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoPill(group.year, color = TextPrimary)
                        InfoPill(group.typeName, color = MoonVioletLight)
                        InfoPill(
                            if (group.isSeries) "${episodes.size} 集" else "正片",
                            color = MoonCyan
                        )
                        InfoPill(
                            if (group.sourceCount > 1) "${group.sourceCount} 个线路" else variant.sourceName.ifBlank { variant.source },
                            color = MoonGold
                        )
                    }
                    if (group.description.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = group.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = if (state.descriptionExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.animateContentSize()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (state.descriptionExpanded) "收起" else "展开简介",
                            style = MaterialTheme.typography.labelMedium,
                            color = MoonCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { viewModel.toggleDescription() }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (group.variants.size > 1) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = 24.dp)) {
                        SectionHeader(
                            title = "播放线路",
                            subtitle = "共 ${group.variants.size} 条线路，优先使用集数更完整的片源",
                            modifier = Modifier.padding(bottom = 11.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            items(group.variants.size, key = { it }) { index ->
                                val item = group.variants[index]
                                val selected = index == state.variantIndex
                                SourceChip(
                                    index = index,
                                    item = item,
                                    selected = selected,
                                    onClick = { viewModel.selectVariant(index) }
                                )
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 26.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "选集",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Spacer(Modifier.width(8.dp))
                        InfoPill("${episodes.size} 集", color = TextTertiary)
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, GlassBorder, CircleShape)
                                .clickable { viewModel.toggleReverse() }
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = null,
                                tint = if (state.reversed) MoonCyan else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (state.reversed) "倒序" else "正序",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.reversed) MoonCyan else TextSecondary
                            )
                        }
                        Spacer(Modifier.width(7.dp))
                        IconButton(
                            onClick = { showEpisodeSheet = true },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FormatListNumbered,
                                contentDescription = "打开选集列表",
                                tint = TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    if (variantWatch != null && variantWatch.durationMs > 0 && !variantWatch.completed) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "上次看到 ${variantWatch.episodeLabel} · ${formatDuration(variantWatch.positionMs)}，点击底部按钮继续播放",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    Spacer(Modifier.height(13.dp))
                }
            }

            if (episodes.size == 1) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    MoviePlayCard(
                        label = if (group.isSeries) "第1集" else "正片",
                        watching = variantWatch != null && !variantWatch.completed,
                        onClick = { viewModel.play(context, 0, resumePositionFor(0)) }
                    )
                }
            } else {
                items(displayedIndices, key = { it }) { index ->
                    EpisodeCell(
                        number = index + 1,
                        selected = index == currentEpisode && variantWatch != null,
                        onClick = { viewModel.play(context, index, resumePositionFor(index)) }
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(12.dp))
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(112.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(SpaceBlack.copy(alpha = 0.86f), Color.Transparent)
                    )
                )
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 14.dp, top = 8.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.34f))
                .border(1.dp, GlassBorder, CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }

        FastScrollBar(
            gridState = gridState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(top = 160.dp, bottom = 150.dp, end = 2.dp),
            minItems = 20
        )

        BottomPlayBar(
            episodeCount = episodes.size,
            episodeIndex = currentEpisode,
            watch = variantWatch,
            isSeries = group.isSeries,
            onPlay = {
                viewModel.play(context, currentEpisode, resumePositionFor(currentEpisode))
            },
            onPickEpisode = { showEpisodeSheet = true },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }

    if (showEpisodeSheet) {
        EpisodePickerSheet(
            variant = variant,
            episodes = episodes,
            currentEpisode = currentEpisode,
            hasProgress = variantWatch != null,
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
private fun DetailHero(group: MovieGroup, variant: MovieResult) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(386.dp)
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(group.poster)
                .crossfade(300)
                .build(),
            contentDescription = group.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(386.dp),
            loading = {},
            error = {}
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            SpaceBlack.copy(alpha = 0.30f),
                            Color.Transparent,
                            SpaceBlack.copy(alpha = 0.55f),
                            SpaceBlack
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(top = 140.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            PosterImage(
                url = group.poster,
                title = group.title,
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(0.68f)
                    .border(1.dp, GlassBorderStrong, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(Modifier.width(15.dp))
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    InfoPill(if (group.isSeries) "剧集" else "电影", color = MoonGold)
                    InfoPill(group.year, color = TextSecondary)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        lineHeight = 32.sp
                    ),
                    color = TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "${group.typeName} · ${variant.sourceName.ifBlank { variant.source }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SourceChip(
    index: Int,
    item: MovieResult,
    selected: Boolean,
    onClick: () -> Unit
) {
    val host = remember(item.episodes.firstOrNull()) {
        runCatching { Uri.parse(item.episodes.firstOrNull().orEmpty()).host }.getOrNull()
    }
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) {
                    Brush.linearGradient(listOf(MoonViolet.copy(alpha = 0.32f), MoonCyan.copy(alpha = 0.10f)))
                } else {
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.055f), Color.White.copy(alpha = 0.025f)))
                }
            )
            .border(
                1.dp,
                if (selected) MoonVioletLight.copy(alpha = 0.65f) else GlassBorder,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "线路 ${index + 1}",
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) TextPrimary else TextSecondary
            )
            Spacer(Modifier.weight(1f))
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MoonCyan,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.sourceName.ifBlank { item.source },
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!host.isNullOrBlank()) {
            Text(
                text = host,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EpisodeCell(
    number: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (selected) {
                    Brush.linearGradient(listOf(MoonViolet, Color(0xFF6D5DF6)))
                } else {
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.035f)))
                }
            )
            .border(
                1.dp,
                if (selected) MoonVioletLight.copy(alpha = 0.7f) else GlassBorder,
                RoundedCornerShape(13.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) TextPrimary else TextSecondary
            )
            if (selected) {
                Text(
                    text = "上次",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = TextPrimary.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun MoviePlayCard(label: String, watching: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(MoonViolet.copy(alpha = 0.26f), Color.White.copy(alpha = 0.05f))
                )
            )
            .border(1.dp, MoonVioletLight.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MoonViolet),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (watching) "继续观看" else "立即播放",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = MoonCyan,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun BottomPlayBar(
    episodeCount: Int,
    episodeIndex: Int,
    watch: WatchRecord?,
    isSeries: Boolean,
    onPlay: () -> Unit,
    onPickEpisode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF161F36).copy(alpha = 0.98f),
                        Color(0xFF0E1423).copy(alpha = 0.98f)
                    )
                )
            )
            .border(1.dp, GlassBorderStrong, RoundedCornerShape(24.dp))
            .padding(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val resume = watch != null && !watch.completed && watch.positionMs > 0
        val text = when {
            isSeries && resume -> "继续播放 第${episodeIndex + 1}集"
            isSeries -> "播放 第${episodeIndex + 1}集"
            episodeCount == 1 && resume -> "继续播放 · ${formatDuration(watch!!.positionMs)}"
            episodeCount == 1 -> "播放正片"
            resume -> "继续播放"
            else -> "播放"
        }
        MoonButton(
            text = text,
            onClick = onPlay,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(7.dp))
        IconButton(
            onClick = onPickEpisode,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, GlassBorder, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.FormatListNumbered,
                contentDescription = "选集",
                tint = TextSecondary,
                modifier = Modifier.size(21.dp)
            )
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
        containerColor = SpaceSurface,
        contentColor = TextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "选集",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "${variant.sourceName.ifBlank { variant.source }} · 共 ${episodes.size} 集",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, GlassBorder, CircleShape)
                        .clickable(onClick = onToggleReverse)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (reversed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = null,
                            tint = MoonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (reversed) "倒序" else "正序",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
                Spacer(Modifier.width(7.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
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
                    contentPadding = PaddingValues(end = 32.dp),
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

