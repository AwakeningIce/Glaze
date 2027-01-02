package com.snuff.glaze.star.crystal

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.Matrix
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snuff.glaze.data.model.RareGemType
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.audio.StarChimeSynth
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * 3D 物理折射切面水晶 / 稀有宝石展示表面（独立 EGL14 + TextureView）。
 * - 支持单指 360° 阻尼惯性旋转、点击晶面触发火彩脉冲与合成音阶；
 * - 支持 `useCutStar=true` 渲染奖励仪式五芒切面星；
 * - 切离/后台立即 0 FPS 彻底休眠。
 */
@Composable
fun CrystalShowcaseSurface(
    modifier: Modifier = Modifier,
    gem: RareGemType? = null,
    useCutStar: Boolean = false,
    locked: Boolean = false,
    qualityLevel: StarQualityLevel = StarQualityLevel.ULTRA,
    interactive: Boolean = true,
    transparentBackground: Boolean = false,
    playTapSound: Boolean = true,
    isActive: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val view = remember(context) { CrystalEglView(context) }

    DisposableEffect(lifecycleOwner, view, isActive) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> view.sceneActive = isActive
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> view.sceneActive = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        view.sceneActive = isActive && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            view.sceneActive = false
        }
    }

    AndroidView(
        factory = { view },
        modifier = modifier,
        update = { v ->
            v.interactive = interactive
            v.playTapSound = playTapSound
            v.renderer.setTargetGem(gem, useCutStar, locked, qualityLevel, transparentBackground)
            val resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            v.sceneActive = isActive && resumed
        },
    )
}

private class CrystalEglView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {

    val renderer = CrystalGlRenderer()
    private var thread: RenderThread? = null
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var tapCount = 0

    @Volatile var interactive = true
    @Volatile var playTapSound = true
    @Volatile var sceneActive = true
        set(value) {
            if (field != value) {
                field = value
                thread?.setActive(value)
            }
        }

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!interactive) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                downX = event.x
                downY = event.y
                moved = false
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastX
                val dy = event.y - lastY
                if (!moved && (abs(event.x - downX) > 10f || abs(event.y - downY) > 10f)) {
                    moved = true
                }
                if (moved) renderer.dragBy(dx, dy)
                lastX = event.x
                lastY = event.y
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!moved) {
                    renderer.triggerPulse()
                    if (playTapSound) {
                        StarChimeSynth.playGemFacetTap(tapCount++)
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        stopThread()
        thread = RenderThread(surface, width, height, renderer, sceneActive).also { it.start() }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        thread?.notifySize(width, height)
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
        thread?.requestStop()
        thread?.let { t ->
            try {
                t.join(700)
            } catch (_: InterruptedException) {
            }
        }
        thread = null
    }

    private class RenderThread(
        private val st: SurfaceTexture,
        private var w: Int,
        private var h: Int,
        private val renderer: CrystalGlRenderer,
        initialActive: Boolean,
    ) : Thread("GlazeCrystalEGL") {
        private val lock = ReentrantLock()
        private val cond = lock.newCondition()
        @Volatile private var running = true
        @Volatile private var active = initialActive
        @Volatile private var sizeDirty = false

        private var disp: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var ctx: EGLContext = EGL14.EGL_NO_CONTEXT
        private var surf: EGLSurface = EGL14.EGL_NO_SURFACE

        fun setActive(v: Boolean) = lock.withLock {
            active = v
            cond.signalAll()
        }

        fun notifySize(nw: Int, nh: Int) = lock.withLock {
            w = nw.coerceAtLeast(1)
            h = nh.coerceAtLeast(1)
            sizeDirty = true
            cond.signalAll()
        }

        fun requestStop() = lock.withLock {
            running = false
            cond.signalAll()
        }

        override fun run() {
            if (!initEgl()) return
            try {
                renderer.onSurfaceCreated()
                renderer.onSurfaceChanged(w, h)
                var lastNs = SystemClock.elapsedRealtimeNanos()
                while (running) {
                    lock.withLock {
                        while (running && !active) {
                            cond.await()
                            lastNs = SystemClock.elapsedRealtimeNanos()
                        }
                    }
                    if (!running) break
                    if (sizeDirty) {
                        val nw: Int
                        val nh: Int
                        lock.withLock {
                            nw = w
                            nh = h
                            sizeDirty = false
                        }
                        renderer.onSurfaceChanged(nw, nh)
                    }
                    val startNs = SystemClock.elapsedRealtimeNanos()
                    val dt = ((startNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.08f)
                    lastNs = startNs
                    renderer.drawFrame(dt)
                    EGL14.eglSwapBuffers(disp, surf)

                    val targetMs = if (renderer.qualityLevel == StarQualityLevel.SAVER) 33L else 16L
                    val sleepMs = targetMs - (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L
                    if (sleepMs > 2L) {
                        lock.withLock {
                            if (running && active) {
                                try {
                                    cond.awaitNanos(sleepMs * 1_000_000L)
                                } catch (_: InterruptedException) {
                                }
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.e("GlazeCrystalEGL", "Crystal render failed", e)
            } finally {
                renderer.release()
                releaseEgl()
            }
        }

        private fun initEgl(): Boolean {
            disp = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (disp == EGL14.EGL_NO_DISPLAY) return false
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(disp, ver, 0, ver, 1)) return false
            val attribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, 0x00000040,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE,
            )
            val cfgs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            if (!EGL14.eglChooseConfig(disp, attribs, 0, cfgs, 0, 1, num, 0) || num[0] <= 0) return false
            val cfg = cfgs[0] ?: return false
            ctx = EGL14.eglCreateContext(
                disp, cfg, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0,
            )
            if (ctx == EGL14.EGL_NO_CONTEXT) return false
            surf = EGL14.eglCreateWindowSurface(disp, cfg, st, intArrayOf(EGL14.EGL_NONE), 0)
            if (surf == EGL14.EGL_NO_SURFACE) return false
            return EGL14.eglMakeCurrent(disp, surf, surf, ctx)
        }

        private fun releaseEgl() {
            if (disp != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(disp, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surf != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(disp, surf)
                if (ctx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(disp, ctx)
                EGL14.eglTerminate(disp)
            }
            disp = EGL14.EGL_NO_DISPLAY
            surf = EGL14.EGL_NO_SURFACE
            ctx = EGL14.EGL_NO_CONTEXT
        }
    }
}

private class CrystalGlRenderer {
    private var progBg = 0
    private var progGem = 0
    private var progExtract = 0
    private var progBlur = 0
    private var progComposite = 0

    private var emptyVao = 0
    private var gemVao = 0
    private var gemVbo = 0
    private var mesh: CrystalMesh = CrystalGeometry.buildBrilliantGem(CrystalGeometry.profileForGem(null))
    private var meshDirty = true

    private var sceneFbo = 0
    private var sceneTex = 0
    private var sceneDepthRb = 0
    private var bloomFboA = 0
    private var bloomTexA = 0
    private var bloomFboB = 0
    private var bloomTexB = 0

    private var width = 1
    private var height = 1
    private var fboDirty = true

    @Volatile private var profile = CrystalGeometry.profileForGem(null)
    @Volatile private var useCutStar = false
    @Volatile private var locked = false
    @Volatile private var transparentBg = false
    @Volatile var qualityLevel: StarQualityLevel = StarQualityLevel.ULTRA

    private var rotYaw = 0.45f
    private var rotPitch = 0.36f
    private var velYaw = 0f
    private var velPitch = 0f
    private var pulse = 0f
    private var time = 0f

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private val vp = FloatArray(16)
    private val rot3 = FloatArray(9)

    fun setTargetGem(
        gem: RareGemType?,
        cutStar: Boolean,
        isLocked: Boolean,
        quality: StarQualityLevel,
        transparent: Boolean,
    ) {
        if (profile.gem != gem || useCutStar != cutStar) {
            profile = CrystalGeometry.profileForGem(gem)
            useCutStar = cutStar
            mesh = if (cutStar) CrystalGeometry.buildCutStar() else CrystalGeometry.buildBrilliantGem(profile)
            meshDirty = true
            pulse = 0.9f
        }
        locked = isLocked
        qualityLevel = quality
        transparentBg = transparent
    }

    fun dragBy(dx: Float, dy: Float) {
        val s = 0.0085f
        velYaw = dx * s * 0.6f
        velPitch = dy * s * 0.45f
        rotYaw += dx * s
        rotPitch = (rotPitch + dy * s).coerceIn(-0.95f, 1.05f)
    }

    fun triggerPulse() {
        pulse = 1.0f
    }

    fun onSurfaceCreated() {
        val vao = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        emptyVao = vao[0]

        progBg = buildProgram(CrystalDiamondShaders.FULLSCREEN_VERT, CrystalDiamondShaders.SHOWCASE_BG_FRAG)
        progGem = buildProgram(CrystalDiamondShaders.GEM_VERT, CrystalDiamondShaders.GEM_FRAG)
        progExtract = buildProgram(CrystalDiamondShaders.FULLSCREEN_VERT, CrystalDiamondShaders.BLOOM_EXTRACT_FRAG)
        progBlur = buildProgram(CrystalDiamondShaders.FULLSCREEN_VERT, CrystalDiamondShaders.BLOOM_BLUR_FRAG)
        progComposite = buildProgram(CrystalDiamondShaders.FULLSCREEN_VERT, CrystalDiamondShaders.COMPOSITE_FRAG)

        val gVao = IntArray(1)
        val gVbo = IntArray(1)
        GLES30.glGenVertexArrays(1, gVao, 0)
        GLES30.glGenBuffers(1, gVbo, 0)
        gemVao = gVao[0]
        gemVbo = gVbo[0]
        meshDirty = true
        fboDirty = true
    }

    fun onSurfaceChanged(w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        fboDirty = true
    }

    fun drawFrame(dt: Float) {
        time += dt
        pulse = (pulse - dt * 1.45f).coerceAtLeast(0f)

        rotYaw += velYaw
        rotPitch = (rotPitch + velPitch).coerceIn(-0.95f, 1.05f)
        val damp = exp(-dt * 4.2f)
        velYaw *= damp
        velPitch *= damp
        if (abs(velYaw) < 0.0008f) {
            rotYaw += dt * 0.42f
        }

        if (fboDirty) {
            rebuildFbos()
            fboDirty = false
        }
        if (meshDirty) {
            uploadMesh()
            meshDirty = false
        }

        val p = profile
        val bounces = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 6
            StarQualityLevel.BALANCED -> 4
            StarQualityLevel.SAVER -> 2
        }

        // 1. 场景离屏绘制
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(0f, 0f, 0f, if (transparentBg) 0f else 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 背景光晕舞台
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(progBg)
        GLES30.glUniform2f(loc(progBg, "uResolution"), width.toFloat(), height.toFloat())
        GLES30.glUniform1f(loc(progBg, "uTime"), time)
        GLES30.glUniform3f(loc(progBg, "uAccentColor"), p.accentColor[0], p.accentColor[1], p.accentColor[2])
        GLES30.glUniform3f(loc(progBg, "uBodyColor"), p.bodyColor[0], p.bodyColor[1], p.bodyColor[2])
        GLES30.glUniform1f(loc(progBg, "uPulse"), pulse)
        GLES30.glUniform1f(loc(progBg, "uTransparentBg"), if (transparentBg) 1f else 0f)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        // 相机与旋转矩阵（竖屏宽高比自适应拉远并微移视觉中心，确保宝石完整居中不被左右/底尖裁切）
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(proj, 0, 36f, aspect, 0.2f, 24f)
        val bobY = sin(time * 1.4f) * 0.04f
        val baseZ = if (useCutStar) 4.15f else 4.0f
        val camZ = if (aspect < 0.85f) baseZ * (0.85f / aspect.coerceAtLeast(0.42f)) else baseZ
        val lookY = if (useCutStar) 0f else -0.14f
        Matrix.setLookAtM(view, 0, 0f, 0.26f + lookY, camZ, 0f, bobY + lookY, 0f, 0f, 1f, 0f)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, 0f, bobY, 0f)
        Matrix.rotateM(model, 0, (rotPitch * 180f / PI.toFloat()), 1f, 0f, 0f)
        Matrix.rotateM(model, 0, (rotYaw * 180f / PI.toFloat()), 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        // 提取 3×3 旋转矩阵
        rot3[0] = model[0]; rot3[1] = model[1]; rot3[2] = model[2]
        rot3[3] = model[4]; rot3[4] = model[5]; rot3[5] = model[6]
        rot3[6] = model[8]; rot3[7] = model[9]; rot3[8] = model[10]

        // 绘制 3D 物理折射切面宝石
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glUseProgram(progGem)
        GLES30.glUniformMatrix4fv(loc(progGem, "uMvp"), 1, false, mvp, 0)
        GLES30.glUniformMatrix3fv(loc(progGem, "uRot"), 1, false, rot3, 0)
        GLES30.glUniform3f(loc(progGem, "uCamPos"), 0f, 0.12f, camZ)
        GLES30.glUniform1f(loc(progGem, "uTime"), time)
        GLES30.glUniform3f(loc(progGem, "uBodyColor"), p.bodyColor[0], p.bodyColor[1], p.bodyColor[2])
        GLES30.glUniform3f(loc(progGem, "uAccentColor"), p.accentColor[0], p.accentColor[1], p.accentColor[2])
        GLES30.glUniform1f(loc(progGem, "uIor"), p.ior)
        GLES30.glUniform1f(loc(progGem, "uDispersion"), p.dispersion)
        GLES30.glUniform1f(loc(progGem, "uAbsorption"), p.absorption)
        GLES30.glUniform1f(loc(progGem, "uRimStrength"), p.rimStrength)
        GLES30.glUniform1f(loc(progGem, "uIridescence"), p.iridescence)
        GLES30.glUniform1i(loc(progGem, "uBounces"), bounces)
        GLES30.glUniform1i(loc(progGem, "uPlaneCount"), mesh.planeCount)
        GLES30.glUniform4fv(loc(progGem, "uPlanes"), CrystalMesh.MAX_PLANES, mesh.planeData, 0)
        GLES30.glUniform1f(loc(progGem, "uPulse"), pulse)
        GLES30.glUniform1f(loc(progGem, "uLocked"), if (locked) 1f else 0f)
        GLES30.glBindVertexArray(gemVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)

        // 2. HDR Bloom 提取与模糊
        val bw = (width / 2).coerceAtLeast(1)
        val bh = (height / 2).coerceAtLeast(1)
        GLES30.glViewport(0, 0, bw, bh)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
        GLES30.glUseProgram(progExtract)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        GLES30.glUniform1i(loc(progExtract, "uSceneTex"), 0)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        val blurRounds = if (qualityLevel == StarQualityLevel.ULTRA) 2 else 1
        for (i in 0 until blurRounds) {
            val scale = 1f + i * 0.9f
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB)
            GLES30.glUseProgram(progBlur)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
            GLES30.glUniform1i(loc(progBlur, "uTex"), 0)
            GLES30.glUniform2f(loc(progBlur, "uDir"), scale / bw, 0f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexB)
            GLES30.glUniform2f(loc(progBlur, "uDir"), 0f, scale / bh)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        }

        // 3. ACES 合成上屏
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glUseProgram(progComposite)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        GLES30.glUniform1i(loc(progComposite, "uSceneTex"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
        GLES30.glUniform1i(loc(progComposite, "uBloomTex"), 1)
        GLES30.glUniform1f(loc(progComposite, "uBloomStrength"), if (locked) 0.25f else 0.65f + 0.25f * pulse)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
    }

    private fun uploadMesh() {
        val data = mesh.vertexData
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data)
            flip()
        }
        val stride = CrystalMesh.FLOATS_PER_VERTEX * 4
        GLES30.glBindVertexArray(gemVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gemVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 36)
        GLES30.glBindVertexArray(0)
    }

    private fun rebuildFbos() {
        deleteFbo(sceneFbo, sceneTex)
        if (sceneDepthRb != 0) {
            GLES30.glDeleteRenderbuffers(1, intArrayOf(sceneDepthRb), 0)
            sceneDepthRb = 0
        }
        deleteFbo(bloomFboA, bloomTexA)
        deleteFbo(bloomFboB, bloomTexB)

        val s = createFbo(width, height, withDepth = true)
        sceneFbo = s.first; sceneTex = s.second; sceneDepthRb = s.third
        val bw = (width / 2).coerceAtLeast(64)
        val bh = (height / 2).coerceAtLeast(64)
        val a = createFbo(bw, bh, withDepth = false)
        bloomFboA = a.first; bloomTexA = a.second
        val b = createFbo(bw, bh, withDepth = false)
        bloomFboB = b.first; bloomTexB = b.second
    }

    private fun createFbo(w: Int, h: Int, withDepth: Boolean): Triple<Int, Int, Int> {
        val fbo = IntArray(1); val tex = IntArray(1)
        GLES30.glGenFramebuffers(1, fbo, 0)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, tex[0], 0)
        var depthRb = 0
        if (withDepth) {
            val rb = IntArray(1)
            GLES30.glGenRenderbuffers(1, rb, 0)
            depthRb = rb[0]
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, depthRb)
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, w, h)
            GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, depthRb)
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return Triple(fbo[0], tex[0], depthRb)
    }

    private fun deleteFbo(fbo: Int, tex: Int) {
        if (fbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
        if (tex != 0) GLES30.glDeleteTextures(1, intArrayOf(tex), 0)
    }

    fun release() {
        deleteFbo(sceneFbo, sceneTex)
        if (sceneDepthRb != 0) GLES30.glDeleteRenderbuffers(1, intArrayOf(sceneDepthRb), 0)
        deleteFbo(bloomFboA, bloomTexA)
        deleteFbo(bloomFboB, bloomTexB)
        intArrayOf(emptyVao, gemVao).filter { it != 0 }.forEach { GLES30.glDeleteVertexArrays(1, intArrayOf(it), 0) }
        if (gemVbo != 0) GLES30.glDeleteBuffers(1, intArrayOf(gemVbo), 0)
        intArrayOf(progBg, progGem, progExtract, progBlur, progComposite).filter { it != 0 }.forEach { GLES30.glDeleteProgram(it) }
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = compile(GLES30.GL_VERTEX_SHADER, vs)
        val f = compile(GLES30.GL_FRAGMENT_SHADER, fs)
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, v)
        GLES30.glAttachShader(p, f)
        GLES30.glLinkProgram(p)
        GLES30.glDeleteShader(v)
        GLES30.glDeleteShader(f)
        return p
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val ok = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) Log.e("CrystalGlRenderer", "Shader err: ${GLES30.glGetShaderInfoLog(s)}")
        return s
    }

    private fun loc(p: Int, name: String) = GLES30.glGetUniformLocation(p, name)
}
