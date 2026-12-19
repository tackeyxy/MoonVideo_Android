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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.moontv.app.ui.theme.CardSurface
import com.moontv.app.ui.theme.CinemaError
import com.moontv.app.ui.theme.CinemaRed
import com.moontv.app.ui.theme.CinemaRedDark
import com.moontv.app.ui.theme.CinemaRedSoft
import com.moontv.app.ui.theme.CinemaTeal
import com.moontv.app.ui.theme.Hairline
import com.moontv.app.ui.theme.HairlineStrong
import com.moontv.app.ui.theme.InkPrimary
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.PageBackground
import com.moontv.app.ui.theme.SoftSurface
import com.moontv.app.ui.theme.SoftSurfaceStrong
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

fun Modifier.appBackground(accent: Boolean = true): Modifier = drawBehind {
    drawRect(PageBackground)
    if (accent) {
        val topGlow = Offset(size.width * 0.96f, size.height * 0.02f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CinemaRed.copy(alpha = 0.075f), Color.Transparent),
                center = topGlow,
                radius = size.width * 0.9f
            ),
            radius = size.width * 0.9f,
            center = topGlow
        )
        val lowerGlow = Offset(size.width * 0.02f, size.height * 0.88f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CinemaTeal.copy(alpha = 0.055f), Color.Transparent),
                center = lowerGlow,
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = lowerGlow
        )
    }
}

@Composable
fun MoonLogo(
    modifier: Modifier = Modifier,
    showWordmark: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFF37261), CinemaRed, CinemaRedDark)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "MoonVideo",
                tint = Color.White,
                modifier = Modifier
                    .size(26.dp)
                    .offset(x = 1.dp)
            )
        }
        if (showWordmark) {
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "MoonVideo",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp
                    ),
                    color = InkPrimary
                )
                Text(
                    text = "月光影视",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
                    color = InkSecondary
                )
            }
        }
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    corner: Dp = 20.dp,
    background: Color = CardSurface,
    borderColor: Color = Hairline,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape),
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
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = InkPrimary
            )
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }
        if (action != null && onAction != null) {
            Text(
                text = action,
                style = MaterialTheme.typography.labelMedium,
                color = CinemaRed,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

enum class MoonButtonVariant {
    PRIMARY,
    SOFT,
    OUTLINE,
    DANGER
}

@Composable
fun MoonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = Icons.Filled.PlayArrow,
    enabled: Boolean = true,
    variant: MoonButtonVariant = MoonButtonVariant.PRIMARY
) {
    val alpha = if (enabled) 1f else 0.42f
    val container = when (variant) {
        MoonButtonVariant.PRIMARY -> CinemaRed
        MoonButtonVariant.SOFT -> CinemaRedSoft
        MoonButtonVariant.OUTLINE -> CardSurface
        MoonButtonVariant.DANGER -> CinemaError.copy(alpha = 0.10f)
    }
    val contentColor = when (variant) {
        MoonButtonVariant.PRIMARY -> Color.White
        MoonButtonVariant.SOFT -> CinemaRedDark
        MoonButtonVariant.OUTLINE -> InkPrimary
        MoonButtonVariant.DANGER -> CinemaError
    }
    val borderColor = when (variant) {
        MoonButtonVariant.PRIMARY -> Color.Transparent
        MoonButtonVariant.SOFT -> CinemaRed.copy(alpha = 0.16f)
        MoonButtonVariant.OUTLINE -> HairlineStrong
        MoonButtonVariant.DANGER -> CinemaError.copy(alpha = 0.22f)
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(container.copy(alpha = container.alpha * alpha))
            .border(1.dp, borderColor.copy(alpha = borderColor.alpha * alpha), shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = contentColor.alpha * alpha),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = contentColor.copy(alpha = contentColor.alpha * alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MoonChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.42f
    val contentColor = if (selected) Color.White else InkSecondary
    val shape = CircleShape
    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(
                when {
                    selected -> CinemaRed
                    else -> CardSurface
                }.copy(alpha = alpha)
            )
            .border(
                width = 1.dp,
                color = if (selected) CinemaRed else HairlineStrong,
                shape = shape
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = (iconTint ?: contentColor).copy(
                    alpha = (iconTint ?: contentColor).alpha * alpha
                ),
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor.copy(alpha = contentColor.alpha * alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun InfoPill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = InkSecondary,
    background: Color = SoftSurface
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    )
}

@Composable
fun PosterImage(
    url: String,
    title: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(titleGradient(title))
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(url)
                .crossfade(260)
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
            .background(SoftSurface)
            .shimmer()
    )
}

fun Modifier.shimmer(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = LinearEasing)
        ),
        label = "shimmer-progress"
    )
    drawBehind {
        val start = size.width * progress - size.width * 0.4f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.72f),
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
            tint = Color.White.copy(alpha = 0.86f),
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = title.take(1),
            style = MaterialTheme.typography.displayMedium,
            color = Color.White.copy(alpha = 0.36f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        )
    }
}

fun titleGradient(title: String): Brush {
    val palettes = listOf(
        listOf(Color(0xFFF3B09D), Color(0xFFC65545)),
        listOf(Color(0xFFA8D7D1), Color(0xFF36857C)),
        listOf(Color(0xFFF0D095), Color(0xFFB6763A)),
        listOf(Color(0xFFC3CCE8), Color(0xFF6274B0)),
        listOf(Color(0xFFE7BBD0), Color(0xFF97547B))
    )
    val colors = palettes[(title.hashCode() and 0x7FFFFFFF) % palettes.size]
    return Brush.linearGradient(colors)
}

@Composable
fun SoftDivider(
    modifier: Modifier = Modifier,
    startInset: Dp = 0.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(1.dp)
            .background(Hairline)
    )
}

@Composable
fun moonSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = CinemaRed,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Color(0xFF9AA1AD),
    uncheckedTrackColor = SoftSurfaceStrong,
    uncheckedBorderColor = HairlineStrong
)

@Composable
fun FastScrollBar(
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
    minItems: Int = 24,
    thumbHeight: Dp = 52.dp,
    trackWidth: Dp = 28.dp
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
                    .background(InkPrimary.copy(alpha = 0.08f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, (progress * maxOffset).roundToInt()) }
                    .width(4.dp)
                    .height(thumbHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CinemaRed)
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
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(CinemaRedSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CinemaRed,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}
