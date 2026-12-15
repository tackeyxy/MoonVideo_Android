package com.moontv.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moontv.app.data.SearchHistory
import com.moontv.app.data.SearchRepository
import com.moontv.app.ui.MainApp
import com.moontv.app.ui.UpdateDialogHost
import com.moontv.app.ui.UpdateViewModel
import com.moontv.app.ui.theme.MoonVideoTheme

class MainActivity : ComponentActivity() {
    private val updateViewModel: UpdateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            MoonVideoTheme {
                val updateState by updateViewModel.state.collectAsStateWithLifecycle()
                MainApp(updateViewModel = updateViewModel)
                UpdateDialogHost(
                    state = updateState,
                    onDismiss = updateViewModel::dismiss,
                    onUpdate = updateViewModel::download,
                    onInstall = updateViewModel::install,
                    onDismissError = updateViewModel::dismissError,
                    onRetry = updateViewModel::checkManually
                )
            }
        }

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                updateViewModel.checkOnPageEntered()
            }
        })
    }

    override fun onDestroy() {
        if (isFinishing) {
            // 搜索框、结果与历史仅驻留内存：退出应用时主动清空，避免下次启动残留。
            SearchHistory.clear()
            SearchRepository.clearMemoryCache()
        }
        super.onDestroy()
    }
}

