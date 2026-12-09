package com.prince.reelcounter.di

import android.content.Context
import com.prince.reelcounter.data.local.AndroidSystemTimeChangeSource
import com.prince.reelcounter.data.local.ReelCounterDatabase
import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.data.repository.RoomReelEventRepository
import com.prince.reelcounter.overlay.DefaultOverlayController
import com.prince.reelcounter.overlay.OverlayController

/**
 * Application-scoped dependency container for manual dependency injection.
 *
 * Platform reel detectors will be exposed here in subsequent steps.
 */
interface AppContainer {
    val applicationContext: Context
    val reelEventRepository: ReelEventRepository
    val overlayController: OverlayController
}

/**
 * Default [AppContainer] implementation backed by the local Room database.
 */
class DefaultAppContainer(
    context: Context
) : AppContainer {
    override val applicationContext: Context = context.applicationContext

    private val database: ReelCounterDatabase by lazy {
        ReelCounterDatabase.getInstance(applicationContext)
    }

    private val systemTimeChangeSource: SystemTimeChangeSource by lazy {
        AndroidSystemTimeChangeSource(applicationContext)
    }

    override val reelEventRepository: ReelEventRepository by lazy {
        RoomReelEventRepository(
            reelEventDao = database.reelEventDao(),
            systemTimeChangeSource = systemTimeChangeSource
        )
    }

    override val overlayController: OverlayController by lazy {
        DefaultOverlayController(applicationContext)
    }
}
