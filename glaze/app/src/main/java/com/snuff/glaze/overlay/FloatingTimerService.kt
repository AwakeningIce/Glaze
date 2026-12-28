package com.snuff.glaze.overlay

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.MainActivity
import com.snuff.glaze.timer.FocusForegroundService
import com.snuff.glaze.timer.TimerPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 桌面专注迷你悬浮窗：轻量原生胶囊视图（不额外起 ComposeView，极低内存占用）。
 * 支持自由拖动、实时倒计时、暂停/继续、点击唤回全屏计时页与关闭。
 */
class FloatingTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null
    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var titleView: TextView? = null
    private var timeView: TextView? = null
    private var actionView: TextView? = null
    private var dotView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val engine = (application as GlazeApplication).container.timerEngine
        if (rootView == null) {
            attachOverlay(engine)
            engine.setFloatingActive(true)
        }
        if (collectJob == null) {
            collectJob = scope.launch {
                engine.state.collectLatest { st ->
                    if (!st.isActive) {
                        stopSelf()
                    } else {
                        titleView?.text = st.currentTodo?.title ?: "专注中"
                        timeView?.text = st.formattedTime()
                        val isPaused = st.phase == TimerPhase.PAUSED
                        actionView?.text = if (isPaused) "▶" else "⏸"
                        (dotView?.background as? GradientDrawable)?.setColor(
                            when (st.phase) {
                                TimerPhase.FOCUSING -> Color.parseColor("#3482FF")
                                TimerPhase.PAUSED -> Color.parseColor("#F59E0B")
                                else -> Color.parseColor("#10B981")
                            },
                        )
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlay(engine: com.snuff.glaze.timer.FocusTimerEngine) {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val dp = { v: Float ->
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), dp(8f), dp(10f), dp(8f))
            elevation = dp(8f).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24f).toFloat()
                setColor(Color.parseColor("#E61C1C1E"))
                setStroke(dp(1f), Color.parseColor("#33FFFFFF"))
            }
        }

        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#3482FF"))
            }
        }
        container.addView(dot, LinearLayout.LayoutParams(dp(8f), dp(8f)).apply { rightMargin = dp(8f) })
        dotView = dot

        val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tvTitle = TextView(this).apply {
            setTextColor(Color.parseColor("#B3FFFFFF"))
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(110f)
        }
        val tvTime = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        textCol.addView(tvTitle)
        textCol.addView(tvTime)
        container.addView(textCol, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            rightMargin = dp(10f)
        })
        titleView = tvTitle
        timeView = tvTime

        val btnToggle = TextView(this).apply {
            text = "⏸"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setOnClickListener {
                if (engine.state.value.phase == TimerPhase.PAUSED) engine.resume() else engine.pause()
            }
        }
        container.addView(btnToggle, LinearLayout.LayoutParams(dp(30f), dp(30f)))
        actionView = btnToggle

        val btnClose = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#99FFFFFF"))
            textSize = 13f
            gravity = Gravity.CENTER
            setOnClickListener { stopSelf() }
        }
        container.addView(btnClose, LinearLayout.LayoutParams(dp(28f), dp(28f)))

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(20f)
            y = dp(140f)
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        container.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).toInt()
                    val dy = (ev.rawY - downY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    lp.x = startX + dx
                    lp.y = startY + dy
                    runCatching { wm.updateViewLayout(container, lp) }.getOrNull()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val open = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(FocusForegroundService.EXTRA_OPEN_TIMER, true)
                        }
                        startActivity(open)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, lp)
            rootView = container
        }.getOrNull()
    }

    override fun onDestroy() {
        val engine = (application as GlazeApplication).container.timerEngine
        engine.setFloatingActive(false)
        collectJob?.cancel()
        scope.cancel()
        rootView?.let { runCatching { windowManager?.removeView(it) }.getOrNull() }
        rootView = null
        super.onDestroy()
    }
}
