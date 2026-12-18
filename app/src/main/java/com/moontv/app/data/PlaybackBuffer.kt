@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.moontv.app.data

import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.upstream.DefaultAllocator

/**
 * 智能缓冲策略：始终保持原始画质，不限制分辨率与码率。
 * 改为按倍速与卡顿情况动态调整预缓冲深度和恢复门槛：
 * - 正常与倍速播放都更快开播、更快从缓冲中恢复；
 * - 倍速越高，预缓冲的媒体时长越长（2x / 3x 下持续供流不断档）；
 * - 发生卡顿后临时加深预缓冲，稳定播放 20 秒后再恢复常规策略。
 *
 * 该对象只包含纯计算逻辑，便于单元测试。
 */
object SmartBufferPolicy {
    const val BASE_MIN_BUFFER_MS = 15_000
    const val SMART_MIN_PLAYOUT_MS = 18_000
    const val STRESSED_MIN_PLAYOUT_MS = 30_000
    const val MAX_BUFFER_MS = 300_000
    const val STANDARD_MAX_BUFFER_MS = 240_000

    const val STANDARD_START_MS = 2_000
    const val STANDARD_REBUFFER_MS = 6_000
    private const val SMART_START_MS = 1_500
    private const val SMART_REBUFFER_MS = 3_000
    private const val STRESSED_START_MS = 2_000
    private const val STRESSED_REBUFFER_MS = 5_000

    const val BACK_BUFFER_MS = 45_000
    const val TARGET_BUFFER_BYTES = 192 * 1024 * 1024

    /** 开播所需缓冲（按播放实际耗时计算的时间，单位毫秒）。 */
    fun startPlaybackMs(smartEnabled: Boolean, stressed: Boolean): Int = when {
        !smartEnabled -> STANDARD_START_MS
        stressed -> STRESSED_START_MS
        else -> SMART_START_MS
    }

    /** 缓冲中断后恢复播放所需缓冲（按播放实际耗时计算的时间，单位毫秒）。 */
    fun startAfterRebufferMs(smartEnabled: Boolean, stressed: Boolean): Int = when {
        !smartEnabled -> STANDARD_REBUFFER_MS
        stressed -> STRESSED_REBUFFER_MS
        else -> SMART_REBUFFER_MS
    }

    /**
     * 持续加载的低水位，返回媒体时长（毫秒）。
     * 高倍速下播放同样时长会消耗数倍媒体时长，因此同时按倍速与额外预读余量放大。
     */
    fun minBufferMediaMs(speed: Float, smartEnabled: Boolean, stressed: Boolean): Int {
        val safeSpeed = speed.coerceIn(0.5f, 4.0f)
        if (!smartEnabled) {
            val media = (BASE_MIN_BUFFER_MS * safeSpeed.coerceAtLeast(1f)).toInt()
            return media.coerceAtMost(STANDARD_MAX_BUFFER_MS)
        }
        val basePlayoutMs = if (stressed) STRESSED_MIN_PLAYOUT_MS else SMART_MIN_PLAYOUT_MS
        val speedBonusMs = ((safeSpeed - 1f).coerceAtLeast(0f) * 6_000f).toInt()
        val playoutMs = basePlayoutMs + speedBonusMs
        val media = (playoutMs * safeSpeed).toInt()
        return media.coerceIn(BASE_MIN_BUFFER_MS, MAX_BUFFER_MS)
    }

    fun maxBufferMediaMs(smartEnabled: Boolean): Int =
        if (smartEnabled) MAX_BUFFER_MS else STANDARD_MAX_BUFFER_MS
}

/**
 * 基于 [SmartBufferPolicy] 的加载控制器。
 * 分配器、轨道选择和回看缓冲沿用 [DefaultLoadControl]，仅替换前向缓冲判断逻辑。
 */
class AdaptiveLoadControl : DefaultLoadControl(
    DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
    SmartBufferPolicy.BASE_MIN_BUFFER_MS,
    SmartBufferPolicy.MAX_BUFFER_MS,
    SmartBufferPolicy.STANDARD_START_MS,
    SmartBufferPolicy.STANDARD_REBUFFER_MS,
    SmartBufferPolicy.TARGET_BUFFER_BYTES,
    true,
    SmartBufferPolicy.BACK_BUFFER_MS,
    true
) {
    @Volatile
    private var smartEnabled: Boolean = true

    @Volatile
    private var stressed: Boolean = false

    private var loading: Boolean = false

    fun updatePolicy(smartEnabled: Boolean, stressed: Boolean) {
        this.smartEnabled = smartEnabled
        this.stressed = smartEnabled && stressed
    }

    override fun onPrepared(playerId: PlayerId) {
        loading = false
        super.onPrepared(playerId)
    }

    override fun onStopped(playerId: PlayerId) {
        loading = false
        super.onStopped(playerId)
    }

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        val bufferedUs = parameters.bufferedDurationUs
        val minBufferUs = SmartBufferPolicy.minBufferMediaMs(
            speed = parameters.playbackSpeed,
            smartEnabled = smartEnabled,
            stressed = stressed
        ) * 1_000L
        val maxBufferUs = SmartBufferPolicy.maxBufferMediaMs(smartEnabled) * 1_000L
        if (bufferedUs < minBufferUs) {
            loading = true
        } else if (bufferedUs >= maxBufferUs) {
            loading = false
        }
        return loading
    }

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean {
        val speed = parameters.playbackSpeed.takeIf { it > 0f } ?: 1f
        // 已缓冲时长是媒体时长；换算成按当前倍速播放的实际耗时再与门槛比较。
        val playoutBufferedUs = (parameters.bufferedDurationUs / speed).toLong()
        val thresholdMs = if (parameters.rebuffering) {
            SmartBufferPolicy.startAfterRebufferMs(smartEnabled, stressed)
        } else {
            SmartBufferPolicy.startPlaybackMs(smartEnabled, stressed)
        }
        return playoutBufferedUs >= thresholdMs * 1_000L
    }
}
