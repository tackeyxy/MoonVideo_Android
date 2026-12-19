package com.moontv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moontv.app.ui.components.AppCard
import com.moontv.app.ui.components.MoonButton
import com.moontv.app.ui.theme.CinemaAmber
import com.moontv.app.ui.theme.CinemaAmberSoft
import com.moontv.app.ui.theme.CinemaError
import com.moontv.app.ui.theme.CinemaErrorSoft
import com.moontv.app.ui.theme.CinemaRed
import com.moontv.app.ui.theme.CinemaRedSoft
import com.moontv.app.ui.theme.CinemaTeal
import com.moontv.app.ui.theme.CinemaTealSoft
import com.moontv.app.ui.theme.Hairline
import com.moontv.app.ui.theme.InkPrimary
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.SoftSurface
import com.moontv.app.ui.theme.SoftSurfaceStrong

@Composable
fun UpdateDialogHost(
    state: UpdateState,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit,
    onInstall: () -> Unit,
    onDismissError: () -> Unit,
    onRetry: () -> Unit = {}
) {
    if (state is UpdateState.Idle) return
    val dismissible = state !is UpdateState.Checking && state !is UpdateState.Downloading
    Dialog(
        onDismissRequest = {
            when (state) {
                is UpdateState.Available, is UpdateState.Downloaded -> onDismiss()
                is UpdateState.UpToDate, is UpdateState.Error -> onDismissError()
                else -> Unit
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        AppCard(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(vertical = 16.dp),
            corner = 26.dp
        ) {
            Column(Modifier.padding(24.dp)) {
                when (state) {
                    is UpdateState.Checking -> CheckingContent()
                    is UpdateState.Available -> AvailableContent(
                        version = state.info.versionName,
                        notes = state.info.notes,
                        onDismiss = onDismiss,
                        onUpdate = onUpdate
                    )
                    is UpdateState.Downloading -> DownloadingContent(
                        version = state.info.versionName,
                        progress = state.progress
                    )
                    is UpdateState.Downloaded -> DownloadedContent(
                        version = state.info.versionName,
                        message = state.message,
                        onDismiss = onDismiss,
                        onInstall = onInstall
                    )
                    is UpdateState.UpToDate -> UpToDateContent(
                        version = state.versionName,
                        onDismiss = onDismissError
                    )
                    is UpdateState.Error -> ErrorContent(
                        message = state.message,
                        onDismiss = onDismissError,
                        onRetry = onRetry
                    )
                    UpdateState.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun UpdateIcon(
    icon: ImageVector,
    tint: Color = CinemaRed,
    background: Color = CinemaRedSoft
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun DialogTitle(title: String, subtitle: String? = null) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = InkPrimary
    )
    if (subtitle != null) {
        Spacer(Modifier.height(5.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
    }
}

@Composable
private fun CheckingContent() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        UpdateIcon(Icons.Rounded.SystemUpdate)
        Spacer(Modifier.width(16.dp))
        Column {
            DialogTitle("正在检查更新")
            Spacer(Modifier.height(10.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = CinemaRed,
                strokeWidth = 2.5.dp
            )
        }
    }
}

@Composable
private fun AvailableContent(
    version: String,
    notes: String,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit
) {
    UpdateIcon(Icons.Rounded.CloudDownload, CinemaAmber, CinemaAmberSoft)
    Spacer(Modifier.height(16.dp))
    DialogTitle("发现新版本 v$version", "修复问题并带来更好的播放体验")
    Spacer(Modifier.height(16.dp))
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        corner = 14.dp,
        background = SoftSurface,
        borderColor = Hairline
    ) {
        Text(
            text = notes.ifBlank { "· 优化播放缓冲策略\n· 修复已知问题\n· 提升应用稳定性" },
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 210.dp)
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        )
    }
    Spacer(Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onDismiss) {
            Text("稍后", color = InkSecondary)
        }
        Spacer(Modifier.width(8.dp))
        MoonButton(
            text = "立即更新",
            onClick = onUpdate,
            icon = Icons.Rounded.CloudDownload
        )
    }
}

@Composable
private fun DownloadingContent(version: String, progress: Float) {
    UpdateIcon(Icons.Rounded.CloudDownload, CinemaTeal, CinemaTealSoft)
    Spacer(Modifier.height(16.dp))
    DialogTitle("正在下载 v$version", "下载完成后会自动调起安装器")
    Spacer(Modifier.height(20.dp))
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape),
        color = CinemaRed,
        trackColor = SoftSurfaceStrong
    )
    Spacer(Modifier.height(11.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "后台下载中，切换页面不会中断",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
        Text(
            text = "${(progress * 100).toInt().coerceIn(0, 100)}%",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = CinemaRed
        )
    }
}

@Composable
private fun DownloadedContent(
    version: String,
    message: String?,
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    UpdateIcon(Icons.Rounded.CheckCircle, CinemaTeal, CinemaTealSoft)
    Spacer(Modifier.height(16.dp))
    DialogTitle("v$version 已下载完成", "点击“立即安装”调起系统安装器")
    if (message != null) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = CinemaTeal
        )
    }
    Spacer(Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onDismiss) {
            Text("稍后", color = InkSecondary)
        }
        Spacer(Modifier.width(8.dp))
        MoonButton(
            text = "立即安装",
            onClick = onInstall,
            icon = Icons.Rounded.SystemUpdate
        )
    }
}

@Composable
private fun UpToDateContent(version: String, onDismiss: () -> Unit) {
    UpdateIcon(Icons.Rounded.CheckCircle, CinemaTeal, CinemaTealSoft)
    Spacer(Modifier.height(16.dp))
    DialogTitle("已是最新版本", "当前版本 v$version，无需更新")
    Spacer(Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        MoonButton(
            text = "知道了",
            onClick = onDismiss,
            icon = null
        )
    }
}

@Composable
private fun ErrorContent(message: String, onDismiss: () -> Unit, onRetry: () -> Unit) {
    UpdateIcon(Icons.Rounded.ErrorOutline, CinemaError, CinemaErrorSoft)
    Spacer(Modifier.height(16.dp))
    DialogTitle("更新失败")
    Spacer(Modifier.height(9.dp))
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = InkSecondary
    )
    Spacer(Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onDismiss) {
            Text("关闭", color = InkSecondary)
        }
        Spacer(Modifier.width(8.dp))
        MoonButton(
            text = "重试",
            onClick = onRetry,
            icon = Icons.Rounded.SystemUpdate
        )
    }
}
