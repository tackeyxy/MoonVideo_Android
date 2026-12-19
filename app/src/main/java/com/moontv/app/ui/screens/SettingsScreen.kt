package com.moontv.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.moontv.app.BuildConfig
import com.moontv.app.data.MediaCache
import com.moontv.app.data.SettingsRepository
import com.moontv.app.data.WatchHistory
import com.moontv.app.ui.UpdateState
import com.moontv.app.ui.UpdateViewModel
import com.moontv.app.ui.components.AppCard
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonButton
import com.moontv.app.ui.components.MoonLogo
import com.moontv.app.ui.components.SectionHeader
import com.moontv.app.ui.components.SoftDivider
import com.moontv.app.ui.components.appBackground
import com.moontv.app.ui.components.moonSwitchColors
import com.moontv.app.ui.theme.CardSurface
import com.moontv.app.ui.theme.CinemaAmber
import com.moontv.app.ui.theme.CinemaAmberSoft
import com.moontv.app.ui.theme.CinemaError
import com.moontv.app.ui.theme.CinemaErrorSoft
import com.moontv.app.ui.theme.CinemaRed
import com.moontv.app.ui.theme.CinemaRedDark
import com.moontv.app.ui.theme.CinemaRedSoft
import com.moontv.app.ui.theme.CinemaTeal
import com.moontv.app.ui.theme.CinemaTealSoft
import com.moontv.app.ui.theme.InkPrimary
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.InkTertiary
import com.moontv.app.ui.theme.SoftSurface
import com.moontv.app.ui.theme.SoftSurfaceStrong
import com.moontv.app.util.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class UpdateBadge(
    val label: String,
    val color: Color,
    val background: Color
)

@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    updateViewModel: UpdateViewModel,
    onDownloadUpdate: () -> Unit
) {
    val context = LocalContext.current
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val smartBuffer by SettingsRepository.smartBuffer.collectAsStateWithLifecycle()
    val autoNext by SettingsRepository.autoNext.collectAsStateWithLifecycle()
    val autoFallback by SettingsRepository.autoFallback.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var cacheSize by remember { mutableStateOf<Long?>(null) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cacheSize = withContext(Dispatchers.IO) { MediaCache.sizeBytes(context) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .appBackground()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Text(
            text = "设置",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = InkPrimary
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "管理播放体验、存储与应用更新",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
        Spacer(Modifier.height(18.dp))

        AppIdentityCard(updateState = updateState)

        Spacer(Modifier.height(24.dp))
        SectionHeader(
            title = "播放体验",
            subtitle = "按网络和倍速自动优化，保持原始画质"
        )
        Spacer(Modifier.height(10.dp))
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SettingSwitchRow(
                    icon = Icons.Rounded.Tune,
                    iconTint = CinemaTeal,
                    iconBackground = CinemaTealSoft,
                    title = "智能缓冲",
                    subtitle = "按倍速与网络状态动态调整预缓冲，保持画质同时减少卡顿",
                    checked = smartBuffer,
                    onCheckedChange = SettingsRepository::setSmartBuffer
                )
                SoftDivider(Modifier.padding(horizontal = 16.dp))
                SettingSwitchRow(
                    icon = Icons.Rounded.PlayCircle,
                    iconTint = CinemaRed,
                    iconBackground = CinemaRedSoft,
                    title = "自动连播",
                    subtitle = "当前集播放结束后自动播放下一集",
                    checked = autoNext,
                    onCheckedChange = SettingsRepository::setAutoNext
                )
                SoftDivider(Modifier.padding(horizontal = 16.dp))
                SettingSwitchRow(
                    icon = Icons.Rounded.SwapVert,
                    iconTint = CinemaAmber,
                    iconBackground = CinemaAmberSoft,
                    title = "线路自动切换",
                    subtitle = "当前线路连续失败时自动尝试其它可用线路",
                    checked = autoFallback,
                    onCheckedChange = SettingsRepository::setAutoFallback
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionHeader(
            title = "存储与记录",
            subtitle = "可随时清理，不会影响应用更新"
        )
        Spacer(Modifier.height(10.dp))
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SettingActionRow(
                    icon = Icons.Rounded.Storage,
                    iconTint = CinemaAmber,
                    iconBackground = CinemaAmberSoft,
                    title = "播放缓存",
                    subtitle = "${cacheSize?.let(::formatSize) ?: "正在计算…"} · 分片缓存让回看和倍速更流畅",
                    action = "清理",
                    onClick = { showClearCacheDialog = true }
                )
                SoftDivider(Modifier.padding(horizontal = 16.dp))
                SettingActionRow(
                    icon = Icons.Rounded.History,
                    iconTint = CinemaTeal,
                    iconBackground = CinemaTealSoft,
                    title = "观看记录",
                    subtitle = "清除首页“继续观看”与全部播放进度",
                    action = "清除",
                    onClick = { showClearHistoryDialog = true }
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionHeader(
            title = "应用更新",
            subtitle = "每 5 分钟自动检查，手动检查可立即刷新"
        )
        Spacer(Modifier.height(10.dp))
        UpdateCard(
            state = updateState,
            updateViewModel = updateViewModel,
            onDownloadUpdate = onDownloadUpdate
        )

        Spacer(Modifier.height(24.dp))
        Text(
            text = "MoonVideo v${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
            style = MaterialTheme.typography.labelSmall,
            color = InkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))
    }

    if (showClearCacheDialog) {
        ConfirmDialog(
            title = "清理播放缓存",
            text = "将删除已缓存的视频分片与图片缓存，不会删除观看记录。",
            confirmText = "清理",
            onConfirm = {
                showClearCacheDialog = false
                scope.launch {
                    withContext(Dispatchers.IO) {
                        MediaCache.clear(context)
                        context.imageLoader.memoryCache?.clear()
                        context.imageLoader.diskCache?.clear()
                    }
                    cacheSize = withContext(Dispatchers.IO) { MediaCache.sizeBytes(context) }
                    Toast.makeText(context, "缓存已清理", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showClearCacheDialog = false }
        )
    }

    if (showClearHistoryDialog) {
        ConfirmDialog(
            title = "清除观看记录",
            text = "首页的“继续观看”和所有播放进度将被删除。",
            confirmText = "清除",
            onConfirm = {
                showClearHistoryDialog = false
                WatchHistory.clear()
                Toast.makeText(context, "观看记录已清除", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearHistoryDialog = false }
        )
    }
}

@Composable
private fun AppIdentityCard(updateState: UpdateState) {
    val badge = updateBadge(updateState)
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MoonLogo(showWordmark = false)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "MoonVideo",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = InkPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "月光影视 · v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }
            Spacer(Modifier.width(10.dp))
            InfoPill(
                text = badge.label,
                color = badge.color,
                background = badge.background
            )
        }
    }
}

@Composable
private fun UpdateCard(
    state: UpdateState,
    updateViewModel: UpdateViewModel,
    onDownloadUpdate: () -> Unit
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingIcon(
                    icon = Icons.Rounded.SystemUpdate,
                    tint = CinemaRed,
                    background = CinemaRedSoft
                )
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "应用更新",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = updateStatusText(state),
                        style = MaterialTheme.typography.bodySmall,
                        color = updateStatusColor(state)
                    )
                }
            }

            if (state is UpdateState.Downloading) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = CinemaRed,
                    trackColor = SoftSurfaceStrong
                )
            }

            Spacer(Modifier.height(14.dp))
            val actionLabel = when (state) {
                is UpdateState.Available -> "立即更新"
                is UpdateState.Downloading -> "正在下载…"
                is UpdateState.Downloaded -> "立即安装"
                is UpdateState.Checking -> "正在检查…"
                is UpdateState.UpToDate, is UpdateState.Error -> "重新检查"
                UpdateState.Idle -> "检查更新"
            }
            val actionIcon = when (state) {
                is UpdateState.Available, is UpdateState.Downloading -> Icons.Rounded.CloudDownload
                is UpdateState.Downloaded -> Icons.Rounded.SystemUpdate
                else -> Icons.Rounded.Refresh
            }
            val enabled = state !is UpdateState.Downloading && state !is UpdateState.Checking
            MoonButton(
                text = actionLabel,
                icon = actionIcon,
                enabled = enabled,
                onClick = {
                    when (state) {
                        is UpdateState.Available -> onDownloadUpdate()
                        is UpdateState.Downloaded -> updateViewModel.install()
                        is UpdateState.Downloading, is UpdateState.Checking -> Unit
                        else -> updateViewModel.checkManually()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SettingIcon(
    icon: ImageVector,
    tint: Color,
    background: Color
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingIcon(icon = icon, tint = iconTint, background = iconBackground)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = InkSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = moonSwitchColors()
        )
    }
}

@Composable
private fun SettingActionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    subtitle: String,
    action: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingIcon(icon = icon, tint = iconTint, background = iconBackground)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = InkSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = action,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = CinemaRedDark.copy(alpha = alpha),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(CinemaRedSoft.copy(alpha = alpha))
                .border(
                    width = 1.dp,
                    color = CinemaRed.copy(alpha = 0.14f * alpha),
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        shape = RoundedCornerShape(24.dp),
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
        },
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmText,
                    color = CinemaRedDark,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "取消",
                    color = InkSecondary
                )
            }
        }
    )
}

private fun updateBadge(state: UpdateState): UpdateBadge = when (state) {
    is UpdateState.Available -> UpdateBadge(
        label = "发现 v${state.info.versionName}",
        color = CinemaAmber,
        background = CinemaAmberSoft
    )
    is UpdateState.Downloading -> UpdateBadge(
        label = "下载 ${(state.progress * 100).toInt()}%",
        color = CinemaTeal,
        background = CinemaTealSoft
    )
    is UpdateState.Downloaded -> UpdateBadge(
        label = "待安装",
        color = CinemaTeal,
        background = CinemaTealSoft
    )
    is UpdateState.UpToDate -> UpdateBadge(
        label = "已是最新",
        color = CinemaTeal,
        background = CinemaTealSoft
    )
    is UpdateState.Checking -> UpdateBadge(
        label = "检查中",
        color = InkSecondary,
        background = SoftSurface
    )
    is UpdateState.Error -> UpdateBadge(
        label = "检查失败",
        color = CinemaError,
        background = CinemaErrorSoft
    )
    UpdateState.Idle -> UpdateBadge(
        label = "正式版",
        color = CinemaRedDark,
        background = CinemaRedSoft
    )
}

private fun updateStatusText(state: UpdateState): String = when (state) {
    is UpdateState.Idle -> "自动检测已开启，当前为 v${BuildConfig.VERSION_NAME}"
    is UpdateState.Checking -> "正在检查新版本…"
    is UpdateState.Available -> "发现新版本 v${state.info.versionName}，建议立即更新"
    is UpdateState.Downloading -> "正在下载 v${state.info.versionName} · ${(state.progress * 100).toInt()}%"
    is UpdateState.Downloaded -> "v${state.info.versionName} 已下载，点击立即安装"
    is UpdateState.UpToDate -> "已是最新版本 v${state.versionName}"
    is UpdateState.Error -> state.message
}

@Composable
private fun updateStatusColor(state: UpdateState): Color = when (state) {
    is UpdateState.Available -> CinemaAmber
    is UpdateState.Downloading, is UpdateState.Downloaded, is UpdateState.UpToDate -> CinemaTeal
    is UpdateState.Error -> CinemaError
    else -> InkSecondary
}
