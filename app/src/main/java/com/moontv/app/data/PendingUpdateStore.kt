package com.moontv.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

data class PendingUpdate(
    val info: UpdateInfo,
    val file: File
)

/**
 * 记录“已经下载并校验、尚待安装”的更新包。
 * 下载服务单独运行在进程内，若应用进程在点击通知前被系统回收，仍可从这里恢复安装入口。
 */
object PendingUpdateStore {
    private const val PREFS_NAME = "moon_update_pending"
    private const val KEY_INFO = "info"
    private const val KEY_PATH = "file_path"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun save(context: Context, info: UpdateInfo, file: File) {
        val appContext = context.applicationContext
        prefs(appContext).edit()
            .putString(KEY_INFO, json.encodeToString(info))
            .putString(KEY_PATH, file.canonicalPath)
            .apply()
    }

    fun load(context: Context): PendingUpdate? {
        val appContext = context.applicationContext
        val preferences = prefs(appContext)
        val rawInfo = preferences.getString(KEY_INFO, null) ?: return null
        val path = preferences.getString(KEY_PATH, null) ?: return null
        val info = runCatching {
            json.decodeFromString<UpdateInfo>(rawInfo)
        }.getOrNull()
        val updatesDir = File(appContext.filesDir, "updates").canonicalFile
        val file = runCatching { File(path).canonicalFile }.getOrNull()
        val isValid = info != null &&
            file != null &&
            file.path.startsWith(updatesDir.path + File.separator) &&
            file.isFile &&
            file.length() >= 1024 * 1024
        if (!isValid) {
            clear(appContext)
            return null
        }
        return PendingUpdate(info!!, file!!)
    }

    fun clear(context: Context) {
        prefs(context.applicationContext).edit()
            .remove(KEY_INFO)
            .remove(KEY_PATH)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
