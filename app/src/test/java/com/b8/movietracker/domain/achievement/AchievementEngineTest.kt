package com.b8.movietracker.domain.achievement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 规则引擎纯单元测试：不依赖 Android / Room / Compose。
 *
 * 覆盖：触发条件、重复解锁拦截、进度计算、偏好类与连续类的边界。
 */
class AchievementEngineTest {

    private val engine = AchievementEngine()

    private fun context(
        totalWatched: Int = 0,
        totalFavorites: Int = 0,
        totalRated: Int = 0,
        currentMonthWatched: Int = 0,
        genreWatchCounts: Map<Long, Int> = emptyMap(),
        averageUserRating: Double = 0.0,
        longestWatchStreak: Int = 0,
    ) = AchievementContext(
        totalWatched = totalWatched,
        totalFavorites = totalFavorites,
        totalRated = totalRated,
        currentMonthWatched = currentMonthWatched,
        genreWatchCounts = genreWatchCounts,
        averageUserRating = averageUserRating,
        longestWatchStreak = longestWatchStreak,
    )

    @Test
    fun `首次观影解锁基础成就`() {
        val unlocked = engine.newlyUnlocked(context(totalWatched = 1), emptySet())
        assertEquals(listOf("first_watch"), unlocked.map { it.id })
    }

    @Test
    fun `已解锁的成就不再重复返回`() {
        val unlocked = engine.newlyUnlocked(
            context(totalWatched = 1),
            setOf("first_watch"),
        )
        assertTrue(unlocked.isEmpty())
    }

    @Test
    fun `收藏十部才解锁收藏家`() {
        assertTrue(engine.newlyUnlocked(context(totalFavorites = 9), emptySet()).none { it.id == "collector_10" })
        assertTrue(engine.newlyUnlocked(context(totalFavorites = 10), emptySet()).any { it.id == "collector_10" })
    }

    @Test
    fun `评分五部解锁影评人`() {
        assertTrue(engine.newlyUnlocked(context(totalRated = 5), emptySet()).any { it.id == "reviewer_5" })
    }

    @Test
    fun `月度观影按档位逐级解锁`() {
        val at3 = engine.newlyUnlocked(context(currentMonthWatched = 3), emptySet()).map { it.id }
        assertTrue(at3.contains("month_watch_3"))
        assertFalse(at3.contains("month_watch_5"))

        val at10 = engine.newlyUnlocked(context(currentMonthWatched = 10), emptySet()).map { it.id }
        assertTrue(at10.containsAll(listOf("month_watch_3", "month_watch_5", "month_watch_10")))
    }

    @Test
    fun `类型偏好成就按 genreId 计数`() {
        val sciFi = engine.newlyUnlocked(
            context(genreWatchCounts = mapOf(878L to 5)),
            emptySet(),
        ).map { it.id }
        assertTrue(sciFi.contains("sci_fi_fan"))
        assertFalse(sciFi.contains("comedy_lover"))
    }

    @Test
    fun `高分品鉴师要求均分达标且样本足够`() {
        val notEnough = engine.newlyUnlocked(
            context(totalRated = 2, averageUserRating = 9.0),
            emptySet(),
        ).map { it.id }
        assertFalse(notEnough.contains("high_score_critic"))

        val enough = engine.newlyUnlocked(
            context(totalRated = 4, averageUserRating = 8.2),
            emptySet(),
        ).map { it.id }
        assertTrue(enough.contains("high_score_critic"))
    }

    @Test
    fun `连续七天打卡成就`() {
        val unlocked = engine.newlyUnlocked(context(longestWatchStreak = 7), emptySet())
        assertTrue(unlocked.any { it.id == "streak_7" })
    }

    @Test
    fun `进度按比例计算且封顶`() {
        val collector = AchievementCatalog.byId("collector_10")!!
        val progress = engine.progress(collector, context(totalFavorites = 4))
        assertEquals(4, progress.current)
        assertEquals(10, progress.target)
        assertEquals(0.4f, progress.fraction, 0.001f)
        assertFalse(progress.isReached)

        val capped = engine.progress(collector, context(totalFavorites = 99))
        assertEquals(1f, capped.fraction, 0.001f)
        assertTrue(capped.isReached)
    }

    @Test
    fun `目录覆盖八种以上徽章且 id 唯一`() {
        val catalog = engine.catalog()
        assertTrue(catalog.size >= 8)
        assertEquals(catalog.size, catalog.map { it.id }.toSet().size)
    }
}