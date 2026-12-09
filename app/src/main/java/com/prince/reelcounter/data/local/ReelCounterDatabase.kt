package com.prince.reelcounter.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.prince.reelcounter.data.local.dao.ReelEventDao
import com.prince.reelcounter.data.local.entity.ReelEventEntity

/**
 * Local Room SQLite database for ReelCounter.
 */
@Database(
    entities = [ReelEventEntity::class],
    version = 1,
    exportSchema = true
)
abstract class ReelCounterDatabase : RoomDatabase() {

    abstract fun reelEventDao(): ReelEventDao

    companion object {
        private const val DATABASE_NAME = "reel_counter.db"

        @Volatile
        private var instance: ReelCounterDatabase? = null

        fun getInstance(context: Context): ReelCounterDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReelCounterDatabase::class.java,
                    DATABASE_NAME
                ).build().also { created ->
                    instance = created
                }
            }
        }
    }
}
