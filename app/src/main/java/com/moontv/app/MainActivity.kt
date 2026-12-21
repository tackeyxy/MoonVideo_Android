package com.moontv.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moontv.app.data.RecommendationRepository
import com.moontv.app.data.SearchHistory
import com.moontv.app.data.SearchRepository
import com.moontv.app.ui.MainApp
import com.moontv.app.ui.UpdateDialogHost
import com.moontv.app.ui.UpdateViewModel
import com.moontv.app.ui.theme.MoonVideoTheme

class MainActivity : ComponentActivity() {
    private val updateViewModel: UpdateViewModel by viewModels()
    private var firstStart = true

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            val context = LocalContext.current
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) {
                // 即使通知权限被拒绝也继续下载；应用内进度与前台服务仍可工作。
                updateViewModel.download()
            }
            val requestDownload: () -> Unit = {
                if (
                    Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    updateViewModel.download()
                }
            }
            MoonVideoTheme {
                val updateState by updateViewModel.state.collectAsStateWithLifecycle()
                MainApp(
                    updateViewModel = updateViewModel,
                    onDownloadUpdate = requestDownload
                )
                UpdateDialogHost(
                    state = updateState,
                    onDismiss = updateViewModel::dismiss,
                    onUpdate = requestDownload,
                    onInstall = updateViewModel::install,
                    onDismissError = updateViewModel::dismissError,
                    onRetry = updateViewModel::retry
                )
            }
        }

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                // 首次启动由 MainApp 的 currentRoute LaunchedEffect 触发检查；
                // 之后每次回到前台（含从播放页、授权页返回）在这里补检/续装，
                // 自动检查频率由 UpdateManager 节流。
                updateViewModel.onForeground(triggerCheck = !firstStart)
                firstStart = false
            }

            override fun onStop(owner: LifecycleOwner) {
                updateViewModel.onBackground()
            }
        })
    }

    override fun onDestroy() {
        if (isFinishing) {
            // 搜索框、结果与历史仅驻留内存：退出应用时主动清空，避免下次启动残留。
            SearchHistory.clear()
            SearchRepository.clearMemoryCache()
            RecommendationRepository.clearMemoryCache()
        }
        super.onDestroy()
    }
}
