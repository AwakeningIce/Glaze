package com.snuff.glaze.star.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.TextureView
import com.snuff.glaze.data.model.StarQualityLevel
import kotlin.math.abs

/**
 * 独立 EGL14 + TextureView 渲染宿主。
 * 采用渲染线程原生 Choreographer VSync 精准节拍：
 * - 彻底消除无节流循环塞满 BufferQueue 导致的 3~4 帧输入排队延迟；
 * - 当 `sceneActive == false` 时立即卸载 FrameCallback，实现真正 0 FPS / 0 GPU 占用。
 */
class StarryEglTextureView(
    context: Context,
) : TextureView(context), TextureView.SurfaceTextureListener {

    val renderer = StarryGlRenderer(context.applicationContext)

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
                if (!isDragging && (abs(event.x - downTouchX) > 10f || abs(event.y - downTouchY) > 10f)) {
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
                renderer.resetRippleStroke()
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
        val t = renderThread ?: return
        renderThread = null
        t.requestStop()
        runCatching { t.join(800) }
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

        fun requestStop() {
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
            if (!initEgl()) return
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

                if (running && active) {
                    lastDrawNanos = 0L
                    ch.postFrameCallback(frameCallback)
                } else if (!running) {
                    return
                }

                Looper.loop()
            } catch (e: Throwable) {
                Log.e("GlazeStarryEGL", "Render loop error", e)
            } finally {
                runCatching { choreographer?.removeFrameCallback(frameCallback) }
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
