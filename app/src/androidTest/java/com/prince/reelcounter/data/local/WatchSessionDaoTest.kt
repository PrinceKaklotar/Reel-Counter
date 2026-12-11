package com.prince.reelcounter.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.prince.reelcounter.data.local.dao.AppWatchDurationRow
import com.prince.reelcounter.data.local.dao.WatchSessionDao
import com.prince.reelcounter.data.local.entity.WatchSessionEntity
import com.prince.reelcounter.tracking.SupportedApps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WatchSessionDaoTest {

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ReelCounterDatabase::class.java
    )

    private lateinit var database: ReelCounterDatabase
    private lateinit var dao: WatchSessionDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ReelCounterDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.watchSessionDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertUpdateRecoverAndAggregateWatchSessions() = runBlocking {
        val activeId = dao.insertSession(
            WatchSessionEntity(
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                startTimeMillis = 1_000L,
                endTimeMillis = 1_000L,
                durationMillis = 0L,
                isActive = true
            )
        )
        dao.updateSessionProgress(
            id = activeId,
            endTimeMillis = 11_000L,
            durationMillis = 10_000L,
            isActive = true
        )
        val zeroId = dao.insertSession(
            WatchSessionEntity(
                appPackageName = SupportedApps.YOUTUBE_PACKAGE,
                startTimeMillis = 12_000L,
                endTimeMillis = 12_000L,
                durationMillis = 0L,
                isActive = true
            )
        )

        val recovered = dao.recoverOrphanedActiveSessions()
        assertEquals(1, recovered)
        val loadedActive = dao.getSessionById(activeId)
        assertNotNull(loadedActive)
        assertFalse(loadedActive!!.isActive)
        assertEquals(10_000L, loadedActive.durationMillis)
        assertNull(dao.getSessionById(zeroId))

        // Add YouTube session spanning [15_000, 35_000) and verify range clipping [20_000, 30_000)
        dao.insertSession(
            WatchSessionEntity(
                appPackageName = SupportedApps.YOUTUBE_PACKAGE,
                startTimeMillis = 15_000L,
                endTimeMillis = 35_000L,
                durationMillis = 20_000L,
                isActive = false
            )
        )

        assertEquals(30_000L, dao.observeTotalDuration().first())
        assertEquals(10_000L, dao.observeTotalDurationInRange(20_000L, 30_000L).first())
        assertEquals(
            listOf(
                AppWatchDurationRow(SupportedApps.YOUTUBE_PACKAGE, 20_000L),
                AppWatchDurationRow(SupportedApps.INSTAGRAM_PACKAGE, 10_000L)
            ),
            dao.observeAllTimeAppDurations().first()
        )
        assertEquals(
            listOf(AppWatchDurationRow(SupportedApps.YOUTUBE_PACKAGE, 10_000L)),
            dao.observeAppDurationsInRange(20_000L, 30_000L).first()
        )
    }

    @Test
    fun migration1To2PreservesExistingReelEventsAndCreatesWatchSessions() {
        val dbV1 = migrationHelper.createDatabase("migration_test.db", 1)
        dbV1.execSQL(
            """
            INSERT INTO reel_events (app_package_name, timestamp, detection_method, confidence)
            VALUES ('com.instagram.android', 123456789, 'IG_REELS_ENTRY', 0.9)
            """.trimIndent()
        )
        dbV1.close()

        val dbV2 = migrationHelper.runMigrationsAndValidate(
            "migration_test.db",
            2,
            true,
            ReelCounterDatabase.MIGRATION_1_2
        )
        dbV2.query("SELECT COUNT(*) FROM reel_events").use { cursor ->
            cursor.moveToFirst()
            assertEquals(1, cursor.getInt(0))
        }
        dbV2.query("SELECT COUNT(*) FROM watch_sessions").use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
        dbV2.close()
    }
}
