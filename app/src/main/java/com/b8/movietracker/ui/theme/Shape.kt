package com.b8.movietracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// ============================================================
// B8 圆角规范
//
// 统一用 5 档，页面里不再出现 RoundedCornerShape(3.dp) 这类随手值：
//   extraSmall 8  → 小标签、Chip、海报缩略图
//   small      12 → 列表卡片、输入框
//   medium     16 → 常规卡片、弹窗
//   large      20 → 底部弹层
//   extraLarge 28 → 设置页大卡片、分享预览
// ============================================================

val B8Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)