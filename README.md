# B8 影视追踪（B8 Movie Tracker）

基于 TMDB 公开 API 的影视追踪 App：浏览/搜索热门影视、查看详情、维护「想看 / 已看」清单，并伴生桌面小组件（P1 模块）。

---

## 一、技术栈

| 分类 | 技术 |
|---|---|
| 语言 | Kotlin |
| UI | Jetpack Compose + Material3 |
| 架构 | MVVM（ViewModel + 协程 + Flow） |
| 网络 | Retrofit + OkHttp + Gson |
| 图片 | Coil |
| 数据库 | Room |
| 配置存储 | Jetpack DataStore（Preferences） |
| 依赖注入 | Hilt |
| 后台任务 | WorkManager |
| 视频播放 | Media3 (ExoPlayer) |
| 文字识别 | Google ML Kit Text Recognition v2（中文模型） |
| 桌面小组件 | 独立模块 `:widget:p1`（AppWidgetProvider + RemoteViews + ContentProvider 只读共享） |

---

## 二、快速开始

### 1. 打开项目

用 Android Studio 选择 **Open**，打开项目，等待 Gradle 同步（国内网络已配阿里云镜像）。

### 2. 配置 TMDB API Key

1. 到 https://www.themoviedb.org/settings/api 注册并申请 API Key（v3 auth）。
2. 在项目根目录的 `local.properties` 加入：

```properties
TMDB_API_KEY=你的API_Key
```

> `local.properties` 已被 `.gitignore` 忽略，不会提交到 Git。

### 3. 国内网络访问 TMDB

TMDB 服务器在国外，国内网络可能被 DNS 污染。用代理时给模拟器设置：

```bash
adb shell settings put global http_proxy 10.0.2.2:7897
```

### 4. 运行

连接设备/模拟器（API ≥ 24），点击 Run。已实现 5 个页面：首页 / 搜索 / 我的片单 / 详情 / 设置。

---

## 三、目录结构

```
├── gradle/
│   └── libs.versions.toml            # 版本目录
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/
│       └── java/com/b8/movietracker/
│           ├── B8Application.kt      # Hilt 入口 + Coil 图片配置 + 提醒配置同步
│           ├── MainActivity.kt       # Compose 入口（SplashScreen 等配置就绪再渲染）
│           ├── MainViewModel.kt      # 启动期读取主题配置，避免主题闪烁
│           ├── data/
│           │   ├── remote/           # 网络层：TmdbApiService / safeApiCall / MovieMapper / 拦截器（Auth + Retry） / DTO
│           │   ├── local/            # 本地层：Room（entity / dao / db / Mapper）+ DataStore（配置项）
│           │   └── repository/       # 仓库实现：TmdbMovieRepository / RoomFavoriteRepository / RoomSearchHistoryRepository / DataStoreSettingsRepository
│           ├── domain/
│           │   ├── model/            # 领域模型：Movie / Genre / FilterCriteria / AppSettings
│           │   ├── repository/       # 仓库接口：MovieRepository / FavoriteRepository / SearchHistoryRepository / SettingsRepository
│           │   ├── filter/           # 筛选引擎：FilterEngine
│           │   ├── recommend/        # 推荐引擎：RecommendEngine
│           │   └── statistics/       # 统计模块：StatisticsManager
│           ├── di/                   # Hilt：NetworkModule / RepositoryModule / DatabaseModule / DataStoreModule
│           ├── notification/         # 通知：NotificationHelper（上映提醒）
│           ├── player/               # 播放器：PlayerManager（ExoPlayer 封装）
│           ├── provider/             # 跨进程只读共享：MovieContentProvider + MovieProviderContract（供桌面小组件读取片单）
│           ├── worker/               # 后台任务：WorkManager（定时扫描片单 / 按配置时间调度）
│           ├── ui/
│           │   ├── common/           # UiState / StateViews（加载·空·错误三态）/ WindowSize（响应式断点）
│           │   ├── components/       # MovieListItem / MoviePosterCard / PosterImage / Shimmer / Skeletons / Interactions / SharedElements / PullToRefreshBox
│           │   ├── home/ search/ mylist/ detail/ settings/   # 5 个页面（detail 含分享卡片预览 ShareCardOverlay）
│           │   ├── navigation/       # NavHost + 路由
│           │   └── theme/            # Color / Dimens / Type / Shape / Theme（浅色·深色双调色板）
│           └── util/                 # ImageUrlBuilder / RatingFormatter / DateUtils / ImageCacheManager / ShareCardGenerator / ShareCardStore / GallerySaver
├── widget/
│   └── p1/                           # 独立伴生模块（另一个 APK）
│       ├── build.gradle.kts          # applicationId = com.b8.movietracker.widget.p1
│       └── src/main/
│           ├── AndroidManifest.xml   # 两个 AppWidgetProvider + 演示页 + 读取权限声明
│           ├── res/layout|xml|drawable|values/   # 小号 2×2 / 中号 4×3 布局与 widget 配置
│           └── java/com/b8/movietracker/widget/p1/
│               ├── data/             # WidgetRepository（读 ContentProvider）/ WidgetData / SampleData
│               ├── widget/           # 两个 Provider + 基类（goAsync 刷新）/ WidgetRenderer / PosterLoader / WidgetIntents
│               └── ui/               # WidgetDemoActivity（模块独立演示页）
```

---

## 四、架构总览：MVVM + 分层 + 数据源拆分

```
UI 层 (Compose) → ViewModel（StateFlow）→ Repository → 数据源
                                              ├── MovieRepository（网络 TMDB）
                                              └── FavoriteRepository（本地 Room）
```

**核心原则**：
1. 单向数据流，状态只从下往上传。
2. 依赖倒置：ViewModel 只依赖接口，换数据源零改动。
3. 单一职责：网络数据源与本地收藏数据源分离。

---

## 五、三层数据模型

| 模型 | 层 | 作用 |
|---|---|---|
| `MovieDto` | data/remote | 与 TMDB JSON 一一对应 |
| `MovieEntity` | data/local | 与 Room 表结构对应 |
| `Movie` | domain | 面向业务的纯净模型 |

**转换链**：`TMDB JSON → Gson → Dto → MovieMapper → Movie → UI`

---

## 六、统一 UI 状态（UiState）

```kotlin
sealed interface UiState<out T> { Loading / Success<T> / Empty / Error }
```

4 个业务页面统一用它表达状态，配合 `UiStateView` 一键渲染加载/空/错误/成功四种视图。

---

## 七、网络层设计

- **统一异常处理**：`safeApiCall` 捕获 HttpException（404/401/5xx）、IOException（无网络）、其他异常，转成友好提示。
- **线程策略**：Retrofit `suspend` 自动切 IO + `flowOn(Dispatchers.IO)` 双保险；ViewModel 用 `viewModelScope` 防泄漏。
- **图片加载**：Coil 全局配置内存(25%)+磁盘(200MB)缓存，`PosterImage` 组件统一占位/错误容错。

---

## 八、功能模块说明

### 1. 图片缓存与加载（Coil）

- `B8Application` 实现 `ImageLoaderFactory`，全局配置内存(25%)+磁盘(200MB)缓存。
- `PosterImage` 组件统一占位/错误容错，避免加载失败空白崩溃。
- `crossfade` 淡入动画，防止滑动闪烁。

### 2. 后台任务与上映提醒（WorkManager + 通知）

- `ReleaseReminderWorker` 定时扫描片单，上映日期临近时发通知。
- `@HiltWorker` + `HiltWorkerFactory` 实现 Worker 依赖注入。
- `NotificationHelper` 通知渠道 + `PendingIntent` 点击跳详情页。
- 通知权限（Android 13+）申请与拒绝降级处理。
- 开关与时间收敛到「设置」页（DataStore 单一来源），「我的片单」只展示当前状态并可跳转设置，避免两处开关互相矛盾。

### 3. 预告片播放（App 内）

- 对接 TMDB videos 接口，筛选 Trailer 获取 YouTube key。
- 详情页海报正中提供播放按钮，点击后在 **App 内**弹出播放器
  （`ui/trailer/TrailerPlayerDialog.kt`，WebView 打开 YouTube 移动版播放页），
  不再跳转外部应用；播放器顶部保留「在浏览器打开」兜底。
- 播放器支持 **全屏 / 窗口双形态**：顶部控制条一键切换——全屏铺满沉浸观看，
  窗口态收起为 16:9 悬浮小窗贴在页面顶部，方便边看边对照详情；状态用
  `rememberSaveable` 保存，旋转/重建不丢。
- 之所以不用 ExoPlayer：TMDB 只给 YouTube key，没有可直接播放的媒体流；
  直接加载 embed 页会被判 Error 153，移动版观看页没有该限制。
- 播放器随对话框销毁 `stopLoading()` + `destroy()`，不会在后台残留解码器/音频。

### 4. 筛选引擎（FilterEngine）

- 纯 Kotlin 模块（domain/filter），与 UI 完全解耦，可独立单元测试。
- `buildQuery()`：把筛选条件（类型/评分/年份/排序）组装成 TMDB discover 接口参数。
- `validate()`：校验条件合法性（评分 0~10、年份起止合法）。

### 5. 搜索历史

- Room 存储（search_history 表），keyword 作主键去重，重复搜索更新时间戳。
- 展示最近 10 条，点击快速搜索，一键清空。

### 6. 观影记录与评分

- movies 表扩展观影字段（用户评分/观影日期/短评/标签/类型）。
- 数据库 2→3 迁移：ALTER TABLE 加可空列，保留老数据。
- 详情页标记「已看」时填写星级评分 + 短评。

### 7. 统计模块（StatisticsManager）

- 纯 Kotlin 模块（domain/statistics），输入已看列表，输出统计结果。
- 统计：已看总数、平均评分、本月观影数、类型分布（groupingBy）。

### 8. 推荐算法（RecommendEngine）

- 纯 Kotlin 标签加权推荐（domain/recommend），与 UI/数据层解耦，可独立单元测试。
- 三步：提取用户类型标签 → 按状态/评分/时间加权 → 匹配候选生成推荐。
- 权重规则：已看 2.0 / 想看 1.0 + 评分÷10 + 近期观影 0.5。
- 首页「为你推荐」横向板块，combine 用户行为与热门自动刷新。
- 行为数据不足时降级展示热门榜单（冷启动处理）。

### 9. 设置中心与配置持久化（Jetpack DataStore）

- 独立「设置」页（底部导航第 4 个 Tab），5 大分区：外观 / 上映提醒 / 默认筛选偏好 / 存储 / 关于。
- `SettingsRepository` 统一收口：接口只暴露 `Flow<AppSettings>` + 若干 `suspend` 写方法；实现 `DataStoreSettingsRepository` 用 Preferences DataStore（`b8_settings`），读走 `data.catch { emit(emptyPreferences()) }.map {}`，写统一 `dataStore.edit {}` 并 `withContext(Dispatchers.IO)`，替代 SharedPreferences。
- 主题模式：跟随系统 / 浅色 / 深色；`Theme.kt` 暴露 `themeMode` 参数，`darkColorScheme()` + `values-night` 资源配合。
- 主题无闪烁：`MainViewModel` 以 `SharingStarted.Eagerly` 先读出配置，`MainActivity` 用 `installSplashScreen()` + `setKeepOnScreenCondition` 把系统启动屏保留到配置就绪，首帧即正确主题。
- 设置 → WorkManager 实时同步：`B8Application` 观察配置流，开关打开按 `reminderHour/Minute` 计算 `initialDelay` 调度周期任务（配置变更 `CANCEL_AND_REENQUEUE`），关闭即取消；Worker 执行前再校验一次开关（双保险）。
- 图片缓存：`ImageCacheManager` 读取 Coil 磁盘缓存大小并支持一键清理（内存 + 磁盘）。

### 10. 首页下拉刷新与分页加载

- 下拉刷新：`PullToRefreshBox`（`ui/components`）封装 material3 1.2.x 的 `PullToRefreshContainer + nestedScrollConnection`（该版本还没有官方的 `PullToRefreshBox`），下拉超过阈值松手触发 `HomeViewModel.refresh()`；刷新期间保留旧列表只转指示器，不闪白、失败也不清空内容。
- 分页加载：`MovieRepository.getPopularMovies(page)` / `discoverMovies(criteria, page)` 透传 `page`；`HomeViewModel` 维护 `currentPage / isLoadingMore / hasMore`，列表滑到倒数第 3 条自动请求下一页并 `distinctBy { id }` 追加；单页不足 20 条判定到底，底部显示「没有更多了」。
- 刷新/分页都按当前筛选条件走（有筛选走 discover，无筛选走热门榜），第一页仍沿用「默认筛选偏好」。

### 11. 影视分享卡片（Canvas 合成 + 系统分享）

- 入口：详情页海报右上角「分享」图标 + 底部「📤 生成分享卡片」按钮，两者都进 `DetailViewModel.generateShareCard()`。
- 合成：`ShareCardGenerator` 用软件 Canvas 画 1080×1440（3:4）竖版卡片 —— 海报由 Coil 加载（命中磁盘缓存）后 `BitmapShader` 居中裁剪 + 28px 圆角 + 半透明描边；标题/简介用 `StaticLayout` 自动换行并限制行数；配色为深色渐变底 + 顶部强调色渐变条 + 品牌水印，右下标注「数据来自 TMDB」。
- 线程：海报加载在 IO、绘制在 `Dispatchers.Default`，全程不占主线程；生成期间 `ShareCardOverlay` 显示 `CircularProgressIndicator` + 「正在生成分享卡片…」，并禁止返回键/点击外部关闭，避免半成品。
- 导出 1（系统分享）：卡片写入 `cacheDir/share/`，经 `FileProvider`（`${applicationId}.fileprovider` + `res/xml/file_paths.xml` 只暴露 `cache/share/`）生成 content:// URI，`ACTION_SEND + FLAG_GRANT_READ_URI_PERMISSION` 拉起系统分享面板 —— Android 10+ 分区存储下**无需任何存储权限**。
- 导出 2（保存相册）：`GallerySaver` 走 MediaStore（`Pictures/B8MovieTracker`，`IS_PENDING` 先占位后置 0）在后台写入；仅 Android 9 及以下才需要 `WRITE_EXTERNAL_STORAGE`（manifest 中已 `maxSdkVersion="28"`）。
- 权限降级：存储权限被拒时不阻断流程 —— Toast 提示「仍可通过「分享」发送卡片」，分享入口始终可用。
- 顺带修掉的稳定性问题：首页推荐流是网络请求，断网/服务异常时异常会冲出 `stateIn` 把 ViewModel 协程打挂（表现为启动即闪退），已在 `recommendedMovies` 链路加 `catch { emit(emptyList()) }` 兜底。

### 12. 桌面小组件（独立伴生模块 `:widget:p1`）

- 模块形态：**独立 APK**（`applicationId = com.b8.movietracker.widget.p1`），与主 App 同时安装、可单独 `:widget:p1:assembleDebug` 演示；模块自带演示页 `WidgetDemoActivity`（Launcher 入口），可实时预览两款组件、切换示例数据、手动刷新桌面。
- 两款组件（`AppWidgetProvider` + `RemoteViews`，未引入 Glance，保持模块零多余依赖）：
  - 小号 2×2：待映影片数量 + 「点击打开我的片单」一键入口；
  - 中号 4×3：标题栏（「即将上映」+ 总数 + 手动刷新）+ 3 条影片（海报 + 标题 + 「12月18日 上映」）+ 底部「在 App 中管理我的片单 ›」入口。
- 数据读取：主 App 暴露**只读 `ContentProvider`**（`MovieContentProvider`，authority `com.b8.movietracker.provider`，`readPermission = com.b8.movietracker.permission.READ_MOVIES`，`protectionLevel="normal"`），只允许查询 `movies` / `movies/upcoming` 路径与白名单列，写操作一律抛 `UnsupportedOperationException`；小组件经 `content://com.b8.movietracker.provider/movies/upcoming` 跨进程读取 —— 未安装主 App / 无权限 / 无数据分别显示三套空态文案，不会出现空白。
- 刷新与生命周期：刷新收敛到**唯一入口** `WidgetUpdater`（`Mutex` 串行，`goAsync()` 延长广播生命周期后切 IO 线程「读数据 → 并行下载海报 → `updateAppWidget`」）；`onUpdate / onEnabled` 触发刷新并按需登记定时任务，`onDisabled` 取消任务；开机时主 App 的 Provider 可能尚未就绪，读取失败会延迟 1.5s 重试一次。
- 定时刷新：`WidgetRefreshScheduler` 用 `WorkManager` 登记 6 小时一次的 `PeriodicWorkRequest`（`enqueueUniquePeriodicWork(..., KEEP)`，唯一任务名 `widget_periodic_refresh`），只读 Provider 重算待映列表，不做额外网络请求。
- 实时同步：主 App 每次写库（加入/移出想看、标记已看、编辑观影记录）后由 `WidgetSync` 向 `WidgetRefreshReceiver` 发送 `DATA_CHANGED` 显式广播，组件立即重读 Provider 刷新，无需等下一次定时任务。
- 一键刷新：小号与中号标题栏都有刷新图标，点击发 `ACTION_REFRESH` 显式广播立即拉取；同一入口也供演示页的「刷新桌面组件」使用。
- 点击跳转（DeepLink）：点击组件整体 / 底部入口 → `b8://mylist` 进入「我的片单」；点击单条影片 → `b8://detail/{movieId}` 直达详情页。主 App 侧 `AppNavHost` 用 `navDeepLink` 声明两条 deepLink，`MainActivity` 增加 `launchMode="singleTop"` + `onNewIntent` 处理（并用 `navigationRequest` 序号保证同一部影片连续点击也能再次跳转），App 已在后台时同样生效。
- 失败兜底：`WidgetCache` 把每次成功读到的数据快照存进 SharedPreferences；读取主 App 失败（未安装 / 无权限 / Provider 未就绪）时回退到上一次缓存并标注「缓存数据」，不崩溃、不空白。
- 渲染性能：`WidgetUpdater` 用「数据指纹（来源 + 数量 + 每部影片 id/上映日期）」去重，数据没变就不重复 `updateAppWidget`（避免反复传 Bitmap）；去重表只放内存、不持久化，`onUpdate` 与手动刷新始终强制推送，避免 launcher 重建后一直显示「Widget loading…」。
- 海报加载：模块内自建 `PosterLoader`（内存 `LruCache` + `cacheDir/widget_posters` 磁盘缓存 + 4s 超时），避免为一张缩略图引入 Coil 全套依赖；3 张海报并行下载，避免串行超时。

### 13. 全局 UI 优化与多端适配（设计系统 + 响应式布局）

- **设计令牌**：颜色集中在 `ui/theme/Color.kt`（浅色/深色双调色板 + `b8Colors()` 扩展语义色：rating / userRating / success / warning），尺寸集中在 `Dimens.kt`（`B8Spacing`：xxs→xxl；`B8Size`：海报、卡片、内容最大宽度等），排版与圆角在 `Type.kt` / `Shape.kt`。页面里不写 `Color(0x…)`、不写魔法 dp，深色模式只换调色板、不用改页面。
- **加载体验**：「加载中」不再是居中转圈，而是与真实布局同构的**骨架屏**——`Shimmer`（线性渐变扫光）+ `Skeletons`（首页列表 / 网格 / 推荐区 / 详情页 / 我的片单 / 搜索各有对应骨架），数据到达时布局不跳动。
- **三态收敛**：`ui/common/StateViews.kt` 统一 `LoadingView / EmptyView / ErrorView / StateScaffold`，空态用中性底色（不含「红牌警告」感），错误态才用 error 色；各页面只描述文案与动作。
- **按压反馈**：`Modifier.pressable` = 水波纹 + 按下缩放（0.96），整卡/整行可点区域统一，列表、海报、按钮行为一致。
- **共享元素转场**：`SharedElements.kt` + `posterModifier`，列表/推荐卡的海报在进入详情页时平滑放大为头图（`AnimatedContent`/`SharedTransitionLayout`），返回时收回。
- **响应式断点**：`WindowSize.kt` 提供 `WindowWidth.Compact / Medium / Expanded`。首页：竖屏单列列表 + 推荐横滑；平板/横屏网格多列；横屏短屏（`screenHeightDp < 500`）自动回退单列并隐藏推荐区，避免「一屏只看得到半张海报」；宽屏下列表限宽 `720dp` 居中。详情页横屏自动切为「左海报 + 右信息」双栏。
- **系统栏跟随主题**：`Theme.kt` 通过 `WindowCompat.getInsetsController` 让状态栏/导航栏图标与背景随 `ThemeMode` 切换（避免「App 深色 + 系统浅色」时的顶部白边）。
- **评分语义**：TMDB 对未上映影片返回 `vote_average = 0.0`，统一由 `RatingFormatter` 输出「暂无评分」，不再显示「★ 0.0」。
- **网络健壮性**：`RetryInterceptor` 对幂等 GET 的瞬时 IO 异常（SSL 握手被中断、DNS 抖动等）自动重试 2 次，用户不再因为一次抖动就看到整页错误。
- **搜索历史**：只记录「输入停稳 900ms 后的完整关键词」（与 300ms 出结果的流分离），不再攒下 "D"、"Du" 这类半截词。
- **详情页折叠头部（滚动进度直驱）**：竖屏详情页头图是「深色底 + 2:3 竖版海报」两层——底层纯深色竖向渐变（给状态栏、返回键提供可读的底，海报本体不被状态栏遮挡），上层严格 2:3 的海报，滚动时按 `BoxWithConstraints + 显式插值` 连续折叠成顶栏缩略图：`posterWidth = lerp(220dp, 48dp, p)`、`posterLeft = lerp((hero - w)/2, 72dp, p)`、`posterTop = lerp((hero - h)/2, 12dp, p)`，用 `offset + size` 摆放；进度直接映射为 `progress`（不跑动画协程），滚动与折叠共用一条时间线。只平移/改尺寸、不做 scale，避免文字被裁；折叠后期底图淡出、实底顶栏按 `barAlpha = (p-0.85)/0.15` 浮现，标题/评分用文字透明度淡入。折叠范围取「头图高度差 × 0.6」，一屏内收完。低配机型（`isLowRamDevice` 或核心数 ≤ 2）自动降级为静态头部 + 无共享元素转场。

### 14. 详情页动态取色与毛玻璃

- **Palette 取色**：`ui/theme/PosterPalette.kt` 用 AndroidX Palette API 从海报里取主色（vibrant）、辅助色（muted / light-vibrant）和暗色（dark-muted），再收敛成一组可用的 UI 颜色：主色压到 HSV V≈0.58（深色模式 0.66）、背景压到低饱和暗色、文字色按主色亮度自动选黑/白，避免「亮黄底配白字」这类不可读组合。
- **线程与开销**：取色在 `Dispatchers.Default` 上跑，只解码 180×270 的小图（`allowHardware(false)`，Palette 需要读像素），失败静默回退主题色；`DetailViewModel` 在详情数据到位后再触发一次取色，重载时取消上一次任务，首帧不等待取色。
- **动态配色**：状态栏区域铺海报暗色（折叠后过渡到顶栏实底）、头图背景用海报取色渐变、主按钮（想看）/图标/评分标签跟随主色或辅助色、正文区域只挂一层 10% 的取色渐变，保证浅色/深色模式下文字都清晰。
- **毛玻璃**：头图背景是「海报降采样到 24px 再放大到 480×720」的廉价高斯模糊（一次算好、绘制零成本），叠一层取色渐变遮罩；底部操作栏是悬浮的半透明取色底 + 1dp 高光描边 + 12dp 阴影，滚动内容从栏底透出。Compose 没有真正的背景模糊 API，逐帧 `RenderEffect` 开销太大，这里用半透明 + 描边近似（代码里有注释说明取舍）。
- **深色模式**：取色时读取 `Configuration.UI_MODE_NIGHT_MASK`，深色模式下降亮度、提饱和度，玻璃底自动切浅色文字。

### 15. 详情页信息补全（基本信息 / 演员 / 相似推荐）

- **一次请求拿全**：`getMovieDetail` 的 `append_to_response` 由 `credits,videos` 扩为 `credits,videos,similar`，TMDB 在同一次响应里带回演职员与相似影片，详情页不再额外发请求。
- **基本信息**：标题下新增 tagline（斜体、弱化）；评分行下方一行展示「片长 · 类型 · 导演」，片长由 `runtimeLabel()` 格式化为「2 小时 45 分钟」，类型取 `genres` 名称、导演取 `credits.crew` 中 `job=Director` 的第一位。
- **演员列表**：详情页「演员」区横滑展示前 12 位——圆形头像（`profileUrl` 走 w185）+ 姓名 + 饰演角色；无头像时用姓名首字占位，不会出现空圈。
- **相似推荐**：底部「相似推荐」横滑卡片（2:3 海报 + 标题 + 评分），点击压栈进入对应影片详情，返回可逐级回退。
- **模型分层**：新增 `domain/model/MovieDetail.kt`（`MovieDetail` + `CastMember`），`MovieRepository.getMovieDetail` 返回 `Flow<MovieDetail>`，UI 只消费聚合模型；`credits` / `similar` 缺失时各自退化为空列表，老数据与异常响应都不会让详情页崩掉。

### 16. 我的台词本（ML Kit 文字识别 + 台词海报）

- **定位**：独立「台词本」页（底部导航 5 个 Tab 之一），把「截图里打动你的一句话」变成可检索、可收藏、可分享的个人手账。
- **入口**：详情页操作区的「✎ 添加台词」直达（路由 `lines?addId=…` 会带上影片与海报，落页即弹出添加面板）；台词本页右下角 FAB 手动添加（先从片单里挑影片）。
- **识别链路**：`LineTextRecognizer` 用 ML Kit Text Recognition v2 中文模型（`text-recognition-chinese`，首次使用自动下载模型）；`InputImage.fromFilePath` 的读图在 `Dispatchers.IO`，识别由 ML Kit 自己的后台线程执行，UI 只接收状态变化——`AddLineUiState.Stage` 显式建模 `SOURCE → RECOGNIZING → EDITING`，识别期间显示进度文案，主线程不阻塞。
- **三条输入路径**：相册选图（系统 Photo Picker，**零存储权限**）、直接拍照（`TakePicture` + 临时文件，走 `FileProvider`）、手动输入（跳过识别直接编辑）。
- **权限降级不阻断**：相机权限被拒 → 弹「相机不可用」对话框，引导去设置开启，或直接「手动输入」；相册/相机拿到的图读取失败也只提示并落在编辑框，随时可以手写。识别结果可逐字修改，空台词不允许保存。
- **数据层**：Room `line_memos` 表（movieId / movieTitle / posterUrl / content / imagePath / createdAt，按 movieId、createdAt 建索引），数据库 **3→4** 迁移 `MIGRATION_3_4`；截图副本存 `filesDir/lines/`，避免相册 URI 授权过期后预览丢失。`LinesRepository` 只暴露 `Flow<List<LineMemo>>` + `suspend` 写方法。
- **列表能力**：按影片聚合的 `FilterChip` 筛选（带条数）+ 关键词搜索（片名/台词，内存过滤零延迟）+ 删除确认；空态区分「还没有台词」与「没有匹配结果」。列表沿用全局 `ListScrollPerf` 滑动暂停图片加载 + 骨架/空态组件。
- **台词海报**：`LineCardGenerator` 用 1080×1440 竖版 Canvas 合成——海报背景 + 柔焦 + 55% 黑蒙版 + 中心柔光，台词用 `StaticLayout` 按长度自适应字号（76→38）居中排布，配原生引号装饰、片名落款与品牌色；生成在 `Dispatchers.Default`，预览弹窗内可「保存到相册」（`GallerySaver` 走 MediaStore）或「分享」（`FileProvider` + `ACTION_SEND`，无需存储权限）。

### 17. 列表卡片重构与滚动动效（视差 / 入场 / 弹性边界）

- **统一卡片观感**：`MoviePosterCard` 与 `MovieListItem` 都改成 `Surface`（16dp 圆角 + 轻阴影 + 6dp 内边距 + tonal elevation 1dp），海报内层 12dp 圆角裁剪，列表里去掉了旧的 0.5dp 分割线，改成「悬浮卡片 + 8dp 间距」；尺寸令牌集中在 `B8Size.cardCornerRadius / cardPosterRadius / cardInset`。
- **图片淡入**：Coil 全局 `crossfade(150ms)` + `PosterImage` 的 `SubcomposeAsyncImage` 自带过渡，加载期间用骨架块占位，不闪白。
- **评分标签**：`RatingBadge` 用 `Brush.linearGradient` 做橙→浅橙渐变圆角底 + 文字 `Shadow`（黑 55%、3px 模糊）描边，亮/暗海报上都不糊；海报卡左下角紧凑版 6dp 圆角，列表行内紧凑版 6dp。
- **滚动视差**：`ui/components/CardMotion.kt` 让每张卡片通过 `onGloballyPositioned` 把自身在视口中的 `overflow`（0 完全可见 → 1 完全滑出）和 `centerFraction`（-1 顶部 / 0 中央 / 1 底部）写进 `CardMotion`；海报层 `cardParallax()` 按 `centerFraction` 反向平移 8%~12%，并把海报固定 `scale 1.10~1.12` 避免露边。
- **进出屏过渡**：`cardEntrance()` 用 `overflow` 驱动透明度（最多淡出 55%）与缩放（最多 0.94），跨屏时卡片「渐隐缩小」。
- **点击反馈**：复用 `Modifier.pressable`——`collectIsPressedAsState` + `animateFloatAsState` 按压缩放到 0.97 + `ripple()` 水波纹，弹簧参数 `DampingRatioMediumBouncy`。
- **弹性边界**：`rememberEdgeStretch()` 用 `NestedScrollConnection.onPostScroll` 把到边后剩余的拖动位移累积成 0~48px 的 `pull`，`graphicsLayer` 做 `translationY` + 轻微 `scaleY` 拉伸，`onPostFling` 用 `Spring.StiffnessLow` 弹回；只挂首页列表与网格。
- **性能**：所有动效都发生在 `graphicsLayer` 的绘制阶段（lambda 里读 state），滑动只触发重绘、不触发重组；`CardMotion` 是 `@Stable` 的 `MutableFloatState`，不引起 LazyList 项重组；没有额外动画协程，弹性回弹只在 fling 结束触发一次。

### 18. 骨架屏与三态视图升级（加载 / 空 / 错误）

- **骨架屏同构**：`ui/components/Skeletons.kt` 按真实布局重写——`HomeSkeleton`（推荐位 4 张卡片 + 两段列表行）、`MovieRowSkeleton`、`MovieGridSkeleton`、`DetailSkeleton`（头图底部 24dp 圆角 + 两颗胶囊按钮）、`MyListSkeleton`、`SearchSkeleton`（52dp 圆角搜索框）；骨架卡片用 `SkeletonCard`（Surface 16dp + 6dp 内边距 + 轻阴影），尺寸与真实卡片一致，加载完成不「跳版」。
- **扫光与降级**：`ShimmerBox / SkeletonLine / SkeletonBlock` 用水平渐变做扫光；列表滑动时（`LocalListScrolling`）自动切成静态底色，避免滚动中叠加无限动画掉帧；低配机型同样走静态底。
- **三态切换动画**：`UiStateView` 用 `AnimatedContent`（`fadeIn 240ms` / `fadeOut 180ms`，`contentKey` 按状态类型）在加载态、空态、错误态之间淡入淡出，不再「闪一下」。
- **状态插画**：`StateScaffold` 统一三态视觉——76dp 图标圆 + 128dp 径向渐晕底 + 呼吸动画（1.0→1.06 缩放），空态/错误态文案分行排版；错误态按钮改为「点击重试」胶囊，主题色随浅/深色自动切换。
- **覆盖范围**：首页（推荐 + 列表）、搜索结果、片单、「我的台词本」均使用对应骨架屏与 `UiStateView`；详情页用 `DetailSkeleton` 兜住首屏。

---

## 九、API Key 安全管理

```
local.properties（.gitignore 忽略）
  → buildConfigField → BuildConfig → ApiConfig → AuthInterceptor（附加 api_key）
```

密钥不进源码、不进 Git；换环境只改 `local.properties`。

---

## 十、迭代路线

- ✅ 阶段0：项目初始化（骨架 + 依赖 + 数据模型 + 网络封装）
- ✅ UI 层：四页面 + 导航 + ViewModel + 统一状态
- ✅ 网络对接 TMDB（safeApiCall / Mapper / Repository 拆分）
- ✅ Room 本地持久化（收藏写库，重启不丢）
- ✅ 图片缓存与加载优化
- ✅ 后台任务与上映提醒（阶段5：WorkManager + 通知）
- ✅ 预告片播放（TMDB 视频接口 + App 内 WebView 播放器，不再跳转）
- ✅ 高级筛选与搜索历史（FilterEngine + 类型/评分/年份/排序 + Room 历史）
- ✅ 观影记录与个人评分（评分/短评 + 想看/已看 Tab + 统计模块）
- ✅ 本地个性化推荐（RecommendEngine 标签加权算法）
- ✅ 设置中心与配置持久化（Jetpack DataStore：主题模式 / 提醒开关与时间 / 默认筛选 / 缓存清理）
- ✅ 首页下拉刷新 + 列表分页加载（滑到底部自动加载下一页）
- ✅ 影视分享卡片（Canvas 合成卡片 + 系统分享 / 保存相册，FileProvider + MediaStore）
- ✅ P1 桌面小组件（独立 `:widget:p1` 模块：双规格 RemoteViews + ContentProvider 只读共享 Room 片单）
- ✅ P1 小组件交互与自动刷新（`b8://` DeepLink 跳转、WorkManager 6 小时定时刷新、一键刷新、缓存兜底、渲染去重）
- ✅ 详情页信息补全（片长/类型/导演基本信息 + 演员横滑 + 相似推荐跳转）
- ✅ 全局 UI 优化与多端适配（设计令牌 + 骨架屏 + 三态视图 + 按压反馈 + 共享元素转场 + 响应式布局 + 深色模式打磨）
- ✅ 性能优化与内存泄漏治理（列表滑动暂停图片加载 + Coil 缓存分级 + 分享任务可取消 + 启动路径瘦身，见 [docs/performance.md](docs/performance.md)）
- ✅ 边界场景补全（断网错误态/恢复自动刷新、权限降级与去设置引导、数据解析与数据库容错、全局崩溃兜底、搜索输入限制，见 [docs/edge-cases.md](docs/edge-cases.md)）
- ✅ 品牌启动动画（1.1s Canvas 开场：环形描边 + 品牌标缩放 + 文案分层淡入，覆盖在真实界面上播放、不阻塞数据加载，可点击跳过，旋转/回前台不重播）
- ✅ 成就系统（独立规则引擎包 + 8 枚徽章 + 成就墙 + 解锁横幅/系统通知，见 [§十二](#十二成就系统achievementengine)）
- ⬜ 打磨（性能分析 / 单元测试 / 发布打包）

---

## 十一、性能与稳定性要点

完整说明与实测数据见 **[docs/performance.md](docs/performance.md)**，这里只列结论：

- **列表**：Compose 没有 RecyclerView，用「稳定 key + `@Immutable` + `contentType`」实现局部刷新与复用；
  滑动中通过 `LocalListScrolling` 暂停图片请求与骨架屏动画，停止后恢复（`ui/common/ScrollPerf.kt`）。
- **图片**：内存缓存 25%（低内存设备 15%）、磁盘 200MB、低内存设备 RGB_565、按组件尺寸解码。
- **内存**：分享卡片合成任务可取消（`shareJob` + `onCleared`），临时 PNG 24 小时自动清理。
- **启动**：提醒订阅（DataStore → WorkManager）推迟到首帧后 1.2s，不再抢首屏 CPU。
- **实测**：滑动结束后 Native Heap −28.6%、PSS −5.1%；模拟器帧率抖动过大，不作为结论依据。
- **边界场景**：断网错误态与恢复自动刷新、权限降级/永久拒绝引导去设置、非法数据与数据库异常兜底、
  全局崩溃处理器、搜索输入长度与控制字符过滤，实现与验证记录见 **[docs/edge-cases.md](docs/edge-cases.md)**。

---

## 十二、成就系统（AchievementEngine）

成就引擎作为**独立的领域包**与 UI、数据层解耦：规则是纯函数，不依赖 Compose / Room / Hilt；UI 只订阅 `AchievementTracker.unlocks`，数据层只提供快照（馆藏）。

### 目录结构

```
domain/achievement/
├── Achievement.kt          // 徽章模型（id/名称/描述/分类/图标）
├── AchievementCategory.kt  // 基础 / 数量 / 偏好 / 连续
├── AchievementCatalog.kt   // 8 枚徽章的规则表（条件用纯函数描述）
├── AchievementProgress.kt  // 单枚徽章进度与解锁状态
├── AchievementSnapshot.kt  // 判定输入快照（馆藏统计）
├── AchievementRules.kt     // 规则函数：achievements / snapshotOf / progressOf
├── AchievementState.kt     // 持久化状态：unlockedAt
├── AchievementEngine.kt    // 引擎：evaluate(snapshot, state) → 新解锁 + 快照
├── AchievementDao.kt       // Room 持久化（achievements 表）
└── AchievementTracker.kt   // 应用层编排：收集馆藏 → 判定 → 落库 → 通知/横幅

ui/achievement/
├── AchievementsScreen.kt       // 成就墙（分组徽章 + 进度 + 详情弹窗）
└── AchievementUnlockHost.kt    // 全局解锁横幅（排队展示，可点击查看）
```

### 徽章一览

| 徽章 | 维度 | 解锁条件 |
|---|---|---|
| 首次观影 | 基础 | 标记看过 ≥ 1 部 |
| 收藏家 | 基础 | 收藏 ≥ 10 部 |
| 影评人 | 基础 | 评分 ≥ 5 部 |
| 月度观影·三连 | 数量 | 当月标记看过 ≥ 3 部 |
| 月度观影·五连 | 数量 | 当月标记看过 ≥ 5 部 |
| 月度观影·十连 | 数量 | 当月标记看过 ≥ 10 部 |
| 科幻发烧友 | 偏好 | 看过电影中科幻类型 ≥ 3 部 |
| 高分品鉴师 | 偏好 | 评分 ≥ 3 部且平均分 > 8 |

### 触发与判定

- 触发点：新增/取消收藏、标记已看（含评分）、App 启动时补扫一次。
- 判定：`AchievementTracker` 收集 `AchievementSnapshot`（馆藏统计 + 观影记录），交给 `AchievementEngine.evaluate`，仅当**未解锁**且规则命中时写入解锁时间；已解锁记录不会被重复写入（幂等）。
- 解锁反馈：全局 `AchievementUnlockHost` 顶部横幅（多个解锁排队逐个展示，点击直达成就墙）+ 系统通知（渠道 `achievement_unlock`，通知权限被拒时静默降级，不影响判定）。
- 持久化：`achievements` 表随 Room 主库（`user_version = 5`）落盘，重启/升级不丢；`allowBackup=true` 使系统备份可覆盖重装场景。

### 测试

`app/src/test/java/com/b8/movietracker/domain/achievement/AchievementEngineTest.kt` 提供 10 个纯逻辑用例（解锁/重复拦截/月度阈值/偏好/连续天数/进度封顶/目录完整性），`./gradlew.bat :app:testDebugUnitTest` 全部通过。

## 十三、页内预告片播放器（WebView + JS 桥）

### 为什么不是 ExoPlayer

TMDB 只提供预告片的 YouTube `key`（`videos` 接口）。ExoPlayer 不能直接播 YouTube 页面，而官方 Android Player SDK 依赖 Google Play 服务且在部分国产机型上不可用、会显著增大包体。这里沿用 WebView 播放 `m.youtube.com/watch`，用 JS 读取 `<video>` 元素的 `currentTime / duration / buffered` 并下发 `play() / pause() / currentTime =`，播放能力来自 YouTube 官方页面本身，App 只负责外壳与自定义控制层。

### 三层结构

- `ui/player/TrailerPlayerState.kt`：持有 WebView 与轮询协程，对外暴露 `isReady / isPlaying / positionMs / durationMs / bufferedPct / hasError`；注入 CSS 隐藏 YouTube 自带的顶栏、推荐、评论、控制条，只留画面；`onPageFinished` 后执行一次 `play()` 与视频铺满脚本。`release()` 停加载、`about:blank`、`destroy()` 释放解码器。
- `ui/player/PlayerControls.kt`：自定义控制层——顶部毛玻璃条（返回、标题、全屏）、中央大播放/暂停（带缩放反馈）、两侧 10s 快退/快进、底部渐变进度条与时间。播放中 3s 无操作自动隐藏；拖动进度条按比例 seek。
- `ui/player/StickyTrailerPlayer.kt`：把 WebView 与控制器组合；`compact` 模式下按 `playerHeight / fullHeight` 用 `graphicsLayer` 等比缩放（用于对话框/小窗场景），`BackHandler` 在全屏时先退全屏。

### 详情页接入

- 竖屏详情页：播放时不再渲染海报头图，播放器（16:9 全宽）作为滚动内容的第一项，随正文一起滑走——**上下滑动只滚动、不缩放**，滑回顶部仍在原位；`headerHeight` 恒为播放器高度。
- 全屏：`requestedOrientation = SENSOR_LANDSCAPE` + 隐藏系统栏，另起一个铺满屏幕的全屏实例（WebView 无法跨容器复用，进出全屏会重新起播）。
- 宽屏（平板/横屏多栏）：沿用 `TrailerPlayerDialog` 对话框形态。

### 已知限制

- 播放能力依赖 YouTube 页面可访问；网络/地区受限时控制器会展示「去浏览器打开」兜底。
- 进度轮询 350ms（播放中）/ 1200ms（暂停），seek 后以本地时间为准，YouTube 缓冲时会有短暂回跳。

## 十四、多主题与渐变背景

### 四套完整色板（`domain/model/AppSettings.kt` + `ui/theme/Color.kt`）

| 主题 | 背景 | 主色 | 定位 |
|---|---|---|---|
| 默认浅色 `LIGHT` | `#FFF8F6` 暖白 | `#C6372F` 珍珠红 | 白天的默认方案 |
| 纯黑深色 `PURE_BLACK` | `#000000` 真黑 | `#FFB4A9` | OLED 省电，纯黑像素不发光 |
| 影院蓝 `CINEMA_BLUE` | `#070B12` 海军蓝 | `#9CCBFF` 冰蓝 | 暗场放映厅氛围 |
| 焦糖红 `CARAMEL_RED` | `#120B08` 暖棕 | `#FFB68F` 琥珀 | 夜间长时间浏览不刺眼 |

- 每套主题都是完整的 Material 3 `ColorScheme`（主色 / 辅助色 / 三级色 / 背景 / surface 五档 / 轮廓 / 错误色）+ `B8ExtraColors` 语义色，页面里不写死任何色值。
- **切换无闪烁**：`B8MovieTrackerTheme` 把目标色板的 26 个颜色做 340ms `animateColorAsState` 插值（`ui/theme/Theme.kt` 的 `animatedColorScheme`），只动颜色不动布局，且 `MainViewModel` 在首帧前就读完 DataStore——冷启动直接以目标主题渲染。
- **可访问性**：`app/src/test/.../ThemeContrastTest.kt` 用 WCAG 2.1 相对亮度公式校验四套主题：正文/次要文字 ≥ 4.5:1、主色与背景 ≥ 3:1、主按钮文字 ≥ 4.5:1、纯黑主题背景必须为 `#000000`（3 个用例全部通过）。
- 主题存 DataStore 的 `theme_mode` 键（沿用旧键名，旧值 `SYSTEM/LIGHT` → 默认浅色、`DARK` → 纯黑深色），重启自动生效。

### 设置页主题选择（`ui/settings/SettingsScreen.kt`）

- 每个主题一行：左侧四色小色卡（背景 / 主色 / 辅助色 / 文字色，用该主题自己的颜色画，未选中也能分辨），中间标题+描述，右侧单选。色卡边框用当前主题的 `outlineVariant`。

### 渐变背景与视差（`ui/common/Backdrop.kt`）

- 首页 / 我的页顶部一层 300dp 竖向渐变：主色 16% → 三级色 7% → 透明。
- 视差：`rememberParallaxOffset(listState)` 取首项滚出距离，背景按 `offset × 0.35` 反向位移，列表上滑时光晕慢慢跟上，形成层次而不抢内容。
- 开关：设置页「渐变背景」，存在 `gradient_background` 键；关掉后 `GradientBackdrop` 直接 return，**不组合任何渐变层**（零开销），`LocalGradientBackground` 全局下发。
- 性能取舍：渐变是单层 Brush 绘制、不参与重组；低配机可关掉省 GPU 合成开销。

## 十五、交互动效（`ui/common/MotionKit.kt`）

统一收口在一份动效令牌里：`B8Motion`（`Instant=120` / `Fast=220` / `Base=260` / `Slow=300` / `Stagger=40`），所有动画时长落在 200–300ms，只有点按反馈与粒子这种"瞬间"用 120–220ms。

| 交互 | 实现 | 时长 |
|---|---|---|
| 想看/收藏心形 | `HeartFavoriteButton`：`Animatable` + `keyframes` 心跳式弹跳（1 → 1.35 → 0.92 → 1）；收藏瞬间 Canvas 画 8 颗粒子沿圆周扩散淡出 | 300ms / 220ms |
| 星级评分 | `AnimatedStarRating`：5 颗星每颗 2 分，点第 N 颗时 1..N 逐颗延迟 `Stagger` 点亮，spring 弹出 + 透明度填充 | 220ms + 逐颗错峰 |
| 底部导航 | `AnimatedNavIcon`（spring 缩放到 1.15 + 上移 1dp）、`AnimatedNavLabel`（透明度 0.72 → 1、字重切 SemiBold） | 220ms |
| 页内 Tab（我的片单 想看/已看） | `AnimatedTabLabel`：缩放 0.9 → 1 + 透明度，只动绘制层不动基线 | 220ms |
| 区块入场 | `Modifier.sectionEntrance(index)`：详情页正文按"简介/演员/预告片/相似推荐"错峰从下 16dp 淡入滑入，**只改 alpha 与 translationY，不影响测量** | 260ms + 40ms 错峰 |
| 列表加载更多 | 首页 `LazyColumn`/`LazyGrid` 条目加 `Modifier.animateItem()`，新卡片滑入、位置变化平滑过渡 | 默认 spring |
| 轻提示 | `B8Toast` 替代系统 Toast：圆角 14dp、6dp 阴影、淡入 + 上移 8dp，2.2s 自动收起（`AppEvents.messages` 统一投递） | 220ms |

- **避坑记录**：最初用 `AnimatedVisibility` 包区块做入场，动画期间父容器高度被压成 0，相邻区块叠在一起（截图可见"剧情简介"压在正文上）。改成纯绘制层 `graphicsLayer` 后布局完全不变，问题消失——动效一律改绘制层，测量层保持稳定。
- 粒子/心形缩放都读 `Animatable.value` 在绘制期生效，不触发重组；首页 24 张卡滚动时无掉帧（`Modifier.animateItem` 由 LazyList 自己驱动）。
- 底部弹窗沿用 `ModalBottomSheet`：从底部滑入 + 半透明遮罩淡入，无需自绘。

## 十六、分支与协作约定

| 改动范围 | 落点分支 |
|---|---|
| 主 App（`app/` 模块：页面 / ViewModel / 数据层 / 主题 / 提醒 / 设置） | `main` |
| 桌面小组件（`widget/p1/` 模块及小组件强相关改动：Provider / Renderer / WidgetUpdater / WidgetSync / 组件侧 DeepLink） | `widget/p1-module` |

- 小组件阶段完成后合并回 `main`（最近一次合并：`e495afc`）。
- 主 App 与小组件同时改动时拆成两个提交，分别落在对应分支。
- 详细的环境与构建注意事项见 [`AGENTS.md`](AGENTS.md)。
