package com.moontv.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.moontv.app.BuildConfig
import com.moontv.app.data.PlaybackSession
import com.moontv.app.data.WatchHistory
import com.moontv.app.data.WatchRecord
import com.moontv.app.data.toPlaybackPayload
import com.moontv.app.ui.UpdateState
import com.moontv.app.ui.TrendingKeywords
import com.moontv.app.ui.UpdateViewModel
import com.moontv.app.ui.components.GlowCard
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonChip
import com.moontv.app.ui.components.MoonLogo
import com.moontv.app.ui.components.SectionHeader
import com.moontv.app.ui.components.moonBackground
import com.moontv.app.ui.components.titleGradient
import com.moontv.app.ui.theme.GlassBorder
import com.moontv.app.ui.theme.MoonCyan
import com.moontv.app.ui.theme.MoonGold
import com.moontv.app.ui.theme.MoonViolet
import com.moontv.app.ui.theme.MoonVioletLight
import com.moontv.app.ui.theme.SpaceBlack
import com.moontv.app.ui.theme.SpaceSurface
import com.moontv.app.ui.theme.TextPrimary
import com.moontv.app.ui.theme.TextSecondary
import com.moontv.app.ui.theme.TextTertiary
import com.moontv.app.util.formatDuration

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onSearchKeyword: (String) -> Unit,
    onOpenSettings: () -> Unit,
    updateViewModel: UpdateViewModel
) {
    val context = LocalContext.current
    val records by WatchHistory.records.collectAsStateWithLifecycle()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val visibleRecords = records.filter { !it.completed && it.episodes.isNotEmpty() && it.positionMs > 0L }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .moonBackground()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))

        HomeHeader(
            updateAvailable = updateState is UpdateState.Available,
            onOpenSettings = onOpenSettings
        )

        Spacer(Modifier.height(24.dp))

        HeroPanel(
            onOpenSearch = onOpenSearch,
            onSearchKeyword = onSearchKeyword
        )

        if (visibleRecords.isNotEmpty()) {
            Spacer(Modifier.height(30.dp))
            SectionHeader(
                title = "继续观看",
                subtitle = "从上次停下的地方继续",
                modifier = Modifier.padding(bottom = 12.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(visibleRecords, key = { it.groupKey }) { record ->
                    ContinueWatchingCard(
                        record = record,
                        onClick = {
                            PlaybackSession.start(context, record.toPlaybackPayload())
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(30.dp))
        SectionHeader(
            title = "热门搜索",
            subtitle = "一次搜索，多源结果",
            modifier = Modifier.padding(bottom = 14.dp)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            TrendingKeywords.items.forEachIndexed { index, keyword ->
                MoonChip(
                    text = keyword,
                    icon = if (index < 3) Icons.Rounded.LocalFireDepartment else null,
                    onClick = { onSearchKeyword(keyword) }
                )
            }
        }

        Spacer(Modifier.height(32.dp))
        SectionHeader(
            title = "更好的观看体验",
            subtitle = "为长时间追剧与倍速观看而设计",
            modifier = Modifier.padding(bottom = 14.dp)
        )
        FeatureRow(
            icon = Icons.Rounded.AutoAwesome,
            color = MoonVioletLight,
            title = "多源聚合",
            subtitle = "同一影片自动合并多个线路，播放失败可随时换源"
        )
        Spacer(Modifier.height(10.dp))
        FeatureRow(
            icon = Icons.Rounded.PlayArrow,
            color = MoonCyan,
            title = "倍速也流畅",
            subtitle = "智能缓冲 + 动态画质上限，1.25x 以上自动优化"
        )
        Spacer(Modifier.height(10.dp))
        FeatureRow(
            icon = Icons.Rounded.SystemUpdate,
            color = MoonGold,
            title = "自动更新",
            subtitle = "每次进入页面自动检测，下载后自动调起安装"
        )

        Spacer(Modifier.height(28.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MoonLogo(showWordmark = false)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "MoonVideo · v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "内容来自第三方聚合接口，仅供学习与交流使用",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary.copy(alpha = 0.7f)
            )
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun HomeHeader(updateAvailable: Boolean, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MoonLogo(Modifier.weight(1f))
        InfoPill("v${BuildConfig.VERSION_NAME}")
        Spacer(Modifier.width(8.dp))
        Box {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, GlassBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "设置",
                    tint = TextSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
            if (updateAvailable) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-2).dp, y = 2.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(MoonCyan)
                        .border(2.dp, SpaceBlack, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun HeroPanel(
    onOpenSearch: () -> Unit,
    onSearchKeyword: (String) -> Unit
) {
    GlowCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(318.dp)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.height * 0.54f,
                center = Offset(size.width * 0.86f, size.height * 0.18f),
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = MoonViolet.copy(alpha = 0.16f),
                radius = size.height * 0.37f,
                center = Offset(size.width * 0.94f, size.height * 0.30f),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.moontv.app.R.drawable.ic_moon_logo),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 54.dp, y = (-20).dp)
                .size(220.dp)
                .alpha(0.14f)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MoonCyan)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "MOON VIDEO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MoonCyan,
                        letterSpacing = 2.6.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(Modifier.height(13.dp))
            Text(
                text = "把电影院\n装进口袋",
                style = MaterialTheme.typography.displayMedium.copy(
                    lineHeight = 43.sp,
                    brush = Brush.linearGradient(
                        listOf(Color.White, MoonVioletLight, MoonCyan.copy(alpha = 0.95f))
                    )
                )
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "聚合多源影视 · 极速搜索 · 倍速也流畅",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 15.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MoonVioletLight,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "搜索电影、剧集、关键词",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(record: WatchRecord, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(252.dp)
            .height(146.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(titleGradient(record.title))
            .clickable(onClick = onClick)
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(record.poster)
                .crossfade(260)
                .build(),
            contentDescription = record.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.46f),
            loading = {},
            error = {}
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, SpaceBlack.copy(alpha = 0.82f))
                    )
                )
        )
        Row(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MoonViolet.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "继续播放",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${record.episodeLabel} · 看到 ${formatDuration(record.positionMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1
                )
            }
        }
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.15f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(record.progress)
                        .height(3.dp)
                        .background(Brush.horizontalGradient(listOf(MoonViolet, MoonCyan)))
                )
            }
        }
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String
) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        corner = 20.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }
    }
}

