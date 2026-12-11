package com.prince.reelcounter.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.prince.reelcounter.data.local.entity.WatchSessionEntity
import kotlinx.coroutines.flow.Flow

/**
 * Projection row for per-app watch duration aggregations.
 */
data class AppWatchDurationRow(
    val appPackageName: String,
    val totalDurationMillis: Long
)

/**
 * Data Access Object for [WatchSessionEntity] persistence and duration aggregation queries.
 */
@Dao
interface WatchSessionDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: WatchSessionEntity): Long

    @Query(
        """
        UPDATE watch_sessions
        SET end_time_millis = :endTimeMillis,
            duration_millis = :durationMillis,
            is_active = :isActive
        WHERE id = :id
        """
    )
    suspend fun updateSessionProgress(
        id: Long,
        endTimeMillis: Long,
        durationMillis: Long,
        isActive: Boolean
    ): Int

    @Query("DELETE FROM watch_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long): Int

    @Query("UPDATE watch_sessions SET is_active = 0 WHERE is_active = 1 AND duration_millis > 0")
    suspend fun finalizeStaleActiveSessions(): Int

    @Query("DELETE FROM watch_sessions WHERE is_active = 1 AND duration_millis <= 0")
    suspend fun deleteEmptyActiveSessions(): Int

    @Transaction
    suspend fun recoverOrphanedActiveSessions(): Int {
        val finalized = finalizeStaleActiveSessions()
        deleteEmptyActiveSessions()
        return finalized
    }

    @Query("SELECT * FROM watch_sessions WHERE id = :id")
    suspend fun getSessionById(id: Long): WatchSessionEntity?

    @Query("SELECT * FROM watch_sessions WHERE is_active = 1 ORDER BY start_time_millis DESC, id DESC")
    suspend fun getActiveSessions(): List<WatchSessionEntity>

    @Query("SELECT * FROM watch_sessions ORDER BY start_time_millis DESC, id DESC")
    fun observeAllSessions(): Flow<List<WatchSessionEntity>>

    @Query(
        """
        SELECT * FROM watch_sessions
        WHERE end_time_millis > :startMillis AND start_time_millis < :endMillis
        ORDER BY start_time_millis DESC, id DESC
        """
    )
    fun observeSessionsInRange(startMillis: Long, endMillis: Long): Flow<List<WatchSessionEntity>>

    @Query("SELECT COALESCE(SUM(duration_millis), 0) FROM watch_sessions WHERE duration_millis > 0")
    fun observeTotalDuration(): Flow<Long>

    @Query(
        """
        SELECT COALESCE(
            SUM(MAX(0, MIN(end_time_millis, :endMillis) - MAX(start_time_millis, :startMillis))),
            0
        )
        FROM watch_sessions
        WHERE end_time_millis > :startMillis AND start_time_millis < :endMillis
        """
    )
    fun observeTotalDurationInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query(
        """
        SELECT
            app_package_name AS appPackageName,
            COALESCE(SUM(duration_millis), 0) AS totalDurationMillis
        FROM watch_sessions
        WHERE duration_millis > 0
        GROUP BY app_package_name
        ORDER BY totalDurationMillis DESC, app_package_name ASC
        """
    )
    fun observeAllTimeAppDurations(): Flow<List<AppWatchDurationRow>>

    @Query(
        """
        SELECT
            app_package_name AS appPackageName,
            COALESCE(
                SUM(MAX(0, MIN(end_time_millis, :endMillis) - MAX(start_time_millis, :startMillis))),
                0
            ) AS totalDurationMillis
        FROM watch_sessions
        WHERE end_time_millis > :startMillis AND start_time_millis < :endMillis
        GROUP BY app_package_name
        HAVING SUM(MAX(0, MIN(end_time_millis, :endMillis) - MAX(start_time_millis, :startMillis))) > 0
        ORDER BY totalDurationMillis DESC, app_package_name ASC
        """
    )
    fun observeAppDurationsInRange(startMillis: Long, endMillis: Long): Flow<List<AppWatchDurationRow>>

    @Query(
        """
        SELECT COALESCE(SUM(duration_millis), 0)
        FROM watch_sessions
        WHERE app_package_name = :appPackageName AND duration_millis > 0
        """
    )
    fun observeDurationForApp(appPackageName: String): Flow<Long>

    @Query(
        """
        SELECT COALESCE(
            SUM(MAX(0, MIN(end_time_millis, :endMillis) - MAX(start_time_millis, :startMillis))),
            0
        )
        FROM watch_sessions
        WHERE app_package_name = :appPackageName
          AND end_time_millis > :startMillis
          AND start_time_millis < :endMillis
        """
    )
    fun observeDurationForAppInRange(
        appPackageName: String,
        startMillis: Long,
        endMillis: Long
    ): Flow<Long>

    @Query("DELETE FROM watch_sessions")
    suspend fun deleteAllSessions(): Int
}
