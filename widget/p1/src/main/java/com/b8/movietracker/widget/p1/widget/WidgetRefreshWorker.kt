package com.b8.movietracker.widget.p1.widget

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * 小组件的定时刷新任务：每 6 小时重读一次主 App 片单并更新桌面。
 *
 * 为什么用 WorkManager 而不是让组件自己 updatePeriodMillis：
 *   updatePeriodMillis 最小间隔是 30 分钟、且由系统按电池策略调度，无法指定 6 小时；
 *   WorkManager 可以精确指定周期、随应用卸载自动取消，也能在失败时按退避重试。
 *   组件自己的 updatePeriodMillis 仍保留（30 分钟）作为「系统层面兜底」，
 *   两者互不冲突：重复刷新会被 [WidgetUpdater] 的指纹去重挡掉。
 */
class WidgetRefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val data = WidgetUpdater.refreshAll(applicationContext, force = false)
            Log.d(TAG, "定时刷新完成：${data.source} / ${data.upcomingCount} 部待映")
            Result.success()
        } catch (t: Throwable) {
            // 读不到数据时保留缓存展示，本身不算失败；只有异常才交给 WorkManager 退避重试
            Log.e(TAG, "定时刷新失败", t)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "B8Widget"

        /** 唯一任务名：重复 enqueue 不会产生多个周期任务 */
        const val WORK_NAME = "widget_periodic_refresh"

        /** 刷新周期：6 小时（任务要求） */
        const val INTERVAL_HOURS = 6L

        /** 构建周期任务（供调度器复用） */
        fun buildRequest(): PeriodicWorkRequest =
            PeriodicWorkRequestBuilder<WidgetRefreshWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .build()
    }
}

/**
 * 定时任务的调度与取消。
 *
 * 调度时机：组件被添加到桌面（onEnabled）或有实例存活时（onUpdate，幂等）；
 * 取消时机：最后一个实例被删除（onDisabled），避免没有组件时还在后台跑任务。
 */
object WidgetRefreshScheduler {

    private const val TAG = "B8Widget"

    /** 确保周期任务已登记；KEEP 策略保证不会重置已有的下一次执行时间 */
    fun ensureScheduled(context: Context) {
        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WidgetRefreshWorker.WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                WidgetRefreshWorker.buildRequest(),
            )
            Log.d(TAG, "已登记每 ${WidgetRefreshWorker.INTERVAL_HOURS} 小时的组件刷新任务")
        }.onFailure { Log.w(TAG, "登记定时刷新失败（WorkManager 未初始化？）", it) }
    }

    /** 最后一个组件被移除时调用 */
    fun cancel(context: Context) {
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(WidgetRefreshWorker.WORK_NAME)
            Log.d(TAG, "已取消定时刷新任务")
        }.onFailure { Log.w(TAG, "取消定时刷新失败", it) }
    }
}