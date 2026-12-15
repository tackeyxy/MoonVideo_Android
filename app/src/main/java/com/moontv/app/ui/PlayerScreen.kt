package com.moontv.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.moontv.app.data.PlaybackVariant
import com.moontv.app.ui.components.GlowCard
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonChip
import com.moontv.app.ui.theme.GlassBorder
import com.moontv.app.ui.theme.MoonCoral
import com.moontv.app.ui.theme.MoonCyan
import com.moontv.app.ui.theme.MoonGold
import com.moontv.app.ui.theme.MoonViolet
import com.moontv.app.ui.theme.MoonVioletLight
import com.moontv.app.ui.theme.SpaceBlack
import com.moontv.app.ui.theme.SpaceSurface
import com.moontv.app.ui.theme.TextPrimary
import com.moontv.app.ui.theme.TextSecondary
import com.moontv.app.ui.theme.TextTertiary
import com.moontv.app.util.episodeDisplayIndices
import com.moontv.app.util.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var controlsVisible by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var showEpisodes by remember { mutableStateOf(false) }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    DisposableEffect(state.isPlaying) {
        val activity = context.findActivity()
        if (state.isPlaying) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { }
    }

    LaunchedEffect(controlsVisible, state.isPlaying, showSettings, showEpisodes, state.error, seekPreview) {
        if (controlsVisible && state.isPlaying && !showSettings && !showEpisodes &&
            state.error == null && seekPreview == null
        ) {
            delay(4_200)
            controlsVisible = false
        }
    }
    LaunchedEffect(state.error) {
        if (state.error != null) controlsVisible = true
    }
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(760)
            seekFeedback = null
        }
    }

    BackHandler {
        when {
            showSettings -> showSettings = false
            showEpisodes -> showEpisodes = false
            else -> {
                viewModel.pause()
                onBack()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = viewModel.exoPlayer
                }
            },
            update = { view -> view.player = viewModel.exoPlayer },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            val forward = offset.x > size.width / 2f
                            viewModel.seekBy(if (forward) 10_000L else -10_000L)
                            seekFeedback = if (forward) "+10 秒" else "-10 秒"
                            controlsVisible = true
                        }
                    )
                }
        )

        AnimatedVisibility(
            visible = state.isBuffering && state.error == null && !controlsVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = MoonCyan,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = state.bufferingHint ?: "正在缓冲…",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        if (seekFeedback != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = seekFeedback!!,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) {
                PlayerTopBar(
                    state = state,
                    onBack = {
                        viewModel.pause()
                        onBack()
                    },
                    onSettings = { showSettings = true },
                    onSpeed = { showSettings = true }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CenterControls(
                        isPlaying = state.isPlaying,
                        isBuffering = state.isBuffering,
                        isEnded = state.playbackState == Player.STATE_ENDED,
                        bufferingHint = state.bufferingHint,
                        onReplay = { viewModel.seekBy(-10_000L) },
                        onToggle = viewModel::togglePlay,
                        onForward = { viewModel.seekBy(10_000L) }
                    )
                }
                PlayerBottomBar(
                    state = state,
                    seekPreview = seekPreview,
                    onSeek = {
                        viewModel.seekTo(it)
                        seekPreview = null
                    },
                    onScrub = { seekPreview = it },
                    onEpisodes = { showEpisodes = true },
                    onNext = viewModel::nextEpisode,
                    onFullscreen = {
                        val activity = context.findActivity() ?: return@PlayerBottomBar
                        activity.requestedOrientation = if (isLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    },
                    isLandscape = isLandscape
                )
            }
        }

        if (state.error != null) {
            PlayerErrorOverlay(
                message = state.error.orEmpty(),
                hasMultipleVariants = viewModel.variants.size > 1,
                onRetry = viewModel::retry,
                onSwitchLine = { showEpisodes = true },
                onBack = {
                    viewModel.pause()
                    onBack()
                }
            )
        }
    }

    if (showSettings) {
        PlayerSettingsSheet(
            state = state,
            variants = viewModel.variants,
            onDismiss = { showSettings = false },
            onSpeed = viewModel::setSpeed,
            onSmartBuffer = viewModel::setSmartBuffer,
            onSwitchVariant = {
                viewModel.switchVariant(it)
                showSettings = false
            },
            onRetry = {
                viewModel.retry()
                showSettings = false
            }
        )
    }

    if (showEpisodes) {
        PlayerEpisodeSheet(
            state = state,
            variants = viewModel.variants,
            episodes = viewModel.currentEpisodes,
            onDismiss = { showEpisodes = false },
            onSelect = { index ->
                viewModel.setEpisode(index)
                showEpisodes = false
            },
            onSwitchVariant = viewModel::switchVariant
        )
    }
}

@Composable
private fun PlayerTopBar(
    state: PlayerUiState,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onSpeed: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                )
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.09f))
        ) {
            Icon(
                Icons.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (state.episodeCount > 1) {
                    "${state.episodeLabel} · ${state.variantName}"
                } else {
                    state.variantName
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
        if (state.qualityLabel != null) {
            InfoPill(
                text = "${state.qualityLabel} 上限",
                color = MoonCyan,
                background = Color.Black.copy(alpha = 0.36f)
            )
            Spacer(Modifier.width(7.dp))
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.09f))
                .clickable(onClick = onSpeed)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = "${formatSpeed(state.speed)}x",
                style = MaterialTheme.typography.labelLarge,
                color = MoonCyan
            )
        }
        Spacer(Modifier.width(7.dp))
        IconButton(
            onClick = onSettings,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.09f))
        ) {
            Icon(
                Icons.Rounded.Settings,
                contentDescription = "播放设置",
                tint = TextPrimary,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun CenterControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    isEnded: Boolean,
    bufferingHint: String?,
    onReplay: () -> Unit,
    onToggle: () -> Unit,
    onForward: () -> Unit
) {
    if (isBuffering) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.30f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MoonCyan,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = bufferingHint ?: "正在缓冲…",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary.copy(alpha = 0.82f),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.38f))
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        IconButton(
            onClick = onReplay,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.24f))
        ) {
            Icon(
                Icons.Rounded.Replay10,
                contentDescription = "后退10秒",
                tint = TextPrimary,
                modifier = Modifier.size(27.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(MoonViolet, Color(0xFF6D5DF6))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = when {
                    isEnded -> "重播"
                    isPlaying -> "暂停"
                    else -> "播放"
                },
                tint = Color.White,
                modifier = Modifier.size(38.dp)
            )
        }
        IconButton(
            onClick = onForward,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.24f))
        ) {
            Icon(
                Icons.Rounded.Forward10,
                contentDescription = "前进10秒",
                tint = TextPrimary,
                modifier = Modifier.size(27.dp)
            )
        }
    }
}

@Composable
private fun PlayerBottomBar(
    state: PlayerUiState,
    seekPreview: Long?,
    onSeek: (Long) -> Unit,
    onScrub: (Long?) -> Unit,
    onEpisodes: () -> Unit,
    onNext: () -> Unit,
    onFullscreen: () -> Unit,
    isLandscape: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        PlayerSeekBar(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            bufferedMs = state.bufferedMs,
            onSeek = onSeek,
            onScrub = onScrub
        )
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatDuration(seekPreview ?: state.positionMs),
                style = MaterialTheme.typography.labelSmall,
                color = if (seekPreview != null) MoonCyan else TextSecondary
            )
            Text(
                text = " / ${formatDuration(state.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (state.episodeCount > 1) "选集 · 第${state.episodeIndex + 1}集" else "选集",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(onClick = onEpisodes)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = onNext,
                enabled = state.episodeIndex < state.episodeCount - 1,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "下一集",
                    tint = if (state.episodeIndex < state.episodeCount - 1) TextPrimary else TextTertiary,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = onFullscreen,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    if (isLandscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = "全屏",
                    tint = TextPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun PlayerSeekBar(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    onSeek: (Long) -> Unit,
    onScrub: (Long?) -> Unit
) {
    val duration = durationMs.coerceAtLeast(1L)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val fraction = if (dragging) dragFraction else {
        (positionMs.toFloat() / duration).coerceIn(0f, 1f)
    }
    val buffered = (bufferedMs.toFloat() / duration).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val trackY = size.height / 2f
            val trackHeight = 4.dp.toPx()
            val corner = CornerRadius(trackHeight / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.15f),
                topLeft = Offset(0f, trackY - trackHeight / 2f),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.32f),
                topLeft = Offset(0f, trackY - trackHeight / 2f),
                size = Size(size.width * buffered, trackHeight),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(MoonViolet, MoonCyan)),
                topLeft = Offset(0f, trackY - trackHeight / 2f),
                size = Size(size.width * fraction, trackHeight),
                cornerRadius = corner
            )
            val handleX = size.width * fraction
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = Offset(handleX, trackY)
            )
            drawCircle(
                color = MoonViolet.copy(alpha = 0.5f),
                radius = 9.dp.toPx(),
                center = Offset(handleX, trackY),
                style = Stroke(1.5.dp.toPx())
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(duration) {
                    detectTapGestures { offset ->
                        val value = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeek((value * duration).toLong())
                    }
                }
                .pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                            onScrub((dragFraction * duration).toLong())
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                            onScrub((dragFraction * duration).toLong())
                        },
                        onDragEnd = {
                            dragging = false
                            onSeek((dragFraction * duration).toLong())
                            onScrub(null)
                        },
                        onDragCancel = {
                            dragging = false
                            onScrub(null)
                        }
                    )
                }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PlayerSettingsSheet(
    state: PlayerUiState,
    variants: List<PlaybackVariant>,
    onDismiss: () -> Unit,
    onSpeed: (Float) -> Unit,
    onSmartBuffer: (Boolean) -> Unit,
    onSwitchVariant: (Int) -> Unit,
    onRetry: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpaceSurface,
        contentColor = TextPrimary,
        dragHandle = {
            Box(
                Modifier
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
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "播放设置",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
                Spacer(Modifier.weight(1f))
                InfoPill(
                    text = if (state.qualityLabel != null) "画质上限 ${state.qualityLabel}" else "自动画质",
                    color = MoonCyan
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("倍速", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speeds.forEach { speed ->
                    MoonChip(
                        text = "${formatSpeed(speed)}x",
                        selected = (state.speed - speed).let { kotlin.math.abs(it) < 0.01f },
                        onClick = { onSpeed(speed) }
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.045f))
                    .clickable { onSmartBuffer(!state.smartBuffer) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = MoonCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("智能缓冲", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = "1.25x 及以上限制 540P，2x 及以上限制 480P；缓冲超过 6 秒会临时启用 480P 上限",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary
                    )
                }
                Switch(
                    checked = state.smartBuffer,
                    onCheckedChange = onSmartBuffer,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MoonViolet,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.08f)
                    )
                )
            }
            if (variants.size > 1) {
                Spacer(Modifier.height(20.dp))
                Text("播放线路", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(9.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    variants.forEachIndexed { index, variant ->
                        MoonChip(
                            text = "线路 ${index + 1} · ${variant.sourceName.ifBlank { variant.source }}",
                            selected = index == state.variantIndex,
                            onClick = { onSwitchVariant(index) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                TextButton(onClick = onRetry) {
                    Text("重试当前集", color = MoonCyan)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text("完成", color = TextSecondary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerEpisodeSheet(
    state: PlayerUiState,
    variants: List<PlaybackVariant>,
    episodes: List<String>,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
    onSwitchVariant: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    var reversed by remember { mutableStateOf(false) }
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
                Modifier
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
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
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
                        text = "${state.variantName} · 共 ${episodes.size} 集",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, GlassBorder, CircleShape)
                        .clickable { reversed = !reversed }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.SwapVert,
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
                        Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (variants.size > 1) {
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    variants.forEachIndexed { index, variant ->
                        MoonChip(
                            text = "线路 ${index + 1} · ${variant.sourceName.ifBlank { variant.source }}",
                            selected = index == state.variantIndex,
                            onClick = { onSwitchVariant(index) }
                        )
                    }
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
                    contentPadding = PaddingValues(end = 34.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayedIndices, key = { it }) { index ->
                        PlayerEpisodeCell(
                            number = index + 1,
                            selected = index == state.episodeIndex,
                            onClick = { closeAndSelect(index) }
                        )
                    }
                }
                com.moontv.app.ui.components.FastScrollBar(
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

@Composable
private fun PlayerEpisodeCell(number: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) {
                    Brush.linearGradient(listOf(MoonViolet, Color(0xFF6D5DF6)))
                } else {
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.035f))
                    )
                }
            )
            .border(
                1.dp,
                if (selected) MoonVioletLight.copy(alpha = 0.6f) else GlassBorder,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) TextPrimary else TextSecondary
        )
    }
}

@Composable
private fun PlayerErrorOverlay(
    message: String,
    hasMultipleVariants: Boolean,
    onRetry: () -> Unit,
    onSwitchLine: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f)),
        contentAlignment = Alignment.Center
    ) {
        GlowCard(modifier = Modifier.fillMaxWidth(0.86f)) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MoonCoral.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MoonCoral,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "播放失败",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    MoonChip(text = "重试", icon = Icons.Rounded.PlayArrow, onClick = onRetry)
                    if (hasMultipleVariants) {
                        MoonChip(text = "切换线路", icon = Icons.Rounded.SwapVert, onClick = onSwitchLine)
                    }
                    MoonChip(text = "返回", icon = Icons.Rounded.ArrowBack, onClick = onBack)
                }
            }
        }
    }
}

private fun formatSpeed(speed: Float): String {
    return if (speed == speed.toInt().toFloat()) speed.toInt().toString()
    else speed.toString().trimEnd('0').trimEnd('.')
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
