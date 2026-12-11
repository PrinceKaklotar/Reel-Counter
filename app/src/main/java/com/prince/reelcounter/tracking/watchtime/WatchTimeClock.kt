package com.prince.reelcounter.tracking.watchtime

import android.os.SystemClock
import java.time.ZoneId

/**
 * Time provider decoupling wall-clock calendar timestamps from monotonic elapsed duration.
 */
interface WatchTimeClock {
    fun wallClockMillis(): Long
    fun monotonicMillis(): Long
    fun zoneId(): ZoneId
}

/**
 * Production [WatchTimeClock] backed by [System.currentTimeMillis], [SystemClock.elapsedRealtime],
 * and [ZoneId.systemDefault].
 */
object SystemWatchTimeClock : WatchTimeClock {
    override fun wallClockMillis(): Long = System.currentTimeMillis()
    override fun monotonicMillis(): Long = SystemClock.elapsedRealtime()
    override fun zoneId(): ZoneId = ZoneId.systemDefault()
}
