# 边界场景兜底：实现与验证

课程要求「加载态 / 空态 / 错误态完整」。本文记录五类边界场景的落地方案、
关键代码位置与真机（模拟器 Android 17 / API 37）实测证据。

统一状态模型：`ui/common/UiState.kt` 的 `UiState.Loading / Success / Empty / Error`，
所有页面通过 `UiStateView` 渲染，错误态一律带「重试」按钮，空态带可操作文案。

---

## 一、网络场景

| 子项 | 实现 | 位置 |
|---|---|---|
| 无网络友好提示 + 重试 | `safeApiCall` 把 `IOException` 统一翻译为「网络连接失败，请检查网络后重试」；`Throwable.userMessage()` 在离线时优先给出「网络未连接，请检查网络后重试」 | `core/error/ErrorMessages.kt`、`data/remote/SafeApiCall.kt` |
| 网络恢复自动刷新 | `NetworkMonitor` 用 `ConnectivityManager.registerNetworkCallback` 暴露 `onlineChanges`；Home / Search / Detail 的 ViewModel 在「由离线转在线且当前是错误态」时自动重试（延迟 1.2s 等底层路由就绪） | `core/network/NetworkMonitor.kt`、各 ViewModel |
| 限流/服务端报错统一吐司、不崩溃 | 429/5xx 除返回错误态外，额外通过 `AppEvents.toast()` 投递一次性提示；`MovieTrackerApp` 统一收集 `AppEvents.messages` 弹 Toast | `SafeApiCall.kt`、`ui/navigation/AppNavHost.kt` |

实测（模拟器）：

```
# 断网冷启动
adb shell cmd connectivity airplane-mode enable && am force-stop && am start
→ 页面文案「网络连接失败，请检查网络后重试」+「重试」可点

# 恢复网络（不做任何点击）
adb shell cmd connectivity airplane-mode disable
→ 约 10s 内错误态自动消失、首屏数据自动加载（无需手动重试）
```

---

## 二、权限场景

| 子项 | 实现 |
|---|---|
| 通知权限（Android 13+） | 开启「上映提醒」前先申请 `POST_NOTIFICATIONS`；拒绝后开关不打开并在文案里说明「关闭后不再发送上映通知」，功能降级但 App 可用 |
| 通知权限永久拒绝 | 权限回调里用 `shouldShowRequestPermissionRationale` 判断：仍可弹窗 → Toast 提示再点一次；不可再弹 → 「通知权限已被拒绝」对话框，提供「去设置」直达系统应用详情页 |
| 存储权限（Android 10 以下保存分享图） | `GallerySaver.needsLegacyStoragePermission()` 判定；拒绝后仅提示，不影响「分享到其他应用」；永久拒绝同样弹「存储权限已被拒绝」对话框 + 去设置 |

公共组件：`ui/common/PermissionUi.kt`（`findActivity()` / `openAppSettings()` / `PermissionSettingsDialog`）。
文案见 `res/values/strings.xml` 的 `permission_open_settings`、`permission_later`。

实测：设置页打开提醒开关 → 系统权限弹窗 → 点「Don't allow」→ 出现「通知权限已被拒绝 / 暂不 / 去设置」对话框；
点「去设置」正确跳转 `com.android.settings` 应用详情页。

---

## 三、数据异常兜底

| 子项 | 实现 |
|---|---|
| 接口非法数据 | `MovieMapper` 返回可空对象：`id <= 0` 或标题为空直接丢弃（`mapNotNull`）；缺字段用 `orEmpty()`/默认值兜底，避免 Gson 把非空字段置 null 导致的 NPE |
| 接口空结果 | 空列表 → `UiState.Empty`，页面展示空态文案（如「没有找到相关影片」） |
| 解析异常 | `JsonSyntaxException` 统一翻译为「数据解析失败，请稍后重试」，不崩溃 |
| 数据库读写失败 | Room 读 Flow 失败 → `LocalDataException` → 错误态；写操作（收藏/已看/历史/设置）失败只弹 Toast，不中断交互 |

位置：`data/remote/MovieMapper.kt`、`data/repository/RoomFavoriteRepository.kt`、
`RoomSearchHistoryRepository.kt`、`DataStoreSettingsRepository.kt`、`core/error/LocalDataException.kt`。

---

## 四、全局异常捕获

`core/crash/CrashHandler.kt` 在 `B8Application.onCreate()` 最早期安装为默认 `UncaughtExceptionHandler`：

1. 崩溃信息写入 `files/crash/last_crash.txt`（时间 / 线程 / 机型 / 系统版本 / 异常 / 完整堆栈）；
2. Toast「应用出了点问题，已记录日志，正在重新打开…」，避免闪退无提示；
3. 1.2s 后重建 `MainActivity` 并结束进程；30 秒内二次崩溃判定为启动循环，不再重启，交还系统处理器。

实测（`adb shell am crash com.b8.movietracker`）：`files/crash/last_crash.txt` 生成，
内容含 `CrashedByAdbException` 堆栈，App 自动重启回首页。

---

## 五、输入边界

`SearchViewModel.onQueryChange()` 统一净化输入（键盘、粘贴、历史点选都会经过）：

- 长度截断到 60 字符（`MAX_QUERY_LENGTH`），超长时输入框下方提示「最多 60 个字符，超出部分已自动截断」；
- 过滤 `isISOControl()` 控制字符（换行、制表符等），防止 URL 参数异常；
- 关键词 `trim` 后为空不发请求、不写历史（空关键词会被 TMDB 当成「匹配全部」返回脏数据）。

实测：输入 80 个字符 → 输入框实际保留 60 个字符并显示截断提示，搜索正常返回「没有找到相关影片」空态，无崩溃。