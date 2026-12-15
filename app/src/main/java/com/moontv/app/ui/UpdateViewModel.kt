package com.moontv.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moontv.app.data.InstallResult
import com.moontv.app.data.SettingsRepository
import com.moontv.app.data.UpdateInfo
import com.moontv.app.data.UpdateManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class Downloaded(
        val info: UpdateInfo,
        val file: File,
        val message: String? = null
    ) : UpdateState
    data class UpToDate(val versionName: String) : UpdateState
    data class Error(
        val message: String,
        /** 下载失败时保留更新信息，点“重试”直接重新下载，而不是重新检查。 */
        val retryInfo: UpdateInfo? = null
    ) : UpdateState
}

class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var checking = false
    private var pendingCheck = false
    private var pendingManual = false
    private var downloadJob: Job? = null
    private var awaitingInstallPermission = false

    /**
     * 首次启动由 MainApp 的路由 LaunchedEffect 触发检查；之后每次回到前台（包括从播放页、
     * 权限页、安装器返回）都会再次检查；若正在等待“安装未知应用”授权，则优先自动续装。
     */
    fun onForeground(triggerCheck: Boolean) {
        if (resumePendingInstall()) return
        if (triggerCheck) checkOnPageEntered()
    }

    /**
     * 每次进入页面都会调用：update.json 每次都会重新读取；GitHub API 兜底由 UpdateManager
     * 做 5 分钟节流，手动检查不受限，避免匿名 API 限流。
     */
    fun checkOnPageEntered() {
        requestCheck(manual = false)
    }

    fun checkManually() {
        requestCheck(manual = true)
    }

    private fun requestCheck(manual: Boolean) {
        val current = _state.value
        if (current is UpdateState.Downloading || current is UpdateState.Downloaded) return
        // 自动检查只从空闲态发起，避免把已发现/已是最新/错误提示覆盖掉。
        if (!manual && current !is UpdateState.Idle) return
        if (checking) {
            pendingCheck = true
            pendingManual = pendingManual || manual
            return
        }
        startCheck(manual)
    }

    private fun startCheck(manual: Boolean) {
        checking = true
        if (manual) _state.value = UpdateState.Checking
        viewModelScope.launch {
            val result = try {
                UpdateManager.checkForUpdate(forceApi = manual)
            } finally {
                checking = false
            }
            result.onSuccess { info ->
                if (info != null) {
                    _state.value = if (manual || !SettingsRepository.isSnoozed(info.versionName)) {
                        UpdateState.Available(info)
                    } else {
                        UpdateState.Idle
                    }
                } else {
                    _state.value = if (manual) {
                        UpdateState.UpToDate(UpdateManager.currentVersionName())
                    } else {
                        UpdateState.Idle
                    }
                }
            }.onFailure { error ->
                _state.value = if (manual) {
                    UpdateState.Error(error.message ?: "检查更新失败")
                } else {
                    UpdateState.Idle
                }
            }

            val nextManual = pendingManual
            val hasPending = pendingCheck
            pendingCheck = false
            pendingManual = false
            if (hasPending) requestCheck(nextManual)
        }
    }

    fun download() {
        val available = _state.value as? UpdateState.Available ?: return
        startDownload(available.info)
    }

    private fun startDownload(info: UpdateInfo) {
        if (downloadJob?.isActive == true) return
        _state.value = UpdateState.Downloading(info, 0f)
        downloadJob = viewModelScope.launch {
            runCatching {
                UpdateManager.downloadApk(getApplication(), info) { progress ->
                    _state.value = UpdateState.Downloading(info, progress)
                }
            }.onSuccess { file ->
                _state.value = UpdateState.Downloaded(info, file)
                // 下载完成后直接调起安装器；若缺少“安装未知应用”权限，会跳到系统授权页。
                install()
            }.onFailure { error ->
                _state.value = UpdateState.Error(
                    error.message ?: "下载失败，请稍后重试",
                    retryInfo = info
                )
            }
        }
    }

    fun install() {
        val downloaded = _state.value as? UpdateState.Downloaded ?: return
        when (UpdateManager.installApk(getApplication(), downloaded.file)) {
            InstallResult.STARTED -> {
                awaitingInstallPermission = false
                _state.value = downloaded.copy(message = "安装器已启动，请按系统提示完成安装。")
            }
            InstallResult.NEED_PERMISSION -> {
                awaitingInstallPermission = true
                _state.value = downloaded.copy(
                    message = "已打开“安装未知应用”权限页。授权后返回应用，会自动继续安装。"
                )
            }
            InstallResult.FAILED -> {
                awaitingInstallPermission = false
                _state.value = downloaded.copy(
                    message = "无法启动安装器，请在系统设置中允许安装未知应用后重试。"
                )
            }
        }
    }

    /** 从授权页返回时，如果权限已授予则自动继续安装。 */
    private fun resumePendingInstall(): Boolean {
        val current = _state.value
        if (current is UpdateState.Downloaded && awaitingInstallPermission) {
            if (UpdateManager.canInstall(getApplication())) {
                awaitingInstallPermission = false
                install()
            }
            return true
        }
        return false
    }

    fun retry() {
        val current = _state.value
        if (current is UpdateState.Error && current.retryInfo != null) {
            startDownload(current.retryInfo)
        } else {
            checkManually()
        }
    }

    fun dismiss() {
        when (val current = _state.value) {
            is UpdateState.Available -> SettingsRepository.snoozeVersion(current.info.versionName)
            is UpdateState.Downloaded -> SettingsRepository.snoozeVersion(current.info.versionName)
            else -> Unit
        }
        awaitingInstallPermission = false
        _state.value = UpdateState.Idle
    }

    fun dismissError() {
        val current = _state.value
        if (current is UpdateState.Error) {
            current.retryInfo?.let { SettingsRepository.snoozeVersion(it.versionName) }
        }
        awaitingInstallPermission = false
        _state.value = UpdateState.Idle
    }
}
