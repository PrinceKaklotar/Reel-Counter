package com.prince.reelcounter

import android.app.Application
import com.prince.reelcounter.di.AppContainer
import com.prince.reelcounter.di.DefaultAppContainer

/**
 * Custom [Application] entry point that initializes and holds the app-wide [AppContainer].
 */
class ReelCounterApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
