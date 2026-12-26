package com.snuff.glaze

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.snuff.glaze.diag.GlazeDiagnostics
import com.snuff.glaze.reminder.ReminderReceiver
import com.snuff.glaze.timer.FocusForegroundService
import com.snuff.glaze.ui.GlazeApp

class MainActivity : ComponentActivity() {

    private val pendingStartTodoId = mutableStateOf<String?>(null)
    private val pendingOpenTimer = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GlazeDiagnostics.log("ACT", "MainActivity onCreate savedInstance=${savedInstanceState != null}")
        enableEdgeToEdge()
        handleIntent(intent)
        val container = (application as GlazeApplication).container
        setContent {
            GlazeApp(
                container = container,
                pendingStartTodoId = pendingStartTodoId.value,
                onConsumeStartTodoId = { pendingStartTodoId.value = null },
                pendingOpenTimer = pendingOpenTimer.value,
                onConsumeOpenTimer = { pendingOpenTimer.value = false },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        GlazeDiagnostics.log("ACT", "MainActivity onResume")
        (application as GlazeApplication).container.cloudSyncManager.onAppForeground()
    }

    override fun onPause() {
        super.onPause()
        GlazeDiagnostics.log("ACT", "MainActivity onPause")
    }

    override fun onStop() {
        super.onStop()
        GlazeDiagnostics.log("ACT", "MainActivity onStop")
        (application as GlazeApplication).container.cloudSyncManager.onAppBackground()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val startId = intent.getStringExtra(ReminderReceiver.EXTRA_START_TODO_ID)
        if (!startId.isNullOrBlank()) {
            pendingStartTodoId.value = startId
        }
        if (intent.getBooleanExtra(FocusForegroundService.EXTRA_OPEN_TIMER, false)) {
            pendingOpenTimer.value = true
        }
    }
}
