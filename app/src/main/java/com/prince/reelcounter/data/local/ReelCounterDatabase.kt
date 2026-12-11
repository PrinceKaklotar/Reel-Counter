package com.prince.reelcounter.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.prince.reelcounter.data.local.dao.ReelEventDao
import com.prince.reelcounter.data.local.dao.WatchSessionDao
import com.prince.reelcounter.data.local.entity.ReelEventEntity
import com.prince.reelcounter.data.local.entity.WatchSessionEntity

/**
 * Local Room SQLite database for ReelCounter.
 */
@Database(
    entities = [ReelEventEntity::class, WatchSessionEntity::class],
    version = 2,
    exportSchema = true
)
abstract class ReelCounterDatabase : RoomDatabase() {

    abstract fun reelEventDao(): ReelEventDao

    abstract fun watchSessionDao(): WatchSessionDao

    companion object {
        private const val DATABASE_NAME = "reel_counter.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `app_package_name` TEXT NOT NULL,
                        `start_time_millis` INTEGER NOT NULL,
                        `end_time_millis` INTEGER NOT NULL,
                        `duration_millis` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_sessions_start_time_millis` ON `watch_sessions` (`start_time_millis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_sessions_end_time_millis` ON `watch_sessions` (`end_time_millis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_sessions_app_package_name` ON `watch_sessions` (`app_package_name`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_sessions_is_active` ON `watch_sessions` (`is_active`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_sessions_start_time_millis_end_time_millis_app_package_name` ON `watch_sessions` (`start_time_millis`, `end_time_millis`, `app_package_name`)"
                )
            }
        }

        @Volatile
        private var instance: ReelCounterDatabase? = null

        fun getInstance(context: Context): ReelCounterDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReelCounterDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { created ->
                        instance = created
                    }
            }
        }
    }
}
