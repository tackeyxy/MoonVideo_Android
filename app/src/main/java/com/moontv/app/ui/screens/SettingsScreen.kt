package com.moontv.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.moontv.app.ui.components.GlowCard
import com.moontv.app.ui.components.InfoPill
import com.moontv.app.ui.components.MoonButton
import com.moontv.app.ui.components.MoonLogo
import com.moontv.app.ui.components.SectionHeader
import com.moontv.app.ui.components.moonBackground
import com.moontv.app.ui.theme.GlassBorder
import com.moontv.app.ui.theme.MoonCoral
import com.moontv.app.ui.theme.MoonCyan
import com.moontv.app.ui.theme.MoonGold
import com.moontv.app.ui.theme.MoonViolet
import com.moontv.app.ui.theme.MoonVioletLight
import com.moontv.app.ui.theme.SpaceSurface
import com.moontv.app.ui.theme.TextPrimary
import com.moontv.app.ui.theme.TextSecondary
import com.moontv.app.ui.theme.TextTertiary
import com.moontv.app.util.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(updateViewModel: UpdateViewModel) {
    val context = LocalContext.current
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val smartBuffer by SettingsRepository.smartBuffer.collectAsStateWithLifecycle()
    val autoNext by SettingsRepository.autoNext.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var cacheSize by remember { mutableLongStateOf(0L) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cacheSize = withContext(Dispatchers.IO) { MediaCache.sizeBytes(context) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .moonBackground()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text("设置", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(3.dp))
        Text(
            text = "让每一次观看都更顺手",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )
        Spacer(Modifier.height(18.dp))

        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MoonLogo(showWordmark = false)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "MoonVideo",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black)
                    )
                    Text(
                        text = "月光影视 · v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
                when (val state = updateState) {
                    is UpdateState.Available -> InfoPill("发现 v${state.info.versionName}", color = MoonGold)
                    is UpdateState.Downloading -> InfoPill("下载 ${(state.progress * 100).toInt()}%", color = MoonCyan)
                    is UpdateState.Downloaded -> InfoPill("待安装", color = MoonCyan)
                    is UpdateState.UpToDate -> InfoPill("已是最新", color = MoonCyan)
                    else -> InfoPill("稳定版", color = MoonVioletLight)
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionHeader(
            title = "更新",
            subtitle = "进入页面自动检测；GitHub 兜底最多每 5 分钟一次",
            modifier = Modifier.padding(bottom = 11.dp)
        )
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Rounded.SystemUpdate, MoonVioletLight)
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text("应用更新", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = updateStatusText(updateState),
                            style = MaterialTheme.typography.bodySmall,
                            color = updateStatusColor(updateState)
                        )
                    }
                }
                val downloading = updateState is UpdateState.Downloading
                if (downloading) {
                    val state = updateState as UpdateState.Downloading
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MoonCyan,
                        trackColor = Color.White.copy(alpha = 0.08f)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val label = when (updateState) {
                        is UpdateState.Available -> "立即更新"
                        is UpdateState.Downloaded -> "立即安装"
                        is UpdateState.Downloading -> "正在下载"
                        else -> "检查更新"
                    }
                    val icon = when (updateState) {
                        is UpdateState.Downloaded -> Icons.Rounded.SystemUpdate
                        else -> Icons.Rounded.CloudDownload
                    }
                    MoonButton(
                        text = label,
                        icon = icon,
                        enabled = updateState !is UpdateState.Downloading,
                        onClick = {
                            when (updateState) {
                                is UpdateState.Available -> updateViewModel.download()
                                is UpdateState.Downloaded -> updateViewModel.install()
                                is UpdateState.Downloading -> Unit
                                else -> updateViewModel.checkManually()
                            }
                        }
                    )
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionHeader(
            title = "播放体验",
            subtitle = "针对倍速与弱网环境自动优化",
            modifier = Modifier.padding(bottom = 11.dp)
        )
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SettingSwitchRow(
                    icon = Icons.Rounded.Tune,
                    color = MoonCyan,
                    title = "智能缓冲",
                    subtitle = "倍速播放时自动限制画质上限，缓冲变慢时进一步降级，优先保证流畅",
                    checked = smartBuffer,
                    onCheckedChange = SettingsRepository::setSmartBuffer
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.055f))
                        .padding(horizontal = 18.dp)
                )
                SettingSwitchRow(
                    icon = Icons.Rounded.PlayCircle,
                    color = MoonVioletLight,
                    title = "自动连播",
                    subtitle = "当前集播放结束后自动播放下一集",
                    checked = autoNext,
                    onCheckedChange = SettingsRepository::setAutoNext
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionHeader(
            title = "存储与记录",
            subtitle = "缓存可在不影响账号的情况下随时清理",
            modifier = Modifier.padding(bottom = 11.dp)
        )
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SettingActionRow(
                    icon = Icons.Rounded.Storage,
                    color = MoonGold,
                    title = "播放缓存",
                    subtitle = "${formatSize(cacheSize)} · 分片缓存让回看和倍速更流畅",
                    action = "清理",
                    onClick = { showClearCacheDialog = true }
                )
                RowDivider()
                SettingActionRow(
                    icon = Icons.Rounded.History,
                    color = MoonCyan,
                    title = "观看记录",
                    subtitle = "清除首页的“继续观看”与播放进度",
                    action = "清除",
                    onClick = { showClearHistoryDialog = true }
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionHeader(
            title = "关于",
            subtitle = "搜索记录仅保存在内存中，退出应用即清空",
            modifier = Modifier.padding(bottom = 11.dp)
        )
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SettingActionRow(
                    icon = Icons.Rounded.Code,
                    color = MoonVioletLight,
                    title = "GitHub 项目",
                    subtitle = BuildConfig.GITHUB_REPO,
                    action = "打开",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/${BuildConfig.GITHUB_REPO}")
                                )
                            )
                        }.onFailure {
                            Toast.makeText(context, "无法打开浏览器", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                RowDivider()
                SettingActionRow(
                    icon = Icons.Rounded.Link,
                    color = MoonCyan,
                    title = "聚合接口",
                    subtitle = BuildConfig.API_BASE,
                    action = "复制",
                    onClick = {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as android.content.ClipboardManager
                        clipboard.setPrimaryClip(
                            android.content.ClipData.newPlainText("MoonVideo API", BuildConfig.API_BASE)
                        )
                        Toast.makeText(context, "接口地址已复制", Toast.LENGTH_SHORT).show()
                    }
                )
                RowDivider()
                SettingActionRow(
                    icon = Icons.Rounded.Info,
                    color = TextSecondary,
                    title = "关于 MoonVideo",
                    subtitle = "内容来自第三方聚合接口，仅供学习交流，请支持正版",
                    action = null,
                    onClick = {}
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = "MoonVideo v${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(130.dp))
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
private fun SettingIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SettingSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingIcon(icon, color)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MoonViolet,
                checkedBorderColor = MoonVioletLight.copy(alpha = 0.45f),
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.08f),
                uncheckedBorderColor = GlassBorder
            )
        )
    }
}

@Composable
private fun SettingActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    action: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = action != null, onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingIcon(icon, color)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
        }
        if (action != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = action,
                style = MaterialTheme.typography.labelMedium,
                color = MoonCyan,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun RowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.055f))
    )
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
        containerColor = SpaceSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(text, style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = MoonCoral)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = TextTertiary)
            }
        }
    )
}

private fun updateStatusText(state: UpdateState): String = when (state) {
    is UpdateState.Idle -> "自动检测已开启，当前为 v${BuildConfig.VERSION_NAME}"
    is UpdateState.Checking -> "正在检查新版本…"
    is UpdateState.Available -> "发现新版本 v${state.info.versionName}，建议立即更新"
    is UpdateState.Downloading -> "正在下载 v${state.info.versionName} · ${(state.progress * 100).toInt()}%"
    is UpdateState.Downloaded -> state.message ?: "v${state.info.versionName} 已下载完成，正在调起安装器"
    is UpdateState.UpToDate -> "已是最新版本 v${state.versionName}"
    is UpdateState.Error -> state.message
}

@Composable
private fun updateStatusColor(state: UpdateState): Color = when (state) {
    is UpdateState.Available -> MoonGold
    is UpdateState.Downloading, is UpdateState.Downloaded -> MoonCyan
    is UpdateState.UpToDate -> MoonCyan
    is UpdateState.Error -> MoonCoral
    else -> TextTertiary
}


