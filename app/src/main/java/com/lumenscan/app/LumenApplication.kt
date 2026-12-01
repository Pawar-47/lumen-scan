package com.lumenscan.app

import android.app.Application
import com.lumenscan.app.di.AppContainer

/** APP-003: dependencies are created once, lazily, and survive configuration changes. */
class LumenApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            com.lumenscan.app.imaging.Thumbnails.clear()
        }
    }
}
