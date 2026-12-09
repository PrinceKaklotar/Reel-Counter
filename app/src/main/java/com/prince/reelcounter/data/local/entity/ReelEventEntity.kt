package com.prince.reelcounter.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity persisting a single locally detected reel event.
 *
 * Timestamps are stored as UTC epoch milliseconds and queried against local timezone bounds.
 */
@Entity(
    tableName = "reel_events",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["app_package_name"]),
        Index(value = ["timestamp", "app_package_name"])
    ]
)
data class ReelEventEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "app_package_name")
    val appPackageName: String,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long,
    @ColumnInfo(name = "detection_method")
    val detectionMethod: String,
    @ColumnInfo(name = "confidence")
    val confidence: Float
)
