package com.b8.movietracker.data.achievement

import android.content.Context
import com.b8.movietracker.data.local.dao.MovieDao
import com.b8.movietracker.data.local.entity.MovieEntity
import com.b8.movietracker.domain.achievement.Achievement
import com.b8.movietracker.domain.achievement.AchievementContext
import com.b8.movietracker.domain.achievement.AchievementEngine
import com.b8.movietracker.domain.repository.AchievementRepository
import com.b8.movietracker.notification.NotificationHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 成就追踪器：把「电影表的变化」翻译成「成就解锁事件」。
 *
 * 解耦关系：
 *   - 规则判定全部委托给 [AchievementEngine]（纯 Kotlin，无 Android 依赖）；
 *   - 本类只负责「聚合快照 → 调引擎 → 落库 → 广播/通知」，属于数据层编排；
 *   - UI 通过 [stats] 与 [AchievementRepository] 读取，不直接依赖本类内部逻辑。
 *
 * 触发方式：订阅 [MovieDao.getAllMovies] 的 Flow。新增观影记录、修改评分、
 * 新增/取消收藏都会让 Flow 重新发射，从而自动触发一次异步判定，
 * 不需要在各个 ViewModel 里散落调用（也覆盖了小组件/其他地方改库的情况）。
 */
@Singleton
class AchievementTracker @Inject constructor(
    private val movieDao: MovieDao,
    private val achievementRepository: AchievementRepository,
    @ApplicationContext private val context: Context,
) {

    private val engine = AchievementEngine()

    /** 解锁事件（UI 做动画提示用） */
    private val _unlocks = MutableSharedFlow<Achievement>(extraBufferCapacity = 8)
    val unlocks: SharedFlow<Achievement> = _unlocks.asSharedFlow()

    /** 实时用户画像快照（成就墙的进度展示用） */
    val stats: Flow<AchievementContext> =
        movieDao.getAllMovies().map { entities -> buildContext(entities) }

    /** 在应用级作用域里启动追踪（Application 调用一次） */
    fun start(scope: CoroutineScope) {
        scope.launch {
            stats.collect { snapshot -> unlockIfNeeded(snapshot) }
        }
    }

    /**
     * 立即判定一次（供测试/调试或手动刷新使用）。
     *
     * @return 本次新解锁的成就
     */
    suspend fun checkNow(): List<Achievement> =
        unlockIfNeeded(buildContext(movieDao.getAllMovies().first()))

    private suspend fun unlockIfNeeded(snapshot: AchievementContext): List<Achievement> {
        val unlocked = achievementRepository.unlockedIds()
        val newly = engine.newlyUnlocked(snapshot, unlocked)
        if (newly.isEmpty()) return emptyList()

        val now = System.currentTimeMillis()
        val confirmed = newly.filter { achievement ->
            achievementRepository.unlock(achievement.id, now)
        }
        confirmed.forEach { achievement ->
            _unlocks.tryEmit(achievement)
            // 通知可能因权限被拒而抛 SecurityException：成就已经落库，
            // 不能因为一条通知把整个追踪协程（及后续成就判定）带崩。
            runCatching { NotificationHelper.showAchievementUnlocked(context, achievement) }
        }
        return confirmed
    }

    /** 把电影表快照聚合成引擎需要的画像 */
    private fun buildContext(entities: List<MovieEntity>): AchievementContext {
        val now = Calendar.getInstance()
        val watched = entities.filter { it.watchStatus == MovieEntity.STATUS_WATCHED }
        val rated = watched.filter { (it.userRating ?: 0.0) > 0.0 }

        val monthCount = watched.count { entity ->
            val date = entity.watchedDate ?: return@count false
            val calendar = Calendar.getInstance().apply { timeInMillis = date }
            calendar.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                calendar.get(Calendar.MONTH) == now.get(Calendar.MONTH)
        }

        val genreCounts = HashMap<Long, Int>()
        watched.forEach { entity ->
            entity.genreIds
                ?.split(',')
                ?.mapNotNull { it.trim().toLongOrNull() }
                ?.forEach { genreId -> genreCounts[genreId] = (genreCounts[genreId] ?: 0) + 1 }
        }

        return AchievementContext(
            totalWatched = watched.size,
            totalFavorites = entities.size,
            totalRated = rated.size,
            currentMonthWatched = monthCount,
            genreWatchCounts = genreCounts,
            averageUserRating = if (rated.isEmpty()) 0.0 else rated.sumOf {
                it.userRating ?: 0.0
            } / rated.size,
            longestWatchStreak = longestStreak(watched.mapNotNull { it.watchedDate }),
        )
    }

    /**
     * 计算历史最长连续打卡天数。
     *
     * 用 Calendar 取「本地年月日」再转成连续序号：项目未开启脱糖，
     * minSdk 24 上不能直接用 java.time，所以这里用纯整数算法。
     */
    private fun longestStreak(timestamps: List<Long>): Int {
        if (timestamps.isEmpty()) return 0
        val days = timestamps.map { millis ->
            val calendar = Calendar.getInstance().apply { timeInMillis = millis }
            civilDayNumber(
                year = calendar.get(Calendar.YEAR),
                month = calendar.get(Calendar.MONTH) + 1,
                day = calendar.get(Calendar.DAY_OF_MONTH),
            )
        }.distinct().sorted()

        var best = 1
        var current = 1
        for (index in 1 until days.size) {
            if (days[index] - days[index - 1] == 1L) {
                current += 1
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    /** 公历年月日 → 连续天数序号（Howard Hinnant 的 civil_from_days 逆算法） */
    private fun civilDayNumber(year: Int, month: Int, day: Int): Long {
        var y = year
        y -= if (month <= 2) 1 else 0
        val era = (if (y >= 0) y else y - 399) / 400
        val yearOfEra = y - era * 400
        val dayOfYear = (153 * (month + (if (month > 2) -3 else 9)) + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        return era * 146097L + dayOfEra - 719468L
    }
}