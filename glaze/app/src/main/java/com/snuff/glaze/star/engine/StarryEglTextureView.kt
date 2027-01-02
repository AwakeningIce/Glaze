package com.snuff.glaze.star.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.TextureView
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.audio.StarChimeSynth
import kotlin.math.abs

/**
 * 独立 EGL14 + TextureView 渲染宿主。
 * - 采用渲染线程原生 Choreographer VSync 精准节拍（切后台或离屏立即卸载，严格 0 FPS）；
 * - 移除主线程 `Thread.join(800)`，销毁 Surface 异步收口绝不阻塞界面切换；
 * - 触摸优先命中湖畔活体动物（轻触切换动作+音符+涟漪，长按拎起拖动放下）。
 */
class StarryEglTextureView(
    context: Context,
    initialActive: Boolean = false,
) : TextureView(context), TextureView.SurfaceTextureListener {

    val renderer = StarryGlRenderer(context.applicationContext)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val density = resources.displayMetrics.density
    private var renderThread: StarryRenderThread? = null
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var downTimeMs = 0L
    private var isDragging = false
    private var hitCompanionOnDown = false
    private var isLiftingCompanion = false
    private var tapSoundCounter = 0
    private var liftRunnable: Runnable? = null

    @Volatile var interactive: Boolean = true
    @Volatile var sceneActive: Boolean = initialActive
        set(value) {
            if (field != value) {
                field = value
                renderer.onSceneActiveChanged(value)
                renderThread?.setActive(value)
            }
        }

    init {
        isOpaque = true
        renderer.onSceneActiveChanged(initialActive)
        surfaceTextureListener = this
    }

    /**
     * 控制底层 TextureView 是否参与合成与触摸：
     * 使用 INVISIBLE 而非 GONE，既 0 绘制 / 0 合成 / 0 触摸拦截，又完整保留 EGL 上下文实现切回 0ms 秒开。
     */
    fun setStageVisible(visible: Boolean) {
        val target = if (visible) VISIBLE else INVISIBLE
        if (visibility != target) visibility = target
    }

    private fun gentleHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            vibrator.vibrate(VibrationEffect.createOneShot(18L, 85))
        }
    }

    private fun cancelLiftTimer() {
        liftRunnable?.let { mainHandler.removeCallbacks(it) }
        liftRunnable = null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!interactive) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                downTouchX = event.x
                downTouchY = event.y
                downTimeMs = SystemClock.uptimeMillis()
                isDragging = false
                isLiftingCompanion = false
                cancelLiftTimer()
                parent?.requestDisallowInterceptTouchEvent(true)

                // 优先命中检测湖畔活体动物
                hitCompanionOnDown = renderer.hitTestCompanion(event.x, event.y, density)
                if (hitCompanionOnDown) {
                    val r = Runnable {
                        isLiftingCompanion = true
                        gentleHaptic()
                        renderer.beginLiftCompanion()
                        renderer.updateLiftCompanion(lastTouchX, lastTouchY)
                    }
                    liftRunnable = r
                    mainHandler.postDelayed(r, 240L)
                } else if (height > 0 && event.y > height * 0.50f && width > 0) {
                    renderer.triggerRipple(event.x / width, event.y / height, 0.85f)
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                if (isLiftingCompanion) {
                    renderer.updateLiftCompanion(event.x, event.y)
                    lastTouchX = event.x
                    lastTouchY = event.y
                    return true
                }
                if (!isDragging && (abs(event.x - downTouchX) > 10f * density || abs(event.y - downTouchY) > 10f * density)) {
                    isDragging = true
                    if (hitCompanionOnDown) {
                        cancelLiftTimer()
                        hitCompanionOnDown = false
                    }
                }
                if (isDragging) {
                    renderer.dragBy(dx, dy)
                    if (height > 0 && event.y > height * 0.50f && width > 0) {
                        renderer.triggerRipple(event.x / width, event.y / height, 0.48f)
                    }
                }
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cancelLiftTimer()
                parent?.requestDisallowInterceptTouchEvent(false)
                if (isLiftingCompanion) {
                    isLiftingCompanion = false
                    hitCompanionOnDown = false
                    renderer.endLiftCompanion()
                    return true
                }
                val duration = SystemClock.uptimeMillis() - downTimeMs
                if (event.actionMasked == MotionEvent.ACTION_UP && hitCompanionOnDown && !isDragging && duration < 280L) {
                    gentleHaptic()
                    StarChimeSynth.playGemFacetTap(tapSoundCounter++)
                    renderer.tapCompanion()
                    hitCompanionOnDown = false
                    return true
                }
                hitCompanionOnDown = false
                if (!isDragging && height > 0 && width > 0 && event.y > height * 0.48f) {
                    renderer.triggerRipple(event.x / width, event.y / height, 1.0f)
                }
                renderer.resetRippleStroke()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        stopThreadAsync()
        renderThread = StarryRenderThread(surface, width, height, renderer, sceneActive).also {
            it.start()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.notifySizeChanged(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        // 由渲染线程在 releaseEgl() 之后安全释放 surfaceTexture，避免主线程 join() 卡顿
        val t = renderThread
        renderThread = null
        if (t != null) {
            t.requestStop(releaseSurfaceOnExit = true)
            return false
        }
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onDetachedFromWindow() {
        cancelLiftTimer()
        stopThreadAsync()
        super.onDetachedFromWindow()
    }

    private fun stopThreadAsync() {
        val t = renderThread ?: return
        renderThread = null
        t.requestStop(releaseSurfaceOnExit = false)
    }

    private class StarryRenderThread(
        private val surfaceTexture: SurfaceTexture,
        @Volatile private var width: Int,
        @Volatile private var height: Int,
        private val renderer: StarryGlRenderer,
        initialActive: Boolean,
    ) : Thread("GlazeStarryEGL") {

        @Volatile private var running = true
        @Volatile private var active = initialActive
        @Volatile private var sizeDirty = false
        @Volatile private var shouldReleaseSurface = false
        @Volatile private var threadHandler: Handler? = null

        private var looper: Looper? = null
        private var choreographer: Choreographer? = null
        private var lastDrawNanos = 0L

        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!running || !active) return
                val ch = choreographer ?: return

                // 先预约下一 VSync，严格跟随系统 120Hz 节拍绝不堆叠 BufferQueue
                ch.postFrameCallback(this)

                // SAVER 档位节流至约 30fps
                if (renderer.qualityLevel == StarQualityLevel.SAVER && lastDrawNanos != 0L) {
                    if (frameTimeNanos - lastDrawNanos < 30_000_000L) return
                }

                if (sizeDirty) {
                    sizeDirty = false
                    renderer.onSurfaceChanged(width.coerceAtLeast(1), height.coerceAtLeast(1))
                }

                val dtSec = if (lastDrawNanos == 0L) {
                    0.0083f
                } else {
                    ((frameTimeNanos - lastDrawNanos) / 1_000_000_000f).coerceIn(0.004f, 0.08f)
                }
                lastDrawNanos = frameTimeNanos

                runCatching {
                    renderer.drawFrame(dtSec)
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                }.onFailure {
                    Log.e("GlazeStarryEGL", "Frame render error", it)
                }
            }
        }

        fun setActive(value: Boolean) {
            active = value
            val h = threadHandler ?: return
            h.post {
                val ch = choreographer ?: return@post
                ch.removeFrameCallback(frameCallback)
                if (running && active) {
                    lastDrawNanos = 0L
                    ch.postFrameCallback(frameCallback)
                }
            }
        }

        fun notifySizeChanged(w: Int, h: Int) {
            width = w.coerceAtLeast(1)
            height = h.coerceAtLeast(1)
            sizeDirty = true
        }

        fun requestStop(releaseSurfaceOnExit: Boolean) {
            if (releaseSurfaceOnExit) shouldReleaseSurface = true
            running = false
            val h = threadHandler
            if (h != null) {
                h.post {
                    choreographer?.removeFrameCallback(frameCallback)
                    looper?.quit()
                }
            }
        }

        override fun run() {
            if (!initEgl()) {
                if (shouldReleaseSurface) runCatching { surfaceTexture.release() }
                return
            }
            try {
                Looper.prepare()
                val myLooper = Looper.myLooper() ?: return
                looper = myLooper
                val handler = Handler(myLooper)
                threadHandler = handler
                val ch = Choreographer.getInstance()
                choreographer = ch

                renderer.onSurfaceCreated()
                renderer.onSurfaceChanged(width.coerceAtLeast(1), height.coerceAtLeast(1))

                if (running) {
                    runCatching {
                        renderer.drawFrame(0.016f)
                        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                    }.onFailure {
                        Log.e("GlazeStarryEGL", "Initial frame render error", it)
                    }
                } else {
                    return
                }

                if (running && active) {
                    lastDrawNanos = 0L
                    ch.postFrameCallback(frameCallback)
                }

                Looper.loop()
            } catch (e: Throwable) {
                Log.e("GlazeStarryEGL", "Render loop error", e)
            } finally {
                runCatching { choreographer?.removeFrameCallback(frameCallback) }
                runCatching { renderer.release() }
                releaseEgl()
                if (shouldReleaseSurface) {
                    runCatching { surfaceTexture.release() }
                }
            }
        }

        private fun initEgl(): Boolean {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, 0x00000040, // EGL_OPENGL_ES3_BIT_KHR
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 0,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) ||
                numConfigs[0] <= 0
            ) {
                return false
            }
            val cfg = configs[0] ?: return false

            val ctxAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
                EGL14.EGL_NONE,
            )
            eglContext = EGL14.eglCreateContext(eglDisplay, cfg, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) return false

            val surfAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, cfg, surfaceTexture, surfAttribs, 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) return false

            val ok = EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
            if (ok) {
                EGL14.eglSwapInterval(eglDisplay, 1)
            }
            return ok
        }

        private fun releaseEgl() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT,
                )
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
            eglDisplay = EGL14.EGL_NO_DISPLAY
            eglSurface = EGL14.EGL_NO_SURFACE
            eglContext = EGL14.EGL_NO_CONTEXT
        }
    }
}
