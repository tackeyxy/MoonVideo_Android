@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.moontv.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.moontv.app.data.PlaybackVariant
import com.moontv.app.ui.components.AppCard
import com.moontv.app.ui.components.FastScrollBar
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonButton
import com.moontv.app.ui.components.MoonButtonVariant
import com.moontv.app.ui.components.MoonChip
import com.moontv.app.ui.components.SoftDivider
import com.moontv.app.ui.components.moonSwitchColors
import com.moontv.app.ui.theme.CardSurface
import com.moontv.app.ui.theme.CinemaError
import com.moontv.app.ui.theme.CinemaErrorSoft
import com.moontv.app.ui.theme.CinemaRed
import com.moontv.app.ui.theme.CinemaRedDark
import com.moontv.app.ui.theme.CinemaRedSoft
import com.moontv.app.ui.theme.CinemaTeal
import com.moontv.app.ui.theme.CinemaTealSoft
import com.moontv.app.ui.theme.Hairline
import com.moontv.app.ui.theme.InkPrimary
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.OnVideoPrimary
import com.moontv.app.ui.theme.OnVideoSecondary
import com.moontv.app.ui.theme.OnVideoTertiary
import com.moontv.app.ui.theme.SoftSurface
import com.moontv.app.ui.theme.SoftSurfaceStrong
import com.moontv.app.util.episodeDisplayIndices
import com.moontv.app.util.formatDuration
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val PlayerAccent = Color(0xFFFF7163)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    inPip: Boolean = false,
    onEnterPip: (() -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var controlsVisible by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var showEpisodes by remember { mutableStateOf(false) }
    var resizeMode by remember {
        mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var gestureFeedback by remember { mutableStateOf<String?>(null) }
    val systemBrightness = remember(context) {
        runCatching {
            android.provider.Settings.System.getInt(
                context.contentResolver,
                android.provider.Settings.System.SCREEN_BRIGHTNESS
            )
        }.getOrDefault(128).coerceIn(0, 255) / 255f
    }.coerceAtLeast(0.02f)
    val brightnessState = remember { mutableFloatStateOf(-1f) }
    val effectiveBrightness =
        if (brightnessState.floatValue >= 0f) brightnessState.floatValue else systemBrightness
    val updateBrightness: (Float) -> Unit = { raw ->
        val value = raw.coerceIn(0.02f, 1f)
        brightnessState.floatValue = value
        applyWindowBrightness(context, value)
    }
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
    LaunchedEffect(inPip) {
        if (inPip) {
            showSettings = false
            showEpisodes = false
        }
    }
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(760)
            seekFeedback = null
        }
    }
    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(760)
            gestureFeedback = null
        }
    }

    BackHandler(enabled = !inPip) {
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
                    resizeMode = resizeMode
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = viewModel.exoPlayer
                }
            },
            update = { view ->
                view.player = viewModel.exoPlayer
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!inPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectPlayerGestures(
                            onSingleTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { forward ->
                                viewModel.seekBy(if (forward) 10_000L else -10_000L)
                                seekFeedback = if (forward) "+10 秒" else "-10 秒"
                                controlsVisible = true
                            },
                            onVerticalDrag = { side, delta ->
                                if (side < 0) {
                                    val base = if (brightnessState.floatValue >= 0f) {
                                        brightnessState.floatValue
                                    } else {
                                        systemBrightness
                                    }
                                    val next = (base + delta * 1.15f).coerceIn(0.02f, 1f)
                                    updateBrightness(next)
                                    gestureFeedback = "亮度 ${(next * 100).roundToInt()}%"
                                } else {
                                    val next = viewModel.adjustVolume(delta * 1.15f)
                                    gestureFeedback = "音量 ${(next * 100).roundToInt()}%"
                                }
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
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(42.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = state.bufferingHint ?: "正在缓冲…",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnVideoSecondary
                        )
                    }
                }
            }

            if (seekFeedback != null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = seekFeedback!!,
                        style = MaterialTheme.typography.titleLarge,
                        color = OnVideoPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = 0.64f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                    )
                }
            }

            if (gestureFeedback != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(top = 74.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        text = gestureFeedback!!,
                        style = MaterialTheme.typography.labelLarge,
                        color = OnVideoPrimary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .padding(horizontal = 18.dp, vertical = 10.dp)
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
                        onSpeed = { showSettings = true },
                        onEnterPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            onEnterPip
                        } else {
                            null
                        }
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
    }

    if (!inPip && showSettings) {
        PlayerSettingsSheet(
            state = state,
            variants = viewModel.variants,
            brightness = effectiveBrightness,
            resizeMode = resizeMode,
            onDismiss = { showSettings = false },
            onSpeed = viewModel::setSpeed,
            onSmartBuffer = viewModel::setSmartBuffer,
            onBrightnessChange = updateBrightness,
            onVolumeChange = viewModel::setVolume,
            onResizeModeChange = { resizeMode = it },
            onAutoAudio = viewModel::enableAutoAudio,
            onSelectAudio = viewModel::selectAudioTrack,
            onAutoText = viewModel::enableAutoText,
            onSelectText = viewModel::selectTextTrack,
            onDisableText = viewModel::disableText,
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

    if (!inPip && showEpisodes) {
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
    onSpeed: () -> Unit,
    onEnterPip: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.74f), Color.Transparent)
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
                .background(Color.Black.copy(alpha = 0.36f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = OnVideoPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = OnVideoPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (state.isSeries || state.episodeCount > 1) {
                    "${state.episodeLabel} · ${state.variantName}"
                } else {
                    state.variantName
                },
                style = MaterialTheme.typography.labelSmall,
                color = OnVideoSecondary,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(PlayerAccent)
                .clickable(role = Role.Button, onClick = onSpeed)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = "${formatSpeed(state.speed)}x",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
        Spacer(Modifier.width(7.dp))
        if (onEnterPip != null) {
            IconButton(
                onClick = onEnterPip,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            ) {
                Icon(
                    Icons.Rounded.PictureInPictureAlt,
                    contentDescription = "画中画",
                    tint = OnVideoPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
        }
        IconButton(
            onClick = onSettings,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.36f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
        ) {
            Icon(
                Icons.Rounded.Settings,
                contentDescription = "播放设置",
                tint = OnVideoPrimary,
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
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = bufferingHint ?: "正在缓冲…",
                style = MaterialTheme.typography.labelMedium,
                color = OnVideoPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.50f))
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
                .background(Color.Black.copy(alpha = 0.38f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
        ) {
            Icon(
                Icons.Rounded.Replay10,
                contentDescription = "后退10秒",
                tint = OnVideoPrimary,
                modifier = Modifier.size(27.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(CircleShape)
                .background(PlayerAccent)
                .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                .clickable(role = Role.Button, onClick = onToggle),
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
                .background(Color.Black.copy(alpha = 0.38f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
        ) {
            Icon(
                Icons.Rounded.Forward10,
                contentDescription = "前进10秒",
                tint = OnVideoPrimary,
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
                color = if (seekPreview != null) PlayerAccent else OnVideoSecondary
            )
            Text(
                text = " / ${formatDuration(state.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = OnVideoTertiary
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (state.isSeries || state.episodeCount > 1) {
                    "选集 · 第${state.episodeIndex + 1}集"
                } else {
                    "选集"
                },
                style = MaterialTheme.typography.labelMedium,
                color = OnVideoPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onEpisodes)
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
                    tint = if (state.episodeIndex < state.episodeCount - 1) {
                        OnVideoPrimary
                    } else {
                        OnVideoTertiary.copy(alpha = 0.6f)
                    },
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
                    tint = OnVideoPrimary,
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
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, trackY - trackHeight / 2f),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.42f),
                topLeft = Offset(0f, trackY - trackHeight / 2f),
                size = Size(size.width * buffered, trackHeight),
                cornerRadius = corner
            )
            drawRoundRect(
                color = PlayerAccent,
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
                color = PlayerAccent.copy(alpha = 0.55f),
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
    brightness: Float,
    resizeMode: Int,
    onDismiss: () -> Unit,
    onSpeed: (Float) -> Unit,
    onSmartBuffer: (Boolean) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onResizeModeChange: (Int) -> Unit,
    onAutoAudio: () -> Unit,
    onSelectAudio: (Int, Int) -> Unit,
    onAutoText: () -> Unit,
    onSelectText: (Int, Int) -> Unit,
    onDisableText: () -> Unit,
    onSwitchVariant: (Int) -> Unit,
    onRetry: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
    val resizeModes = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "适应",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "拉伸铺满",
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "裁剪铺满"
    )
    val sectionStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardSurface,
        contentColor = InkPrimary,
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "播放设置",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                InfoPill(
                    text = if (state.smartBuffer) "原画质 · 智能缓冲" else "原画质",
                    color = CinemaTeal,
                    background = CinemaTealSoft
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("播放速度", style = sectionStyle, color = InkPrimary)
            Spacer(Modifier.height(9.dp))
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

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SoftSurface)
                    .clickable(role = Role.Button) { onSmartBuffer(!state.smartBuffer) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CinemaTealSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = CinemaTeal,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "智能缓冲",
                        style = sectionStyle,
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "保持原始画质，按倍速与实时网络动态增加预缓冲并加快缓冲恢复，不限制分辨率与码率",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = state.smartBuffer,
                    onCheckedChange = onSmartBuffer,
                    colors = moonSwitchColors()
                )
            }

            Spacer(Modifier.height(16.dp))
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                corner = 18.dp
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Brightness6,
                            contentDescription = null,
                            tint = CinemaRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("画面与声音", style = sectionStyle, color = InkPrimary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("画面比例", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        resizeModes.forEach { (mode, label) ->
                            MoonChip(
                                text = label,
                                selected = resizeMode == mode,
                                onClick = { onResizeModeChange(mode) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SoftDivider()
                    Spacer(Modifier.height(4.dp))
                    PlayerSettingSlider(
                        icon = Icons.Rounded.Brightness6,
                        label = "亮度",
                        value = brightness,
                        valueText = "${(brightness * 100).roundToInt()}%",
                        valueRange = 0.02f..1f,
                        onValueChange = onBrightnessChange
                    )
                    PlayerSettingSlider(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        label = "音量",
                        value = state.volume,
                        valueText = "${(state.volume * 100).roundToInt()}%",
                        valueRange = 0f..1f,
                        onValueChange = onVolumeChange
                    )
                }
            }

            if (state.audioTracks.size > 1) {
                Spacer(Modifier.height(14.dp))
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    corner = 18.dp
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Audiotrack,
                                contentDescription = null,
                                tint = CinemaRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text("音轨", style = sectionStyle, color = InkPrimary)
                        }
                        Spacer(Modifier.height(11.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MoonChip(
                                text = "自动",
                                selected = state.audioAuto,
                                onClick = onAutoAudio
                            )
                            state.audioTracks.forEach { track ->
                                MoonChip(
                                    text = track.label,
                                    selected = !state.audioAuto && track.selected,
                                    onClick = { onSelectAudio(track.groupIndex, track.trackIndex) }
                                )
                            }
                        }
                    }
                }
            }

            if (state.textTracks.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    corner = 18.dp
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = null,
                                tint = CinemaRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text("字幕", style = sectionStyle, color = InkPrimary)
                        }
                        Spacer(Modifier.height(11.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MoonChip(
                                text = "自动",
                                selected = state.subtitlesAuto,
                                onClick = onAutoText
                            )
                            MoonChip(
                                text = "关闭",
                                selected = state.subtitlesDisabled,
                                onClick = onDisableText
                            )
                            state.textTracks.forEach { track ->
                                MoonChip(
                                    text = track.label,
                                    selected = !state.subtitlesAuto &&
                                        !state.subtitlesDisabled &&
                                        track.selected,
                                    onClick = { onSelectText(track.groupIndex, track.trackIndex) }
                                )
                            }
                        }
                    }
                }
            }

            if (variants.size > 1) {
                Spacer(Modifier.height(14.dp))
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    corner = 18.dp
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = null,
                                tint = CinemaRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text("播放线路", style = sectionStyle, color = InkPrimary)
                        }
                        Spacer(Modifier.height(11.dp))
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
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoonButton(
                    text = "重试当前集",
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Refresh,
                    variant = MoonButtonVariant.OUTLINE
                )
                MoonButton(
                    text = "完成",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    icon = null
                )
            }
        }
    }
}

@Composable
private fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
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

@Composable
private fun PlayerSettingSlider(
    icon: ImageVector,
    label: String,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = InkSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkSecondary,
            modifier = Modifier.width(34.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = CinemaRed,
                activeTrackColor = CinemaRed,
                inactiveTrackColor = SoftSurfaceStrong,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp)
        )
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
        containerColor = CardSurface,
        contentColor = InkPrimary,
        dragHandle = { SheetDragHandle() }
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
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${state.variantName} · 共 ${episodes.size} 集",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (reversed) CinemaRedSoft else SoftSurface)
                        .border(
                            width = 1.dp,
                            color = if (reversed) CinemaRed.copy(alpha = 0.24f) else Hairline,
                            shape = CircleShape
                        )
                        .clickable(role = Role.Button) { reversed = !reversed }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.SwapVert,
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
                }
                Spacer(Modifier.width(7.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SoftSurface)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = InkSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            if (variants.size > 1) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    contentPadding = PaddingValues(end = 30.dp, bottom = 8.dp),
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

@Composable
private fun PlayerEpisodeCell(number: Int, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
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
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) Color.White else InkPrimary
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
            .background(Color.Black.copy(alpha = 0.64f)),
        contentAlignment = Alignment.Center
    ) {
        AppCard(
            modifier = Modifier.fillMaxWidth(0.88f),
            corner = 24.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CinemaErrorSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = CinemaError,
                        modifier = Modifier.size(27.dp)
                    )
                }
                Spacer(Modifier.height(13.dp))
                Text(
                    text = "无法播放当前内容",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    MoonButton(
                        text = "重试",
                        onClick = onRetry,
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Refresh
                    )
                    if (hasMultipleVariants) {
                        MoonButton(
                            text = "切换线路",
                            onClick = onSwitchLine,
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.SwapVert,
                            variant = MoonButtonVariant.SOFT
                        )
                    }
                }
                Spacer(Modifier.height(9.dp))
                MoonButton(
                    text = "返回详情",
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    variant = MoonButtonVariant.OUTLINE
                )
            }
        }
    }
}

private fun formatSpeed(speed: Float): String {
    return if (speed == speed.toInt().toFloat()) speed.toInt().toString()
    else speed.toString().trimEnd('0').trimEnd('.')
}

/**
 * 单指手势：单击显隐控件、双击左右区域 ±10 秒，
 * 左半屏上下滑调节亮度、右半屏上下滑调节音量。
 */
private suspend fun PointerInputScope.detectPlayerGestures(
    onSingleTap: () -> Unit,
    onDoubleTap: (forward: Boolean) -> Unit,
    onVerticalDrag: (side: Int, deltaFraction: Float) -> Unit
) {
    coroutineScope {
        var lastTapAt = 0L
        var lastTapPosition = Offset.Zero
        var pendingTap: Job? = null
        val gestureScope = this
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val downPosition = down.position
            val side = if (downPosition.x < size.width / 2f) -1 else 1
            var verticalDrag = false
            var horizontalMoved = false
            var lastY = downPosition.y
            var upChange: PointerInputChange? = null

            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    upChange = null
                    break
                }
                val totalDx = change.position.x - downPosition.x
                val totalDy = change.position.y - downPosition.y
                if (!verticalDrag) {
                    if (abs(totalDy) > viewConfiguration.touchSlop &&
                        abs(totalDy) >= abs(totalDx)
                    ) {
                        verticalDrag = true
                        pendingTap?.cancel()
                        lastTapAt = 0L
                        lastY = change.position.y
                        change.consume()
                        onVerticalDrag(side, -totalDy / size.height)
                    } else if (abs(totalDx) > viewConfiguration.touchSlop &&
                        abs(totalDx) > abs(totalDy)
                    ) {
                        horizontalMoved = true
                    }
                } else if (change.pressed) {
                    val deltaY = change.position.y - lastY
                    lastY = change.position.y
                    if (deltaY != 0f) {
                        change.consume()
                        onVerticalDrag(side, -deltaY / size.height)
                    }
                }
                if (!change.pressed) {
                    upChange = change
                    break
                }
            }

            val up = upChange ?: return@awaitEachGesture
            if (verticalDrag || horizontalMoved) {
                up.consume()
                return@awaitEachGesture
            }
            up.consume()
            val now = up.uptimeMillis
            val isDoubleTap =
                now - lastTapAt <= viewConfiguration.doubleTapTimeoutMillis &&
                    (up.position - lastTapPosition).getDistance() <=
                    viewConfiguration.touchSlop * 3f
            if (isDoubleTap) {
                lastTapAt = 0L
                pendingTap?.cancel()
                onDoubleTap(up.position.x > size.width / 2f)
            } else {
                lastTapAt = now
                lastTapPosition = up.position
                pendingTap?.cancel()
                pendingTap = gestureScope.launch {
                    delay(viewConfiguration.doubleTapTimeoutMillis.toLong())
                    if (lastTapAt == now) {
                        lastTapAt = 0L
                        onSingleTap()
                    }
                }
            }
        }
    }
}

private fun applyWindowBrightness(context: Context, value: Float) {
    val activity = context.findActivity() ?: return
    val attributes = activity.window.attributes
    attributes.screenBrightness = value.coerceIn(0.02f, 1f)
    activity.window.attributes = attributes
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
