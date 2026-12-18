@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.moontv.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.moontv.app.data.AdaptiveLoadControl
import com.moontv.app.data.MediaCache
import com.moontv.app.data.Network
import com.moontv.app.data.PlaybackPayload
import com.moontv.app.data.PlaybackSession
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
import java.util.Locale

enum class PlayerTrackKind { AUDIO, TEXT }

data class PlayerTrackOption(
    val kind: PlayerTrackKind,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean
)

data class PlayerUiState(
    val title: String = "",
    val episodeLabel: String = "",
    val variantIndex: Int = 0,
    val variantName: String = "",
    val episodeIndex: Int = 0,
    val episodeCount: Int = 1,
    val isSeries: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val speed: Float = 1f,
    val smartBuffer: Boolean = true,
    val bufferingHint: String? = null,
    val error: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val volume: Float = 1f,
    val audioTracks: List<PlayerTrackOption> = emptyList(),
    val textTracks: List<PlayerTrackOption> = emptyList(),
    val audioAuto: Boolean = true,
    val subtitlesAuto: Boolean = true,
    val subtitlesDisabled: Boolean = false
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
                "Referer" to Network.apiReferer,
                "Accept" to "*/*",
                "Accept-Language" to "zh-CN,zh;q=0.9"
            )
        )

    /** 缓存初始化失败时为 null，播放走无缓存直连，避免播放页直接崩溃。 */
    private val cacheDataSourceFactory: CacheDataSource.Factory? =
        MediaCache.getOrNull(context)?.let { cache ->
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(httpDataSourceFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }

    private val loadErrorPolicy = MoonLoadErrorHandlingPolicy()
    private val loadControl = AdaptiveLoadControl()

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
    private var bufferStressed = false
    private var stableSince = 0L
    private var saveJob: Job? = null
    private var tickerJob: Job? = null
    private var autoNextJob: Job? = null
    private var retryJob: Job? = null
    private var retrying = false
    private var pendingRetryPosition: Long? = null
    private var resumeRetryOnForeground = false
    private var endedHandled = false
    private val failedVariantIndices = mutableSetOf<Int>()

    val variants: List<PlaybackVariant> get() = payload.variants
    val currentVariant: PlaybackVariant
        get() = payload.variants[currentVariantIndex.coerceIn(0, variants.lastIndex)]
    val currentEpisodes: List<String> get() = currentVariant.episodes

    init {
        val savedRecord = WatchHistory.find(payload.groupKey)
        if (
            savedRecord != null &&
            savedRecord.episodeIndex == currentEpisodeIndex &&
            !savedRecord.completed &&
            savedRecord.positionMs > 0L &&
            savedRecord.matchesVariant(
                currentVariant.id,
                currentVariant.source,
                currentVariantIndex
            )
        ) {
            startPosition = savedRecord.positionMs
        }
        loadControl.updatePolicy(SettingsRepository.smartBuffer.value, stressed = false)
        val initialSpeed = SettingsRepository.playbackSpeed.value.coerceIn(0.5f, 3.0f)
        player = buildPlayer()
        player.setPlaybackSpeed(initialSpeed)
        _uiState.value = PlayerUiState(
            title = payload.title,
            episodeLabel = episodeLabelFor(currentEpisodeIndex, currentVariant.episodes.size),
            variantIndex = currentVariantIndex,
            variantName = currentVariant.sourceName.ifBlank { currentVariant.source },
            episodeIndex = currentEpisodeIndex,
            episodeCount = currentVariant.episodes.size,
            isSeries = payload.isSeries || currentVariant.episodes.size > 1,
            speed = initialSpeed,
            smartBuffer = SettingsRepository.smartBuffer.value
        )
    }

    private fun buildPlayer(): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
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
                retrying = false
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
            // 播放器刚就绪时立刻补写一次时长，避免历史记录长时间停留在 duration=0。
            if (playbackState == Player.STATE_READY && player.duration > 0) {
                saveProgress(force = true)
            }
            if (playbackState == Player.STATE_ENDED && !endedHandled) {
                endedHandled = true
                saveProgress(force = true)
                if (SettingsRepository.autoNext.value && currentEpisodeIndex < currentVariant.episodes.lastIndex) {
                    val endedEpisode = currentEpisodeIndex
                    val endedVariant = currentVariantIndex
                    autoNextJob?.cancel()
                    autoNextJob = viewModelScope.launch {
                        delay(600)
                        autoNextJob = null
                        // 延迟期间用户可能已手动选集/切线路/重播，必须校验后再继续。
                        if (
                            endedHandled &&
                            currentVariantIndex == endedVariant &&
                            currentEpisodeIndex == endedEpisode &&
                            player.playbackState == Player.STATE_ENDED
                        ) {
                            openEpisode(endedEpisode + 1, 0, saveCurrent = false)
                        }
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

        override fun onTracksChanged(tracks: Tracks) {
            updateAvailableTracks(tracks)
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
            isBuffering = retrying || player.playbackState == Player.STATE_BUFFERING,
            isPlaying = player.isPlaying,
            playbackState = player.playbackState
        )
    }

    private fun updateBufferingStrategy() {
        val now = System.currentTimeMillis()
        val buffering = player.playbackState == Player.STATE_BUFFERING
        val smartBuffer = _uiState.value.smartBuffer
        if (buffering) {
            stableSince = 0L
            if (bufferingSince == 0L) bufferingSince = now
            val bufferedFor = now - bufferingSince
            if (smartBuffer && bufferedFor > 2_500) {
                if (!bufferStressed) {
                    bufferStressed = true
                    loadControl.updatePolicy(smartEnabled = true, stressed = true)
                }
                if (_uiState.value.bufferingHint == null) {
                    _uiState.value = _uiState.value.copy(
                        bufferingHint = "正在加深预缓冲，保持原画质"
                    )
                }
            } else if (
                smartBuffer &&
                _uiState.value.speed >= 1.25f &&
                bufferedFor > 1_000 &&
                _uiState.value.bufferingHint == null
            ) {
                _uiState.value = _uiState.value.copy(
                    bufferingHint = "正在智能缓冲，保持原画质流畅播放"
                )
            }
        } else {
            if (bufferingSince != 0L) bufferingSince = 0L
            if (stableSince == 0L) stableSince = now
            if (player.isPlaying && now - stableSince > 15_000 && retryCount > 0) {
                retryCount = 0
            }
            if (bufferStressed && player.isPlaying && now - stableSince > 20_000) {
                bufferStressed = false
                loadControl.updatePolicy(smartEnabled = smartBuffer, stressed = false)
            }
            if (player.isPlaying && _uiState.value.bufferingHint != null && !retrying) {
                _uiState.value = _uiState.value.copy(bufferingHint = null)
            }
        }
    }

    private fun handlePlayerError(error: PlaybackException) {
        if (isRetryablePlaybackError(error) && retryCount < 2) {
            retryCount++
            retrying = true
            val position = player.currentPosition.coerceAtLeast(0)
            _uiState.value = _uiState.value.copy(
                isBuffering = true,
                bufferingHint = "连接不稳定，正在自动重试…"
            )
            pendingRetryPosition = position
            retryJob?.cancel()
            retryJob = viewModelScope.launch {
                delay(1_200)
                retryJob = null
                pendingRetryPosition = null
                openEpisode(
                    currentEpisodeIndex,
                    position,
                    saveCurrent = false,
                    resetRetry = false,
                    autoRetry = true
                )
            }
            return
        }
        retrying = false
        val fallbackPosition = maxOf(
            player.currentPosition.coerceAtLeast(0L),
            _uiState.value.positionMs
        )
        pendingRetryPosition = null
        resumeRetryOnForeground = false
        autoNextJob?.cancel()
        if (tryAutoFallback(fallbackPosition)) return
        val httpStatus = generateSequence<Throwable>(error) { it.cause }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()?.responseCode
        val message = when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> when {
                httpStatus != null && httpStatus in 500..599 ->
                    "片源服务器暂时不可用（HTTP $httpStatus），请稍后重试或切换线路"
                httpStatus != null ->
                    "当前线路无法播放（HTTP $httpStatus，可能受地区限制或片源失效），请切换线路"
                else -> "当前线路无法播放（可能受地区限制或片源失效），请切换线路"
            }
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "网络连接失败，请检查网络后重试"
            PlaybackException.ERROR_CODE_TIMEOUT ->
                "加载超时，请检查网络后重试或切换线路"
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

    /**
     * 只对临时性网络错误做应用层重试；解析失败、404、解码失败等应尽快提示用户换源。
     */
    private fun isRetryablePlaybackError(error: PlaybackException): Boolean {
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_TIMEOUT -> true
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
                val status = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()?.responseCode
                status == null || status >= 500 || status == 408 || status == 429
            }
            else -> false
        }
    }

    fun openEpisode(
        index: Int,
        startMs: Long = 0L,
        saveCurrent: Boolean = true,
        resetRetry: Boolean = true,
        autoRetry: Boolean = false
    ) {
        autoNextJob?.cancel()
        autoNextJob = null
        retryJob?.cancel()
        retryJob = null
        if (resetRetry) {
            retryCount = 0
            pendingRetryPosition = null
            resumeRetryOnForeground = false
            failedVariantIndices.clear()
        }
        if (currentVariant.episodes.isEmpty()) return
        if (saveCurrent) saveProgress(force = true)
        val safeIndex = index.coerceIn(0, currentVariant.episodes.lastIndex)
        currentEpisodeIndex = safeIndex
        retrying = autoRetry
        endedHandled = false
        bufferingSince = 0L
        stableSince = 0L
        lastSavedPosition = -1L
        lastSavedEpisode = -1

        val url = currentVariant.episodes[safeIndex]
        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .setMediaId("${currentVariant.id}-$safeIndex")
            .build()
        val dataSourceFactory: DataSource.Factory = cacheDataSourceFactory ?: httpDataSourceFactory
        val source = if (isHls(url)) {
            HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
        } else {
            ProgressiveMediaSource.Factory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
        }

        player.stop()
        player.clearMediaItems()
        player.setMediaSource(source, startMs.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = true
        loadControl.updatePolicy(_uiState.value.smartBuffer, bufferStressed)
        _uiState.value = _uiState.value.copy(
            episodeIndex = safeIndex,
            episodeCount = currentVariant.episodes.size,
            episodeLabel = episodeLabelFor(safeIndex, currentVariant.episodes.size),
            variantName = currentVariant.sourceName.ifBlank { currentVariant.source },
            error = null,
            isBuffering = true,
            bufferingHint = when {
                retrying -> "连接不稳定，正在自动重试…"
                _uiState.value.speed >= 1.25f -> "倍速播放，正在预缓冲…"
                else -> null
            },
            positionMs = startMs,
            bufferedMs = 0,
            durationMs = 0
        )
        persistSessionState(startMs)
        saveProgressAt(startMs)
    }

    fun switchVariant(index: Int) {
        if (index !in variants.indices || index == currentVariantIndex) return
        // 先按旧线路保存进度，再切换索引，避免把旧线路的位置写到新线路名下。
        val position = if (player.playbackState == Player.STATE_ENDED) {
            0L
        } else {
            player.currentPosition.coerceAtLeast(0L)
        }
        saveProgress(force = true)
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
        openEpisode(currentEpisodeIndex, position, saveCurrent = false)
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
        autoNextJob?.cancel()
        if (_uiState.value.error != null || player.playerError != null) {
            retry()
            return
        }
        if (player.playbackState == Player.STATE_ENDED) {
            endedHandled = false
            player.seekTo(0)
            player.play()
            return
        }
        if (player.isPlaying) player.pause() else player.play()
    }

    fun play() {
        autoNextJob?.cancel()
        if (_uiState.value.error != null || player.playerError != null) {
            retry()
            return
        }
        if (player.playbackState == Player.STATE_ENDED) {
            endedHandled = false
            player.seekTo(0)
        }
        player.play()
    }

    fun pause() {
        autoNextJob?.cancel()
        player.pause()
        saveProgress(force = true)
    }

    fun seekTo(positionMs: Long) {
        autoNextJob?.cancel()
        if (player.playbackState == Player.STATE_ENDED) endedHandled = false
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
        SettingsRepository.setPlaybackSpeed(value)
        _uiState.value = _uiState.value.copy(speed = value)
        // 不降低画质，仅按新倍速更新智能预缓冲策略。
        loadControl.updatePolicy(_uiState.value.smartBuffer, bufferStressed)
    }

    fun setVolume(volume: Float) {
        val value = volume.coerceIn(0f, 1f)
        player.volume = value
        _uiState.value = _uiState.value.copy(volume = value)
    }

    fun adjustVolume(delta: Float): Float {
        val value = (_uiState.value.volume + delta).coerceIn(0f, 1f)
        setVolume(value)
        return value
    }

    fun selectAudioTrack(groupIndex: Int, trackIndex: Int) {
        val group = player.currentTracks.groups.getOrNull(groupIndex) ?: return
        if (group.type != C.TRACK_TYPE_AUDIO) return
        trackSelector.setParameters(
            trackSelector.parameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
                .build()
        )
        _uiState.value = _uiState.value.copy(
            audioAuto = false,
            audioTracks = _uiState.value.audioTracks.map {
                it.copy(
                    selected = it.kind == PlayerTrackKind.AUDIO &&
                        it.groupIndex == groupIndex &&
                        it.trackIndex == trackIndex
                )
            }
        )
    }

    fun enableAutoAudio() {
        trackSelector.setParameters(
            trackSelector.parameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .build()
        )
        _uiState.value = _uiState.value.copy(audioAuto = true)
    }

    fun selectTextTrack(groupIndex: Int, trackIndex: Int) {
        val group = player.currentTracks.groups.getOrNull(groupIndex) ?: return
        if (group.type != C.TRACK_TYPE_TEXT) return
        trackSelector.setParameters(
            trackSelector.parameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
                .build()
        )
        _uiState.value = _uiState.value.copy(
            subtitlesAuto = false,
            subtitlesDisabled = false,
            textTracks = _uiState.value.textTracks.map {
                it.copy(
                    selected = it.kind == PlayerTrackKind.TEXT &&
                        it.groupIndex == groupIndex &&
                        it.trackIndex == trackIndex
                )
            }
        )
    }

    fun enableAutoText() {
        trackSelector.setParameters(
            trackSelector.parameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
        )
        _uiState.value = _uiState.value.copy(
            subtitlesAuto = true,
            subtitlesDisabled = false
        )
    }

    fun disableText() {
        trackSelector.setParameters(
            trackSelector.parameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        )
        _uiState.value = _uiState.value.copy(
            subtitlesAuto = false,
            subtitlesDisabled = true,
            textTracks = _uiState.value.textTracks.map { it.copy(selected = false) }
        )
    }

    private fun updateAvailableTracks(tracks: Tracks) {
        val audio = mutableListOf<PlayerTrackOption>()
        val text = mutableListOf<PlayerTrackOption>()
        var audioOrdinal = 0
        var textOrdinal = 0
        tracks.groups.forEachIndexed { groupIndex, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (trackIndex in 0 until group.length) {
                        if (!group.isTrackSupported(trackIndex)) continue
                        audioOrdinal++
                        audio += PlayerTrackOption(
                            kind = PlayerTrackKind.AUDIO,
                            groupIndex = groupIndex,
                            trackIndex = trackIndex,
                            label = trackLabel(group.getTrackFormat(trackIndex), group.type, audioOrdinal),
                            selected = group.isTrackSelected(trackIndex)
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (trackIndex in 0 until group.length) {
                        if (!group.isTrackSupported(trackIndex)) continue
                        textOrdinal++
                        text += PlayerTrackOption(
                            kind = PlayerTrackKind.TEXT,
                            groupIndex = groupIndex,
                            trackIndex = trackIndex,
                            label = trackLabel(group.getTrackFormat(trackIndex), group.type, textOrdinal),
                            selected = group.isTrackSelected(trackIndex)
                        )
                    }
                }
            }
        }
        val parameters = trackSelector.parameters
        val audioOverride = parameters.overrides.values.any { it.type == C.TRACK_TYPE_AUDIO }
        val textOverride = parameters.overrides.values.any { it.type == C.TRACK_TYPE_TEXT }
        val textDisabled = parameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        _uiState.value = _uiState.value.copy(
            audioTracks = audio,
            textTracks = text,
            audioAuto = !audioOverride,
            subtitlesAuto = !textOverride && !textDisabled,
            subtitlesDisabled = textDisabled
        )
    }

    private fun trackLabel(format: Format, type: Int, ordinal: Int): String {
        format.label?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        format.language?.trim()?.takeIf { it.isNotEmpty() }?.let { language ->
            val display = Locale.forLanguageTag(language).displayLanguage
            return display.takeIf { it.isNotBlank() && !it.equals(language, ignoreCase = true) }
                ?: language
        }
        return if (type == C.TRACK_TYPE_AUDIO) "音轨 $ordinal" else "字幕 $ordinal"
    }

    private fun tryAutoFallback(position: Long): Boolean {
        if (!SettingsRepository.autoFallback.value || variants.size <= 1) return false
        failedVariantIndices += currentVariantIndex
        val nextIndex = variants.indices.firstOrNull {
            it !in failedVariantIndices && currentEpisodeIndex < variants[it].episodes.size
        } ?: return false
        currentVariantIndex = nextIndex
        _uiState.value = _uiState.value.copy(
            variantIndex = nextIndex,
            variantName = currentVariant.sourceName.ifBlank { currentVariant.source },
            episodeIndex = currentEpisodeIndex,
            episodeCount = currentVariant.episodes.size,
            episodeLabel = episodeLabelFor(currentEpisodeIndex, currentVariant.episodes.size)
        )
        retryCount = 0
        pendingRetryPosition = null
        openEpisode(
            currentEpisodeIndex,
            position,
            saveCurrent = false,
            resetRetry = false,
            autoRetry = true
        )
        _uiState.value = _uiState.value.copy(
            error = null,
            isBuffering = true,
            bufferingHint = "当前线路播放失败，正在切换线路…"
        )
        return true
    }

    fun setSmartBuffer(enabled: Boolean) {
        SettingsRepository.setSmartBuffer(enabled)
        if (!enabled) bufferStressed = false
        _uiState.value = _uiState.value.copy(
            smartBuffer = enabled,
            bufferingHint = if (enabled) _uiState.value.bufferingHint else null
        )
        loadControl.updatePolicy(enabled, bufferStressed)
    }

    fun retry() {
        retryCount = 0
        pendingRetryPosition = null
        resumeRetryOnForeground = false
        openEpisode(currentEpisodeIndex, player.currentPosition.coerceAtLeast(0), saveCurrent = false)
    }

    private fun saveProgressAt(position: Long) {
        val variant = currentVariant
        if (variant.episodes.isEmpty()) return
        val existing = WatchHistory.find(payload.groupKey)
        val preservedDuration = if (
            existing != null &&
            existing.episodeIndex == currentEpisodeIndex &&
            existing.matchesVariant(variant.id, variant.source, currentVariantIndex)
        ) {
            existing.durationMs
        } else {
            0L
        }
        // player.stop()/clearMediaItems() 之后时长会暂时不可用，此时不要用 0 覆盖
        // 同一集已有的时长；新时长就绪后 onPlaybackStateChanged(READY) 会补写。
        val duration = player.duration.takeIf { it > 0 } ?: preservedDuration
        val safePosition = if (duration > 0) position.coerceIn(0L, duration) else position.coerceAtLeast(0L)
        val record = WatchRecord(
            groupKey = payload.groupKey,
            title = payload.title,
            poster = payload.poster,
            year = payload.year,
            typeName = payload.typeName,
            source = variant.source,
            sourceName = variant.sourceName,
            variantIndex = currentVariantIndex,
            variantId = variant.id,
            episodeIndex = currentEpisodeIndex,
            positionMs = safePosition,
            durationMs = duration,
            episodes = variant.episodes,
            series = payload.isSeries,
            updatedAt = System.currentTimeMillis()
        )
        WatchHistory.upsert(record)
        lastSavedAt = System.currentTimeMillis()
        lastSavedPosition = safePosition
        lastSavedEpisode = currentEpisodeIndex
    }

    private fun saveProgress(force: Boolean = false) {
        if (currentVariant.episodes.isEmpty()) return
        val position = player.currentPosition.coerceAtLeast(0)
        val duration = player.duration.takeIf { it > 0 } ?: 0L
        if (!force && position < 1_000L && duration <= 0L) return
        val now = System.currentTimeMillis()
        if (!force &&
            !player.isPlaying &&
            currentEpisodeIndex == lastSavedEpisode &&
            position == lastSavedPosition
        ) {
            return
        }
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
        val retryPending = retrying || retryJob?.isActive == true
        autoNextJob?.cancel()
        retryJob?.cancel()
        retryJob = null
        if (retryPending && pendingRetryPosition == null) {
            pendingRetryPosition = player.currentPosition.coerceAtLeast(0L)
        }
        resumeRetryOnForeground = retryPending
        retrying = false
        player.pause()
        _uiState.value = _uiState.value.copy(isBuffering = false, bufferingHint = null)
        saveProgress(force = true)
    }

    /** 回到前台时，如果后台期间取消过一次等待中的自动重试，则无缝续上该次重试。 */
    fun onHostStart() {
        if (!resumeRetryOnForeground) return
        resumeRetryOnForeground = false
        val position = pendingRetryPosition ?: player.currentPosition.coerceAtLeast(0L)
        pendingRetryPosition = null
        openEpisode(
            currentEpisodeIndex,
            position,
            saveCurrent = false,
            resetRetry = false,
            autoRetry = true
        )
    }

    private fun persistSessionState(startMs: Long) {
        PlaybackSession.update(
            context,
            payload.copy(
                variantIndex = currentVariantIndex,
                episodeIndex = currentEpisodeIndex,
                startPositionMs = startMs.coerceAtLeast(0L)
            )
        )
    }

    fun isHls(url: String): Boolean {
        return url.contains(".m3u8", ignoreCase = true) || url.contains("/hls/", ignoreCase = true)
    }

    private fun episodeLabelFor(index: Int, count: Int): String {
        return if (payload.isSeries || count > 1) "第${index + 1}集" else "正片"
    }

    override fun onCleared() {
        saveProgress(force = true)
        tickerJob?.cancel()
        saveJob?.cancel()
        autoNextJob?.cancel()
        retryJob?.cancel()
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
            // 保留默认策略对解析失败、文件不存在、位置越界等错误的“立即失败”判定。
            if (super.getRetryDelayMsFor(loadErrorInfo) == C.TIME_UNSET) {
                return C.TIME_UNSET
            }
            return 1_500L
        }
    }
}
