package com.snuff.glaze

import android.content.Context
import com.snuff.glaze.audio.GlazeAudioManager
import com.snuff.glaze.data.backup.GlazeBackupManager
import com.snuff.glaze.data.db.GlazeDatabaseHelper
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.repository.GlazeRepository
import com.snuff.glaze.sync.CloudSyncManager
import com.snuff.glaze.timer.FocusTimerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 轻量级依赖容器（无 Hilt/KAPT，适配 AGP 9 + Kotlin 2.5）。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val databaseHelper = GlazeDatabaseHelper(appContext)
    val repository = GlazeRepository(databaseHelper)
    val preferences = GlazePreferences(appContext)
    val audioManager = GlazeAudioManager(appContext)
    val backupManager = GlazeBackupManager(appContext, repository)
    val cloudSyncManager = CloudSyncManager(appContext, repository, backupManager)
    val timerEngine = FocusTimerEngine(appContext, repository, audioManager)

    /** 在 Application 创建时提前并发预热 SQLite、DataStore 与云同步状态，缩短冷启动首屏等待。 */
    fun preloadAsync() {
        preloadScope.launch {
            runCatching { preferences.settingsFlow.first() }
        }
        preloadScope.launch {
            runCatching { repository.reloadAll() }
        }
        preloadScope.launch {
            runCatching { cloudSyncManager.ensureLoaded() }
        }
    }
}
