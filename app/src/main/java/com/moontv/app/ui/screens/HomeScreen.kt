package com.moontv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moontv.app.data.GroupSnapshotStore
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.PlaybackSession
import com.moontv.app.data.WatchHistory
import com.moontv.app.data.WatchRecord
import com.moontv.app.data.toPlaybackPayload
import com.moontv.app.ui.HomeViewModel
import com.moontv.app.ui.TrendingKeywords
import com.moontv.app.ui.UpdateState
import com.moontv.app.ui.UpdateViewModel
import com.moontv.app.ui.components.MoonChip
import com.moontv.app.ui.components.MoonLogo
import com.moontv.app.ui.components.PosterImage
import com.moontv.app.ui.components.SectionHeader
import com.moontv.app.ui.components.appBackground
import com.moontv.app.ui.theme.CardSurface
import com.moontv.app.ui.theme.CinemaAmber
import com.moontv.app.ui.theme.CinemaAmberSoft
import com.moontv.app.ui.theme.CinemaRed
import com.moontv.app.ui.theme.CinemaRedDark
import com.moontv.app.ui.theme.Hairline
import com.moontv.app.ui.theme.InkPrimary
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.SoftSurface
import com.moontv.app.util.formatDuration

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onSearchKeyword: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetail: (MovieGroup) -> Unit,
    updateViewModel: UpdateViewModel
) {
    val context = LocalContext.current
    val homeViewModel: HomeViewModel = viewModel()
    val records by WatchHistory.records.collectAsStateWithLifecycle()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val visibleRecords = records.filter {
        !it.completed && it.episodes.isNotEmpty() && it.positionMs > 0L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .appBackground()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))

        HomeHeader(
            updateAvailable = updateState is UpdateState.Available,
            onOpenSettings = onOpenSettings
        )

        Spacer(Modifier.height(20.dp))

        SearchHero(onOpenSearch = onOpenSearch)

        if (visibleRecords.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            SectionHeader(
                title = "继续观看",
                subtitle = "从上次停下的地方接着看",
                modifier = Modifier.padding(bottom = 12.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 4.dp)
            ) {
                items(visibleRecords, key = { it.groupKey }) { record ->
                    ContinueWatchingCard(
                        record = record,
                        onClick = {
                            val group = GroupSnapshotStore.find(context, record.groupKey)
                            val payload = if (group != null) {
                                val variantIndex = record.resolveVariantIndex(group)
                                val variant = group.variants[variantIndex]
                                group.toPlaybackPayload(
                                    variantIndex = variantIndex,
                                    episodeIndex = record.episodeIndex.coerceIn(
                                        0,
                                        (variant.episodes.size - 1).coerceAtLeast(0)
                                    ),
                                    startPositionMs = if (record.completed) 0L else record.positionMs
                                )
                            } else {
                                record.toPlaybackPayload()
                            }
                            PlaybackSession.start(context, payload)
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        HomeRecommendationSection(
            viewModel = homeViewModel,
            onOpenDetail = onOpenDetail,
            onFallbackSearch = onSearchKeyword
        )

        Spacer(Modifier.height(28.dp))
        SectionHeader(
            title = "热门搜索",
            subtitle = "点一下，直接查看多源聚合结果",
            modifier = Modifier.padding(bottom = 12.dp)
        )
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

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun HomeHeader(
    updateAvailable: Boolean,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MoonLogo(Modifier.weight(1f))
        if (updateAvailable) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(CinemaAmberSoft)
                    .border(1.dp, CinemaAmber.copy(alpha = 0.18f), CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenSettings)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = CinemaAmber,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "发现新版本",
                    style = MaterialTheme.typography.labelMedium,
                    color = CinemaAmber
                )
            }
        }
    }
}

@Composable
private fun SearchHero(onOpenSearch: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFFFFE7DF),
                        Color(0xFFFFF2E7),
                        CardSurface
                    )
                )
            )
            .border(1.dp, Color(0xFFF0D9D0), shape)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = (-38).dp)
                .size(148.dp)
                .clip(CircleShape)
                .background(CinemaRed.copy(alpha = 0.06f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 64.dp, y = 6.dp)
                .size(156.dp)
                .border(1.dp, CinemaRed.copy(alpha = 0.10f), CircleShape)
        )

        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(CinemaRed)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "发现好片",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = CinemaRedDark
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "想看的电影，\n从这里开始",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 26.sp,
                            lineHeight = 35.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "多线路片源，自动匹配完整剧集。",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = InkSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.78f))
                        .border(1.dp, CinemaRed.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = CinemaRed,
                        modifier = Modifier
                            .size(38.dp)
                            .offset(x = 1.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardSurface)
                    .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = onOpenSearch)
                    .padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = InkSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "搜索电影、剧集或演员",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CinemaRed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(record: WatchRecord, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val progress = record.progress.coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .width(304.dp)
            .clip(shape)
            .background(CardSurface)
            .border(1.dp, Hairline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PosterImage(
            url = record.poster,
            title = record.title,
            modifier = Modifier
                .width(62.dp)
                .height(86.dp),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .height(86.dp)
        ) {
            Text(
                text = record.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 18.sp
                ),
                color = InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${record.episodeLabel} · 看到 ${formatDuration(record.positionMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(SoftSurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceAtLeast(0.03f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(CinemaRed)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "继续",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = CinemaRedDark
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = CinemaRed,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
