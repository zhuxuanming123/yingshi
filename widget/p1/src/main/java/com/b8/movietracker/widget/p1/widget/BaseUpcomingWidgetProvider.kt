package com.b8.movietracker.widget.p1.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.util.Log

/**
 * 两款组件共用的 Provider 基类：只负责「生命周期 → 触发一次刷新」。
 *
 * 生命周期（AppWidgetProvider 的回调都由 onReceive 分发）：
 *   - onEnabled   第一个实例被添加时调用一次 → 登记 6 小时定时刷新
 *   - onUpdate   添加后、系统 updatePeriodMillis（30 分钟）以及手动刷新时调用 → 立即刷新一次
 *   - onDeleted   删除某一实例时调用
 *   - onDisabled  最后一个实例被删除时调用 → 取消定时任务，节省电量
 *
 * 真正的「读数据 → 渲染 → 推送」在 [WidgetUpdater] 里，它保证串行 + 去重 + 缓存回退；
 * 这里只做调度，因此两款组件除了注册的 XML 不同，代码几乎可以共用。
 *
 * 线程模型：onUpdate 运行在主线程，而读 Provider + 下载海报是阻塞 IO，
 * 所以用 goAsync() 把广播的生命周期延长，再切到 IO 线程完成工作，最后 finish()。
 */
abstract class BaseUpcomingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // 每次收到更新都确保定时任务在（幂等，KEEP 不会重置周期）
        WidgetRefreshScheduler.ensureScheduled(context)
        refresh(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        Log.d(TAG, "${javaClass.simpleName} onEnabled：首个实例已添加，登记定时刷新")
        WidgetRefreshScheduler.ensureScheduled(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        Log.d(TAG, "${javaClass.simpleName} onDeleted：删除实例 ${appWidgetIds.joinToString()}")
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Log.d(TAG, "${javaClass.simpleName} onDisabled：已无实例，取消定时刷新")
        WidgetRefreshScheduler.cancel(context)
    }

    /**
     * 立即刷新（异步）。
     *
     * 注意必须由 onReceive 的调用栈进入（onUpdate 里），
     * 否则 goAsync() 拿不到有效的 PendingResult。
     */
    protected fun refresh(context: Context) {
        val pendingResult = goAsync()
        WidgetUpdater.refreshAsync(context) { pendingResult.finish() }
    }

    private companion object {
        const val TAG = "B8Widget"
    }
}