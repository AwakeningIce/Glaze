package com.snuff.glaze

import android.app.Application
import android.content.ComponentCallbacks2
import com.snuff.glaze.diag.GlazeDiagnostics
import com.snuff.glaze.ui.components.clearGlazeAuroraCache

class GlazeApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        GlazeDiagnostics.init(this)
        container = AppContainer(this).apply { preloadAsync() }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            clearGlazeAuroraCache()
        }
    }
}
