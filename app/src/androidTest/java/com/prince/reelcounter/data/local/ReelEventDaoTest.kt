package com.prince.reelcounter.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.prince.reelcounter.data.local.dao.AppReelCountRow
import com.prince.reelcounter.data.local.dao.ReelEventDao
import com.prince.reelcounter.data.local.entity.ReelEventEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReelEventDaoTest {

    private lateinit var database: ReelCounterDatabase
    private lateinit var dao: ReelEventDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ReelCounterDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.reelEventDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertAndQueryEventsAndCounts() = runBlocking {
        val insertedId = dao.insertEvent(
            ReelEventEntity(
                appPackageName = "com.instagram.android",
                timestamp = 1_000L,
                detectionMethod = "ACCESSIBILITY_SCROLL",
                confidence = 0.95f
            )
        )
        val loaded = dao.getEventById(insertedId)
        assertNotNull(loaded)
        assertEquals("com.instagram.android", loaded?.appPackageName)

        dao.insertEvents(
            listOf(
                ReelEventEntity(
                    appPackageName = "com.google.android.youtube",
                    timestamp = 2_000L,
                    detectionMethod = "VIEW_HIERARCHY",
                    confidence = 0.90f
                ),
                ReelEventEntity(
                    appPackageName = "com.instagram.android",
                    timestamp = 3_000L,
                    detectionMethod = "ACCESSIBILITY_SCROLL",
                    confidence = 0.88f
                )
            )
        )

        assertEquals(3, dao.observeTotalCount().first())
        assertEquals(2, dao.observeCountInRange(startMillis = 1_500L, endMillis = 3_500L).first())

        val allTimeAppCounts = dao.observeAllTimeAppCounts().first()
        assertEquals(
            listOf(
                AppReelCountRow("com.instagram.android", 2),
                AppReelCountRow("com.google.android.youtube", 1)
            ),
            allTimeAppCounts
        )

        val rangedEvents = dao.observeEventsInRange(startMillis = 1_000L, endMillis = 3_000L).first()
        assertEquals(listOf(2_000L, 1_000L), rangedEvents.map { it.timestamp })

        assertEquals(3, dao.deleteAllEvents())
        assertEquals(0, dao.observeTotalCount().first())
    }
}
