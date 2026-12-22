# MoonVideo 架构与开发指南

## 1. 总体结构

单模块 Compose 应用，分为数据层（`data`）、界面与状态层（`ui`）、入口与系统服务（根包）以及纯工具（`util`）。

```text
HomeScreen / HomeViewModel
  ├─ RecommendationRepository / RecommendationClient
  │    └─ 豆瓣 recent_hot(movie/tv) / chart/top_list
  │         └─ 内存 LRU（5 分钟）+ 分类 / 地区 / 类型 / 上滑追加
  └─ 点击推荐：SearchRepository.search(title) → selectRecommendationMatch
       ├─ 命中：GroupSnapshotStore → detail/{groupKey}
       └─ 未命中或失败：回退搜索页 / 推荐内重试

SearchScreen
  └─ SearchViewModel
       └─ SearchRepository / SearchClient
            └─ GET /api/search?q=...
                 └─ buildMovieGroups()  ── 聚合、评分、稳定分组 key

GroupSnapshotStore（文件快照）
  ├─ Detail 路由：detail/{groupKey}
  └─ Home 继续观看：恢复完整线路列表

DetailScreen / DetailViewModel
  ├─ WatchHistory：稳定 variantId + source 定位上次线路
  └─ PlaybackSession（内存 + 文件快照）
       └─ PlayerActivity / PlayerViewModel / PlayerScreen
            ├─ Media3 ExoPlayer + AdaptiveLoadControl + MediaCache
            ├─ WatchHistory：每 5 秒与关键节点保存进度
            └─ VideoSize / Tracks / PiP / 手势与设置面板
```

## 2. 页面与导航

- `MainActivity`：启动页、Edge-to-Edge、`MainApp` 导航、全局更新弹窗、更新通知权限申请、前后台更新检查。
- `MainApp`：`home` / `search` / `settings` / `detail/{groupKey}` 四个路由，浅色影院主题下使用标准底部导航承载一级页面；首页与搜索页复用同一个 `openDetail` 回调，详情页只通过路由传 `groupKey`，内容从 `GroupSnapshotStore` 恢复，避免进程重建后空白。
- `PlayerActivity`：独立全屏播放 Activity；`configChanges` 处理旋转等配置变化，支持画中画；退出时清理 `PlaybackSession` 文件。
- `MoonVideoApp`：初始化 `WatchHistory`、`SettingsRepository`，并配置 Coil OkHttp 客户端 / 磁盘缓存。

## 3. 搜索与聚合

`SearchClient`（`data/SearchRepository.kt`）：

- 地址与 Cookie 来自 `BuildConfig.API_BASE` / `BuildConfig.API_COOKIE`，由 `moonvideo.properties` 或环境变量注入。
- 复用 `Network.api`；OkHttp `enqueue` 与 `suspendCancellableCoroutine` 绑定，页面发起新搜索时可取消旧请求。
- 对 5xx / IO 异常最多重试 3 次（700ms、1400ms 退避）；401/403 直接提示口令失效。
- 内存 LRU 缓存最多 10 个关键词，退出应用时清理。

`buildMovieGroups`（`data/ApiModels.kt`）：

- 分组 key：`标准化片名 | 四位年份 | tv/movie`；`normalizeTitle` 去掉空白与标点并转小写，年份统一取四位数字。
- 单集结果优先按 `typeName/category` 识别剧集（电视剧、短剧、动漫、综艺等），避免与多集线路拆组。
- 线路按集数降序、sourceName 排序并去重；相关性评分优先标题精确/前缀/包含，其次匹配简介、类型和年份。
- `SearchViewModel` 将聚合结果按每批 20 条渐进展示：`visibleGroups` 只暴露 `loadedCount` 范围内的结果，搜索网格上滑接近底部时自动追加；切换类型筛选、仅看相关、显示全部或发起新搜索都会重置到首批。

## 4. 首页推荐

`RecommendationClient`（`data/RecommendationRepository.kt`）与模型（`data/RecommendationModels.kt`）：

- 电影：`GET https://m.douban.com/rexxar/api/v2/subject/recent_hot/movie`，支持“热门 / 最新 / 豆瓣高分 / 冷门佳片”×“全部 / 华语 / 欧美 / 韩国 / 日本”。
- 剧集与综艺：`GET .../recent_hot/tv`，通过 `category=tv|show` 与 `type` 区分综合、国产/美/日/韩剧、纪录片、动画及国内外综艺。
- 类型榜：`GET https://movie.douban.com/j/chart/top_list`，固定 `interval_id=100:90`，按类型 ID 请求前 10% 口碑榜；`type_name` 编码后放入 Referer。
- 推荐接口使用浏览器 UA、Origin/Referer 与 `Accept-Language`，不携带个人 Cookie；对 5xx / IO 异常最多重试 3 次，协程取消会同步取消 OkHttp `Call`。
- 统一映射为 `RecommendationItem`：从 `card_subtitle` 拆出年份、地区与类型；剧集/综艺优先取 `episodes_info`，否则使用“新上线/新片”徽标；类型榜使用 `TOP n` 徽标且不展示 `release_date`（可能是重映年份）。图片 `doubanio.com` 必须附带 `https://movie.douban.com/` Referer，否则返回 418。

`RecommendationRepository`：

- 内存 LRU 最多 24 个查询结果，5 分钟 TTL；同一筛选条件网络失败时回退旧缓存并标记 `fromCache`。
- `HomeViewModel` 维护当前标签页、电影双维筛选、剧集/综艺/类型筛选与追加加载状态。
- 每次加载 12 条并以 3 列 × 4 行网格连续展示；首批或切换筛选显示骨架屏，上滑接近页面底部时自动请求下一批并按 `stableKey` 去重追加。加载失败保留已展示内容并在网格底部提供内联重试，空尾页关闭继续加载。
- 点击推荐卡片时调用 `SearchRepository.search(title)` 与 `buildMovieGroups`，由 `selectRecommendationMatch` 优先选择同名、同影视类型且年份最接近的聚合分组并直接打开详情；没有可靠结果时带着片名回退到搜索页，搜索失败则在推荐区显示可重试提示。

## 5. 详情与续播

`GroupSnapshotStore`：

- 以 `sha256(groupKey)` 命名 JSON 文件，存放于 `filesDir/group_snapshots/`，保留最近 24 个；内存再缓存 8 个。
- 打开详情、开始播放前写入；详情页恢复、首页续播、进程重建时读取。

`WatchRecord` / `WatchHistory`：

- 每个 `groupKey` 只保留一条观看记录，最多 48 条（首页按每批 12 条自动追加）。
- 新记录保存 `variantId`（平台线路 ID）、`source`、`series`；线路顺序变化时优先按 `variantId + source` 重新定位，旧记录回退到 `source + episodes` / `source` / `sourceName` / 原索引。
- 进度保存在 `filesDir/state/watch_history.json`，通过单线程顺序写入与临时文件原子替换；首次启动自动迁移旧的 `moonwatch_history` SharedPreferences。
- 完成判定：`durationMs > 0 && position >= duration * 0.96`；完成记录再次播放从头开始。

续播入口保持一致：

- 详情页电影卡、选集格、选集面板和底部按钮使用同一套 `resumePositionFor(episodeIndex)`。
- 首页“播放历史”把未完成的观看记录以 3 列 × 4 行网格展示，初始 12 条，上滑接近历史区底部时自动追加下一批 12 条；播放时优先读取 `GroupSnapshotStore` 的完整线路列表，再叠加 `WatchRecord` 的线路、集数与进度，快照缺失时回退到单线路 payload。

## 6. 播放器

`PlaybackSession`：

- `PlaybackPayload` / `PlaybackVariant` 使用 kotlinx.serialization；`start()` 写 `filesDir/playback_session.json`。
- 切集、切线路时由 `PlayerViewModel.persistSessionState()` 更新快照；`PlayerActivity` 启动时优先恢复。
- 进程重建后，`PlayerViewModel` 用 `WatchHistory` 中匹配当前线路/集数的最新位置覆盖初始进度。

`PlayerViewModel`：

- 数据源：`OkHttpDataSource` + 可选 `CacheDataSource`（`MediaCache` 320MB LRU），按 URL 后缀/路径判断 HLS 或 Progressive。
- 缓冲：`AdaptiveLoadControl` 按倍速与卡顿状态调整最低缓冲、恢复门槛和上限，默认不限制分辨率/码率。
- 错误：Media3 载入重试 + 应用层 2 次同位置重试；最终失败且开启“线路自动切换”时，逐个尝试本轮未失败的线路，全部失败才展示错误遮罩。
- 切后台：正常暂停并保存；若发生在自动重试等待窗口，取消任务并记录位置，回前台自动续上该次重试。
- 配置：倍速写入 `SettingsRepository`；“智能缓冲”“自动连播”“线路自动切换”持久化。
- 轨道：监听 `onTracksChanged` 暴露音轨/字幕列表，通过 `DefaultTrackSelector` 的 override/disable 参数切换。
- 其他：`player.volume` 与界面音量同步；亮度由 `PlayerScreen` 写入当前窗口亮度；支持 FIT/FILL/ZOOM 画面比例。

`PlayerScreen`：

- 手势：单击显隐控件，双击左右半屏 ±10 秒，左半屏上下滑亮度，右半屏上下滑音量。
- 控件：自定义顶部栏（清晰度外置标题、倍速、画中画、设置）、中央播放/快退/快进、底部进度条（含缓冲进度）/选集/下一集/全屏方向切换。
- 设置面板：倍速、智能缓冲、画面比例、亮度、音量、音轨、字幕、播放线路、重试。
- 画中画：Android O+ 支持；按 Home 且正在播放时自动尝试进入，小窗时隐藏覆盖控件。

## 7. 缓存与设置

- `MediaCache`：`cacheDir/media_cache`，320MB LRU；初始化失败自动 `SimpleCache.delete` 重建，仍失败则降级为无缓存播放。
- Coil：`cacheDir/image_cache`，128MB 磁盘缓存；`dytt` 网域图片附加 API Referer，`doubanio.com` 图片附加 `https://movie.douban.com/` Referer 与浏览器 UA。
- `SettingsRepository`：`moon_settings` SharedPreferences，保存智能缓冲、自动连播、线路自动切换、上次倍速、更新忽略时间和版本。
- 设置页清理缓存同时清空 Media3 缓存、Coil 内存/磁盘缓存；清除观看记录会同时更新 `WatchHistory` 状态流与文件。

## 8. 应用内更新

1. **检查**：`UpdateManager.checkForUpdate(force)`。自动检查对 `update.json` 和 GitHub Release API 均做 5 分钟节流；手动检查强制刷新。清单优先于 GitHub API。
2. **下载**：`UpdateDownloadService` 前台 `dataSync` 服务 + wake lock；通知仅在 Android 13+ 已授予 `POST_NOTIFICATIONS` 时展示，下载入口会先申请权限。
3. **校验**：多下载地址回退；校验最小长度、文件大小、SHA-256、APK 包名、版本号以及 APK 签名证书与当前应用一致（兼容密钥轮换历史）。
4. **安装**：下载完成后写入 `PendingUpdateStore`；前台自动调起安装，后台回前台续装；进程被回收后重新打开应用仍可从 `PendingUpdateStore` 恢复“已下载待安装”状态。
5. **发布**：`scripts/release.ps1` 只提交允许的版本文件，校验签名/版本/远端哈希。

## 9. 迭代约定

- 新增需要跨进程恢复的状态：优先写入 `filesDir/state` 或快照文件，不要只依赖 `object` 单例。
- 新增接口配置：放入 `moonvideo.properties.example` 并通过 `BuildConfig` 注入，禁止提交真实口令。
- 新增播放器错误类型：在 `PlayerViewModel.handlePlayerError` 映射用户文案，并考虑是否纳入重试或自动换线。
- 新增纯逻辑：放在不依赖 Android Framework 的对象中，并补 JUnit 测试；涉及持久化格式时同时补序列化兼容测试。
- 修改 `WatchRecord` / `PlaybackPayload` / `MovieGroup` 字段时保留默认值，确保旧 JSON 可反序列化。
