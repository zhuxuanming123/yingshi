package com.b8.movietracker.widget.p1.data

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * 小组件的「上次成功数据」本地缓存。
 *
 * 为什么需要：
 *   主 App 可能被用户强行停止、被卸载，或者 ContentProvider 在开机瞬间尚未就绪。
 *   如果此时组件直接显示空态，用户会误以为片单被清空了。
 *   因此每次成功读到数据就落一份快照，读取失败时回退到快照 ——
 *   「保留上次缓存数据，不崩溃、不空白」是这一层的核心职责。
 *
 * 存储：SharedPreferences + JSON（只有几条记录，不需要数据库）。
 * 线程：所有方法内部同步读写，调用方（WorkManager / goAsync 协程）已在后台线程。
 */
object WidgetCache {

    private const val TAG = "WidgetCache"
    private const val PREFS_NAME = "widget_data_cache"
    private const val KEY_SNAPSHOT = "snapshot"
    private const val KEY_SAVED_AT = "saved_at"

    /** 最多缓存这么多条，与小组件展示条数（3 条）留出余量 */
    private const val MAX_CACHED = 20

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 缓存一次成功读取的结果（空片单也会被缓存，用于区分「真的没有待映」与「读不到」） */
    fun save(context: Context, data: WidgetData) {
        if (data.source == Source.SAMPLE) return
        runCatching {
            val array = JSONArray()
            data.movies.take(MAX_CACHED).forEach { movie ->
                array.put(
                    JSONObject()
                        .put("id", movie.id)
                        .put("title", movie.title)
                        .put("posterUrl", movie.posterUrl ?: JSONObject.NULL)
                        .put("releaseDate", movie.releaseDate ?: JSONObject.NULL),
                )
            }
            val snapshot = JSONObject()
                .put("count", data.upcomingCount)
                .put("movies", array)
            prefs(context).edit()
                .putString(KEY_SNAPSHOT, snapshot.toString())
                .putLong(KEY_SAVED_AT, System.currentTimeMillis())
                .apply()
        }.onFailure { Log.w(TAG, "缓存待映片单失败", it) }
    }

    /** 读取上次成功的快照；没有缓存或缓存损坏时返回 null */
    fun load(context: Context): WidgetData? {
        val raw = prefs(context).getString(KEY_SNAPSHOT, null) ?: return null
        return runCatching {
            val snapshot = JSONObject(raw)
            val array = snapshot.optJSONArray("movies") ?: JSONArray()
            val movies = ArrayList<UpcomingMovie>(array.length())
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                movies += UpcomingMovie(
                    id = item.optLong("id"),
                    title = item.optString("title"),
                    posterUrl = if (item.isNull("posterUrl")) null else item.optString("posterUrl"),
                    releaseDate = if (item.isNull("releaseDate")) null else item.optString("releaseDate"),
                )
            }
            WidgetData(
                upcomingCount = snapshot.optInt("count", movies.size),
                movies = movies,
                source = Source.CACHED,
            )
        }.onFailure { Log.w(TAG, "读取缓存的待映片单失败", it) }.getOrNull()
    }

    /** 最后一次成功写入缓存的时间（演示页用来显示「数据更新于…」） */
    fun savedAt(context: Context): Long =
        prefs(context).getLong(KEY_SAVED_AT, 0L)
}