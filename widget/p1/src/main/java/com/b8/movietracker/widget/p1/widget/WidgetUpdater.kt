package com.b8.movietracker.widget.p1.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.b8.movietracker.widget.p1.data.Source
import com.b8.movietracker.widget.p1.data.WidgetCache
import com.b8.movietracker.widget.p1.data.WidgetData
import com.b8.movietracker.widget.p1.data.WidgetRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * 组件刷新中枢：读数据 → 渲染 → 推送 RemoteViews。
 *
 * 之所以单独抽出来，是因为刷新有三个触发源（系统 onUpdate、刷新按钮广播、
 * WorkManager 定时任务），都走同一段逻辑才能保证：
 *   1. **串行**：Mutex 保证同一时刻只有一次刷新，避免连续点击造成重复渲染；
 *   2. **去重**：数据内容（来源 + 数量 + 每条 id/上映时间）没变时直接跳过 updateAppWidget，
 *      不重复往桌面进程传 Bitmap（这是 RemoteViews 最贵的开销）；
 *   3. **容错**：读取失败时 [WidgetRepository] 会回退缓存，这里再补一次短暂重试，
 *      应付「开机时 Provider 还没就绪」的时序问题。
 */
object WidgetUpdater {

    private const val TAG = "B8Widget"
    private const val RETRY_DELAY_MS = 1_500L

    /** 刷新串行锁：避免「点刷新 + 定时任务 + 系统 onUpdate」同时跑三遍渲染 */
    private val mutex = Mutex()

    /**
     * 上一次推送的指纹（按 widgetId）。
     *
     * 注意：**只在内存里记**，不要持久化。持久化的指纹会在下面两种情况里把推送挡掉：
     *   1. 桌面（launcher）被杀后重建实例，会重新走 onUpdate 要一次数据；
     *   2. 组件进程被系统回收后重建，内存里的视图已经没了。
     * 两种情况如果只比对持久化指纹，就会「数据没变 → 跳过推送」，桌面一直停在
     * 「Widget loading…」或上一次的旧渲染上。所以去重只用于同一次进程存活期内
     * 的连点/重复刷新，并且 [force] 为 true 的调用（onUpdate、刷新按钮）永远推送。
     */
    private val lastPushed = ConcurrentHashMap<Int, String>()

    /** 对外异步入口：广播/按钮等不允许挂起的地方用它 */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 异步刷新，结束后回调（配合 goAsync 的 PendingResult.finish()） */
    fun refreshAsync(
        context: Context,
        force: Boolean = true,
        onFinished: () -> Unit = {},
    ) {
        val appContext = context.applicationContext ?: context
        scope.launch {
            try {
                refreshAll(appContext, force)
            } catch (t: Throwable) {
                Log.e(TAG, "刷新小组件失败", t)
            } finally {
                onFinished()
            }
        }
    }

    /** 同步刷新（挂起函数，供 WorkManager / 演示页直接调用） */
    suspend fun refreshAll(context: Context, force: Boolean = false): WidgetData = mutex.withLock {
        var data = WidgetRepository.load(context)

        // 主 App 的 ContentProvider 在开机瞬间可能还没就绪，且没有缓存可用时，
        // 稍等片刻再读一次，避免桌面停在「未检测到主应用数据」。
        if (data.source == Source.UNAVAILABLE && WidgetCache.load(context) == null) {
            delay(RETRY_DELAY_MS)
            data = WidgetRepository.load(context)
        }

        val manager = AppWidgetManager.getInstance(context)
        updateSmall(context, manager, data, force)
        updateMedium(context, manager, data, force)
        data
    }

    // ------------------------------------------------------------------
    // 小号组件
    // ------------------------------------------------------------------
    private fun updateSmall(
        context: Context,
        manager: AppWidgetManager,
        data: WidgetData,
        force: Boolean,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, SmallUpcomingWidgetProvider::class.java))
        if (ids.isEmpty()) return

        // 小号只显示数量，海报变化与它无关，指纹更小
        val signature = "${signatureOf(data)}|${pageOf(data)}"
        val targets = ids.filter { force || lastPushed[it] != signature }
        if (targets.isEmpty()) return

        val views = WidgetRenderer.small(context, data)
        targets.forEach {
            manager.updateAppWidget(it, views)
            lastPushed[it] = signature
        }
    }

    // ------------------------------------------------------------------
    // 中号组件
    // ------------------------------------------------------------------
    private suspend fun updateMedium(
        context: Context,
        manager: AppWidgetManager,
        data: WidgetData,
        force: Boolean,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, MediumUpcomingWidgetProvider::class.java))
        if (ids.isEmpty()) return

        val signature = signatureOf(data)
        val targets = ids.filter { force || lastPushed[it] != signature }
        if (targets.isEmpty()) return

        // 渲染（含海报下载）放在锁内：海报有内存/磁盘缓存，重复刷新命中缓存即可
        val views = WidgetRenderer.medium(context, data)
        targets.forEach {
            manager.updateAppWidget(it, views)
            lastPushed[it] = signature
        }
    }

    /** 数据指纹：来源 + 数量 + 每条影片的 id/上映时间，任何一项变化都要重渲染 */
    private fun signatureOf(data: WidgetData): String = buildString {
        append(data.source.name).append('#').append(data.upcomingCount)
        data.movies.forEach { movie ->
            append('|').append(movie.id).append(':').append(movie.releaseDate)
        }
    }

    /** 小号只展示数量，海报变化与它无关，单独给个更小的指纹 */
    private fun pageOf(data: WidgetData): String = data.movies.take(3).joinToString { it.id.toString() }

}