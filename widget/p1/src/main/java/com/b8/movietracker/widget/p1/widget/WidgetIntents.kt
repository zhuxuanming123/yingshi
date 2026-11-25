package com.b8.movietracker.widget.p1.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.b8.movietracker.widget.p1.data.WidgetRepository
import com.b8.movietracker.widget.p1.ui.WidgetDemoActivity

/**
 * 小组件里的点击跳转（PendingIntent）集中管理。
 *
 * 三类入口：
 *   1. 点击组件整体 / 底部入口 → DeepLink `b8://mylist`，直接落到主 App 的「我的片单」；
 *   2. 点击单条影片 → DeepLink `b8://detail/{id}`，直接落到对应影片详情页；
 *   3. 点击刷新按钮 → 发一条显式广播给本模块的 [WidgetRefreshReceiver]，立即重读数据。
 *
 * 为什么用 DeepLink 而不是 extra：
 *   URI 形式的深链由 Navigation 组件的 navDeepLink 统一匹配，
 *   无论 App 是冷启动还是已在前台（singleTop + onNewIntent），都能落到正确页面；
 *   同时也让「b8://」可以被浏览器等外部环境直接打开。
 *
 * 主 App 未安装时一律降级到本模块的演示页，保证点击有反馈。
 */
object WidgetIntents {

    /** 与主 App MainActivity.EXTRA_MOVIE_ID 保持一致（保留给旧入口的兼容） */
    const val EXTRA_MOVIE_ID = "movie_id"

    /** 打开「我的片单」（与主 App Routes.DEEPLINK_MY_LIST 保持一致） */
    fun myList(context: Context): PendingIntent =
        openDeepLink(context, Uri.parse(MY_LIST_URI), REQUEST_CODE_MY_LIST)

    /** 打开指定影片详情（与主 App Routes.DEEPLINK_DETAIL 保持一致） */
    fun movieDetail(context: Context, movieId: Long): PendingIntent =
        openDeepLink(context, Uri.parse("$DETAIL_PREFIX$movieId"), detailRequestCode(movieId))

    /** 刷新按钮：显式广播给本模块的接收器，由它统一刷新两款组件 */
    fun refreshWidgets(context: Context): PendingIntent {
        val intent = Intent(context, WidgetRefreshReceiver::class.java)
            .setAction(WidgetRefreshReceiver.ACTION_REFRESH)
        return PendingIntent.getBroadcast(context, REQUEST_CODE_REFRESH, intent, pendingFlags())
    }

    /**
     * 构造「打开主 App 某个页面」的 PendingIntent。
     *
     * 用 ACTION_VIEW + 自定义 scheme，主 App 的 MainActivity 已声明对应的 intent-filter，
     * 因此系统会直接把它交给主 App（而不是让用户选浏览器）。
     */
    private fun openDeepLink(context: Context, uri: Uri, requestCode: Int): PendingIntent {
        if (!isMainAppInstalled(context)) return openDemoActivity(context, requestCode)

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            // 指定包名，避免弹「用哪个应用打开」的选择框
            setPackage(WidgetRepository.MAIN_PACKAGE)
            // 从 AppWidget 的 PendingIntent 启动 Activity 需要 NEW_TASK
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return PendingIntent.getActivity(context, requestCode, intent, pendingFlags())
    }

    private fun isMainAppInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage(WidgetRepository.MAIN_PACKAGE) != null

    /** 主 App 不存在时的兜底：打开本模块的演示页，至少能告诉用户发生了什么 */
    private fun openDemoActivity(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, WidgetDemoActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, requestCode, intent, pendingFlags())
    }

    /**
     * 每部影片要有独立的 requestCode，否则 PendingIntent 会被复用，
     * 点击不同条目都跳到同一部影片。
     */
    private fun detailRequestCode(movieId: Long): Int {
        val mixed = (movieId xor (movieId ushr 32)).toInt() and 0x7FFFFFFF
        return mixed % 1_000_000 + 2
    }

    private fun pendingFlags(): Int {
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags = flags or PendingIntent.FLAG_IMMUTABLE
        }
        return flags
    }

    private const val MY_LIST_URI = "b8://mylist"
    private const val DETAIL_PREFIX = "b8://detail/"

    private const val REQUEST_CODE_MY_LIST = 1
    private const val REQUEST_CODE_REFRESH = 1_001
}