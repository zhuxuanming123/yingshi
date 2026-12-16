package com.b8.movietracker.domain.model

import androidx.compose.runtime.Immutable

/**
 * 台词本条目（领域模型）。
 *
 * @param movieId 关联影片 id
 * @param movieTitle 影片标题（冗余存储，离线也能显示）
 * @param posterUrl 影片海报完整 URL
 * @param content 台词正文
 * @param imagePath 原截图文件名（应用私有目录），手动输入时为 null
 * @param createdAt 创建时间戳
 */
@Immutable
data class LineMemo(
    val id: Long = 0,
    val movieId: Long,
    val movieTitle: String,
    val posterUrl: String?,
    val content: String,
    val imagePath: String?,
    val createdAt: Long,
)