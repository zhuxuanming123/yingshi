package com.b8.movietracker.sync

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * 主 App → 桌面小组件（独立 APK :widget:p1）的「数据已变更」通知。
 *
 * 为什么需要它：
 *   小组件的数据来自 ContentProvider 推送查询，但查询只在「系统要求刷新时」发生。
 *   用户在 App 里加入/移出片单后，桌面上的组件如果不刷新，就会一直显示旧数据。
 *   这里在写库成功后发一条显式广播，小组件收到后立即重读 Provider 并更新 RemoteViews，
 *   做到「上映日期/片单变更实时同步」。
 *
 * 安全与容错：
 *   - 只发显式广播（setComponent），不暴露成可被任意 App 触发的隐式 action；
 *   - 小组件 App 未安装时 sendBroadcast 会静默失败，用 runCatching 包住，绝不影响主流程。
 */
object WidgetSync {

    /** 小组件独立 APK 的包名（跨 APK 契约，与 widget/p1/build.gradle.kts 保持一致） */
    const val WIDGET_PACKAGE = "com.b8.movietracker.widget.p1"

    /** 小组件侧约定的「数据变更」action */
    const val ACTION_DATA_CHANGED = "com.b8.movietracker.widget.p1.action.DATA_CHANGED"

    private const val TAG = "WidgetSync"

    /**
     * 小组件模块的刷新接收器类名。
     * 只发一条广播给它：它内部会同时刷新小号与中号两款组件，
     * 比逐个通知 Provider 更省事，也不会出现「一款刷新了、另一款还是旧数据」。
     */
    private const val RECEIVER_CLASS = "$WIDGET_PACKAGE.widget.WidgetRefreshReceiver"

    /**
     * 通知桌面小组件数据已变更。
     * 在 Room 写入（加入/移除想看、标记已看、编辑观影记录）之后调用。
     */
    fun notifyDataChanged(context: Context) {
        val appContext = context.applicationContext ?: context
        runCatching {
            val intent = Intent(ACTION_DATA_CHANGED)
                .setComponent(ComponentName(WIDGET_PACKAGE, RECEIVER_CLASS))
            appContext.sendBroadcast(intent)
        }.onFailure { error ->
            // 小组件未安装 / 权限未授予：属于正常情况，仅记录日志
            Log.w(TAG, "通知小组件刷新失败（可能未安装小组件 APK）", error)
        }
    }
}