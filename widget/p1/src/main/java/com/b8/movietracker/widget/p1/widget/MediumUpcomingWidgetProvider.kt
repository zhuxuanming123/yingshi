package com.b8.movietracker.widget.p1.widget

/**
 * 中号组件（4×3）：3 条即将上映（海报 + 标题 + 上映时间）。
 *
 * 渲染逻辑在 [WidgetRenderer.medium]，刷新调度在 [BaseUpcomingWidgetProvider]，
 * 手动刷新/数据变更广播由 [WidgetRefreshReceiver] 统一处理 —— 这里只做组件注册标记。
 */
class MediumUpcomingWidgetProvider : BaseUpcomingWidgetProvider()