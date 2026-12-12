# AGENTS.md —— 协作约定（给人和 AI 看）

本文件描述本仓库的**分支约定**与环境注意事项，新增改动前请先读一遍。

## 一、分支约定（重要）

| 改动范围 | 落点分支 | 说明 |
|---|---|---|
| **主 App**（`app/` 模块） | `main` | 页面、ViewModel、领域/数据层、主题、通知、WorkManager 提醒、设置中心等 |
| **桌面小组件**（`widget/p1/` 模块，以及与小组件强相关的改动） | `widget/p1-module` | 小组件布局/Provider/Renderer/PosterLoader、`WidgetUpdater`、`WidgetRefreshScheduler`、`WidgetSync`、小组件专用 DeepLink 目标等 |

- 小组件阶段完成后，再把 `widget/p1-module` 合并回 `main`（合并过一次：`e495afc`）。
- 一次性同时改主 App 与小组件时：拆成两个提交，主 App 部分留 `main`，小组件部分走分支。
- 提交信息用中文、一句话说清「做了什么 + 为什么」，不要只写「update」。

## 二、构建与验证

仓库自带 Gradle Wrapper（Gradle 8.7，`gradlew.bat` 可跨机器复用；`distributionUrl` 指向腾讯镜像），Android Studio 直接 Sync 即可：

```powershell
cmd /c ".\gradlew.bat :app:assembleDebug --console=plain 2>&1"
```

也可用本机 Gradle 8.7 发行版（JDK 17+ 编译目标，本机 JDK 24）：

```powershell
cmd /c '"C:\Users\86137\.gradle\wrapper\dists\gradle-8.7-bin\af3un6e4ivqgjcdo5lfa5efog\gradle-8.7\bin\gradle.bat" :app:assembleDebug --console=plain 2>&1'
```

小组件模块单独构建：

```powershell
cmd /c '"...\gradle.bat" :widget:p1:assembleDebug --console=plain 2>&1'
```

每次都要求 `BUILD SUCCESSFUL`；提交前至少通过 `:app:assembleDebug`。

## 三、代码注意事项

- **改含中文的源码禁止用 PowerShell 写文件**（会把 UTF-8 当 GBK 重编码成乱码）。用编辑工具，或 Python：`io.open(path, encoding='utf-8', newline='')`。
- `TMDB_IMAGE_BASE_URL` 必须是 `https://image.tmdb.org/t/p/`（不带尺寸），尺寸由 `ApiConfig.ImageSize` 追加，否则海报 404。
- 模拟器联调临时改动（mock 服务地址、`network_security_config.xml` 明文放行）**提交前必须还原**。
- 小组件与主 App 通过 `MovieContentProvider` 跨进程只读共享，改动 Provider 列白名单时两边都要验证。
- 验证命令产物：`app/build/outputs/apk/debug/app-debug.apk`；模拟器 `emulator-5554`（adb：`C:\Users\86137\AppData\Local\Android\Sdk\platform-tools\adb.exe`）。