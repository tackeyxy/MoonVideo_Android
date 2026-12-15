package com.moontv.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.moontv.app.data.MediaCache
import com.moontv.app.data.Network
import com.moontv.app.data.PlaybackPayload
import com.moontv.app.data.PlaybackVariant
import com.moontv.app.data.SettingsRepository
import com.moontv.app.data.WatchHistory
import com.moontv.app.data.WatchRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class PlayerUiState(
    val title: String = "",
    val episodeLabel: String = "",
    val variantIndex: Int = 0,
    val variantName: String = "",
    val episodeIndex: Int = 0,
    val episodeCount: Int = 1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val speed: Float = 1f,
    val smartBuffer: Boolean = true,
    val qualityLabel: String? = null,
    val bufferingHint: String? = null,
    val error: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    val payload: PlaybackPayload = requireNotNull(
        com.moontv.app.data.PlaybackSession.payload
    ) { "播放参数丢失" }

    private val context = application.applicationContext
    private val trackSelector = DefaultTrackSelector(context)
    /**
     * 采用 OkHttp 数据源：连接池、HTTP/2 与快速失败重连明显改善 HLS 分片加载，
     * 慢速线路在 2x / 3x 倍速下也能持续拿到后续分片。
     */
    private val httpDataSourceFactory = OkHttpDataSource.Factory(Network.playback)
        .setUserAgent(Network.USER_AGENT)
        .setDefaultRequestProperties(
            mapOf(
                "Referer" to "http://129.154.52.248:3000/",
                "Accept" to "*/*",
                "Accept-Language" to "zh-CN,zh;q=0.9"
            )
        )

    private val cacheDataSourceFactory = CacheDataSource.Factory()
        .setCache(MediaCache.get(context))
        .setUpstreamDataSourceFactory(httpDataSourceFactory)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    private val loadErrorPolicy = MoonLoadErrorHandlingPolicy()

    private val player: ExoPlayer

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val exoPlayer: ExoPlayer
        get() = player

    private var currentVariantIndex = payload.variantIndex.coerceIn(
        0,
        (payload.variants.size - 1).coerceAtLeast(0)
    )
    private var currentEpisodeIndex = payload.episodeIndex.coerceIn(
        0,
        (payload.variants[currentVariantIndex].episodes.size - 1).coerceAtLeast(0)
    )
    private var startPosition = payload.startPositionMs
    private var retryCount = 0
    private var lastSavedAt = 0L
    private var lastSavedPosition = -1L
    private var lastSavedEpisode = -1
    private var bufferingSince = 0L
    private var emergencyQuality = false
    private var stableSince = 0L
    private var saveJob: Job? = null
    private var tickerJob: Job? = null
    private var endedHandled = false

    val variants: List<PlaybackVariant> get() = payload.variants
    val currentVariant: PlaybackVariant
        get() = payload.variants[currentVariantIndex.coerceIn(0, variants.lastIndex)]
    val currentEpisodes: List<String> get() = currentVariant.episodes

    init {
        player = buildPlayer()
        _uiState.value = PlayerUiState(
            title = payload.title,
            episodeLabel = episodeLabelFor(currentEpisodeIndex, currentVariant.episodes.size),
            variantIndex = currentVariantIndex,
            variantName = currentVariant.sourceName.ifBlank { currentVariant.source },
            episodeIndex = currentEpisodeIndex,
            episodeCount = currentVariant.episodes.size,
            speed = 1f,
            smartBuffer = SettingsRepository.smartBuffer.value
        )
    }

    private fun buildPlayer(): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                // 首帧 15s 即可开始播放；慢速线路仍会继续后台预缓冲到 4 分钟。
                15_000,
                240_000,
                2_000,
                6_000
            )
            .setTargetBufferBytes(192 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(45_000, true)
            .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
            .build()
        val exoPlayer = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
        exoPlayer.setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true
        )
        exoPlayer.setHandleAudioBecomingNoisy(true)
        exoPlayer.setWakeMode(C.WAKE_MODE_NETWORK)
        exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        return exoPlayer
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
            if (isPlaying) {
                endedHandled = false
                stableSince = System.currentTimeMillis()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            if (buffering && bufferingSince == 0L) bufferingSince = System.currentTimeMillis()
            if (playbackState != Player.STATE_BUFFERING) bufferingSince = 0L
            _uiState.value = _uiState.value.copy(
                playbackState = playbackState,
                isBuffering = buffering,
                durationMs = player.duration.takeIf { it > 0 } ?: _uiState.value.durationMs
            )
            if (playbackState == Player.STATE_ENDED && !endedHandled) {
                endedHandled = true
                saveProgress(force = true)
                if (SettingsRepository.autoNext.value && currentEpisodeIndex < currentVariant.episodes.lastIndex) {
                    viewModelScope.launch {
                        delay(600)
                        openEpisode(currentEpisodeIndex + 1, 0, saveCurrent = false)
                    }
                } else {
                    _uiState.value = _uiState.value.copy(isPlaying = false)
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlayerError(error)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _uiState.value = _uiState.value.copy(
                videoWidth = videoSize.width,
                videoHeight = videoSize.height
            )
        }
    }

    init {
        player.addListener(playerListener)
        openEpisode(currentEpisodeIndex, startPosition, saveCurrent = false)
        startTicker()
        saveJob = viewModelScope.launch {
            while (isActive) {
                delay(5_000)
                saveProgress()
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                updateProgress()
                updateBufferingStrategy()
                delay(500)
            }
        }
    }

    private fun updateProgress() {
        val duration = player.duration.takeIf { it > 0 } ?: 0L
        val state = _uiState.value
        _uiState.value = state.copy(
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = if (duration > 0) duration else state.durationMs,
            bufferedMs = player.bufferedPosition.coerceAtLeast(0),
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            isPlaying = player.isPlaying,
            playbackState = player.playbackState
        )
    }

    private fun updateBufferingStrategy() {
        val now = System.currentTimeMillis()
        val buffering = player.playbackState == Player.STATE_BUFFERING
        if (buffering) {
            stableSince = 0L
            if (bufferingSince == 0L) bufferingSince = now
            val bufferedFor = now - bufferingSince
            if (_uiState.value.speed > 1.25f && bufferedFor > 3_000 && _uiState.value.bufferingHint == null) {
                _uiState.value = _uiState.value.copy(
                    bufferingHint = "正在智能缓冲，优先保证倍速流畅"
                )
            }
            if (bufferedFor > 6_000 && !emergencyQuality && _uiState.value.smartBuffer) {
                emergencyQuality = true
                applyQualityPolicy(emergency = true)
                _uiState.value = _uiState.value.copy(
                    bufferingHint = "网络较慢，已自动切换流畅画质",
                    qualityLabel = "480P"
                )
            }
        } else {
            if (bufferingSince != 0L) bufferingSince = 0L
            if (stableSince == 0L) stableSince = now
            if (player.isPlaying && now - stableSince > 15_000 && retryCount > 0) {
                retryCount = 0
            }
            if (emergencyQuality && player.isPlaying && now - stableSince > 15_000) {
                emergencyQuality = false
                applyQualityPolicy(emergency = false)
                _uiState.value = _uiState.value.copy(bufferingHint = null)
            }
            if (player.isPlaying && _uiState.value.bufferingHint != null && !emergencyQuality) {
                _uiState.value = _uiState.value.copy(bufferingHint = null)
            }
        }
    }

    private fun handlePlayerError(error: PlaybackException) {
        val retryable = error.errorCode != PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
            error.errorCode != PlaybackException.ERROR_CODE_DECODING_FAILED &&
            error.errorCode != PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
        if (retryable && retryCount < 2) {
            retryCount++
            val position = player.currentPosition.coerceAtLeast(0)
            _uiState.value = _uiState.value.copy(
                isBuffering = true,
                bufferingHint = "连接不稳定，正在自动重试…"
            )
            viewModelScope.launch {
                delay(1_200)
                openEpisode(currentEpisodeIndex, position, saveCurrent = false, resetRetry = false)
            }
            return
        }
        val message = when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "当前线路无法播放（可能受地区限制或片源失效），请切换线路"
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "网络连接失败，请检查网络后重试"
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "片源已失效，请切换线路"
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ->
                "视频解码失败，请尝试切换线路"
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                "视频格式异常，请切换线路"
            else -> "播放失败，请切换线路或稍后重试"
        }
        _uiState.value = _uiState.value.copy(
            isBuffering = false,
            error = message,
            bufferingHint = null
        )
    }

    fun openEpisode(
        index: Int,
        startMs: Long = 0L,
        saveCurrent: Boolean = true,
        resetRetry: Boolean = true
    ) {
        if (resetRetry) retryCount = 0
        if (currentVariant.episodes.isEmpty()) return
        if (saveCurrent) saveProgress(force = true)
        val safeIndex = index.coerceIn(0, currentVariant.episodes.lastIndex)
        currentEpisodeIndex = safeIndex
        endedHandled = false
        emergencyQuality = false
        bufferingSince = 0L
        stableSince = 0L
        lastSavedPosition = -1L
        lastSavedEpisode = -1

        val url = currentVariant.episodes[safeIndex]
        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .setMediaId("${currentVariant.id}-$safeIndex")
            .build()
        val source = if (isHls(url)) {
            HlsMediaSource.Factory(cacheDataSourceFactory)
                .setAllowChunklessPreparation(true)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
        } else {
            ProgressiveMediaSource.Factory(cacheDataSourceFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
        }

        player.stop()
        player.clearMediaItems()
        player.setMediaSource(source, startMs.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = true
        applyQualityPolicy()
        _uiState.value = _uiState.value.copy(
            episodeIndex = safeIndex,
            episodeCount = currentVariant.episodes.size,
            episodeLabel = episodeLabelFor(safeIndex, currentVariant.episodes.size),
            variantName = currentVariant.sourceName.ifBlank { currentVariant.source },
            error = null,
            isBuffering = true,
            bufferingHint = if (_uiState.value.speed > 1.25f) "倍速播放，正在预缓冲…" else null,
            positionMs = startMs,
            bufferedMs = 0,
            durationMs = 0
        )
        saveProgressAt(startMs)
    }

    fun switchVariant(index: Int) {
        if (index !in variants.indices || index == currentVariantIndex) return
        val position = player.currentPosition.coerceAtLeast(0L)
        currentVariantIndex = index
        currentEpisodeIndex = currentEpisodeIndex.coerceIn(0, currentVariant.episodes.lastIndex)
        _uiState.value = _uiState.value.copy(
            variantIndex = index,
            variantName = currentVariant.sourceName.ifBlank { currentVariant.source },
            episodeIndex = currentEpisodeIndex,
            episodeCount = currentVariant.episodes.size,
            episodeLabel = episodeLabelFor(currentEpisodeIndex, currentVariant.episodes.size),
            error = null
        )
        openEpisode(currentEpisodeIndex, position, saveCurrent = true)
    }

    fun setEpisode(index: Int) {
        openEpisode(index, 0L, saveCurrent = true)
    }

    fun nextEpisode() {
        if (currentEpisodeIndex < currentVariant.episodes.lastIndex) {
            openEpisode(currentEpisodeIndex + 1, 0L, saveCurrent = true)
        }
    }

    fun previousEpisode() {
        if (currentEpisodeIndex > 0) {
            openEpisode(currentEpisodeIndex - 1, 0L, saveCurrent = true)
        }
    }

    fun togglePlay() {
        if (_uiState.value.error != null) {
            retry()
            return
        }
        if (player.isPlaying) player.pause() else player.play()
    }

    fun play() {
        if (_uiState.value.error != null) retry() else player.play()
    }

    fun pause() {
        player.pause()
        saveProgress(force = true)
    }

    fun seekTo(positionMs: Long) {
        val duration = player.duration.takeIf { it > 0 } ?: _uiState.value.durationMs
        val target = if (duration > 0) positionMs.coerceIn(0, duration) else positionMs.coerceAtLeast(0)
        player.seekTo(target)
        _uiState.value = _uiState.value.copy(positionMs = target)
    }

    fun seekBy(offsetMs: Long) {
        seekTo(player.currentPosition + offsetMs)
    }

    fun setSpeed(speed: Float) {
        val value = speed.coerceIn(0.5f, 3.0f)
        player.setPlaybackSpeed(value)
        _uiState.value = _uiState.value.copy(speed = value)
        applyQualityPolicy()
    }

    fun setSmartBuffer(enabled: Boolean) {
        SettingsRepository.setSmartBuffer(enabled)
        _uiState.value = _uiState.value.copy(smartBuffer = enabled)
        emergencyQuality = false
        applyQualityPolicy()
    }

    private fun applyQualityPolicy(emergency: Boolean = false) {
        if (!_uiState.value.smartBuffer) {
            _uiState.value = _uiState.value.copy(qualityLabel = null)
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                .setMaxVideoBitrate(Int.MAX_VALUE)
                .build()
            return
        }
        val speed = _uiState.value.speed
        val (label, width, height, bitrate) = when {
            emergency || speed > 2.0f -> QualityCap("480P", 854, 480, 1_500_000)
            speed > 1.25f -> QualityCap("540P", 960, 540, 2_500_000)
            else -> QualityCap(null, Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE)
        }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(width, height)
            .setMaxVideoBitrate(bitrate)
            .build()
        _uiState.value = _uiState.value.copy(qualityLabel = label)
    }

    private data class QualityCap(
        val label: String?,
        val width: Int,
        val height: Int,
        val bitrate: Int
    )

    fun retry() {
        retryCount = 0
        openEpisode(currentEpisodeIndex, player.currentPosition.coerceAtLeast(0), saveCurrent = false)
    }

    private fun saveProgressAt(position: Long) {
        val variant = currentVariant
        if (variant.episodes.isEmpty()) return
        val duration = player.duration.takeIf { it > 0 } ?: 0L
        val record = WatchRecord(
            groupKey = payload.groupKey,
            title = payload.title,
            poster = payload.poster,
            year = payload.year,
            typeName = payload.typeName,
            source = variant.source,
            sourceName = variant.sourceName,
            variantIndex = currentVariantIndex,
            episodeIndex = currentEpisodeIndex,
            positionMs = position.coerceAtLeast(0),
            durationMs = duration,
            episodes = variant.episodes,
            updatedAt = System.currentTimeMillis()
        )
        WatchHistory.upsert(record)
        lastSavedAt = System.currentTimeMillis()
        lastSavedPosition = position
        lastSavedEpisode = currentEpisodeIndex
    }

    private fun saveProgress(force: Boolean = false) {
        if (currentVariant.episodes.isEmpty()) return
        val position = player.currentPosition.coerceAtLeast(0)
        val duration = player.duration.takeIf { it > 0 } ?: 0L
        if (!force && position < 1_000L && duration <= 0L) return
        val now = System.currentTimeMillis()
        if (!force &&
            currentEpisodeIndex == lastSavedEpisode &&
            now - lastSavedAt < 4_500L &&
            position - lastSavedPosition < 2_000L
        ) {
            return
        }
        saveProgressAt(position)
    }

    fun pauseForBackground() {
        player.pause()
        saveProgress(force = true)
    }

    fun isHls(url: String): Boolean {
        return url.contains(".m3u8", ignoreCase = true) || url.contains("/hls/", ignoreCase = true)
    }

    private fun episodeLabelFor(index: Int, count: Int): String {
        return if (count > 1) "第${index + 1}集" else "正片"
    }

    override fun onCleared() {
        saveProgress(force = true)
        tickerJob?.cancel()
        saveJob?.cancel()
        player.removeListener(playerListener)
        player.release()
        super.onCleared()
    }

    private class MoonLoadErrorHandlingPolicy :
        DefaultLoadErrorHandlingPolicy(5) {
        override fun getRetryDelayMsFor(
            loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
        ): Long {
            val code = (loadErrorInfo.exception as? HttpDataSource.InvalidResponseCodeException)
                ?.responseCode
            if (code != null && code in 400..499 && code != 408 && code != 429) {
                return C.TIME_UNSET
            }
            return 1_500L
        }
    }
}


