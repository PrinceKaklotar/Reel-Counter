package com.prince.reelcounter.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity persisting a locally tracked reel/Shorts viewing session segment.
 *
 * Active sessions are periodically checkpointed with [isActive] = true so process kills or crashes
 * retain bounded progress without inflating offline time.
 */
@Entity(
    tableName = "watch_sessions",
    indices = [
        Index(value = ["start_time_millis"]),
        Index(value = ["end_time_millis"]),
        Index(value = ["app_package_name"]),
        Index(value = ["is_active"]),
        Index(value = ["start_time_millis", "end_time_millis", "app_package_name"])
    ]
)
data class WatchSessionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "app_package_name")
    val appPackageName: String,
    @ColumnInfo(name = "start_time_millis")
    val startTimeMillis: Long,
    @ColumnInfo(name = "end_time_millis")
    val endTimeMillis: Long,
    @ColumnInfo(name = "duration_millis")
    val durationMillis: Long,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean
)
