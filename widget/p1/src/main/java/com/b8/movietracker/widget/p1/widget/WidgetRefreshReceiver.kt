package com.b8.movietracker.widget.p1.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 小组件的「刷新」与「数据变更」统一入口。
 *
 * 两个 action：
 *   - [ACTION_REFRESH]：组件上的刷新按钮 / 演示页按钮触发；
 *   - [ACTION_DATA_CHANGED]：主 App 写库成功后发来的广播（片单/上映日期变了）。
 *
 * 为什么两件事放在一个接收器里：两者要做的事完全一样 —— 立即重读数据并刷新两款组件，
 * 合并后只需要一个 PendingIntent，也不会出现「只刷新了中号、小号还是旧数字」的情况。
 */
class WidgetRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_REFRESH && action != ACTION_DATA_CHANGED) return

        Log.d(TAG, "收到刷新请求：$action")
        // 广播默认在主线程回调，这里用 goAsync 延长生命周期，再切到 IO 线程刷新
        val pendingResult = goAsync()
        scope.launch {
            try {
                WidgetUpdater.refreshAll(context.applicationContext, force = true)
            } catch (t: Throwable) {
                Log.e(TAG, "刷新失败", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "B8Widget"

        /** 组件刷新按钮 / 演示页「刷新桌面组件」 */
        const val ACTION_REFRESH = "com.b8.movietracker.widget.p1.action.REFRESH"

        /** 主 App 数据变更（与主 App WidgetSync.ACTION_DATA_CHANGED 保持一致） */
        const val ACTION_DATA_CHANGED = "com.b8.movietracker.widget.p1.action.DATA_CHANGED"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}