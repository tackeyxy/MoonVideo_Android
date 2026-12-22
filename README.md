# MoonVideo（月光影视）

Android 原生影视聚合客户端：豆瓣分类推荐首页、搜索影片、聚合多线路、选集播放、观看进度续播、Media3 播放优化与应用内更新。

首页内置豆瓣电影 / 剧集 / 综艺 / 类型榜推荐，支持分类、地区筛选与 3×4 网格上滑自动加载；播放历史同样按 3×4 网格自动追加展示。搜索列表每批显示 20 条，上滑接近底部自动加载下一批。点击任意推荐会复用聚合搜索自动匹配片源并进入详情，未匹配到时回退到搜索页。

## 技术栈

- Kotlin 2.1.21、Jetpack Compose（Material 3）、Navigation Compose
- Media3 ExoPlayer 1.6.1（HLS / Progressive、OkHttp 数据源、媒体缓存）
- OkHttp 4.12、Coil 2.7、kotlinx.serialization
- `minSdk 24`、`targetSdk / compileSdk 36`、Java 17、Gradle 8.11.1

## 目录结构

```text
app/src/main/java/com/moontv/app/
├── MainActivity.kt / PlayerActivity.kt      # 主界面与独立播放页
├── UpdateDownloadService.kt                 # 更新包前台下载服务
├── data/                                    # 网络、搜索、豆瓣推荐、播放、缓存、历史、更新
├── ui/                                      # ViewModel、导航、播放器与通用组件
│   ├── screens/                             # 首页推荐 / 搜索 / 详情 / 设置
│   └── theme/                               # 浅色影院主题
└── util/                                    # 选集顺序、格式化、原子文件写入
```

更详细的状态流、持久化格式与扩展点见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。

## 本地配置

仓库不保存接口口令和签名密码。

1. 复制配置模板并填写：

   ```powershell
   Copy-Item moonvideo.properties.example moonvideo.properties
   ```

   `moonvideo.properties` 已加入 `.gitignore`，包含：

   - `apiBase`：搜索接口地址，生产环境建议使用 HTTPS
   - `apiCookie`：搜索接口的完整 Cookie 头
   - `githubRepo`：应用内更新使用的 GitHub 仓库（`owner/repo`）

   也可用环境变量：`MOONVIDEO_API_BASE`、`MOONVIDEO_API_COOKIE`、`MOONVIDEO_GITHUB_REPO`。

2. 发布构建还需要复制 `keystore.properties.example` 为 `keystore.properties`，配置签名文件路径与口令（或对应 `MOONVIDEO_*` 环境变量）。

## 构建与测试

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

### Windows 中文路径注意

当前工作区若包含中文路径，JDK 21 + Gradle 8.11 的测试 worker 可能无法正确解析 `@argfile` classpath，表现为所有测试类 `ClassNotFoundException`。这不是业务测试失败，可通过纯 ASCII 路径 / junction 运行：

```powershell
New-Item -ItemType Junction -Path C:\dev\MoonVideo_Android -Target (Get-Location)
Set-Location C:\dev\MoonVideo_Android
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

长期建议将仓库放在纯 ASCII 路径，避免 Kotlin 增量缓存与测试 worker 的路径编码问题。

## 测试覆盖

- `GroupingTest`：多线路聚合、相关性评分、单集剧集识别、年份格式归一化、筛选状态
- `SearchClientTest`：Cookie/参数、5xx 重试、缺少口令提示、协程取消中断 OkHttp
- `RecommendationClientTest`：豆瓣电影/剧集/综艺/类型榜参数、字段解析、5xx 重试、解析失败与协程取消
- `RecommendationModelsTest`：推荐副标题解析、榜单映射、评分/徽标格式化、推荐与搜索结果匹配
- `HomeViewModelTest`：筛选切换、上滑追加与去重、空尾页与失败重试、缓存回退、推荐直达详情/回退搜索
- `SearchViewModelTest`：搜索首批展示、上滑追加、筛选/显示全部/新搜索重置批次
- `ModelSerializationTest`：详情快照与播放会话序列化、稳定线路解析、旧观看记录回退
- `SmartBufferPolicyTest`：倍速/卡顿缓冲策略
- `EpisodeOrderTest`：倒序选集真实索引映射
- `UpdateLogicTest`：版本比较与更新源选择
- `SearchRepositoryTest`：线上接口集成测试（不可达时跳过）

## 发布流程

1. 调整 `app/build.gradle.kts` 中的 `versionCode` / `versionName`。
2. 可选：新增 `docs/release-notes/vX.Y.Z.md` 作为更新说明。
3. 先提交业务改动；发布脚本只允许自动提交 `app/build.gradle.kts`、`update.json` 和对应 release notes。
4. 运行：

   ```powershell
   pwsh scripts/release.ps1
   ```

脚本会构建签名 Release、校验签名/版本、生成 APK 哈希与 `update.json`、推送 `main` 与 tag、创建 GitHub Release 并回读校验。可选参数：`-SkipBuild`、`-SkipPush`、`-SkipRelease`。

## 安全说明

- 应用内更新会校验 APK 的包名、版本、大小、SHA-256 以及签名证书是否与当前安装应用一致。
- `update.json` 与 APK 下载支持代理回退；真正的代码完整性由签名证书校验保证。
- 当前搜索服务仍为 HTTP，传输层需要服务端升级 HTTPS 后才能关闭明文流量；第三方视频源也可能使用 HTTP，因此 Manifest 目前保留明文流量能力。
