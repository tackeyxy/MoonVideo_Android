<p align="center">
  <img src="docs/icon-512.png" width="112" alt="MoonVideo" />
</p>

# MoonVideo（月光影视）Android

| 首页 | 搜索 | 详情 | 播放 / 倍速 |
| --- | --- | --- | --- |
| ![首页](docs/screenshot-home.png) | ![搜索](docs/screenshot-search.png) | ![详情](docs/screenshot-detail.png) | ![播放](docs/screenshot-player.png) |

基于 [API.txt](API.txt) 中提供的影视搜索接口制作的 Android 客户端。界面使用 Jetpack Compose，
播放使用 Media3 / ExoPlayer，支持多线路聚合、选集、倍速播放、智能缓冲和自动更新。

> 本项目仅用于学习与交流。所有影片信息、海报与播放地址均来自第三方聚合接口，
> 请支持正版影视内容。

## 当前版本

- **v1.0.2**（versionCode 3）— 2026-12-15
- 发布页：[GitHub Releases](https://github.com/tackeyxy/MoonVideo_Android/releases)
- 更新说明：[docs/release-notes/v1.0.2.md](docs/release-notes/v1.0.2.md)

## 功能

- **搜索**
  - 调用 `API.txt` 中的 `GET /api/search?q=...`，携带 `Cookie` 访问口令、`X-Requested-With: com.moontv.app`、`Referer` 与 Android Chrome User-Agent。
  - 搜索框内自带清除按钮（仅在有内容时显示），一键清空输入与结果并重新聚焦。
  - 搜索词、搜索结果和搜索历史只保存在**内存**中：应用进程退出后搜索框、结果与历史自动清空，不写入本地存储。
  - 自动聚合同名、同年份、同类型的多个播放线路，并过滤弱相关结果；标题未命中时会继续匹配简介、类型与年份，搜索演员也能找到作品。
  - 没有任何命中时进入空态，可一键“显示全部”或清空；重新搜索会自动回到结果顶部。
  - 电影 / 剧集筛选、海报网格、下拉结果较多时支持右侧快速滚动条。
- **详情与选集**
  - 线路切换、简介展开、年份 / 类型 / 集数信息。
  - 集数较多时支持右侧拖动或点击快速滑动（按视口几何过滤可见项，40 集左右也能正常显示）。
  - 详情页与播放器内选集都支持正序 / 倒序切换，倒序只反转展示顺序，点击与选中仍使用真实集索引。
  - “继续观看”基于本地观看进度，可一键恢复上次集数与进度；未看过时不显示“上次”标记，切换线路后不会误用旧线路的进度。
  - 已播完的记录从 0 开始重播；播放器内播完可直接点播放键重播。
- **应用内播放**
  - Media3 ExoPlayer + HLS，支持 m3u8 与普通视频。
  - 0.5x ~ 3.0x 倍速，双击左 / 右侧后退 / 前进 10 秒，底部进度条可拖动，横竖屏切换。
  - 自动连播（可在设置中关闭）；自动下一集带竞态保护，不会覆盖手动选集或切线路。
  - 播放失败自动重试，仍失败时可直接重试当前集、切换线路或返回。
- **倍速缓冲优化**
  - 320MB LRU 分片缓存（`SimpleCache` + 默认 `CacheDataSink`），回看、重播同一集和反复 seek 时可直接命中；缓存初始化异常时自动降级为无缓存直连，不让播放页崩溃。
  - 播放数据源改用 OkHttp：连接池 + 重定向 + 自动重试，HLS 分片不再反复握手，慢速线路在 2x / 3x 倍速下也能持续取流。
  - 缓冲参数：首帧 / seek 后 2 秒即可开播；持续缓冲低水位 15 秒（Media3 在倍速下自动按倍率放大：2x → 30 秒、3x → 45 秒媒体时长）；后台最多预缓冲 240 秒媒体时长；回缓冲需 6 秒播放时长；保留 45 秒内存回看缓冲。
  - 智能画质上限：1.25x 及以上限制 540P / 2.5Mbps，2x 及以上（或缓冲超过 6 秒）限制 480P / 1.5Mbps；播放稳定 15 秒后恢复当前倍速对应的上限。
  - 画质上限针对多码率自适应 HLS 生效；单码率 m3u8 / 普通 mp4 无法降码率，界面显示的是“画质上限”策略值。
  - 自定义 `LoadErrorHandlingPolicy`：网络类错误按 1.5 秒间隔重试，单次加载最多重试 5 次；4xx（408 / 429 除外）立即失败；解析失败、404、解码失败等不再做应用层重试，尽快提示换源。
  - 错误提示区分 5xx（片源服务器暂时不可用）与 4xx（线路失效 / 地区限制）；自动重试期间保持“正在重试”状态，不被进度刷新覆盖。
- **应用内更新**
  - 每次进入应用页面、应用回到前台时自动检测；`update.json` 作为主清单每次都会读取，GitHub Release API 作为兜底并带 ETag 与 5 分钟节流，避免匿名 API 60 次/小时限流。手动检查始终实时查询。
  - 检测到新版本后可下载 APK；下载完成后自动调起系统安装器。
  - 未授予“安装未知应用”权限时自动打开系统授权页，授权返回应用后自动继续安装。
  - 下载与校验：支持 GitHub 直连与 `gh-proxy.com` / `ghfast.top` 镜像回退；校验包名、版本号 / 版本名、文件大小与 SHA-256，安装时由系统校验签名。
  - 下载失败时“重试”直接重新下载；检查失败时“重试”重新检查；支持 6 小时“稍后”提醒。
  - 更新检查顺序：`update.json`（gh-proxy → ghfast → raw 直连）→ GitHub `releases/latest`（ETag，5 分钟节流）→ 按更高版本采用。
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
  `maven.aliyun.com/repository/google`、`maven.aliyun.com/repository/public`，
  同时保留 `google()` / `mavenCentral()` / `gradlePluginPortal()` 作为回退。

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

签名文件与口令不会提交到公开仓库，避免被用于伪造更新包：

1. 生成 keystore（PKCS12）：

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
   `MOONVIDEO_KEY_PASSWORD`。示例见 [keystore.properties.example](keystore.properties.example)。

> - 构建脚本**不包含任何默认口令**；Release 构建缺少签名文件或口令时会直接失败。
> - 后续版本必须使用**同一把签名密钥**，否则设备上的旧版本无法覆盖安装新版本。
> - 若怀疑 keystore 泄露，可用 `keytool -storepasswd` 轮换 PKCS12 口令（证书不变，不影响升级）；
>   若密钥本身泄露，则需要更换密钥并让用户手动重装。

## 测试

```powershell
# 离线单元测试 + 一个线上接口集成测试（接口不可达时自动跳过）
.\gradlew.bat :app:testDebugUnitTest
```

覆盖内容：

- `GroupingTest`：标题 / 演员简介相关性、无关查询、多线路聚合、电影 / 剧集区分、筛选计数。
- `EpisodeOrderTest`：正倒序展示索引映射与边界。
- `UpdateLogicTest`：版本比较、`update.json` 优先、仅 versionCode 提升、API 兜底。
- `SearchRepositoryTest`：线上接口搜索与聚合（不可达时 `Assume` 跳过）。

> Windows 中文工程路径提示：Java 启动器展开 Gradle 的 `@argfile` 时可能无法正确解码中文路径，
> 导致测试 worker 报 `ClassNotFoundException`。这不是源码问题；可在纯 ASCII 路径下运行，
> 或创建一个目录联接后执行：
>
> ```powershell
> New-Item -ItemType Junction -Path C:\Users\<你>\mvtest-link -Target E:\个人\project\MoonVideo_Android
> cd C:\Users\<你>\mvtest-link
> .\gradlew.bat :app:testDebugUnitTest
> ```

## 接口

- Base URL：`http://129.154.52.248:3000`
- 搜索：`GET /api/search?q=关键词`
- 必需请求头：
  - `X-Requested-With: com.moontv.app`
  - `Cookie: auth={"role":"user","password":"654321"}`
  - Android Chrome User-Agent、`Referer: http://129.154.52.248:3000/search`

接口返回 `results[]`，包含 `title`、`poster`、`episodes[]`、`source`、`source_name`、
`year`、`type_name`、`desc` 等字段。应用按“标准化片名 + 年份 + 电影/剧集”聚合线路，
并按完整度优先选择可用线路。完整调用示例见 [API.txt](API.txt)。

## 发布与自动更新

### GitHub Release 约定

- tag：`v1.0.1`、`v1.0.2`……（当前仓库自 v1.0.1 起发布）
- Release assets：
  - `MoonVideo-vX.Y.Z.apk`（带版本号）
  - `MoonVideo-latest.apk`（固定名称，方便 `releases/latest/download/...` 和镜像回退）
- Release 必须是非 draft、非 prerelease，否则 `/releases/latest` 不会返回它。
- 每次发版同步更新根目录 `update.json`：

```json
{
  "versionName": "1.0.2",
  "versionCode": 3,
  "notes": "更新说明",
  "downloadUrl": "https://github.com/tackeyxy/MoonVideo_Android/releases/download/v1.0.2/MoonVideo-v1.0.2.apk",
  "size": 3466548,
  "sha256": "apk 的 sha256"
}
```

### 应用检查顺序

1. `update.json`：`gh-proxy.com` → `ghfast.top` → `raw.githubusercontent.com` 直连（每次进入页面 / 回前台都会读取）；
2. 若清单没有更高版本：GitHub `releases/latest` API（带 `If-None-Match`，5 分钟节流；手动检查不受限）；
3. 取两者中更高的版本；下载时优先 `downloadUrl` / Release 资产，再回退 `MoonVideo-latest.apk` 与镜像。

### 一键发布（推荐）

前置条件：已配置 `keystore.properties`（或 `MOONVIDEO_*` 环境变量）、`local.properties`，
并且本机 git credential manager 已保存对 `github.com` 有 `repo` 权限的凭据（不落盘、不打印）。

```powershell
# 1. 修改 app/build.gradle.kts 中的 versionCode / versionName
# 2. 编写 docs/release-notes/vX.Y.Z.md（脚本会写入 update.json 与 Release 正文）
# 3. 执行发布脚本（构建 → 校验 → 写 update.json → commit/push → tag → Release → 上传 → 端到端校验）
pwsh scripts/release.ps1
```

常用参数：

- `-SkipBuild`：复用已构建的 `app/build/outputs/apk/release/app-release.apk`
- `-SkipPush`：只本地构建与写 `update.json`，不提交 / 推送 / 建 Release
- `-SkipRelease`：允许在 `-SkipPush` 时只做本地发布前检查

脚本会校验：

- `apksigner` 签名与证书指纹、`aapt2` 包名 / versionCode / versionName；
- 本地 APK、远端 Release 资产、`releases/latest/download/MoonVideo-latest.apk` 下载结果三者 SHA-256 一致；
- 远端 `update.json` 的版本、`sha256` 与本地一致。

### 手动发布步骤（脚本不可用时）

```powershell
# 1. 修改 app/build.gradle.kts 中 versionCode / versionName
# 2. 构建签名 Release
.\gradlew.bat :app:assembleRelease
# 3. 校验并复制 APK 到 release/（该目录被 .gitignore 忽略，不会入库）
C:\Android\Sdk\build-tools\36.0.0\apksigner.bat verify --print-certs app\build\outputs\apk\release\app-release.apk
Copy-Item app\build\outputs\apk\release\app-release.apk release\MoonVideo-v1.0.2.apk
Copy-Item app\build\outputs\apk\release\app-release.apk release\MoonVideo-latest.apk
# 4. 计算 size / sha256 并更新 update.json
# 5. commit + push main
git add . && git commit -m "release: MoonVideo v1.0.2"
git push origin main
# 6. 在 GitHub Releases 上传两个 APK，tag 使用 v1.0.2（非 draft、非 prerelease）
# 7. 核验 releases/latest 与 raw update.json
```

## 目录结构

```
app/src/main/java/com/moontv/app/
├── MoonVideoApp.kt          # Coil / 本地记录初始化
├── MainActivity.kt          # 主界面、更新弹窗宿主、前台/授权返回处理
├── PlayerActivity.kt        # 独立全屏播放 Activity
├── data/
│   ├── ApiModels.kt         # 接口模型、线路聚合与相关性评分
│   ├── SearchRepository.kt  # 搜索请求、内存缓存、内存搜索历史
│   ├── WatchHistory.kt      # 本地观看进度（SharedPreferences）
│   ├── MediaCache.kt        # SimpleCache 播放缓存与异常降级
│   ├── UpdateManager.kt     # 清单优先 / GitHub Release 兜底检查、APK 下载校验与安装
│   ├── Network.kt           # API / 更新 / 下载 / 播放 / 图片 OkHttp 客户端
│   ├── SettingsRepository.kt# 智能缓冲、自动连播等设置
│   └── Playback.kt          # 播放参数传递
├── ui/
│   ├── screens/             # 首页、搜索、详情、设置
│   ├── components/          # 主题组件、海报、快速滚动条、更新弹窗
│   ├── PlayerScreen.kt      # 播放界面与选集弹层
│   ├── PlayerViewModel.kt   # 播放状态机、缓冲策略、错误重试
│   └── theme/               # 配色与排版
├── util/
│   ├── Episodes.kt          # 选集正倒序展示索引
│   └── Formatters.kt
app/src/test/java/com/moontv/app/  # 离线单测 + 线上集成测试
scripts/release.ps1        # 构建、发布与端到端校验脚本
docs/release-notes/        # 版本更新说明
```

## 已知限制

- 应用只使用 `API.txt` 提供的搜索接口，不内置片源；接口可用性、内容版权与播放质量由第三方负责。
- 画质上限只对声明了多码率 / 分辨率的自适应 HLS 生效；单码率线路无法降画质，速度与清晰度受源站限制。
- 播放地址可能带时效 token；缓存对回看 / 重播有效，但换集不会命中上一集的缓存。
- 更新检查默认优先 `update.json`；如果发布时只建了 Release 而未更新清单，客户端要等下一次手动检查或 5 分钟后的 API 兜底才会发现（因此推荐使用发布脚本）。

## 免责声明

本项目不存储、不托管任何影视资源，仅通过用户提供的第三方接口展示搜索结果与播放地址。
接口可用性、内容版权与播放质量由第三方负责。请在遵守当地法律法规的前提下学习使用。
