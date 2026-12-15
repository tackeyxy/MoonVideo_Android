package com.moontv.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moontv.app.data.InstallResult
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
    data class Error(val message: String, val manual: Boolean) : UpdateState
}

class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var lastCheckAt = 0L
    private var checking = false

    fun checkOnPageEntered() {
        val now = System.currentTimeMillis()
        if (now - lastCheckAt < 60_000L) return
        check(manual = false)
    }

    fun checkManually() {
        check(manual = true)
    }

    private fun check(manual: Boolean) {
        if (checking) return
        val current = _state.value
        if (current is UpdateState.Downloading || current is UpdateState.Downloaded) return

        checking = true
        lastCheckAt = System.currentTimeMillis()
        if (manual) _state.value = UpdateState.Checking

        viewModelScope.launch {
            val result = UpdateManager.checkForUpdate()
            checking = false
            result.onSuccess { info ->
                if (info != null) {
                    if (manual || !SettingsRepository.isSnoozed(info.versionName)) {
                        _state.value = UpdateState.Available(info)
                    } else {
                        _state.value = UpdateState.Idle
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
                    UpdateState.Error(error.message ?: "检查更新失败", manual = true)
                } else {
                    UpdateState.Idle
                }
            }
        }
    }

    fun download() {
        val available = _state.value as? UpdateState.Available ?: return
        _state.value = UpdateState.Downloading(available.info, 0f)
        viewModelScope.launch {
            runCatching {
                UpdateManager.downloadApk(
                    getApplication(),
                    available.info
                ) { progress ->
                    _state.value = UpdateState.Downloading(available.info, progress)
                }
            }.onSuccess { file ->
                _state.value = UpdateState.Downloaded(available.info, file)
            }.onFailure { error ->
                _state.value = UpdateState.Error(
                    error.message ?: "下载失败，请稍后重试",
                    manual = true
                )
            }
        }
    }

    fun install() {
        val downloaded = _state.value as? UpdateState.Downloaded ?: return
        when (UpdateManager.installApk(getApplication(), downloaded.file)) {
            InstallResult.STARTED -> {
                _state.value = downloaded.copy(message = "安装器已启动，请按系统提示完成安装。")
            }
            InstallResult.NEED_PERMISSION -> {
                _state.value = downloaded.copy(
                    message = "已打开“安装未知应用”权限页。授权后返回此页面，点击“立即安装”继续。"
                )
            }
            InstallResult.FAILED -> {
                _state.value = downloaded.copy(
                    message = "无法启动安装器，请在系统设置中允许安装未知应用后重试。"
                )
            }
        }
    }

    fun dismiss() {
        val current = _state.value
        if (current is UpdateState.Available) {
            SettingsRepository.snoozeVersion(current.info.versionName)
        }
        _state.value = UpdateState.Idle
    }

    fun dismissError() {
        _state.value = UpdateState.Idle
    }
}
