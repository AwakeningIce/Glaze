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
import com.snuff.glaze.widget.GlazeWidgetConstants

class MainActivity : ComponentActivity() {

    private val pendingStartTodoId = mutableStateOf<String?>(null)
    private val pendingOpenTimer = mutableStateOf(false)
    private val pendingOpenTodoDetailId = mutableStateOf<String?>(null)
    private val pendingQuickAddTodo = mutableStateOf(false)
    private val pendingOpenCountdowns = mutableStateOf(false)
    private val pendingOpenStarTab = mutableStateOf(false)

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
                pendingOpenTodoDetailId = pendingOpenTodoDetailId.value,
                onConsumeOpenTodoDetailId = { pendingOpenTodoDetailId.value = null },
                pendingQuickAddTodo = pendingQuickAddTodo.value,
                onConsumeQuickAddTodo = { pendingQuickAddTodo.value = false },
                pendingOpenCountdowns = pendingOpenCountdowns.value,
                onConsumeOpenCountdowns = { pendingOpenCountdowns.value = false },
                pendingOpenStarTab = pendingOpenStarTab.value,
                onConsumeOpenStarTab = { pendingOpenStarTab.value = false },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        (application as GlazeApplication).container.timerEngine.onAppForegroundChanged(true)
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
        val container = (application as GlazeApplication).container
        container.timerEngine.onAppForegroundChanged(false)
        container.cloudSyncManager.onAppBackground()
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
        val detailId = intent.getStringExtra(GlazeWidgetConstants.EXTRA_OPEN_TODO_DETAIL_ID)
        if (!detailId.isNullOrBlank()) {
            pendingOpenTodoDetailId.value = detailId
        }
        if (intent.getBooleanExtra(GlazeWidgetConstants.EXTRA_QUICK_ADD_TODO, false)) {
            pendingQuickAddTodo.value = true
        }
        if (intent.getBooleanExtra(GlazeWidgetConstants.EXTRA_OPEN_COUNTDOWNS, false)) {
            pendingOpenCountdowns.value = true
        }
        if (intent.getBooleanExtra(GlazeWidgetConstants.EXTRA_OPEN_STAR_TAB, false)) {
            pendingOpenStarTab.value = true
        }
    }
}
