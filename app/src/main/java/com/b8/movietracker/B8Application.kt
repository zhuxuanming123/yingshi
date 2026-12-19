package com.b8.movietracker

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.b8.movietracker.data.achievement.AchievementTracker
import com.b8.movietracker.data.local.dao.MovieDao
import com.b8.movietracker.domain.repository.SettingsRepository
import com.b8.movietracker.sync.WidgetSync
import com.b8.movietracker.worker.ReleaseReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 应用入口 Application 类，四个职责：
 *   1. @HiltAndroidApp —— Hilt 依赖注入入口
 *   2. ImageLoaderFactory —— 配置全局 Coil 图片加载器（内存+磁盘缓存）
 *   3. Configuration.Provider —— 把 HiltWorkerFactory 交给 WorkManager，
 *      让 @HiltWorker 注解的 Worker 能被 Hilt 注入依赖（MovieDao / SettingsRepository）
 *   4. 配置订阅者 —— 监听 DataStore 里的「上映提醒」配置，
 *      设置一变就实时同步 WorkManager 周期任务（开启/关闭/改时间）
 */
@HiltAndroidApp
class B8Application : Application(), ImageLoaderFactory, Configuration.Provider {

    /** Hilt 提供的 Worker 工厂，用于创建 @HiltWorker 注解的 Worker */
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    /** 配置项仓库（DataStore） */
    @Inject
    lateinit var settingsRepository: SettingsRepository

    /** 成就规则引擎的运行时（订阅观影统计，异步判定解锁） */
    @Inject
    lateinit var achievementTracker: AchievementTracker

    /** 影片 DAO：用于订阅片单变化，变化后通知桌面小组件刷新 */
    @Inject
    lateinit var movieDao: MovieDao

    /** 应用级协程作用域：随进程存活，不需要手动取消 */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** WorkManager 配置：使用 Hilt 的 WorkerFactory，否则 @HiltWorker 无法注入 */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()

        // 全局崩溃兜底（边界场景任务 4）：
        // 任何未捕获异常先落日志、再友好提示并尝试重启，避免"点了没反应直接闪退"。
        // 必须在主线程消息循环跑起来之前安装，才能覆盖启动早期的崩溃。
        installCrashHandler()

        // 冷启动优化：提醒订阅不属于「首屏必需」路径。
        // 同步启动会立刻初始化 DataStore 读盘 + WorkManager（后者内部还要起线程池、
        // 读 SQLite、注册系统闹钟），实测占掉启动关键路径上百毫秒。
        // 推迟到首帧绘制之后再做，用户感知不到，任务也照常按配置调度。
        applicationScope.launch {
            delay(STARTUP_DEFER_MS)
            observeReminderSettings()
            // 成就校验同样是「非首屏必需」：跟提醒订阅一起推迟，启动后再订阅观影统计流。
            achievementTracker.start(applicationScope)
            // 片单变化 → 通知桌面小组件（独立 APK）刷新：
            // Room 的 Flow 在任意增删改后自动重发，这里统一兜住所有写入口
            //（详情页收藏/取消、片单页删除、标记已看…），避免每个 ViewModel 各广播一次。
            observeWidgetDataChanges()
        }
    }

    private companion object {
        /** 冷启动时把非关键初始化推迟这么久（首帧 + 首屏请求发出之后） */
        const val STARTUP_DEFER_MS = 1_200L

        /** 图片磁盘缓存上限：200MB */
        const val DISK_CACHE_BYTES = 200L * 1024 * 1024
    }

    /**
     * 订阅提醒配置，把「DataStore 里的配置」映射为「WorkManager 里的任务」。
     *
     * 三种情况：
     *   - 开关打开：按设定时间调度（首次用 KEEP，避免每次启动都重置计时；配置变化才重建）
     *   - 开关关闭：取消任务（配置仍然保留，下次打开还能恢复）
     *   - 时间修改：restart=true → CANCEL_AND_REENQUEUE，让新的 initialDelay 生效
     */
    /** 安装全局崩溃处理器（日志 + 友好提示 + 重启） */
    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(
            com.b8.movietracker.core.crash.CrashHandler(this, defaultHandler)
        )
    }

    private fun observeReminderSettings() {
        applicationScope.launch {
            var firstEmission = true
            settingsRepository.settings
                .map { settings ->
                    ReminderConfig(
                        enabled = settings.reminderEnabled,
                        hour = settings.reminderHour,
                        minute = settings.reminderMinute,
                    )
                }
                .distinctUntilChanged()
                .collect { config ->
                    if (config.enabled) {
                        ReleaseReminderScheduler.schedule(
                            context = this@B8Application,
                            hour = config.hour,
                            minute = config.minute,
                            restart = !firstEmission,
                        )
                    } else {
                        ReleaseReminderScheduler.cancel(this@B8Application)
                    }
                    firstEmission = false
                }
        }
    }

    /** 全局唯一的 Coil ImageLoader：Hilt 的 [com.b8.movietracker.di.ImageLoaderModule] 复用这一份 */
    val imageLoader: ImageLoader by lazy { buildImageLoader() }

    /**
     * 订阅片单表的任何变化（收藏 / 取消 / 标记已看 / 删除），
     * 变化后给桌面小组件发「数据已变更」广播，让小组件立即重绘。
     *
     * 用「表级 Flow + drop(1)」而不是在每个写入口里手写广播：
     *   - 首帧发射是订阅时的当前数据，不需要通知（drop(1)）
     *   - 任何写路径（包括以后新增的）都会被兜住，不会漏
     */
    private fun observeWidgetDataChanges() {
        applicationScope.launch {
            movieDao.getAllMovies()
                .drop(1)
                .collect {
                    WidgetSync.notifyDataChanged(this@B8Application)
                }
        }
    }

    override fun newImageLoader(): ImageLoader = imageLoader

    private fun buildImageLoader(): ImageLoader {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val lowRam = activityManager.isLowRamDevice

        // 内存缓存：普通设备占可用内存 25%，低内存设备降到 15%
        // （把剩下的预算留给 List 数据、Bitmap 峰值与 Compose 本身，避免 LMK 杀进程）
        val memoryCache = MemoryCache.Builder(this)
            .maxSizePercent(if (lowRam) 0.15 else 0.25)
            .build()
        // 磁盘缓存：200MB 封顶，Coil 内部按 LRU 淘汰，设置页的「缓存大小/一键清理」直接读它
        val diskCache = DiskCache.Builder()
            .directory(cacheDir.resolve("image_cache"))
            .maxSizeBytes(DISK_CACHE_BYTES)
            .build()
        return ImageLoader.Builder(this)
            .memoryCache(memoryCache)
            .diskCache(diskCache)
            // 淡入 150ms：比默认 100ms 稍长，避免列表滚动时大量图片「硬切」造成的闪烁感
            .crossfade(150)
            // 低内存设备用 RGB_565：每像素 2 字节（ARGB_8888 是 4 字节）。
            // 海报都是不透明 JPEG，视觉差异几乎不可见，但一张 500×750 的海报
            // 解码后内存从 ~1.4MB 降到 ~0.7MB，是最直接的抗 OOM 手段。
            .bitmapConfig(if (lowRam) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
            .build()
    }

    /** 提醒配置的"最小可比较单位"：只有开关或时间变化才会触发重新调度 */
    private data class ReminderConfig(
        val enabled: Boolean,
        val hour: Int,
        val minute: Int,
    )
}