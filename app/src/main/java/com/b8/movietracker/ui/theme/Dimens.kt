package com.b8.movietracker.ui.theme

import androidx.compose.ui.unit.dp

// ============================================================
// B8 尺寸规范
//
// 4dp 基准网格：所有间距都从这里取，避免 10dp/13dp 这类随手值导致
// 页面之间「看起来差不多但就是不对齐」。
// ============================================================

object B8Spacing {
    /** 4dp：图标与文字的内联间距 */
    val xxs = 4.dp

    /** 8dp：紧密元素之间 */
    val xs = 8.dp

    /** 12dp：列表项内部 */
    val sm = 12.dp

    /** 16dp：页面水平边距、卡片内边距 */
    val md = 16.dp

    /** 24dp：区块之间 */
    val lg = 24.dp

    /** 32dp：大区块/空态上下留白 */
    val xl = 32.dp

    /** 48dp：页面顶部首屏留白 */
    val xxl = 48.dp
}

object B8Size {
    /** 列表项海报 */
    val listPosterWidth = 82.dp
    val listPosterHeight = 122.dp

    /** 推荐横滑卡片 */
    val recommendCardWidth = 108.dp
    val recommendCardHeight = 162.dp

    /** 详情页「相似推荐」卡片（比首页推荐略窄，避免一屏只放得下两张） */
    val similarCardWidth = 96.dp
    val similarCardHeight = 144.dp

    /** 详情页海报（竖屏） */
    val detailPosterHeight = 340.dp

    /** 详情页顶部头图区域高度（竖屏，海报居中悬浮） */
    val detailHeroHeight = 330.dp

    /** 详情页头图里海报卡片宽度（保持 2:3 竖版比例，不裁切） */
    val detailHeroPosterWidth = 196.dp

    /** 详情页海报（横屏/平板左栏） */
    val detailPosterWidthLarge = 260.dp
    val detailPosterHeightLarge = 390.dp

    /** 列表卡片：外层圆角 */
    val cardCornerRadius = 16.dp

    /** 列表卡片：内层海报圆角 */
    val cardPosterRadius = 12.dp

    /** 卡片内边距（海报到卡片边缘） */
    val cardInset = 6.dp

    /** 触控目标最小尺寸 */
    val minTouchTarget = 48.dp

    /** 平板/横屏下正文最大宽度，避免一行文字过长 */
    val contentMaxWidth = 720.dp

    /** 设置页等表单页最大宽度 */
    val formMaxWidth = 640.dp
}

/**
 * 响应式断点（与 Material3 WindowSizeClass 一致）：
 *   Compact  < 600dp  → 手机竖屏
 *   Medium   600~839  → 手机横屏 / 小折叠展开
 *   Expanded ≥ 840dp  → 平板
 */
object B8Breakpoint {
    const val MEDIUM_WIDTH = 600
    const val EXPANDED_WIDTH = 840
}