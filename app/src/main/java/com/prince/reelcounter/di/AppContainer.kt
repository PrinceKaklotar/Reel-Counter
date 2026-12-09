package com.prince.reelcounter.di

import android.content.Context

/**
 * Application-scoped dependency container for manual dependency injection.
 *
 * Room database, repositories, and platform reel detectors will be exposed here
 * as `lazy` properties in subsequent steps.
 */
interface AppContainer {
    val applicationContext: Context
}

/**
 * Default [AppContainer] implementation backed by the Android application context.
 */
class DefaultAppContainer(
    context: Context
) : AppContainer {
    override val applicationContext: Context = context.applicationContext
}
