package com.b8.movietracker.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 台词本条目（Room 表 `line_memos`）。
 *
 * 为什么把影片标题/海报冗余存一遍：
 * - 台词本列表要在离线/无网时也能显示影片名与封面，不依赖 TMDB 再查一次；
 * - 影片详情来自网络，若只存 movieId，断网后整页都渲染不出来。
 * 冗余字段的代价只是几个字符串，换来的是「本地数据自洽」。
 *
 * @param imagePath 台词截图在应用私有目录（filesDir/lines）下的文件名；手动输入时为空
 */
@Entity(
    tableName = "line_memos",
    indices = [Index("movieId"), Index("createdAt")],
)
data class LineMemoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** 关联影片的 TMDB id */
    @ColumnInfo(name = "movieId")
    val movieId: Long,

    @ColumnInfo(name = "movieTitle")
    val movieTitle: String,

    /** 海报完整 URL（已拼好尺寸），可为空 */
    @ColumnInfo(name = "posterUrl")
    val posterUrl: String?,

    /** 台词正文（OCR 识别后允许人工修正） */
    @ColumnInfo(name = "content")
    val content: String,

    /** 原始截图文件名（私有目录），手动输入时为 null */
    @ColumnInfo(name = "imagePath")
    val imagePath: String?,

    /** 创建时间戳（毫秒），列表按它倒序 */
    @ColumnInfo(name = "createdAt")
    val createdAt: Long,
)