package com.moontv.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.moontv.app.R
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

fun Modifier.moonBackground(accent: Boolean = true): Modifier = drawBehind {
    drawRect(
        Brush.verticalGradient(
            listOf(
                SpaceBlack,
                Color(0xFF0A0F1D),
                Color(0xFF080B14),
                SpaceBlack
            )
        )
    )
    if (accent) {
        val topGlowCenter = Offset(size.width * 1.02f, size.height * 0.02f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(MoonViolet.copy(alpha = 0.22f), Color.Transparent),
                center = topGlowCenter,
                radius = size.width * 1.05f
            ),
            radius = size.width * 1.05f,
            center = topGlowCenter
        )
        val sideGlowCenter = Offset(-size.width * 0.22f, size.height * 0.54f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(MoonCyan.copy(alpha = 0.10f), Color.Transparent),
                center = sideGlowCenter,
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = sideGlowCenter
        )
        var seed = 7
        repeat(22) {
            seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
            val x = (seed % 1000) / 1000f * size.width
            seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
            val y = (seed % 1000) / 1000f * size.height
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = if (it % 4 == 0) 1.8f else 1.1f,
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun MoonLogo(modifier: Modifier = Modifier, showWordmark: Boolean = true) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .shadow(16.dp, CircleShape, spotColor = MoonViolet.copy(alpha = 0.6f))
                .clip(CircleShape)
                .background(Color(0xFF11172A))
                .padding(1.dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_moon_logo),
                contentDescription = "MoonVideo",
                modifier = Modifier.fillMaxSize()
            )
        }
        if (showWordmark) {
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "MoonVideo",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.6).sp,
                        brush = Brush.linearGradient(listOf(TextPrimary, MoonVioletLight))
                    )
                )
                Text(
                    text = "月光影视",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextTertiary,
                        letterSpacing = 2.4.sp
                    )
                )
            }
        }
    }
}

@Composable
fun GlowCard(
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF172039),
                        Color(0xFF0E1423),
                        Color(0xFF0B101D)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.18f),
                        MoonViolet.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.03f)
                    )
                ),
                shape = shape
            ),
        content = content
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }
        if (action != null && onAction != null) {
            Text(
                text = action,
                style = MaterialTheme.typography.labelMedium,
                color = MoonCyan,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
fun MoonChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val background = if (selected) {
        Brush.linearGradient(listOf(MoonViolet, Color(0xFF6D5DF6)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.03f)))
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .border(
                1.dp,
                if (selected) MoonVioletLight.copy(alpha = 0.5f) else GlassBorder,
                CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) TextPrimary else TextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
fun InfoPill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TextSecondary,
    background: Color = Color.White.copy(alpha = 0.07f)
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    )
}

@Composable
fun MoonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = Icons.Filled.PlayArrow,
    enabled: Boolean = true
) {
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MoonViolet.copy(alpha = alpha),
                        Color(0xFF6D5DF6).copy(alpha = alpha),
                        MoonCyan.copy(alpha = 0.85f * alpha)
                    )
                )
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
    }
}

@Composable
fun PosterImage(
    url: String,
    title: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(titleGradient(title))
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(url)
                .crossfade(280)
                .build(),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = { ShimmerBox(Modifier.fillMaxSize()) },
            error = { PosterFallback(title) }
        )
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.04f))
            .shimmer()
    )
}

fun Modifier.shimmer(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing)
        ),
        label = "shimmer-progress"
    )
    drawBehind {
        val start = size.width * progress - size.width * 0.4f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                start = Offset(start, 0f),
                end = Offset(start + size.width * 0.55f, size.height)
            )
        )
    }
}

@Composable
fun PosterFallback(title: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(titleGradient(title)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(34.dp)
        )
        Text(
            text = title.take(1),
            style = MaterialTheme.typography.displayMedium,
            color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)
        )
    }
}

fun titleGradient(title: String): Brush {
    val palettes = listOf(
        listOf(Color(0xFF3B2C6B), Color(0xFF161A33)),
        listOf(Color(0xFF123C4A), Color(0xFF10182A)),
        listOf(Color(0xFF4A2435), Color(0xFF171225)),
        listOf(Color(0xFF1E3A5F), Color(0xFF101728)),
        listOf(Color(0xFF463A1B), Color(0xFF171727))
    )
    val colors = palettes[(title.hashCode() and 0x7FFFFFFF) % palettes.size]
    return Brush.linearGradient(colors)
}

@Composable
fun FastScrollBar(
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
    minItems: Int = 24,
    thumbHeight: Dp = 54.dp,
    trackWidth: Dp = 30.dp
) {
    fun visibleCount(info: LazyGridLayoutInfo): Int {
        val viewportHeight = info.viewportSize.height
        if (viewportHeight <= 0) return info.visibleItemsInfo.size
        // 预取/屏外项也可能出现在 visibleItemsInfo 中；按视口几何过滤，
        // 否则 40 集这类“刚好只差一行”的列表会被误判为“全部可见”而隐藏快速条。
        return info.visibleItemsInfo.count { item ->
            item.offset.y < viewportHeight && item.offset.y + item.size.height > 0
        }
    }

    val layoutInfo = gridState.layoutInfo
    val total = layoutInfo.totalItemsCount
    val visible = visibleCount(layoutInfo)
    val canScroll = gridState.canScrollForward || gridState.canScrollBackward
    if (total <= minItems || visible <= 0 || !canScroll || visible >= total) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxFirst = (total - visible).coerceAtLeast(1)
    val progress = (gridState.firstVisibleItemIndex.toFloat() / maxFirst).coerceIn(0f, 1f)

    BoxWithConstraints(modifier.width(trackWidth).fillMaxHeight()) {
        val trackHeightPx = constraints.maxHeight.toFloat()
        val thumbPx = with(density) { thumbHeight.toPx() }
        val maxOffset = (trackHeightPx - thumbPx).coerceAtLeast(1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                // 只以 total / maxOffset 为 key：滚动时 visible 数量会变化，若作为 key
                // 会导致进行中的拖动手势被重置；进度在回调中实时读取，避免使用旧值。
                .pointerInput(total, maxOffset) {
                    var lastTarget = -1
                    var scrollJob: Job? = null
                    fun targetAt(y: Float): Int {
                        val info = gridState.layoutInfo
                        val currentMaxFirst =
                            (info.totalItemsCount - visibleCount(info)).coerceAtLeast(1)
                        val fraction = ((y - thumbPx / 2f) / maxOffset).coerceIn(0f, 1f)
                        return (fraction * currentMaxFirst).roundToInt()
                    }
                    fun scrollToTarget(target: Int) {
                        lastTarget = target
                        scrollJob?.cancel()
                        scrollJob = scope.launch { gridState.scrollToItem(target) }
                    }
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            lastTarget = -1
                            // 以手指落点直接定位，点/拖到哪一段就跳到哪一段。
                            scrollToTarget(targetAt(offset.y))
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val target = targetAt(change.position.y)
                            if (target != lastTarget) {
                                scrollToTarget(target)
                            }
                        },
                        onDragEnd = { lastTarget = -1 },
                        onDragCancel = { lastTarget = -1 }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.07f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, (progress * maxOffset).roundToInt()) }
                    .width(5.dp)
                    .height(thumbHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.verticalGradient(listOf(MoonViolet, MoonCyan))
                    )
            )
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(MoonViolet.copy(alpha = 0.26f), Color.Transparent)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MoonVioletLight,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}
