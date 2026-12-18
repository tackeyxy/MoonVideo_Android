package com.moontv.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.moontv.app.BuildConfig
import com.moontv.app.util.sha256Hex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

@Serializable
data class UpdateInfo(
    val versionName: String,
    val versionCode: Long = 0,
    val notes: String,
    val downloadUrls: List<String>,
    val size: Long = 0,
    val sha256: String? = null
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
    val size: Long = 0,
    /** GitHub Release API 现在会返回 "sha256:..." 摘要；旧数据可能为空。 */
    val digest: String = ""
)

object UpdateManager {
    private const val GITHUB_API = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}"
    private const val RAW_BASE = "https://raw.githubusercontent.com/${BuildConfig.GITHUB_REPO}/main"
    private const val RELEASE_DOWNLOAD_BASE =
        "https://github.com/${BuildConfig.GITHUB_REPO}/releases/download"
    private const val STABLE_APK =
        "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest/download/MoonVideo-latest.apk"
    private const val PREFIX_PROXY = "https://v4.gh-proxy.org/"

    /** 自动检查时，GitHub API 作为 update.json 的兜底最多每 5 分钟请求一次，避免匿名 60 次/小时限流。 */
    private const val API_FALLBACK_INTERVAL_MS = 5 * 60 * 1000L
    /** 自动检查对 update.json 同样做 5 分钟节流，避免每次切页面或退出播放页都访问多个镜像。 */
    private const val MANIFEST_AUTO_INTERVAL_MS = 5 * 60 * 1000L
    private const val DEFAULT_NOTES = "修复已知问题，提升播放与缓冲体验。"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Volatile
    private var lastApiCheckAt = 0L
    @Volatile
    private var lastManifestCheckAt = 0L
    @Volatile
    private var lastManifestFetchSucceeded = false
    private var cachedManifest: UpdateInfo? = null
    private var releaseEtag: String? = null
    private var cachedRelease: GitHubRelease? = null

    /** 默认优先走前缀代理下载，代理不可达时再回退直连与其他镜像。 */
    private fun withProxies(url: String): List<String> = listOf(
        "$PREFIX_PROXY$url",
        url,
        "https://gh-proxy.com/$url",
        "https://ghfast.top/$url"
    ).distinct()

    /**
     * 清单优先走前缀代理，再尝试其他镜像，最后回退 raw 直连。
     */
    private fun rawCandidates(path: String): List<String> = listOf(
        "$PREFIX_PROXY$RAW_BASE/$path",
        "https://gh-proxy.com/$RAW_BASE/$path",
        "https://ghfast.top/$RAW_BASE/$path",
        "$RAW_BASE/$path"
    ).distinct()

    /** 优先使用发布者填写的下载地址，再尝试约定命名的固定版本资产，最后回退到 latest。 */
    private fun releaseDownloadUrls(versionName: String, explicit: List<String>): List<String> =
        buildList {
            addAll(explicit)
            if (versionName.isNotBlank()) {
                addAll(withProxies("$RELEASE_DOWNLOAD_BASE/v$versionName/MoonVideo-v$versionName.apk"))
            }
            addAll(withProxies(STABLE_APK))
        }.distinct()

    private fun normalizeSha256(value: String): String {
        val trimmed = value.trim()
        val hex = if (trimmed.startsWith("sha256:", ignoreCase = true)) {
            trimmed.substringAfter(':')
        } else {
            trimmed
        }
        return hex.trim().lowercase()
    }

    private fun isNewer(info: UpdateInfo, currentName: String, currentCode: Long): Boolean =
        compareVersions(info.versionName, currentName) > 0 || info.versionCode > currentCode

    /**
     * 选择要提示的更新：update.json 优先；没有可用清单更新时才采用 GitHub Release API 的结果。
     * 这样既能保证“每次进页面”都通过清单快速检测，又不会因 API 返回旧 Release 而遮蔽新清单。
     */
    internal fun selectUpdate(
        currentVersionName: String,
        currentVersionCode: Long,
        manifest: UpdateInfo?,
        api: UpdateInfo?
    ): UpdateInfo? {
        if (manifest != null && isNewer(manifest, currentVersionName, currentVersionCode)) {
            return manifest
        }
        if (api != null && isNewer(api, currentVersionName, currentVersionCode)) {
            return api
        }
        return null
    }

    private fun releaseToInfo(release: GitHubRelease): UpdateInfo? {
        val remoteVersion = normalizeVersion(release.tagName.ifBlank { release.name })
        if (remoteVersion.isBlank()) return null
        val versionedName = "MoonVideo-v$remoteVersion.apk"
        val apkAssets = release.assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        val preferred = apkAssets.firstOrNull { it.name.equals(versionedName, ignoreCase = true) }
            ?: apkAssets.firstOrNull { it.name.contains("latest", ignoreCase = true) }
            ?: apkAssets.maxByOrNull { it.size }
        val explicitUrls = buildList {
            if (!preferred?.browserDownloadUrl.isNullOrBlank()) {
                addAll(withProxies(preferred!!.browserDownloadUrl))
            }
        }
        return UpdateInfo(
            versionName = remoteVersion,
            notes = release.body.ifBlank { DEFAULT_NOTES },
            downloadUrls = releaseDownloadUrls(remoteVersion, explicitUrls),
            size = preferred?.size ?: 0L,
            sha256 = preferred?.digest
                ?.takeIf { it.isNotBlank() }
                ?.let(::normalizeSha256)
                ?.takeIf { it.isNotEmpty() }
        )
    }

    private fun manifestToInfo(manifest: UpdateManifest): UpdateInfo? {
        val version = normalizeVersion(manifest.versionName)
        if (version.isBlank()) return null
        val explicitUrls = if (manifest.downloadUrl.isNotBlank()) {
            withProxies(manifest.downloadUrl)
        } else {
            emptyList()
        }
        return UpdateInfo(
            versionName = version,
            versionCode = manifest.versionCode.toLong(),
            notes = manifest.notes.ifBlank { DEFAULT_NOTES },
            downloadUrls = releaseDownloadUrls(version, explicitUrls),
            size = manifest.size,
            sha256 = manifest.sha256
                .takeIf { it.isNotBlank() }
                ?.let(::normalizeSha256)
                ?.takeIf { it.isNotEmpty() }
        )
    }

    fun currentVersionName(): String = BuildConfig.VERSION_NAME.substringBefore("-")
    fun currentVersionCode(): Long = BuildConfig.VERSION_CODE.toLong()
    fun isNewerThanCurrent(info: UpdateInfo): Boolean =
        isNewer(info, currentVersionName(), currentVersionCode())

    /**
     * 更新检查顺序：
     * 1. 自动检查每 5 分钟读取一次 update.json（手动检查可强制刷新），有更新立即返回；
     * 2. 清单没有新版本时查询 GitHub Release API 兜底，自动检查同样节流 5 分钟。
     */
    suspend fun checkForUpdate(force: Boolean = false): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        val currentName = currentVersionName()
        val currentCode = currentVersionCode()
        val now = System.currentTimeMillis()
        val manifestDue = force || now - lastManifestCheckAt >= MANIFEST_AUTO_INTERVAL_MS
        var manifestFailure: Throwable? = null
        if (manifestDue) {
            val manifestResult = runCatching { fetchManifest() }
            lastManifestCheckAt = System.currentTimeMillis()
            manifestResult.onSuccess {
                cachedManifest = manifestToInfo(it)
                lastManifestFetchSucceeded = true
            }
            manifestResult.onFailure {
                lastManifestFetchSucceeded = false
                manifestFailure = it
            }
        }
        val manifestInfo = cachedManifest

        val manifestUpdate = manifestInfo?.takeIf { isNewer(it, currentName, currentCode) }
        if (manifestUpdate != null) {
            return@withContext Result.success(manifestUpdate)
        }

        val apiDue = force || System.currentTimeMillis() - lastApiCheckAt >= API_FALLBACK_INTERVAL_MS
        if (!apiDue) {
            if (manifestDue && !lastManifestFetchSucceeded && manifestFailure != null) {
                return@withContext Result.failure(
                    UpdateException("无法连接更新服务器，请检查网络后重试", manifestFailure)
                )
            }
            return@withContext Result.success(null)
        }

        val apiResult = runCatching { fetchLatestRelease() }
        lastApiCheckAt = System.currentTimeMillis()
        if (apiResult.isFailure && !lastManifestFetchSucceeded) {
            return@withContext Result.failure(
                UpdateException(
                    "无法连接更新服务器，请检查网络后重试",
                    apiResult.exceptionOrNull() ?: manifestFailure
                )
            )
        }
        val apiInfo = apiResult.getOrNull()?.let(::releaseToInfo)
        Result.success(selectUpdate(currentName, currentCode, manifestInfo, apiInfo))
    }

    private fun fetchLatestRelease(): GitHubRelease {
        val builder = Request.Builder()
            .url("$GITHUB_API/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "MoonVideo-Android/${currentVersionName()}")
        val etag = releaseEtag
        if (!etag.isNullOrBlank()) {
            builder.header("If-None-Match", etag)
        }
        Network.update.newCall(builder.build()).execute().use { response ->
            if (response.code == 304) {
                return cachedRelease
                    ?: throw UpdateException("GitHub Release 返回 304，但本地没有缓存")
            }
            if (!response.isSuccessful) {
                throw UpdateException("GitHub Release 请求失败：HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw UpdateException("GitHub Release 返回为空")
            val release = try {
                json.decodeFromString(GitHubRelease.serializer(), body)
            } catch (e: Exception) {
                throw UpdateException("GitHub Release 数据解析失败", e)
            }
            releaseEtag = response.header("ETag")
            cachedRelease = release
            return release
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
                Network.manifest.newCall(request).execute().use { response ->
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
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                Network.download.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw UpdateException("下载失败 HTTP ${response.code}")
                    val body = response.body ?: throw UpdateException("下载内容为空")
                    val total = if (body.contentLength() > 0) body.contentLength() else info.size
                    body.byteStream().use { input ->
                        FileOutputStream(temp).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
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
                if (info.size > 0 && downloaded != info.size) {
                    throw UpdateException("安装包大小不符，请重试")
                }
                val actualSha256 = digest.digest().joinToString("") { byte ->
                    (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
                }
                val expectedSha256 = info.sha256?.takeIf { it.isNotBlank() }
                if (expectedSha256 != null && !actualSha256.equals(expectedSha256, ignoreCase = true)) {
                    throw UpdateException("安装包摘要校验失败，请重试")
                }
                validateApk(context, temp, info)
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

    private fun validateApk(context: Context, file: File, expected: UpdateInfo) {
        val signingFlags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val info = packageArchiveInfo(context, file, signingFlags)
            ?: throw UpdateException("无法解析安装包")
        if (info.packageName != context.packageName) {
            throw UpdateException("安装包包名不匹配")
        }
        verifyArchiveSigner(context, info, signingFlags)
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        val name = normalizeVersion(info.versionName ?: "")
        if (expected.versionCode > 0 && code != expected.versionCode) {
            throw UpdateException("安装包版本号不一致")
        }
        if (expected.versionName.isNotBlank() && compareVersions(name, expected.versionName) != 0) {
            throw UpdateException("安装包版本不一致")
        }
        if (code <= currentVersionCode() && compareVersions(name, currentVersionName()) <= 0) {
            throw UpdateException("安装包版本异常")
        }
        if (!isNewer(expected, currentVersionName(), currentVersionCode())) {
            throw UpdateException("安装包版本异常")
        }
    }

    private fun packageArchiveInfo(
        context: Context,
        file: File,
        flags: Int
    ): PackageInfo? {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(file.absolutePath, flags)
        }
    }

    private fun installedPackageInfo(
        context: Context,
        flags: Int
    ): PackageInfo? {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, flags)
        }
    }

    private fun verifyArchiveSigner(
        context: Context,
        archiveInfo: PackageInfo,
        flags: Int
    ) {
        val installedInfo = installedPackageInfo(context, flags)
            ?: throw UpdateException("无法读取当前应用签名")
        val installedDigests = activeSignerDigests(installedInfo)
        val archiveDigests = activeSignerDigests(archiveInfo)
        if (installedDigests.isEmpty() || archiveDigests.isEmpty()) {
            throw UpdateException("无法校验证书签名")
        }
        if (archiveDigests == installedDigests) return

        // 兼容 Android 密钥轮换：新安装包的签名历史应包含当前已安装应用的证书。
        val archiveHistory = signingHistoryDigests(archiveInfo)
        if (archiveHistory.isNotEmpty() && installedDigests.any { it in archiveHistory }) return
        throw UpdateException("安装包签名与当前应用不一致")
    }

    private fun activeSignerDigests(info: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT >= 28) {
            return info.signingInfo?.apkContentsSigners.orEmpty()
                .map { sha256Hex(it.toByteArray()) }
                .toSet()
        }
        @Suppress("DEPRECATION")
        return info.signatures.orEmpty()
            .map { sha256Hex(it.toByteArray()) }
            .toSet()
    }

    private fun signingHistoryDigests(info: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT < 28) return emptySet()
        val signingInfo = info.signingInfo ?: return emptySet()
        if (!signingInfo.hasPastSigningCertificates()) return emptySet()
        return signingInfo.signingCertificateHistory.orEmpty()
            .map { sha256Hex(it.toByteArray()) }
            .toSet()
    }

    fun canInstall(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun installApk(context: Context, file: File): InstallResult {
        if (!canInstall(context)) {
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
