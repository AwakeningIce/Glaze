package com.snuff.glaze

import android.app.Application
import com.snuff.glaze.diag.GlazeDiagnostics

class GlazeApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        GlazeDiagnostics.init(this)
        container = AppContainer(this).apply { preloadAsync() }
    }
}
