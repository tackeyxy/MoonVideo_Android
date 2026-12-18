package com.moontv.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.moontv.app.data.PendingUpdateStore
import com.moontv.app.data.UpdateInfo
import com.moontv.app.data.UpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateDownloadState
    data class Completed(val info: UpdateInfo, val file: File) : UpdateDownloadState
    data class Failed(val info: UpdateInfo, val message: String) : UpdateDownloadState
}

/**
 * 更新下载状态保存在进程级单例里，Activity/ViewModel 重建后仍能接续当前下载。
 */
object UpdateDownloadTracker {
    private val _state = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val state: StateFlow<UpdateDownloadState> = _state.asStateFlow()

    internal fun publish(state: UpdateDownloadState) {
        _state.value = state
    }

    internal fun clearTerminal() {
        val current = _state.value
        if (current is UpdateDownloadState.Completed || current is UpdateDownloadState.Failed) {
            _state.value = UpdateDownloadState.Idle
        }
    }
}

/**
 * 前台下载服务：把 APK 下载放到前台服务中执行，应用退到后台或切换页面时不会被系统中断。
 * 下载进度通过通知展示，完成后保留一条可点击的通知用于回到应用继续安装。
 */
class UpdateDownloadService : Service() {
    companion object {
        private const val CHANNEL_ID = "update_download"
        private const val PROGRESS_NOTIFICATION_ID = 1001
        private const val RESULT_NOTIFICATION_ID = 1002

        private const val EXTRA_VERSION_NAME = "version_name"
        private const val EXTRA_VERSION_CODE = "version_code"
        private const val EXTRA_NOTES = "notes"
        private const val EXTRA_DOWNLOAD_URLS = "download_urls"
        private const val EXTRA_SIZE = "size"
        private const val EXTRA_SHA256 = "sha256"

        private const val NOTIFICATION_ACTION = "com.moontv.app.action.UPDATE_NOTIFICATION"

        fun start(context: Context, info: UpdateInfo) {
            val intent = Intent(context, UpdateDownloadService::class.java).apply {
                putExtra(EXTRA_VERSION_NAME, info.versionName)
                putExtra(EXTRA_VERSION_CODE, info.versionCode)
                putExtra(EXTRA_NOTES, info.notes)
                putStringArrayListExtra(EXTRA_DOWNLOAD_URLS, ArrayList(info.downloadUrls))
                putExtra(EXTRA_SIZE, info.size)
                putExtra(EXTRA_SHA256, info.sha256)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelResultNotification(context: Context) {
            NotificationManagerCompat.from(context).cancel(RESULT_NOTIFICATION_ID)
        }

        private fun parseInfo(intent: Intent?): UpdateInfo? {
            val versionName = intent?.getStringExtra(EXTRA_VERSION_NAME) ?: return null
            return UpdateInfo(
                versionName = versionName,
                versionCode = intent.getLongExtra(EXTRA_VERSION_CODE, 0L),
                notes = intent.getStringExtra(EXTRA_NOTES).orEmpty(),
                downloadUrls = intent.getStringArrayListExtra(EXTRA_DOWNLOAD_URLS).orEmpty(),
                size = intent.getLongExtra(EXTRA_SIZE, 0L),
                sha256 = intent.getStringExtra(EXTRA_SHA256)
            )
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    private var lastNoticeAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val info = parseInfo(intent)
        if (info == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (downloadJob?.isActive == true) {
            return START_NOT_STICKY
        }
        UpdateDownloadTracker.publish(UpdateDownloadState.Downloading(info, 0f))
        startAsForeground(buildProgressNotification(info, 0f))

        val wakeLock = (getSystemService(PowerManager::class.java))?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "MoonVideo:UpdateDownload"
        )?.apply {
            setReferenceCounted(false)
            acquire(30 * 60 * 1000L)
        }

        downloadJob = serviceScope.launch {
            try {
                val file = UpdateManager.downloadApk(applicationContext, info) { progress ->
                    val clamped = progress.coerceIn(0f, 1f)
                    UpdateDownloadTracker.publish(UpdateDownloadState.Downloading(info, clamped))
                    publishProgressNotification(info, clamped)
                }
                PendingUpdateStore.save(applicationContext, info, file)
                UpdateDownloadTracker.publish(UpdateDownloadState.Completed(info, file))
                notifyResult(
                    title = "MoonVideo v${info.versionName} 下载完成",
                    text = "点击打开应用并继续安装"
                )
            } catch (e: CancellationException) {
                UpdateDownloadTracker.publish(
                    UpdateDownloadState.Failed(info, "下载已取消，请重试")
                )
                throw e
            } catch (e: Exception) {
                val message = e.message ?: "下载失败，请稍后重试"
                UpdateDownloadTracker.publish(UpdateDownloadState.Failed(info, message))
                notifyResult(
                    title = "MoonVideo v${info.versionName} 下载失败",
                    text = "点击返回应用重试"
                )
            } finally {
                if (wakeLock?.isHeld == true) wakeLock.release()
                ServiceCompat.stopForeground(this@UpdateDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startAsForeground(notification: android.app.Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, PROGRESS_NOTIFICATION_ID, notification, type)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "应用更新下载",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "显示更新安装包的下载进度与结果"
        }
        manager.createNotificationChannel(channel)
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = NOTIFICATION_ACTION
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildProgressNotification(info: UpdateInfo, progress: Float): android.app.Notification {
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_moon_logo)
            .setContentTitle("正在下载 MoonVideo v${info.versionName}")
            .setContentText("$percent% · 后台下载中")
            .setContentIntent(contentIntent())
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setProgress(100, percent, false)
            .build()
    }

    private fun publishProgressNotification(info: UpdateInfo, progress: Float) {
        val now = System.currentTimeMillis()
        if (progress < 1f && now - lastNoticeAt < 400L) return
        lastNoticeAt = now
        notifyIfAllowed(PROGRESS_NOTIFICATION_ID, buildProgressNotification(info, progress))
    }

    private fun notifyResult(title: String, text: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_moon_logo)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        notifyIfAllowed(RESULT_NOTIFICATION_ID, notification)
    }

    private fun notifyIfAllowed(id: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(this).notify(id, notification)
    }
}
