package com.b8.movietracker.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.b8.movietracker.data.local.dao.AchievementDao
import com.b8.movietracker.data.local.dao.LineMemoDao
import com.b8.movietracker.data.local.dao.MovieDao
import com.b8.movietracker.data.local.dao.SearchHistoryDao
import com.b8.movietracker.data.local.entity.LineMemoEntity
import com.b8.movietracker.data.local.entity.MovieEntity
import com.b8.movietracker.data.local.entity.SearchHistoryEntity
import com.b8.movietracker.data.local.entity.UnlockedAchievementEntity

/**
 * Room 数据库定义。
 *
 * 版本历史：
 *   - version 1：movies 表（基础片单）
 *   - version 2：+ search_history 表（搜索历史）
 *   - version 3：movies 表 + 观影记录字段（评分/日期/短评/标签/类型）
 *   - version 4：+ line_memos 表（台词本）
 *   - version 5：+ unlocked_achievements 表（成就解锁记录）
 */
@Database(
    entities = [
        MovieEntity::class,
        SearchHistoryEntity::class,
        LineMemoEntity::class,
        UnlockedAchievementEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun movieDao(): MovieDao

    abstract fun searchHistoryDao(): SearchHistoryDao

    abstract fun lineMemoDao(): LineMemoDao

    abstract fun achievementDao(): AchievementDao

    companion object {
        /** 迁移 1 -> 2：新增 search_history 表 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS search_history (" +
                        "keyword TEXT PRIMARY KEY NOT NULL, " +
                        "timestamp INTEGER NOT NULL)"
                )
            }
        }

        /** 迁移 2 -> 3：movies 表新增观影记录字段 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE movies ADD COLUMN userRating REAL")
                db.execSQL("ALTER TABLE movies ADD COLUMN watchedDate INTEGER")
                db.execSQL("ALTER TABLE movies ADD COLUMN review TEXT")
                db.execSQL("ALTER TABLE movies ADD COLUMN tags TEXT")
                db.execSQL("ALTER TABLE movies ADD COLUMN genreIds TEXT")
            }
        }

        /** 迁移 3 -> 4：新增台词本表 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS line_memos (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "movieId INTEGER NOT NULL, " +
                        "movieTitle TEXT NOT NULL, " +
                        "posterUrl TEXT, " +
                        "content TEXT NOT NULL, " +
                        "imagePath TEXT, " +
                        "createdAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_line_memos_movieId ON line_memos(movieId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_line_memos_createdAt ON line_memos(createdAt)")
            }
        }

        /** 迁移 4 -> 5：新增成就解锁记录表 */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS unlocked_achievements (" +
                        "achievementId TEXT PRIMARY KEY NOT NULL, " +
                        "unlockedAt INTEGER NOT NULL)"
                )
            }
        }
    }
}
