package com.snuff.glaze.star.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.TextureView
import com.snuff.glaze.data.model.StarQualityLevel
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * 独立 EGL14 + TextureView 渲染宿主。
 * 相比 GLSurfaceView，与 Compose HorizontalPager / NexioNavStack / SoftGlass 叠加无任何黑洞与裁切问题；
 * 当 isActive == false 时渲染线程彻底休眠等待，实现真正 0 FPS / 0 GPU 占用。
 */
class StarryEglTextureView(
    context: Context,
) : TextureView(context), TextureView.SurfaceTextureListener {

    val renderer = StarryGlRenderer()

    private var renderThread: StarryRenderThread? = null
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var isDragging = false

    @Volatile var interactive: Boolean = true
    @Volatile var sceneActive: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                renderThread?.setActive(value)
            }
        }

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!interactive) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                downTouchX = event.x
                downTouchY = event.y
                isDragging = false
                parent?.requestDisallowInterceptTouchEvent(true)
                if (height > 0 && event.y > height * 0.56f && width > 0) {
                    renderer.triggerRipple(event.x / width, event.y / height, 0.72f)
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                if (!isDragging && (kotlin.math.abs(event.x - downTouchX) > 10f ||
                        kotlin.math.abs(event.y - downTouchY) > 10f)
                ) {
                    isDragging = true
                }
                if (isDragging) {
                    renderer.dragBy(dx, dy)
                    if (height > 0 && event.y > height * 0.56f && width > 0) {
                        renderer.triggerRipple(event.x / width, event.y / height, 0.36f)
                    }
                }
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!isDragging && height > 0 && width > 0 && event.y > height * 0.50f) {
                    renderer.triggerRipple(event.x / width, event.y / height, 0.90f)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        stopThread()
        renderThread = StarryRenderThread(surface, width, height, renderer, sceneActive).also {
            it.start()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.notifySizeChanged(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        stopThread()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onDetachedFromWindow() {
        stopThread()
        super.onDetachedFromWindow()
    }

    private fun stopThread() {
        renderThread?.requestStop()
        renderThread?.let { t ->
            runCatching { t.join(800) }
        }
        renderThread = null
    }

    private class StarryRenderThread(
        private val surfaceTexture: SurfaceTexture,
        private var width: Int,
        private var height: Int,
        private val renderer: StarryGlRenderer,
        initialActive: Boolean,
    ) : Thread("GlazeStarryEGL") {

        private val lock = ReentrantLock()
        private val cond = lock.newCondition()
        @Volatile private var running = true
        @Volatile private var active = initialActive
        @Volatile private var sizeDirty = false

        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

        fun setActive(value: Boolean) {
            lock.withLock {
                active = value
                cond.signalAll()
            }
        }

        fun notifySizeChanged(w: Int, h: Int) {
            lock.withLock {
                width = w.coerceAtLeast(1)
                height = h.coerceAtLeast(1)
                sizeDirty = true
                cond.signalAll()
            }
        }

        fun requestStop() {
            lock.withLock {
                running = false
                cond.signalAll()
            }
        }

        override fun run() {
            if (!initEgl()) return
            try {
                renderer.onSurfaceCreated()
                renderer.onSurfaceChanged(width, height)
                var lastNanos = SystemClock.elapsedRealtimeNanos()

                while (running) {
                    lock.withLock {
                        while (running && !active) {
                            cond.await()
                            lastNanos = SystemClock.elapsedRealtimeNanos()
                        }
                    }
                    if (!running) break

                    if (sizeDirty) {
                        val w: Int
                        val h: Int
                        lock.withLock {
                            w = width
                            h = height
                            sizeDirty = false
                        }
                        renderer.onSurfaceChanged(w, h)
                    }

                    val frameStart = SystemClock.elapsedRealtimeNanos()
                    val dtSec = ((frameStart - lastNanos) / 1_000_000_000f).coerceIn(0.008f, 0.08f)
                    lastNanos = frameStart

                    renderer.drawFrame(dtSec)
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    val targetFrameMs = when (renderer.qualityLevel) {
                        StarQualityLevel.SAVER -> 33L // 30fps
                        else -> 16L // 60fps
                    }
                    val spentMs = (SystemClock.elapsedRealtimeNanos() - frameStart) / 1_000_000L
                    val sleepMs = targetFrameMs - spentMs
                    if (sleepMs > 2L) {
                        lock.withLock {
                            if (running && active) {
                                runCatching { cond.awaitNanos(sleepMs * 1_000_000L) }
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.e("GlazeStarryEGL", "Render loop error", e)
            } finally {
                runCatching { renderer.release() }
                releaseEgl()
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

            return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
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
