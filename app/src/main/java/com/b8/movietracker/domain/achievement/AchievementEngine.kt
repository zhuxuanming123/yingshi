package com.b8.movietracker.domain.achievement

/**
 * 成就规则引擎：纯函数式判定，不依赖 Android / 数据库 / 系统时间。
 *
 * 使用方式：
 * ```
 * val newly = engine.newlyUnlocked(context, unlockedIds)
 * ```
 * 引擎只负责「算」，重复解锁拦截与解锁时间记录由数据层（Room 主键 + 插入返回值）保证，
 * 因此引擎可以被任意组合复用，也方便单测。
 */
class AchievementEngine(
    private val catalog: List<Achievement> = AchievementCatalog.ALL,
) {

    /** 所有定义（成就墙需要展示未解锁项） */
    fun catalog(): List<Achievement> = catalog

    /** 当前快照下所有达成的成就（包含已解锁的） */
    fun evaluate(context: AchievementContext): List<Achievement> =
        catalog.filter { it.rule.isSatisfied(context) }

    /**
     * 本次判定中「新达成且尚未解锁」的成就。
     *
     * @param unlockedIds 已经持久化过的成就 id
     */
    fun newlyUnlocked(
        context: AchievementContext,
        unlockedIds: Set<String>,
    ): List<Achievement> =
        evaluate(context).filter { it.id !in unlockedIds }

    /** 单条成就的进度 */
    fun progress(achievement: Achievement, context: AchievementContext): AchievementProgress =
        achievement.rule.progress(context)
}