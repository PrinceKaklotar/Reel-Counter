package com.prince.reelcounter.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.prince.reelcounter.data.local.entity.ReelEventEntity
import kotlinx.coroutines.flow.Flow

/**
 * Projection row for per-app reel count aggregations.
 */
data class AppReelCountRow(
    val appPackageName: String,
    val count: Int
)

/**
 * Data Access Object for [ReelEventEntity] persistence and statistics queries.
 */
@Dao
interface ReelEventDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: ReelEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvents(events: List<ReelEventEntity>): List<Long>

    @Query("SELECT * FROM reel_events ORDER BY timestamp DESC, id DESC")
    fun observeAllEvents(): Flow<List<ReelEventEntity>>

    @Query(
        """
        SELECT * FROM reel_events
        WHERE timestamp >= :startMillis AND timestamp < :endMillis
        ORDER BY timestamp DESC, id DESC
        """
    )
    fun observeEventsInRange(startMillis: Long, endMillis: Long): Flow<List<ReelEventEntity>>

    @Query("SELECT * FROM reel_events ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int): Flow<List<ReelEventEntity>>

    @Query("SELECT * FROM reel_events WHERE id = :id")
    suspend fun getEventById(id: Long): ReelEventEntity?

    @Query("SELECT COUNT(*) FROM reel_events")
    fun observeTotalCount(): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM reel_events
        WHERE timestamp >= :startMillis AND timestamp < :endMillis
        """
    )
    fun observeCountInRange(startMillis: Long, endMillis: Long): Flow<Int>

    @Query(
        """
        SELECT app_package_name AS appPackageName, COUNT(*) AS count
        FROM reel_events
        GROUP BY app_package_name
        ORDER BY count DESC, app_package_name ASC
        """
    )
    fun observeAllTimeAppCounts(): Flow<List<AppReelCountRow>>

    @Query(
        """
        SELECT app_package_name AS appPackageName, COUNT(*) AS count
        FROM reel_events
        WHERE timestamp >= :startMillis AND timestamp < :endMillis
        GROUP BY app_package_name
        ORDER BY count DESC, app_package_name ASC
        """
    )
    fun observeAppCountsInRange(startMillis: Long, endMillis: Long): Flow<List<AppReelCountRow>>

    @Query("DELETE FROM reel_events")
    suspend fun deleteAllEvents(): Int
}
