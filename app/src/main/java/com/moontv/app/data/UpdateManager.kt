package com.moontv.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.moontv.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

data class UpdateInfo(
    val versionName: String,
    val versionCode: Long = 0,
    val notes: String,
    val downloadUrls: List<String>,
    val size: Long = 0
)

enum class InstallResult {
    STARTED,
    NEED_PERMISSION,
    FAILED
}

class UpdateException(message: String, cause: Throwable? = null) : Exception(message, cause)

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

@Serializable
private data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0
)

object UpdateManager {
    private const val GITHUB_API = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}"
    private const val RAW_BASE = "https://raw.githubusercontent.com/${BuildConfig.GITHUB_REPO}/main"
    private const val STABLE_APK =
        "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest/download/MoonVideo-latest.apk"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private fun withProxies(url: String): List<String> = listOf(
        url,
        "https://gh-proxy.com/$url",
        "https://ghfast.top/$url"
    )

    private fun rawCandidates(path: String): List<String> = withProxies("$RAW_BASE/$path")

    fun currentVersionName(): String = BuildConfig.VERSION_NAME.substringBefore("-")
    fun currentVersionCode(): Long = BuildConfig.VERSION_CODE.toLong()

    suspend fun checkForUpdate(): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        // 优先使用 GitHub Release API；失败后回退到仓库中的 update.json
        val release = runCatching { fetchLatestRelease() }.getOrNull()
        if (release != null) {
            val remoteVersion = normalizeVersion(release.tagName.ifBlank { release.name })
            if (remoteVersion.isNotBlank()) {
                if (compareVersions(remoteVersion, currentVersionName()) <= 0) {
                    return@withContext Result.success(null)
                }
                val apkAssets = release.assets
                    .filter { it.name.endsWith(".apk", ignoreCase = true) }
                    .sortedWith(
                        compareByDescending<GitHubAsset> { it.name.contains("latest", ignoreCase = true) }
                            .thenByDescending { it.size }
                    )
                val urls = buildList {
                    apkAssets.forEach { addAll(withProxies(it.browserDownloadUrl)) }
                    addAll(withProxies(STABLE_APK))
                }.distinct()
                return@withContext Result.success(
                    UpdateInfo(
                        versionName = remoteVersion,
                        notes = release.body.ifBlank { "修复已知问题，提升播放与缓冲体验。" },
                        downloadUrls = urls,
                        size = apkAssets.firstOrNull()?.size ?: 0L
                    )
                )
            }
        }

        try {
            val manifest = fetchManifest()
            val hasNewVersion = manifest.versionCode > currentVersionCode() ||
                compareVersions(manifest.versionName, currentVersionName()) > 0
            if (!hasNewVersion) {
                Result.success(null)
            } else {
                val urls = buildList {
                    if (manifest.downloadUrl.isNotBlank()) addAll(withProxies(manifest.downloadUrl))
                    addAll(withProxies(STABLE_APK))
                }.distinct()
                Result.success(
                    UpdateInfo(
                        versionName = normalizeVersion(manifest.versionName),
                        versionCode = manifest.versionCode.toLong(),
                        notes = manifest.notes.ifBlank { "修复已知问题，提升播放与缓冲体验。" },
                        downloadUrls = urls,
                        size = manifest.size
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(
                UpdateException(
                    if (release == null) "无法连接更新服务器，请检查网络后重试"
                    else "检查更新失败，请稍后重试",
                    e
                )
            )
        }
    }

    private fun fetchLatestRelease(): GitHubRelease {
        val request = Request.Builder()
            .url("$GITHUB_API/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "MoonVideo-Android/${currentVersionName()}")
            .build()
        Network.update.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw UpdateException("GitHub Release 请求失败：HTTP ${response.code}")
            val body = response.body?.string() ?: throw UpdateException("GitHub Release 返回为空")
            return json.decodeFromString(GitHubRelease.serializer(), body)
        }
    }

    private fun fetchManifest(): UpdateManifest {
        var lastError: Exception? = null
        for (url in rawCandidates("update.json")) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "MoonVideo-Android/${currentVersionName()}")
                    .build()
                Network.update.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw UpdateException("update.json HTTP ${response.code}")
                    val body = response.body?.string() ?: throw UpdateException("update.json 为空")
                    return json.decodeFromString(UpdateManifest.serializer(), body)
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw UpdateException("update.json 获取失败", lastError)
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updateDir = File(context.filesDir, "updates").apply { mkdirs() }
        updateDir.listFiles()?.forEach { file ->
            if (file.extension == "apk" || file.extension == "part") file.delete()
        }
        val target = File(updateDir, "MoonVideo-${info.versionName}.apk")
        var lastError: Exception? = null

        for (url in info.downloadUrls.distinct()) {
            val temp = File(updateDir, "download.part")
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", Network.USER_AGENT)
                    .header("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
                    .build()
                Network.download.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw UpdateException("下载失败 HTTP ${response.code}")
                    val body = response.body ?: throw UpdateException("下载内容为空")
                    val total = if (body.contentLength() > 0) body.contentLength() else info.size
                    var downloaded = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(temp).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (total > 0) {
                                    onProgress((downloaded.toFloat() / total).coerceIn(0f, 1f))
                                }
                            }
                            output.flush()
                        }
                    }
                }
                if (temp.length() < 1024 * 1024) {
                    throw UpdateException("安装包不完整")
                }
                validateApk(context, temp)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                onProgress(1f)
                return@withContext target
            } catch (e: Exception) {
                lastError = e
                temp.delete()
            }
        }
        throw UpdateException(
            "安装包下载失败，请检查网络或稍后重试" +
                (lastError?.message?.let { "（$it）" } ?: ""),
            lastError
        )
    }

    private fun validateApk(context: Context, file: File) {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        } ?: throw UpdateException("无法解析安装包")
        if (info.packageName != context.packageName) {
            throw UpdateException("安装包包名不匹配")
        }
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        if (code <= currentVersionCode() &&
            compareVersions(info.versionName ?: "", currentVersionName()) <= 0
        ) {
            throw UpdateException("安装包版本异常")
        }
    }

    fun installApk(context: Context, file: File): InstallResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(intent)
                InstallResult.NEED_PERMISSION
            } catch (e: Exception) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_SECURITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                InstallResult.FAILED
            }
        }

        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallResult.STARTED
        } catch (e: Exception) {
            InstallResult.FAILED
        }
    }

    fun normalizeVersion(value: String): String {
        val cleaned = value.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.filterIndexed { index, c -> c.isDigit() || (c == '.' && index > 0) }
            .trim('.')
    }

    fun compareVersions(left: String, right: String): Int {
        val a = normalizeVersion(left).split('.').mapNotNull { it.toIntOrNull() }
        val b = normalizeVersion(right).split('.').mapNotNull { it.toIntOrNull() }
        val max = maxOf(a.size, b.size)
        for (i in 0 until max) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }
}

