package com.moontv.app

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.moontv.app.data.PlaybackSession
import com.moontv.app.ui.PlayerScreen
import com.moontv.app.ui.PlayerViewModel
import com.moontv.app.ui.theme.MoonVideoTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class PlayerActivity : ComponentActivity() {
    private val playerViewModel: PlayerViewModel by viewModels()
    private val inPictureInPictureMode = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (PlaybackSession.restore(applicationContext) == null) {
            finish()
            return
        }
        enableEdgeToEdge()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContent {
            MoonVideoTheme {
                PlayerScreen(
                    viewModel = playerViewModel,
                    onBack = { finish() },
                    inPip = inPictureInPictureMode.value,
                    onEnterPip = { enterPipIfPossible() }
                )
            }
        }
        observePlaybackForPip()
    }

    private fun observePlaybackForPip() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                playerViewModel.uiState
                    .map { Triple(it.isPlaying, it.videoWidth, it.videoHeight) }
                    .distinctUntilChanged()
                    .collect { (playing, width, height) ->
                        updatePipParams(playing, width, height)
                    }
            }
        }
    }

    private fun updatePipParams(playing: Boolean, width: Int, height: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(buildAspectRatio(width, height))
            .setAutoEnterEnabled(playing)
        if (playing) {
            val rect = Rect()
            if (window.decorView.getGlobalVisibleRect(rect)) {
                builder.setSourceRectHint(rect)
            }
        }
        runCatching { setPictureInPictureParams(builder.build()) }
    }

    override fun onUserLeaveHint() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            !isInPictureInPictureMode
        ) {
            val playing = runCatching { playerViewModel.exoPlayer.isPlaying }.getOrDefault(false)
            if (playing) {
                enterPipIfPossible()
            }
        }
        super.onUserLeaveHint()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPictureInPictureMode.value = isInPictureInPictureMode
    }

    private fun enterPipIfPossible() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || isInPictureInPictureMode) return
        val videoSize = runCatching { playerViewModel.exoPlayer.videoSize }.getOrNull()
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(buildAspectRatio(videoSize?.width ?: 0, videoSize?.height ?: 0))
            .build()
        runCatching { enterPictureInPictureMode(params) }
    }

    private fun buildAspectRatio(width: Int, height: Int): Rational {
        val safeWidth = width.takeIf { it > 0 } ?: 16
        val safeHeight = height.takeIf { it > 0 } ?: 9
        val aspect = safeWidth.toFloat() / safeHeight.toFloat()
        val clamped = aspect.coerceIn(0.42f, 2.39f)
        return if (clamped == aspect) {
            Rational(safeWidth, safeHeight)
        } else {
            Rational((clamped * 1000f).roundToInt(), 1000)
        }
    }

    override fun onStart() {
        super.onStart()
        playerViewModel.onHostStart()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            playerViewModel.pauseForBackground()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            PlaybackSession.clear(applicationContext)
        }
    }
}


