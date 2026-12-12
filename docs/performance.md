# 性能优化与内存泄漏治理

> 阶段目标：列表滑动更顺、图片加载更省、页面销毁不留尾巴、冷启动更快。
> 本文记录**做了什么、为什么这么做、实测结果、以及哪些结论在模拟器上不可靠**。

---

## 一、列表优化（Compose 列表）

本项目 UI 全部是 Jetpack Compose，没有 `RecyclerView` / `ListAdapter` / `notifyDataSetChanged`（全仓 grep 命中 0）。
所以「DiffUtil 局部刷新 / 复用 ItemView」在 Compose 里的等价物是：

| 你的要求 | Compose 等价实现 | 本项目落点 |
|---|---|---|
| DiffUtil 局部刷新 | 稳定 `key` + 数据类 `equals` + 重组跳过 | `items(list, key = { it.id })`（原本就有）+ `@Immutable` 标注 |
| 复用 ItemView | 重组跳过（recomposition skipping） | `Movie` / `Genre` / `FilterCriteria` / `UiState` 标 `@Immutable` |
| 减少 inflate | `contentType` 让同类条目共用子组合 | 首页/我的/搜索的 LazyColumn、LazyGrid 全部补 `contentType` |
| 滑动暂停图片加载 | 滚动状态 → CompositionLocal → 占位图 | 新增 `ui/common/ScrollPerf.kt` |

### 1.1 滑动时暂停图片加载

新增 `app/src/main/java/com/b8/movietracker/ui/common/ScrollPerf.kt`：

- `ImageLoadGate`：一个全局 `StateFlow<Boolean>`，表示「当前有列表在滑动」；
- `LocalListScrolling`：CompositionLocal，把滚动状态下发给 `PosterImage`；
- `ListScrollPerf(LazyListState)` / `ListScrollPerf(LazyGridState)`：用 `derivedStateOf { isScrollInProgress }` 计算，`snapshotFlow` 同步到 gate，页面离开时 `DisposableEffect` 复位。

`PosterImage` 的行为变成：

```kotlin
val scrolling = LocalListScrolling.current
when {
    url.isNullOrBlank() -> 占位图
    scrolling && !loaded && !failed -> 占位图（不发起请求、不解码）
    else -> AsyncImage(...)   // 停止滑动后恢复
}
```

`Shimmer` 同理：滑动中改为静态底色，**停掉无限循环动画**（动画每帧都要跑，是列表滑动时最容易被忽略的耗电/掉帧来源）。

**代价**：慢速拖动时，新进入视口的条目在手指抬起前只显示占位图。这是有意的取舍——快速滑动（大多数场景）收益最大，慢速拖动时用户本来就在看已加载的内容。

### 1.2 稳定性标注

`Movie`、`Genre`、`FilterCriteria`、`UiState` 全部标 `@Immutable`，告诉 Compose 编译器「实例不可变、可以安全跳过重组」。
列表里成百上千个卡片，每次父级重组时靠它避免整片重绘。

> 注意：`Movie.genreIds: List<Int>`、`tags: List<String>` 是 `List`，Kotlin 的 `List` 接口本身不被 Compose 视为 stable；
> 这里标注 `@Immutable` 是**开发者承诺**——所有地方都只读、不原地修改，这一点在全项目成立（筛选/编辑都是 copy 出新实例）。

---

## 二、图片加载（Coil）

`B8Application.newImageLoader()`：

| 项 | 优化前 | 优化后 |
|---|---|---|
| 内存缓存 | 可用内存 25% | 普通设备 25% / 低内存设备 15% |
| 磁盘缓存 | 200MB | 200MB（抽成常量） |
| 像素格式 | ARGB_8888 | 低内存设备 RGB_565，其余 ARGB_8888 |
| 淡入 | 100ms | 150ms（减少滚动时图片「硬切」的闪烁感） |

**大图采样**：`AsyncImage` 默认按组件约束尺寸请求（Coil 会 decode 到目标尺寸，不会把原图整张解码进内存），
所以海报列表不会出现「一张 2000px 原图占 16MB」的情况；这一点原本就成立，本次没有改，但确认了没有 `size(Size.ORIGINAL)` 这类写法。

**RGB_565 的取舍**：TMDB 海报是 JPEG（不透明），没有 alpha；RGB_565 每像素 2 字节，内存直接减半，色带在照片上几乎不可见。
只在 `ActivityManager.isLowRamDevice` 的设备上启用，普通设备保持 ARGB_8888 的画质。

---

## 三、内存泄漏治理

逐项排查了 ViewModel / 协程 / 播放器 / 广播 / 静态引用：

| 检查项 | 结论 | 处理 |
|---|---|---|
| 静态 Context / Activity 引用 | 无（全仓 grep `companion object` + `Context` 无命中） | — |
| ViewModel 里的协程 | 全部用 `viewModelScope`，随 ViewModel 自动取消 | 保持 |
| Application 级协程 | `applicationScope`（SupervisorJob + Default），随进程存活，符合语义 | 加注释说明为什么不需要取消 |
| 分享卡片生成任务 | 原实现只 `viewModelScope.launch`，**取消预览/退出页面后仍会跑完大图合成** | 新增 `shareJob` 引用：关闭预览 `cancel()`、`onCleared()` 取消并清空 `ShareCardState`，生成中 `ensureActive()` 及时止损 |
| 分享卡片临时文件 | `cacheDir/share` 只增不减 | 新增 `ShareCardStore.prune()`：每次生成前清理 24 小时前的旧 PNG |
| 广播接收器 | 项目内无 `registerReceiver` | — |
| 播放器 | `PlayerManager` / `VideoPlayer` 是未接线的死代码（预告片走 `Intent` 打开 YouTube） | 不启用；若日后接线，注意其 Handler 10ms 轮询与 MediaPlayer 释放 |
| DataStore / Room / Coil 单例 | Hilt `@Singleton`，随进程存活，无泄漏 | 保持 |

---

## 四、启动优化

`B8Application.onCreate()` 里原本**同步**调用 `observeReminderSettings()`：订阅 DataStore 后立刻调度 WorkManager
（WorkManager 首次初始化要起线程池、读 SQLite、注册系统闹钟）。

改为：先返回，`applicationScope.launch { delay(1200); observeReminderSettings() }`。

- 提醒是「每天某个时刻」的任务，晚 1.2 秒调度对用户完全无感；
- 首帧和首屏请求期间不再和 WorkManager 初始化抢 CPU；
- Coil 的 `ImageLoader` 本来就是首次使用时才创建（`ImageLoaderFactory`），无需改动。

---

## 五、实测数据

环境：Pixel_4 AVD（`-gpu swiftshader_indirect -no-window`，软件渲染），Android 14，adb 直连；
网络经宿主代理（`adb reverse 7897`）。测量脚本见 `.tmp/perf_scroll.ps1`（不入库）。

**方法**：冷启动 → 等首屏数据 → `dumpsys gfxinfo reset` → 12 次慢速拖动（`input swipe ... 500ms`，每帧都有真实位移）
→ 读 `dumpsys gfxinfo`（帧数 / Janky / 百分位）与 `dumpsys meminfo`（PSS / Native / Java）。
两轮交替安装旧 APK 与优化 APK，避免环境漂移。

### 5.1 滑动帧

| 轮次 | 版本 | 帧数 | Janky 占比 | p50 | p90 | p99 |
|---|---|---|---|---|---|---|
| 第 1 轮 | 优化前 | 467 | 12.63% | 28ms | 44ms | 85ms |
| 第 1 轮 | 优化后 | 587 | 13.80% | 25ms | 53ms | 150ms |
| 第 2 轮 | 优化前 | 254 | 52.76% | 48ms | 117ms | 450ms |
| 第 2 轮 | 优化后 | 299 | 52.17% | 57ms | 109ms | 400ms |

### 5.2 内存（滑动结束后）

| 版本 | TOTAL PSS | Native Heap | Java Heap |
|---|---|---|---|
| 优化前（两次均值） | 129,445 KB | 52,834 KB | 17,444 KB |
| 优化后（两次均值） | 122,856 KB | 37,726 KB | 16,740 KB |
| 变化 | **−5.1%** | **−28.6%** | −4.0% |

### 5.3 冷启动（`am start -W`，各 3 次取中位数）

优化前 5,113 / 5,130ms，优化后 5,456 / 5,546ms —— 差异落在模拟器噪声内（同一模拟器跨轮次浮动可达 ±1s），
**不足以证明启动变快**，结论是「没有回退，收益在首帧后 CPU 让渡」。

### 5.4 怎么解读这组数据（重要）

1. **帧率数据在模拟器上不可靠**：同一版本两轮之间 Janky 可以从 12% 跳到 52%（宿主 CPU 负载、软件渲染、温度都影响），
   优化前后差值远小于轮次间差值，因此**不能宣称滑动帧率提升**。p50（25–57ms）基本由 swiftshader 软件合成决定。
2. **内存是硬指标、可复现**：Native Heap −28.6%、PSS −5.1%。Native 掉得多，主要来自
   ① 滚动中不发起新解码、② 低内存设备 RGB_565（模拟器非 lowRam，未触发）、③ 停止滚动后集中解码但总量不变——
   更可能是「同一时刻存活的 Bitmap 变少」。
3. 若要在真机上验证滑动帧率，用 `adb shell dumpsys gfxinfo <pkg> framestats` 或 Macrobenchmark + `FrameTimingMetric`，
   CI 里跑 10 轮取中位数。

---

## 六、后续可做

- **Baseline Profile**：用 Macrobenchmark 生成启动/滑动 profile，冷启动通常还能再快 15~30%，这是启动优化的下一站；
- **Paging 3**：首页现在是「一次拉一页」，条目多了之后 DiffUtil 的替代品应该是 Paging 的增量加载；
- **图片尺寸分级**：列表用 w342、网格用 w500、详情用 w780，现在统一走 `ApiConfig.ImageSize`，可以按组件细分；
- **真机帧率基线**：模拟器只用于功能验证，性能数据以真机为准。