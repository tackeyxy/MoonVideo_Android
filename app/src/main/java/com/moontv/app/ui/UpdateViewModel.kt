package com.moontv.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moontv.app.UpdateDownloadService
import com.moontv.app.UpdateDownloadState
import com.moontv.app.UpdateDownloadTracker
import com.moontv.app.data.InstallResult
import com.moontv.app.data.PendingUpdateStore
import com.moontv.app.data.SettingsRepository
import com.moontv.app.data.UpdateInfo
import com.moontv.app.data.UpdateManager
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
    private var awaitingInstallPermission = false
    private var foreground = false
    private var pendingInstallOnForeground = false

    init {
        PendingUpdateStore.load(getApplication())?.let { pending ->
            if (UpdateManager.isNewerThanCurrent(pending.info)) {
                _state.value = UpdateState.Downloaded(
                    info = pending.info,
                    file = pending.file,
                    message = "安装包已下载完成，点击“立即安装”继续。"
                )
            } else {
                PendingUpdateStore.clear(getApplication())
            }
        }
        // 下载在前台服务中继续；这里只同步进度与结果，Activity 重建后仍能接上。
        viewModelScope.launch {
            UpdateDownloadTracker.state.collect { task ->
                when (task) {
                    is UpdateDownloadState.Downloading -> {
                        val current = _state.value
                        if (current is UpdateState.Downloading ||
                            current is UpdateState.Idle ||
                            current is UpdateState.Available
                        ) {
                            _state.value = UpdateState.Downloading(task.info, task.progress)
                        }
                    }
                    is UpdateDownloadState.Completed -> {
                        UpdateDownloadTracker.clearTerminal()
                        if (foreground) {
                            _state.value = UpdateState.Downloaded(task.info, task.file)
                            install()
                        } else {
                            pendingInstallOnForeground = true
                            _state.value = UpdateState.Downloaded(
                                info = task.info,
                                file = task.file,
                                message = "下载已完成，返回应用或点击通知继续安装。"
                            )
                        }
                    }
                    is UpdateDownloadState.Failed -> {
                        UpdateDownloadTracker.clearTerminal()
                        _state.value = UpdateState.Error(
                            task.message,
                            retryInfo = task.info
                        )
                    }
                    UpdateDownloadState.Idle -> Unit
                }
            }
        }
    }

    /**
     * 首次启动由 MainApp 的路由 LaunchedEffect 触发检查；之后每次回到前台（包括从播放页、
     * 权限页、安装器返回）都会再次检查；若正在等待“安装未知应用”授权，则优先自动续装。
     */
    fun onForeground(triggerCheck: Boolean) {
        foreground = true
        if (resumePendingInstall()) return
        val current = _state.value
        if (current is UpdateState.Downloaded && pendingInstallOnForeground) {
            pendingInstallOnForeground = false
            install()
            return
        }
        if (triggerCheck) checkOnPageEntered()
    }

    fun onBackground() {
        foreground = false
    }

    /**
     * 每次进入页面都会调用；UpdateManager 对 update.json 与 GitHub API 兜底均做
     * 5 分钟自动节流，手动检查不受限。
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
                UpdateManager.checkForUpdate(force = manual)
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
        if (_state.value is UpdateState.Downloading) return
        if (UpdateDownloadTracker.state.value is UpdateDownloadState.Downloading) return
        pendingInstallOnForeground = false
        PendingUpdateStore.clear(getApplication())
        _state.value = UpdateState.Downloading(info, 0f)
        UpdateDownloadService.start(getApplication(), info)
    }

    fun install() {
        val downloaded = _state.value as? UpdateState.Downloaded ?: return
        UpdateDownloadService.cancelResultNotification(getApplication())
        when (UpdateManager.installApk(getApplication(), downloaded.file)) {
            InstallResult.STARTED -> {
                awaitingInstallPermission = false
                PendingUpdateStore.clear(getApplication())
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
            is UpdateState.Downloaded -> {
                SettingsRepository.snoozeVersion(current.info.versionName)
                PendingUpdateStore.clear(getApplication())
            }
            else -> Unit
        }
        awaitingInstallPermission = false
        pendingInstallOnForeground = false
        _state.value = UpdateState.Idle
    }

    fun dismissError() {
        val current = _state.value
        if (current is UpdateState.Error) {
            current.retryInfo?.let { SettingsRepository.snoozeVersion(it.versionName) }
        }
        awaitingInstallPermission = false
        pendingInstallOnForeground = false
        _state.value = UpdateState.Idle
    }
}
