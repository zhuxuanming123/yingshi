# B8 影视追踪（B8 Movie Tracker）

一个使用 **Jetpack Compose** 实现的 Android 影视追踪 App：浏览与搜索 TMDB 影片、收藏想看/已看、评分写短评、看成就、记台词、接收上映提醒，并配有 **桌面小组件** 与 **深链分享**。

- 语言 / UI：Kotlin + Jetpack Compose（Material 3）
- 架构：MVVM + Repository + 单向数据流（UDF），Hilt 依赖注入
- 数据：Room（4 张表，4 条手写迁移）+ Preferences DataStore
- 网络 / 图片：Retrofit + OkHttp（Auth / Retry 拦截器）、Coil（内存 + 200MB 磁盘缓存）
- 后台：WorkManager 每日上映提醒（通知点击直达详情）
- 工程：单 Activity + Compose Navigation；`app`（主 App）与 `widget:p1`（独立 APK 的小组件）两个模块

---

## 界面预览

| 首页 | 详情 | 我的片单 |
|:---:|:---:|:---:|
| <img src="docs/screenshots/01_home.png" width="230"/> | <img src="docs/screenshots/02_detail.png" width="230"/> | <img src="docs/screenshots/03_mylist.png" width="230"/> |

| 成就墙 | 我的台词本 | 设置中心 |
|:---:|:---:|:---:|
| <img src="docs/screenshots/04_achievement.png" width="230"/> | <img src="docs/screenshots/05_lines.png" width="230"/> | <img src="docs/screenshots/06_settings.png" width="230"/> |

> 均为模拟器实拍，浅色主题「珍珠红」。完整演示见 [文档与演示物料](#文档与演示物料)。

---

## 功能总览

### 页面与路由

| 页面 | 路由 | 主要能力 |
|---|---|---|
| 首页 | `home` | 热门影视列表（正在热映与高分佳作）、为你推荐（`RecommendEngine`：类型/收藏偏好加权）、下拉刷新、筛选入口 |
| 搜索 | `search` | 关键词搜索、搜索历史（Room，最近 10 条）、类型/评分/年份筛选（`FilterEngine`）、排序、无限分页 |
| 详情 | `detail/{movieId}` | 海报取色背景、评分/上映日/片长/导演、剧情简介、演员横滑、预告片（内联播放 + 全屏）、相似推荐、想看/已看/评分短评、分享卡片 |
| 我的片单 | `my_list` | 想看/已看双 Tab、收藏卡片、观看统计（`StatisticsManager`：总数/均分/本月）、成就入口 |
| 台词本 | `lines` | 台词卡片、按影片筛选、OCR 从截图识别台词、深链带影片上下文添加（`lines?movieId=`） |
| 设置 | `settings` | 4 套主题 + 渐变背景开关、上映提醒开关/每日时间、默认筛选偏好、图片缓存查看与清理 |
| 成就 | `achievements` | 10 枚徽章（初次观影、收藏家、影评人、月度观影·三连/五连/十全、科幻发烧友、喜剧爱好者、高分品鉴师、连续七天打卡），解锁弹层 + 成就墙 |
| 小组件 | — | 4×2 中号「即将上映」海报网格、4×1 小号；独立 APK，经 ContentProvider 只读主 App 数据 |

### 深链

| 链接 | 打开 |
|---|---|
| `b8://detail/{movieId}` | 影片详情 |
| `b8://mylist` | 我的片单 |
| `b8://achievements` | 成就墙 |

分享走 `ACTION_SEND` 文本 + 自绘分享卡片（`ShareCardGenerator`：海报取色 + 渐变背景 + 影片信息排版）。

### 稳定性与体验细节

- `CrashHandler` 写入崩溃日志（`files/crash/last_crash.txt`）、Toast 安抚并自动重启到首页；30 秒内二次崩溃则不再重启，避免启动循环。`NetworkMonitor` 监听断网给出离线提示。
- 图片全部走统一 `ImageLoader`（App 与小组件不重复建缓存），海报加载有 Shimmer 占位。
- 列表滚动性能有 `ScrollPerf` 埋点；动效集中在 `MotionKit`，全局曲线一致。

---

## 技术栈

| 分类 | 选型 |
|---|---|
| 语言 / 构建 | Kotlin 1.9.24、AGP 8.4.2、Gradle 8.7、KSP 1.9.24-1.0.20 |
| UI | Compose BOM 2024.10.01、Material 3、Navigation Compose 2.8.4、SplashScreen 1.0.1 |
| 架构 | Hilt 2.51.1、Lifecycle 2.8.3、Coroutines 1.8.1、ViewModel Compose |
| 网络 | Retrofit 2.11.0、OkHttp 4.12.0、Gson 2.10.1 |
| 图片 | Coil 2.6.0、Palette 1.0.0（海报取色） |
| 存储 | Room 2.6.1、Preferences DataStore 1.1.1 |
| 媒体 / 文本 | Media3 1.3.1、ML Kit Text Recognition 16.0.1（台词 OCR） |
| 后台 | WorkManager 2.9.1 |
| 测试 | JUnit4 4.13.2 |
| 目标 | compileSdk / targetSdk 35，minSdk 24，versionName 0.1.0 |

---

## 架构设计

```
┌────────────────────────── UI 层（Compose）──────────────────────────┐
│  Screen（纯展示 + 事件回调）   ViewModel（StateFlow<UiState>）        │
│  UiState / AppEvents（Toast、导航等一次性事件）                        │
└──────────────▲────────────────────────────┬────────────────────────┘
               │ collectAsStateWithLifecycle │ suspend / Flow
┌──────────────┴────────────────────────────▼────────────────────────┐
│ 领域层：model · repository 接口 · RecommendEngine · FilterEngine      │
│        AchievementEngine / StatisticsManager（纯 Kotlin，可单测）     │
├─────────────────────────────────────────────────────────────────────┤
│ 数据层：Room（Entity/DAO/Migration）· DataStore · Retrofit · Repository │
└─────────────────────────────────────────────────────────────────────┘
                 ▲ Hilt（SingletonComponent）注入整套依赖
```

- **单向数据流**：Screen 只读 `UiState`、只发事件；ViewModel 用 `MutableStateFlow.update {}` 合并状态，避免多流组合导致闪烁。
- **纯逻辑抽离**：推荐、筛选、成就、统计都不依赖 Android 框架，直接 JVM 单测。
- **主 App 与小组件解耦**：`widget:p1` 是**独立 APK**（`com.b8.movietracker.widget.p1`），不依赖主 App 的类；通过 `MovieContentProvider`（`content://com.b8.movietracker.provider/movies/upcoming`）只读 Room，主 App 写库后通过 `WidgetSync` 发**显式广播**通知刷新。
- **配置集中**：主题、提醒、默认筛选全部收敛到 `SettingsRepository`，页面不直接读写 DataStore。

### Hilt 模块

| 模块 | 提供 |
|---|---|
| `NetworkModule` | OkHttp（`AuthInterceptor` 注入 api_key、`RetryInterceptor` 退避重试）、Retrofit、`TmdbApiService` |
| `RepositoryModule` | 各 Repository 的 `@Binds` 实现 |
| `DataStoreModule` | `SettingsRepository`（DataStore 实现） |
| `DatabaseModule` | `AppDatabase`、4 个 DAO |
| `ImageLoaderModule` | 全局唯一 `ImageLoader`（与 `B8Application` 共用缓存） |

---

## 数据层

### Room（版本 5，4 张表）

| 表 | 关键字段 | 用途 |
|---|---|---|
| `movies` | `id`(PK)、`title`、`posterUrl`、`releaseDate`、`voteAverage`、`overview`、`genreIds`、`isFavorite`、`isWatched`、`userRating`、`watchedDate`、`review`、`tags` | 收藏与观看记录的统一事实表 |
| `search_history` | `keyword`(PK)、`timestamp` | 搜索历史，查询取最近 10 条 |
| `line_memos` | `id`(PK autoincrement)、`movieId`、`movieTitle`、`posterUrl`、`content`、`imagePath`、`createdAt` | 台词本（索引：movieId / createdAt） |
| `unlocked_achievements` | `achievementId`(PK)、`unlockedAt` | 成就解锁记录，保证只播报一次 |

迁移链：`1→2`（搜索历史）→ `2→3`（观影字段）→ `3→4`（台词本）→ `4→5`（成就）。全部手写 `Migration`，`exportSchema = false`。

### DataStore（Preferences）

`AppSettings` + `SettingsRepository` 统一管理，键名与默认值：

| 键 | 类型 | 默认 | 说明 |
|---|---|---|---|
| `theme_mode` | String | `LIGHT` | `LIGHT` / `PURE_BLACK` / `CINEMA_BLUE` / `CARAMEL_RED`（兼容旧值 `SYSTEM`、`DARK`） |
| `gradient_background` | Boolean | `true` | 渐变背景开关（关闭改用纯色省电） |
| `reminder_enabled` | Boolean | `false` | 上映提醒总开关（默认关，避免未经同意发通知） |
| `reminder_hour` / `reminder_minute` | Int | `20` / `0` | 每日提醒时间 |
| `default_sort` | String | `POPULARITY_DESC` | 默认排序 |
| `default_min_vote` | Double? | `null` | 默认最低评分（null = 不限） |
| `default_genres` | StringSet | 空 | 默认类型（存 TMDB 类型 id） |

- 读：`dataStore.data` + `distinctUntilChanged`；磁盘文件损坏（`IOException`）降级为默认配置，不崩溃。
- 写：统一 `withContext(Dispatchers.IO) { dataStore.edit {} }`，失败 Toast 提示。
- 启动时主题从 DataStore 同步读取后立即应用于首帧（配合 SplashScreen），切换主题无闪烁。

### 缓存策略

- Coil：内存缓存 25%（低内存设备 15%，`RGB_565`），磁盘缓存 **200 MB**（`B8Application.DISK_CACHE_BYTES`）。
- 设置页「图片缓存」显示磁盘占用，「一键清理」调用 `ImageCacheManager.clear()` 并立即刷新数值。
- 片单、台词本、成就等核心页面只读 Room，断网可正常浏览；影视元数据（首页/搜索/详情）依赖网络，失败时给出可重试错误态。

---

## 网络层

TMDB v3 接口（`TmdbApiService`）：

| 接口 | 参数要点 |
|---|---|
| `movie/popular`、`movie/top_rated`、`trending/movie/week` | `page`、`language`、`region` |
| `search/movie` | `query`、`page` |
| `movie/{id}` | `append_to_response=credits,videos,similar`（一次请求拿齐详情） |
| `movie/{id}/videos` | 预告片单独兜底 |
| `genre/movie/list` | 类型字典 |
| `discover/movie` | `with_genres`、`vote_average.gte`、`primary_release_date.gte/lte`、`sort_by` |

- `AuthInterceptor` 统一注入 `api_key`；`RetryInterceptor` 只对幂等 GET 的 IO 异常做指数退避重试（2 次、300ms 起，不重试 4xx/5xx）；`SafeApiCall` 把异常映射为中文 `ErrorMessages`。
- `TMDB_IMAGE_BASE_URL` 固定为 `https://image.tmdb.org/t/p/`（不带尺寸），尺寸由 `ApiConfig.ImageSize` 追加，否则海报 404。
- `local.properties` 提供 `TMDB_API_KEY`，通过 `BuildConfig` 注入，不入库。

---

## 主题系统

| 主题 | 枚举 | 风格 | 主色 | 背景 |
|---|---|---|---|---|
| 默认浅色 | `LIGHT` | 珍珠红 · 暖白底 | `#C0392B` | `#F7F1EA` |
| 纯黑深色 | `PURE_BLACK` | 纯黑底 · OLED 省电 | `#FF6B5E` | `#000000` |
| 影院蓝 | `CINEMA_BLUE` | 银幕蓝 · 冷调深底 | `#6F9FD8` | `#0B1220` |
| 焦糖红 | `CARAMEL_RED` | 暖棕底 · 琥珀红 | `#C0392B` | `#1C1510` |

- 每套主题同时定义 Material 3 语义色与品牌渐变色，页面不再写死颜色。
- `Backdrop` / 渐变开关统一控制页面背景：开启为双色渐变，关闭退化为纯色（省电，也便于截图）。
- 对比度由 `ThemeContrastTest` 三条单测兜底（正文 / 次要文字 / 按钮前景满足 WCAG AA）。
- 主题切换即时生效，不重建 Activity，无白屏闪烁。

---

## 上映提醒（WorkManager）

```
设置页（开关/时间） → SettingsRepository → ReleaseReminderScheduler.schedule()
      → PeriodicWorkRequest（24h，首次对齐到每日提醒时间）
      → ReleaseReminderWorker.doWork()
          读取 DataStore 开关 → 查询「想看」且 7 天内上映 → NotificationHelper 发通知
          → 通知点击 PendingIntent → b8://detail/{movieId}
```

- 修改提醒时间会**取消并重排**后台任务，避免重复提醒或错时。
- Worker 用 `@HiltWorker` + `HiltWorkerFactory` 注入仓库；Manifest 关闭默认 `WorkManagerInitializer`，由 `B8Application` 实现 `Configuration.Provider`。
- 通知渠道 `release_reminder`（低打扰、同类合并）；Android 13+ 在打开开关时请求 `POST_NOTIFICATIONS`，被永久拒绝会引导到系统设置。
- 时间选择器是自绘 `TimeWheelPicker`（12 小时制 + AM/PM），不依赖系统对话框。

---

## 桌面小组件（`widget:p1`，独立 APK）

- 两种尺寸：`widget_small`（4×1，一条即将上映）与 `widget_medium`（4×2，最多 4 张海报网格）。
- 数据：`MovieContentProvider` 暴露只读列白名单（`id/title/posterUrl/releaseDate`），小组件不反编译、不依赖主 App 类。
- 刷新三条链路：
  1. 主 App 写库成功 → `WidgetSync` 发显式广播 `com.b8.movietracker.widget.p1.action.DATA_CHANGED` → `WidgetRefreshReceiver` 立即重读并更新；
  2. 小组件自带 `WidgetRefreshWorker`：每 6 小时兜底刷新（`WidgetCache` + 指纹去重，避免重复渲染）；
  3. 组件 `updatePeriodMillis`（30 分钟）作为系统级兜底。
- 点击：海报 → `b8://detail/{id}`；空态/头部 → 打开 App。
- 空态：无 7 天内上映影片时显示「暂无即将上映的影片」，不留白、不崩溃。

---

## 台词本（OCR 记台词）

1. 台词本页 → FAB「添加台词」→ 选择影片 →「从相册选择截图」。
2. `LineTextRecognizer`（ML Kit 中文 OCR）识别整张截图，按行合并、去空行。
3. 可编辑台词、选择配图，保存后图片落盘（`imagePath`），卡片可再次更换背景图。
4. 从详情页「写台词」进入时通过 `lines?movieId=&movieTitle=&posterUrl=` 带上影片上下文。

---

## 动效与交互规范

- 路由切换：`AnimatedContent` 横向滑入 + 淡入（200~260ms，`FastOutSlowIn`）。
- 列表错峰入场：`LaunchedEffect` 递增可见数量，每项延迟 30~40ms 淡入上移，首屏不阻塞滚动。
- 按压反馈：卡片 `graphicsLayer` 缩放 0.97 + 阴影降低；详情页操作按钮 `animateColorAsState` 平滑切换已看/想看。
- 滚动、下拉刷新使用 Material 3 默认曲线，不叠加自定义弹簧，避免「手感变怪」。

---

## 构建与运行

环境：JDK 17+（本机 JDK 24）、Android SDK 35、Gradle 8.7。

```powershell
# 仓库自带 Wrapper（Gradle 8.7，distributionUrl 指向腾讯镜像，可跨机器复用）
cmd /c ".\gradlew.bat :app:assembleDebug --console=plain 2>&1"

# 小组件（独立 APK）
cmd /c ".\gradlew.bat :widget:p1:assembleDebug --console=plain 2>&1"
```

没有网络下载 Gradle 时，也可用本机发行版：

```powershell
cmd /c '"C:\Users\86137\.gradle\wrapper\dists\gradle-8.7-bin\af3un6e4ivqgjcdo5lfa5efog\gradle-8.7\bin\gradle.bat" :app:assembleDebug --console=plain 2>&1'
```

配置 TMDB Key（`local.properties`，不入库）：

```properties
TMDB_API_KEY=你的_tmdb_v3_key
```

产物：`app/build/outputs/apk/debug/app-debug.apk`；小组件 APK：`widget/p1/build/outputs/apk/debug/`。

### 常见问题

| 现象 | 处理 |
|---|---|
| `aapt2` 找不到 / 版本冲突 | 清理 `~/.gradle/caches` 中 aapt2 目录后重试；确保只用一套 Gradle |
| 中文源码乱码 | 不要用 PowerShell 写含中文的文件；用编辑器或 Python `io.open(..., encoding='utf-8')` |
| 海报 404 | 检查 `TMDB_IMAGE_BASE_URL` 是否为 `https://image.tmdb.org/t/p/`（不带尺寸） |
| 提醒不触发 | 确认通知权限、电池优化白名单；调试可 `adb shell cmd jobscheduler run -f com.b8.movietracker <jobId>` 强制跑一次 |
| 小组件空白 | 确认主 App 至少启动过一次（Provider 有数据）、小组件 APK 已安装 |
| 模拟器联调改了 mock 地址/明文网络 | 提交前还原 `network_security_config.xml` 与 `ApiConfig` 中的 mock 开关 |

---

## 测试

```powershell
cmd /c ".\gradlew.bat :app:testDebugUnitTest --console=plain 2>&1"
```

| 测试 | 覆盖 |
|---|---|
| `AchievementEngineTest`（10 例） | 首藏、十部、百部、影评人、连续观看、边界值 |
| `ThemeContrastTest`（3 例） | 四套主题的正文 / 次要文字 / 按钮对比度达到 WCAG AA |

---

## 代码地图

```
app/src/main/java/com/b8/movietracker/
├── B8Application.kt            # 全局 ImageLoader、WorkManager 配置、启动同步
├── MainActivity.kt             # 单 Activity + 深链入口
├── MainViewModel.kt
├── core/                       # CrashHandler、ErrorMessages、NetworkMonitor、UiState 事件
├── data/
│   ├── local/db/               # AppDatabase + 迁移
│   ├── local/dao|entity/       # 4 个 DAO 与 Entity
│   ├── local/datastore/        # DataStore 实例定义
│   ├── remote/                 # Retrofit API、DTO、拦截器、SafeApiCall、Mapper
│   └── repository/             # 6 个 Repository 实现
├── di/                         # Hilt 模块（Network/Database/Repository/DataStore/ImageLoader）
├── domain/
│   ├── model|repository/       # 领域模型与仓库接口
│   ├── achievement/            # 成就规则 + 引擎（纯 Kotlin）
│   ├── recommend/ filter/      # 推荐与筛选引擎
│   └── statistics/             # 观看统计
├── notification/               # NotificationHelper（渠道、权限、点击深链）
├── player/                     # Media3 PlayerManager
├── provider/                   # MovieContentProvider + 列契约
├── sync/                       # WidgetSync（主 App → 小组件广播）
├── ui/
│   ├── navigation/             # Routes、AppNavHost（含 deepLinks）
│   ├── theme/                  # 4 套主题、颜色、字体、海报取色
│   ├── common|components/      # 动效、占位骨架、卡片、播放器等复用组件
│   └── home|search|detail|mylist|lines|settings|achievement|player|trailer|splash
├── util/                       # 图片缓存、分享卡/台词卡生成、OCR、日期与评分格式化
└── worker/                     # ReleaseReminderScheduler / ReleaseReminderWorker

widget/p1/src/main/java/…      # 独立小组件 APK：Provider、Renderer、PosterLoader、刷新 Worker/Receiver
```

规模：约 **145 个 Kotlin 文件、1.57 万行**（`app` + `widget:p1` 的 `src/main`），XML 资源 26 个。

---

## 文档与演示物料

| 物料 | 位置 |
|---|---|
| 界面截图 | [`docs/screenshots/`](docs/screenshots/) |
| 项目成果展示 PPT | [`B8影视追踪-项目成果展示.pptx`](B8影视追踪-项目成果展示.pptx)（20 页：架构、数据库、小组件、提醒链路、问题复盘） |
| 功能演示视频 | [`B8影视追踪-演示视频.mp4`](B8影视追踪-演示视频.mp4)（约 5 分钟，中文字幕 + 旁白，覆盖全部功能） |
| 协作约定 | [`AGENTS.md`](AGENTS.md)（分支、构建、编码注意事项） |

演示视频顺序：首页 → 筛选与详情 → 预告片 → 收藏/观看/评分 → 我的片单与统计 → 成就 → 深链分享 → 台词本 OCR → 上映提醒 → 桌面小组件 → 设置与主题 → 收尾，可作为验收时的完整功能走查。

---

## 版本记录

| 版本 | 变更 |
|---|---|
| 0.1.0 | 首个完整版本：首页/搜索/详情/片单/台词本/设置/成就、4 套主题、每日上映提醒、桌面小组件、深链与分享、OCR 台词、动效体系 |