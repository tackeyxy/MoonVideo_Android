<p align="center">
  <img src="docs/icon-512.png" width="112" alt="MoonVideo" />
</p>

# MoonVideo（月光影视）Android

| 首页 | 搜索 | 详情 | 播放 / 倍速 |
| --- | --- | --- | --- |
| ![首页](docs/screenshot-home.png) | ![搜索](docs/screenshot-search.png) | ![详情](docs/screenshot-detail.png) | ![播放](docs/screenshot-player.png) |

基于 `API.txt` 中提供的影视搜索接口制作的 Android 客户端。界面使用 Jetpack Compose，
播放使用 Media3 / ExoPlayer，支持多线路聚合、选集、倍速播放、智能缓冲和自动更新。

> 本项目仅用于学习与交流。所有影片信息、海报与播放地址均来自第三方聚合接口，
> 请支持正版影视内容。

## 功能

- **搜索**
  - 调用 `API.txt` 中的 `GET /api/search?q=...`，携带 Cookie 访问口令与 `X-Requested-With: com.moontv.app`。
  - 搜索框内自带清除按钮（仅在有内容时显示）。
  - 搜索词和搜索历史只保存在**内存**中：应用进程退出后搜索框、结果与历史自动清空，不写入本地存储。
  - 自动聚合同名、同年份、同类型的多个播放线路，并过滤弱相关结果；可一键显示全部。
  - 电影 / 剧集筛选、海报网格、下拉结果较多时支持右侧快速滚动条。
- **详情与选集**
  - 线路切换、简介展开、年份 / 类型 / 集数信息。
  - 集数较多时支持右侧拖动快速滑动。
  - 支持正序 / 倒序切换，详情页与播放器内都能操作。
  - “继续观看”基于本地观看进度，可一键恢复上次集数与进度。
- **应用内播放**
  - Media3 ExoPlayer + HLS，支持 m3u8 与普通视频。
  - 0.5x ~ 3.0x 倍速，双击左 / 右侧后退 / 前进 10 秒，底部进度条可拖动。
  - 播放失败自动重试，仍失败时可直接切换线路或重试当前集。
- **倍速缓冲优化**
  - 320MB LRU 分片缓存（`SimpleCache`），回看、换集、倍速时命中缓存。
  - 播放数据源改用 OkHttp：连接池 + HTTP/2 + 跨协议重定向，HLS 分片不再反复握手，
    慢速线路在 2x / 3x 倍速下也能持续取流。
  - 大缓冲区间：首帧 15s 即可开播，后台最多预缓冲 4 分钟，回缓冲 6s，保留 45s 回看缓存。
  - 智能画质上限：1.25x 以上限制 540P / 2.5Mbps，2x 以上限制 480P / 1.5Mbps。
  - 缓冲超过 6 秒时临时降级到 480P，播放稳定 15 秒后恢复。
  - 自定义 `LoadErrorHandlingPolicy`，对网络类错误使用 1.5s 间隔重试，4xx 直接提示换源。
  - 显示当前线路、画质策略与缓冲状态，可在播放设置中关闭智能缓冲。
- **应用内更新**
  - 每次进入应用页面、应用回到前台时自动检测 GitHub Release（60 秒节流，避免触发 API 限流）。
  - 也支持在“设置”中手动检查。
  - 检测到新版本后可下载 APK，并通过 `FileProvider` 调起系统安装器。
  - 未授予“安装未知应用”权限时自动打开系统授权页，授权后返回继续安装。
  - 更新检查优先使用 GitHub Release API，失败时回退到仓库中的 `update.json`；
    下载同时支持 `gh-proxy.com` / `ghfast.top` 镜像回退。
- **界面**
  - 深色影院风格、渐变月光配色、玻璃卡片、海报网格与光泽动效。
  - 悬浮底部导航，详情页沉浸式头图。
  - 应用图标与启动图均由项目内矢量 / PNG 生成，无外部素材依赖。

## 环境

- Android Studio / 命令行构建均可
- JDK 21
- Android SDK Platform 36、Build-Tools 36.0.0
- Gradle 8.11.1、AGP 8.10.1、Kotlin 2.1.21
- `minSdk 24` / `targetSdk 36`

### 国内镜像

- Gradle 发行版：`gradle/wrapper/gradle-wrapper.properties` 使用腾讯云镜像
  `https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-bin.zip`
- Maven 依赖：`settings.gradle.kts` 优先使用阿里云镜像
  `maven.aliyun.com/repository/google` 与 `maven.aliyun.com/repository/public`

## 构建

```powershell
# 配置 SDK 路径（不要提交 local.properties）
"sdk.dir=C\:\\Android\\Sdk" | Set-Content local.properties

# Debug
.\gradlew.bat :app:assembleDebug

# Release（需要签名配置，见下）
.\gradlew.bat :app:assembleRelease
```

输出：

- Debug：`app/build/outputs/apk/debug/app-debug.apk`
- Release：`app/build/outputs/apk/release/app-release.apk`

### 签名

签名文件与密码不会提交到公开仓库，避免被用于伪造更新包：

1. 生成 keystore：

```powershell
keytool -genkeypair -v -keystore keystore\moonvideo-release.jks `
  -alias moonvideo -keyalg RSA -keysize 2048 -validity 10000
```

2. 在项目根目录创建 `keystore.properties`：

```properties
storeFile=keystore/moonvideo-release.jks
storePassword=你的密码
keyAlias=moonvideo
keyPassword=你的密码
```

3. 也可以使用环境变量 `MOONVIDEO_STORE_PASSWORD`、`MOONVIDEO_KEY_ALIAS`、
   `MOONVIDEO_KEY_PASSWORD`。

> 后续版本必须使用**同一把签名密钥**，否则设备上的旧版本无法覆盖安装新版本。

## 接口

- Base URL：`http://129.154.52.248:3000`
- 搜索：`GET /api/search?q=关键词`
- 必需请求头：
  - `X-Requested-With: com.moontv.app`
  - `Cookie: auth={"role":"user","password":"654321"}`
  - Android Chrome User-Agent、`Referer: http://129.154.52.248:3000/search`

接口返回 `results[]`，包含 `title`、`poster`、`episodes[]`、`source`、`source_name`、
`year`、`type_name`、`desc` 等字段。应用会按“标准化片名 + 年份 + 电影/剧集”聚合线路，
并按完整度优先选择可用线路。

## 发布与自动更新

### GitHub Release 约定

- tag：`v1.0.0`、`v1.0.1`……
- Release assets：
  - `MoonVideo-vX.Y.Z.apk`（带版本号）
  - `MoonVideo-latest.apk`（固定名称，方便 `releases/latest/download/...` 和镜像回退）
- 每次发版同步更新根目录 `update.json`：

```json
{
  "versionName": "1.0.1",
  "versionCode": 2,
  "notes": "更新说明",
  "downloadUrl": "https://github.com/tackeyxy/MoonVideo_Android/releases/download/v1.0.1/MoonVideo-v1.0.1.apk",
  "size": 12345678
}
```

应用检查顺序：

1. `https://api.github.com/repos/tackeyxy/MoonVideo_Android/releases/latest`
2. `https://raw.githubusercontent.com/tackeyxy/MoonVideo_Android/main/update.json`
3. `gh-proxy.com` / `ghfast.top` 镜像

下载 APK 时也会在 GitHub 原地址失败后尝试镜像，因此网络受限环境也能更新。

### 发版步骤

```powershell
# 1. 修改 app/build.gradle.kts 中 versionCode / versionName
# 2. 构建签名 Release
.\gradlew.bat :app:assembleRelease
# 3. 将 APK 复制到 release/，按约定命名
# 4. 更新 update.json
git add .
git commit -m "release: v1.0.1"
git push origin main
# 5. 在 GitHub Releases 上传两个 APK，tag 使用 v1.0.1
```

## 目录结构

```
app/src/main/java/com/moontv/app/
├── MoonVideoApp.kt          # Coil / 本地记录初始化
├── MainActivity.kt          # 主界面、更新弹窗宿主
├── PlayerActivity.kt        # 独立全屏播放 Activity
├── data/
│   ├── ApiModels.kt         # 接口模型与线路聚合 / 排序
│   ├── SearchRepository.kt  # 搜索请求、内存缓存、内存搜索历史
│   ├── WatchHistory.kt      # 本地观看进度（SharedPreferences）
│   ├── MediaCache.kt        # SimpleCache 播放缓存
│   ├── UpdateManager.kt     # GitHub Release / update.json 检查与 APK 下载安装
│   └── Playback.kt          # 播放参数传递
└── ui/
    ├── screens/             # 首页、搜索、详情、设置、播放器
    ├── components/          # 主题组件、海报、快速滚动条、更新弹窗
    └── theme/               # 配色与排版
```

## 免责声明

本项目不存储、不托管任何影视资源，仅通过用户提供的第三方接口展示搜索结果与播放地址。
接口可用性、内容版权与播放质量由第三方负责。请在遵守当地法律法规的前提下学习使用。

