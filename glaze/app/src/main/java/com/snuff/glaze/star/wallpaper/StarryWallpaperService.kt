package com.snuff.glaze.star.wallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.MotionEvent
import android.view.SurfaceHolder
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.astronomy.AstronomyCalculator
import com.snuff.glaze.star.engine.StarryGlRenderer
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * 系统级实时动态壁纸服务：复用 StarryGlRenderer。
 * - 不可见 / 息屏时立即暂停 EGL 渲染线程至 0 FPS。
 * - 支持桌面翻页视差（onOffsetsChanged）与点击涟漪（onTouchEvent）。
 */
class StarryWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = StarryWallpaperEngine()

    private inner class StarryWallpaperEngine : Engine() {

        private val renderer = StarryGlRenderer(applicationContext).apply {
            qualityLevel = StarQualityLevel.BALANCED
        }
        private var thread: WallpaperRenderThread? = null
        private var viewWidth = 1
        private var viewHeight = 1

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            setOffsetNotificationsEnabled(true)
            refreshEphemeris()
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            stopThread()
            val frame = holder.surfaceFrame
            viewWidth = frame.width().coerceAtLeast(1)
            viewHeight = frame.height().coerceAtLeast(1)
            thread = WallpaperRenderThread(holder, viewWidth, viewHeight, renderer, isVisible).also {
                it.start()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            viewWidth = width.coerceAtLeast(1)
            viewHeight = height.coerceAtLeast(1)
            thread?.notifySizeChanged(viewWidth, viewHeight)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) {
                refreshEphemeris()
            }
            thread?.setActive(visible)
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int,
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            renderer.setParallaxOffset(xOffset, yOffset)
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN ||
                event.actionMasked == MotionEvent.ACTION_POINTER_DOWN
            ) {
                if (viewWidth > 0 && viewHeight > 0 && event.y > viewHeight * 0.48f) {
                    renderer.triggerRipple(event.x / viewWidth, event.y / viewHeight, 0.72f)
                }
            }
            super.onTouchEvent(event)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            stopThread()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            stopThread()
            super.onDestroy()
        }

        private fun refreshEphemeris() {
            val loc = AstronomyCalculator.readLocalCoarseLocation(applicationContext, enabled = false)
            renderer.ephemeris = AstronomyCalculator.computeSnapshot(observer = loc)
        }

        private fun stopThread() {
            thread?.requestStop()
            thread?.let { t -> runCatching { t.join(800) } }
            thread = null
        }
    }

    private class WallpaperRenderThread(
        private val holder: SurfaceHolder,
        private var width: Int,
        private var height: Int,
        private val renderer: StarryGlRenderer,
        initialActive: Boolean,
    ) : Thread("GlazeWallpaperEGL") {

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
                    val dtSec = ((frameStart - lastNanos) / 1_000_000_000f).coerceIn(0.01f, 0.1f)
                    lastNanos = frameStart

                    renderer.drawFrame(dtSec)
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    val spentMs = (SystemClock.elapsedRealtimeNanos() - frameStart) / 1_000_000L
                    val sleepMs = 25L - spentMs // 约 40fps 平衡动态壁纸功耗与丝滑度
                    if (sleepMs > 2L) {
                        lock.withLock {
                            if (running && active) {
                                runCatching { cond.awaitNanos(sleepMs * 1_000_000L) }
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.e("GlazeWallpaperEGL", "Wallpaper render loop failed", e)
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
            val cfgAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, 0x00000040,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            if (!EGL14.eglChooseConfig(eglDisplay, cfgAttribs, 0, configs, 0, 1, num, 0) || num[0] <= 0) {
                return false
            }
            val cfg = configs[0] ?: return false
            eglContext = EGL14.eglCreateContext(
                eglDisplay, cfg, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0,
            )
            if (eglContext == EGL14.EGL_NO_CONTEXT) return false
            eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay, cfg, holder.surface, intArrayOf(EGL14.EGL_NONE), 0,
            )
            if (eglSurface == EGL14.EGL_NO_SURFACE) return false
            return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        }

        private fun releaseEgl() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT,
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

    companion object {
        /** 跳转系统动态壁纸选择器预览并设置「Glaze 专注星空」。 */
        fun openLiveWallpaperChooser(context: Context) {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(context, StarryWallpaperService::class.java),
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching { context.startActivity(intent) }.isSuccess
            if (!started) {
                runCatching {
                    context.startActivity(
                        Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
    }
}
