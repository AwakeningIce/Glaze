package com.snuff.glaze.star.crystal

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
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
import com.snuff.glaze.R
import com.snuff.glaze.data.model.RareGemType
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.audio.StarChimeSynth
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * 3D 物理折射切面水晶 / 稀有宝石展示表面（独立 EGL14 + TextureView + 原生 120Hz Choreographer）。
 *
 * - 当本地 `starpause_pack` 资产就绪时：
 *   - `gem != null`：启用 1:1 复刻 StarPause 的 18 通道稀有宝石特效栈（6 次全内反射、色散、星环/编织环、星尘、伴星、距离场柔光、8 芒耀斑、howl 冲击波）+ `RGBA16F` 双尺度 HDR Bloom + ACES；
 *   - `gem == null`：启用 `stars-v2` 真实 `diamond.mesh` + `showcase_shape_map.rgba16f` + `showcase_environment.rgba16f` 立方体光学追踪；
 * - 资产包缺失时自动回退程序化 `CrystalGeometry` + `CrystalDiamondShaders`，保证零崩溃。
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
    colorIndex: Int = 2,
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
            v.renderer.setTargetGem(gem, useCutStar, locked, qualityLevel, transparentBackground, colorIndex)
            val resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            v.sceneActive = isActive && resumed
        },
    )
}

private class CrystalEglView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    val renderer = CrystalGlRenderer(context.applicationContext)
    private var thread: CrystalRenderThread? = null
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
        thread = CrystalRenderThread(surface, width, height, renderer, sceneActive).also { it.start() }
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
                t.join(800)
            } catch (_: InterruptedException) {
            }
        }
        thread = null
    }

    private class CrystalRenderThread(
        private val st: SurfaceTexture,
        @Volatile private var w: Int,
        @Volatile private var h: Int,
        private val renderer: CrystalGlRenderer,
        initialActive: Boolean,
    ) : Thread("GlazeCrystalEGL"), Choreographer.FrameCallback {
        @Volatile private var running = true
        @Volatile private var active = initialActive
        @Volatile private var sizeDirty = false
        @Volatile private var looper: Looper? = null
        @Volatile private var handler: Handler? = null
        private var choreographer: Choreographer? = null

        private var disp: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var ctx: EGLContext = EGL14.EGL_NO_CONTEXT
        private var surf: EGLSurface = EGL14.EGL_NO_SURFACE
        private var lastFrameNs = 0L
        private var lastDrawNs = 0L

        fun setActive(v: Boolean) {
            active = v
            handler?.post {
                val ch = choreographer ?: return@post
                ch.removeFrameCallback(this)
                if (running && active) {
                    lastFrameNs = 0L
                    ch.postFrameCallback(this)
                }
            }
        }

        fun notifySize(nw: Int, nh: Int) {
            w = nw.coerceAtLeast(1)
            h = nh.coerceAtLeast(1)
            sizeDirty = true
        }

        fun requestStop() {
            running = false
            handler?.post {
                choreographer?.removeFrameCallback(this)
                looper?.quitSafely()
            }
        }

        override fun run() {
            Looper.prepare()
            val myLooper = Looper.myLooper() ?: return
            looper = myLooper
            handler = Handler(myLooper)

            if (!initEgl()) {
                releaseEgl()
                return
            }
            try {
                renderer.onSurfaceCreated()
                renderer.onSurfaceChanged(w, h)
                choreographer = Choreographer.getInstance()
                if (running && active) {
                    choreographer?.postFrameCallback(this)
                }
                Looper.loop()
            } catch (e: Throwable) {
                Log.e("GlazeCrystal", "Crystal render loop failed", e)
            } finally {
                choreographer?.removeFrameCallback(this)
                renderer.release()
                releaseEgl()
            }
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!running || !active) return
            val ch = choreographer ?: return

            if (renderer.qualityLevel == StarQualityLevel.SAVER && lastDrawNs != 0L) {
                val elapsedMs = (frameTimeNanos - lastDrawNs) / 1_000_000L
                if (elapsedMs < 30L) {
                    ch.postFrameCallback(this)
                    return
                }
            }

            if (sizeDirty) {
                sizeDirty = false
                renderer.onSurfaceChanged(w, h)
            }

            val dt = if (lastFrameNs == 0L) {
                0.016f
            } else {
                ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.004f, 0.06f)
            }
            lastFrameNs = frameTimeNanos
            lastDrawNs = frameTimeNanos

            try {
                renderer.drawFrame(dt)
                EGL14.eglSwapBuffers(disp, surf)
            } catch (e: Throwable) {
                Log.e("GlazeCrystal", "Crystal frame error", e)
            }

            if (running && active) {
                ch.postFrameCallback(this)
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

private class CrystalGlRenderer(private val context: Context) {
    companion object {
        private const val TAG = "GlazeCrystal"
        private const val FULLSCREEN_VERT = """#version 300 es
void main() {
    gl_Position = vec4((gl_VertexID == 1 || gl_VertexID == 3) ? 1.0 : -1.0, gl_VertexID >= 2 ? 1.0 : -1.0, 0.0, 1.0);
}"""
    }

    // ---- StarPause 高精 HDR 管线资源 ----
    private var hdrPipelineReady = false
    private var diamondMeshReady = false
    private var studioCubeTex = 0
    private var showcaseShapeCubeTex = 0
    private var glassPalette: List<FloatArray> = CrystalAssetLoader.DEFAULT_GLASS_PALETTE
    private var specialGemRenderer: SpecialGemRenderer? = null

    private var progDiamondShowcase = 0
    private var progShowcaseBloom = 0
    private var progShowcaseComposite = 0
    private var diamondVao = 0
    private var diamondVbo = 0
    private var diamondVertexCount = 0

    private var hdrFbo = 0
    private var hdrTex = 0
    private var msaaFbo = 0
    private var msaaColorRb = 0
    private var msaaSamples = 0
    private val bloomFbos = IntArray(4)
    private val bloomTexs = IntArray(4)
    private var renderW = 1
    private var renderH = 1

    // ---- 程序化兜底管线资源 ----
    private var progBg = 0
    private var progGem = 0
    private var progExtract = 0
    private var progBlur = 0
    private var progComposite = 0
    private var gemVao = 0
    private var gemVbo = 0
    private var fallbackMesh: CrystalMesh = CrystalGeometry.buildBrilliantGem(CrystalGeometry.profileForGem(null))
    private var fallbackMeshDirty = true
    private var fbSceneFbo = 0
    private var fbSceneTex = 0
    private var fbSceneDepthRb = 0
    private var fbBloomFboA = 0
    private var fbBloomTexA = 0
    private var fbBloomFboB = 0
    private var fbBloomTexB = 0

    private var emptyVao = 0
    private var width = 1
    private var height = 1
    private var fboDirty = true

    @Volatile private var targetGem: RareGemType? = null
    @Volatile private var profile = CrystalGeometry.profileForGem(null)
    @Volatile private var useCutStar = false
    @Volatile private var locked = false
    @Volatile private var transparentBg = false
    @Volatile private var colorIndex = 2
    @Volatile var qualityLevel: StarQualityLevel = StarQualityLevel.ULTRA
    private var lastQualityForFbo: StarQualityLevel = StarQualityLevel.ULTRA

    private var rotYaw = 0.25f
    private var rotPitch = 0.14f
    private var velYaw = 0f
    private var velPitch = 0f
    private var pulse = 0f
    private var howlAgeSec = 99f
    private var time = 0f

    private val rotMat3 = FloatArray(9)
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val vp = FloatArray(16)
    private val mvp = FloatArray(16)

    // 高斯权重缓存
    private val gaussianCache = HashMap<Int, Pair<Int, FloatArray>>()

    fun setTargetGem(
        gem: RareGemType?,
        cutStar: Boolean,
        isLocked: Boolean,
        quality: StarQualityLevel,
        transparent: Boolean,
        newColorIndex: Int,
    ) {
        val changed = targetGem != gem || useCutStar != cutStar || colorIndex != newColorIndex
        if (changed) {
            targetGem = gem
            useCutStar = cutStar
            colorIndex = newColorIndex
            profile = CrystalGeometry.profileForGem(gem)
            fallbackMesh = if (cutStar) CrystalGeometry.buildCutStar() else CrystalGeometry.buildBrilliantGem(profile)
            fallbackMeshDirty = true
            pulse = 0.85f
            howlAgeSec = 0f
        }
        locked = isLocked
        if (qualityLevel != quality) {
            qualityLevel = quality
            fboDirty = true
        }
        transparentBg = transparent
    }

    fun dragBy(dx: Float, dy: Float) {
        val s = 0.0085f
        velYaw = dx * s * 0.55f
        velPitch = dy * s * 0.40f
        rotYaw += dx * s
        rotPitch = (rotPitch + dy * s).coerceIn(-0.95f, 0.95f)
    }

    fun triggerPulse() {
        pulse = 1.0f
        howlAgeSec = 0f
    }

    fun onSurfaceCreated() {
        val vao = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        emptyVao = vao[0]

        val maxSamplesArr = IntArray(1)
        GLES20.glGetIntegerv(GLES30.GL_MAX_SAMPLES, maxSamplesArr, 0)
        msaaSamples = maxSamplesArr[0].coerceIn(1, 4)

        initHdrPipeline()
        if (!hdrPipelineReady || !diamondMeshReady) {
            initFallbackPipeline()
        }
        fboDirty = true
    }

    private fun initHdrPipeline() {
        if (!CrystalAssetLoader.hasStudioEnvironment(context)) {
            Log.i(TAG, "未检测到 starpause_pack 展台环境贴图，启用程序化兜底水晶渲染器")
            return
        }
        try {
            studioCubeTex = CrystalAssetLoader.decodeAndUploadCubeMap(
                context, "crystal/showcase_environment.rgba16f", size = 512, generateMipmaps = true,
            )
            if (studioCubeTex == 0) return

            glassPalette = CrystalAssetLoader.loadShowcasePalette(context)
            progShowcaseBloom = linkProgram(FULLSCREEN_VERT, readRaw(R.raw.glaze_crystal_showcase_bloom_frag))
            progShowcaseComposite = linkProgram(FULLSCREEN_VERT, readRaw(R.raw.glaze_crystal_showcase_composite_frag))
            specialGemRenderer = SpecialGemRenderer(context)

            if (CrystalAssetLoader.hasDiamondShowcaseAssets(context)) {
                val mesh = CrystalAssetLoader.loadDiamondMesh(context)
                showcaseShapeCubeTex = CrystalAssetLoader.decodeAndUploadCubeMap(
                    context, "crystal/showcase_shape_map.rgba16f", size = 512, generateMipmaps = false,
                )
                if (mesh != null && showcaseShapeCubeTex != 0) {
                    val commonSrc = readRaw(R.raw.glaze_crystal_diamond_common)
                    val vertSrc = readRaw(R.raw.glaze_crystal_diamond_vert)
                    val showcaseFrag = readRaw(R.raw.glaze_crystal_showcase_frag)
                    progDiamondShowcase = linkProgram(vertSrc, "#version 300 es\n$commonSrc\n$showcaseFrag")

                    val vaoArr = IntArray(1)
                    val vboArr = IntArray(1)
                    GLES30.glGenVertexArrays(1, vaoArr, 0)
                    GLES20.glGenBuffers(1, vboArr, 0)
                    diamondVao = vaoArr[0]
                    diamondVbo = vboArr[0]
                    diamondVertexCount = mesh.vertexCount

                    val buf = ByteBuffer.allocateDirect(mesh.interleavedVertices.size * 4)
                        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                            put(mesh.interleavedVertices)
                            flip()
                        }
                    GLES30.glBindVertexArray(diamondVao)
                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, diamondVbo)
                    GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, mesh.interleavedVertices.size * 4, buf, GLES20.GL_STATIC_DRAW)
                    for (attr in 0 until 5) {
                        GLES20.glEnableVertexAttribArray(attr)
                        GLES20.glVertexAttribPointer(attr, 3, GLES20.GL_FLOAT, false, 60, attr * 12)
                    }
                    GLES30.glBindVertexArray(0)
                    diamondMeshReady = progDiamondShowcase != 0
                }
            }
            hdrPipelineReady = progShowcaseBloom != 0 && progShowcaseComposite != 0 && specialGemRenderer != null
        } catch (e: Throwable) {
            Log.e(TAG, "初始化 StarPause 高精 HDR 管线失败，回退程序化路径", e)
            hdrPipelineReady = false
        }
    }

    private fun initFallbackPipeline() {
        if (progGem != 0) return
        progBg = linkProgram(CrystalDiamondShaders.FULLSCREEN_VERT, CrystalDiamondShaders.SHOWCASE_BG_FRAG)
        progGem = linkProgram(CrystalDiamondShaders.GEM_VERT, CrystalDiamondShaders.GEM_FRAG)
        progExtract = linkProgram(CrystalDiamondShaders.FULLSCREEN_VERT, CrystalDiamondShaders.BLOOM_EXTRACT_FRAG)
        progBlur = linkProgram(CrystalDiamondShaders.FULLSCREEN_VERT, CrystalDiamondShaders.BLOOM_BLUR_FRAG)
        progComposite = linkProgram(CrystalDiamondShaders.FULLSCREEN_VERT, CrystalDiamondShaders.COMPOSITE_FRAG)
        val gVao = IntArray(1)
        val gVbo = IntArray(1)
        GLES30.glGenVertexArrays(1, gVao, 0)
        GLES20.glGenBuffers(1, gVbo, 0)
        gemVao = gVao[0]
        gemVbo = gVbo[0]
        fallbackMeshDirty = true
    }

    fun onSurfaceChanged(w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        fboDirty = true
    }

    fun drawFrame(dt: Float) {
        time += dt
        pulse = (pulse - dt * 1.45f).coerceAtLeast(0f)
        if (howlAgeSec < 10f) howlAgeSec += dt

        rotYaw += velYaw
        rotPitch = (rotPitch + velPitch).coerceIn(-0.95f, 0.95f)
        val damp = exp(-dt * 4.2f)
        velYaw *= damp
        velPitch *= damp
        if (abs(velYaw) < 0.0008f) {
            rotYaw += dt * 0.38f
        }

        if (fboDirty || lastQualityForFbo != qualityLevel) {
            rebuildFbos()
            lastQualityForFbo = qualityLevel
            fboDirty = false
        }

        val gem = targetGem
        if (hdrPipelineReady && (gem != null || diamondMeshReady)) {
            drawHdrShowcase(gem)
        } else {
            drawFallback()
        }
    }

    private fun drawHdrShowcase(gem: RareGemType?) {
        val isSpecial = gem != null
        val useMsaa = msaaFbo != 0 && qualityLevel != StarQualityLevel.SAVER
        val targetFbo = if (useMsaa) msaaFbo else hdrFbo

        // 构建旋转矩阵：微幅悬浮 + 拖转欧拉角
        val pitch = rotPitch + sin(time * 0.9f) * 0.05f
        val yaw = rotYaw
        val cp = cos(pitch); val sp = sin(pitch)
        val cy = cos(yaw); val sy = sin(yaw)
        // Column-major: R = Ry * Rx
        rotMat3[0] = cy;       rotMat3[1] = 0f;  rotMat3[2] = -sy
        rotMat3[3] = sy * sp;  rotMat3[4] = cp;  rotMat3[5] = cy * sp
        rotMat3[6] = sy * cp;  rotMat3[7] = -sp; rotMat3[8] = cy * cp

        val aspect = renderW.toFloat() / renderH.coerceAtLeast(1)
        val fovDeg = 34f
        val tanHalfV = tan(Math.toRadians((fovDeg * 0.5).toDouble())).toFloat()
        val tanHalfH = tanHalfV * aspect
        val baseRadius = if (isSpecial) 0.92f else 0.98f
        // 竖屏/紧凑窗口自适应留足星环与辉光边距
        val radius = baseRadius * (1f + pulse * 0.04f)
        val minSpan = min(tanHalfH, tanHalfV)
        val fitFactor = if (isSpecial) 2.25f else 1.80f
        val camDist = (radius * fitFactor / minSpan).coerceIn(3.6f, 11.5f)
        val opacity = if (locked) 0.56f else 1.0f

        // 1. 离屏 HDR 场景绘制
        GLES20.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, targetFbo)
        GLES20.glViewport(0, 0, renderW, renderH)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        if (isSpecial && gem != null) {
            specialGemRenderer?.draw(
                gem = gem,
                studioCubeTex = studioCubeTex,
                orientationMat3 = rotMat3,
                timeSec = time,
                opacity = opacity,
                viewportW = renderW.toFloat(),
                viewportH = renderH.toFloat(),
                radius = radius,
                cameraDist = camDist,
                tanHalfV = tanHalfV,
                pulseAmount = pulse,
                howlAgeSec = howlAgeSec,
                highResShape = qualityLevel != StarQualityLevel.SAVER,
            )
        } else if (diamondMeshReady) {
            drawDiamondStar(radius, camDist, tanHalfH, tanHalfV)
        }

        // MSAA Resolve 至 HDR 纹理
        if (useMsaa) {
            GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, msaaFbo)
            GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, hdrFbo)
            GLES30.glBlitFramebuffer(0, 0, renderW, renderH, 0, 0, renderW, renderH, GLES20.GL_COLOR_BUFFER_BIT, GLES20.GL_NEAREST)
        }

        // 2. 双尺度 HDR Bloom（1/4 分辨率）
        val bw = (renderW + 3) / 4
        val bh = (renderH + 3) / 4
        val bloomR = min(renderW, renderH).toFloat() * 0.42f

        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES30.glBindVertexArray(emptyVao)

        GLES20.glUseProgram(progShowcaseBloom)
        GLES20.glUniform1i(loc(progShowcaseBloom, "mode"), 0)
        GLES20.glUniform4f(
            loc(progShowcaseBloom, "bloomParams"),
            if (isSpecial) 0.95f else 0.85f,
            0.25f,
            if (isSpecial) 1.0f else 0.0f,
            0f,
        )
        GLES20.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbos[0])
        GLES20.glViewport(0, 0, bw, bh)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hdrTex)
        GLES20.glUniform1i(loc(progShowcaseBloom, "source"), 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glUniform1i(loc(progShowcaseBloom, "mode"), 1)
        val radiusLoc = loc(progShowcaseBloom, "radius")
        val weightsLoc = loc(progShowcaseBloom, "weights")
        val totalLoc = loc(progShowcaseBloom, "total")
        val dirLoc = loc(progShowcaseBloom, "direction")
        for (pass in 0 until 2) {
            val sigma = ((bloomR / 4f) * if (pass == 0) 0.025f else 0.10f).coerceIn(0.6f, 16f)
            val (r, weights) = gaussianWeights(sigma)
            var total = 0f
            for (i in 0..(r * 2)) total += weights[i]
            GLES20.glUniform1i(radiusLoc, r)
            GLES20.glUniform1fv(weightsLoc, weights.size, weights, 0)
            GLES20.glUniform1f(totalLoc, total)

            GLES20.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbos[1])
            GLES20.glViewport(0, 0, bw, bh)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexs[0])
            GLES20.glUniform2i(dirLoc, 1, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            GLES20.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbos[pass + 2])
            GLES20.glViewport(0, 0, bw, bh)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexs[1])
            GLES20.glUniform2i(dirLoc, 0, 1)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }

        // 3. ACES + sRGB 合成上屏（保留透明通道以融入玻璃卡片 / 飞星覆盖层）
        GLES20.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(progShowcaseComposite)
        GLES20.glUniform1f(loc(progShowcaseComposite, "layerOpacity"), if (locked) 0.72f else 1.0f)
        GLES20.glUniform1f(loc(progShowcaseComposite, "isLinearHDR"), if (isSpecial) 1.0f else 0.0f)
        GLES20.glUniform2f(loc(progShowcaseComposite, "tileOrigin"), 0f, 0f)
        GLES20.glUniform2f(loc(progShowcaseComposite, "viewport"), width.toFloat(), height.toFloat())
        GLES20.glUniform2f(loc(progShowcaseComposite, "screenSize"), width.toFloat(), height.toFloat())
        if (transparentBg) {
            GLES20.glUniform4f(loc(progShowcaseComposite, "pageParams"), 0f, 0f, 0f, 0f)
        } else {
            // 深空宝石展台底色（线性空间）
            GLES20.glUniform4f(loc(progShowcaseComposite, "pageParams"), 0.002f, 0.004f, 0.015f, 1.0f)
        }
        GLES20.glUniform4f(loc(progShowcaseComposite, "imageParams"), 0f, 1f, 1f, 1.0f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hdrTex)
        GLES20.glUniform1i(loc(progShowcaseComposite, "scene"), 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexs[2])
        GLES20.glUniform1i(loc(progShowcaseComposite, "narrow"), 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexs[3])
        GLES20.glUniform1i(loc(progShowcaseComposite, "wide"), 2)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bloomTexs[3])
        GLES20.glUniform1i(loc(progShowcaseComposite, "pageImage"), 3)

        if (transparentBg) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        } else {
            GLES20.glDisable(GLES20.GL_BLEND)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES30.glBindVertexArray(0)
    }

    private fun drawDiamondStar(radius: Float, camDist: Float, tanHalfH: Float, tanHalfV: Float) {
        val slot = ((colorIndex % 5) + 5) % 5
        val glass = glassPalette[slot % glassPalette.size]
        val absorption = CrystalAssetLoader.DEFAULT_ABSORPTIONS[slot % CrystalAssetLoader.DEFAULT_ABSORPTIONS.size]

        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(progDiamondShowcase)
        GLES20.glUniform3f(loc(progDiamondShowcase, "cameraRight"), 1f, 0f, 0f)
        GLES20.glUniform3f(loc(progDiamondShowcase, "cameraUp"), 0f, 1f, 0f)
        GLES20.glUniform3f(loc(progDiamondShowcase, "cameraForward"), 0f, 0f, -1f)
        GLES20.glUniform4f(loc(progDiamondShowcase, "cameraPosition"), 0f, 0f, camDist, 1f)
        GLES20.glUniform4f(loc(progDiamondShowcase, "centerAndRadius"), 0f, 0f, 0f, radius)
        GLES20.glUniform2f(loc(progDiamondShowcase, "projectionScale"), tanHalfH, tanHalfV)
        GLES20.glUniformMatrix3fv(loc(progDiamondShowcase, "orientation"), 1, false, rotMat3, 0)
        GLES20.glUniform4f(loc(progDiamondShowcase, "glass"), glass[0], glass[1], glass[2], 1f)
        GLES20.glUniform4f(loc(progDiamondShowcase, "optics"), 1.52f, 0.025f, 1.15f, absorption)
        GLES20.glUniform4f(loc(progDiamondShowcase, "emission"), slot.toFloat(), 0f, 0f, 3.0f)
        GLES20.glUniform4f(loc(progDiamondShowcase, "glassLook"), 0.35f, 0f, 1f, 0.6f)
        GLES20.glUniform4f(loc(progDiamondShowcase, "coreAppearance"), 0f, 0f, time, 0f)
        GLES20.glUniform4f(loc(progDiamondShowcase, "artFacet"), 0f, 0f, 0f, 0f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_CUBE_MAP, showcaseShapeCubeTex)
        GLES20.glUniform1i(loc(progDiamondShowcase, "shapeMap"), 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_CUBE_MAP, studioCubeTex)
        GLES20.glUniform1i(loc(progDiamondShowcase, "studio"), 1)
        GLES30.glBindVertexArray(diamondVao)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, diamondVertexCount)
        GLES30.glBindVertexArray(0)
    }

    private fun drawFallback() {
        if (progGem == 0) initFallbackPipeline()
        if (fallbackMeshDirty) {
            uploadFallbackMesh()
            fallbackMeshDirty = false
        }
        val p = profile
        val bounces = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 6
            StarQualityLevel.BALANCED -> 4
            StarQualityLevel.SAVER -> 2
        }

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbSceneFbo)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(0f, 0f, 0f, if (transparentBg) 0f else 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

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
        rotMat3[0] = model[0]; rotMat3[1] = model[1]; rotMat3[2] = model[2]
        rotMat3[3] = model[4]; rotMat3[4] = model[5]; rotMat3[5] = model[6]
        rotMat3[6] = model[8]; rotMat3[7] = model[9]; rotMat3[8] = model[10]

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glUseProgram(progGem)
        GLES30.glUniformMatrix4fv(loc(progGem, "uMvp"), 1, false, mvp, 0)
        GLES30.glUniformMatrix3fv(loc(progGem, "uRot"), 1, false, rotMat3, 0)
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
        GLES30.glUniform1i(loc(progGem, "uPlaneCount"), fallbackMesh.planeCount)
        GLES30.glUniform4fv(loc(progGem, "uPlanes"), CrystalMesh.MAX_PLANES, fallbackMesh.planeData, 0)
        GLES30.glUniform1f(loc(progGem, "uPulse"), pulse)
        GLES30.glUniform1f(loc(progGem, "uLocked"), if (locked) 1f else 0f)
        GLES30.glBindVertexArray(gemVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, fallbackMesh.vertexCount)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)

        val bw = (width / 2).coerceAtLeast(1)
        val bh = (height / 2).coerceAtLeast(1)
        GLES30.glViewport(0, 0, bw, bh)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbBloomFboA)
        GLES30.glUseProgram(progExtract)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbSceneTex)
        GLES30.glUniform1i(loc(progExtract, "uSceneTex"), 0)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        val blurRounds = if (qualityLevel == StarQualityLevel.ULTRA) 2 else 1
        for (i in 0 until blurRounds) {
            val scale = 1f + i * 0.9f
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbBloomFboB)
            GLES30.glUseProgram(progBlur)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbBloomTexA)
            GLES30.glUniform1i(loc(progBlur, "uTex"), 0)
            GLES30.glUniform2f(loc(progBlur, "uDir"), scale / bw, 0f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbBloomFboA)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbBloomTexB)
            GLES30.glUniform2f(loc(progBlur, "uDir"), 0f, scale / bh)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        }

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glUseProgram(progComposite)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbSceneTex)
        GLES30.glUniform1i(loc(progComposite, "uSceneTex"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbBloomTexA)
        GLES30.glUniform1i(loc(progComposite, "uBloomTex"), 1)
        GLES30.glUniform1f(loc(progComposite, "uBloomStrength"), if (locked) 0.25f else 0.65f + 0.25f * pulse)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
    }

    private fun uploadFallbackMesh() {
        val data = fallbackMesh.vertexData
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data); flip()
        }
        val stride = CrystalMesh.FLOATS_PER_VERTEX * 4
        GLES30.glBindVertexArray(gemVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gemVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_DYNAMIC_DRAW)
        for (i in 0..3) {
            GLES30.glEnableVertexAttribArray(i)
            GLES30.glVertexAttribPointer(i, 3, GLES30.GL_FLOAT, false, stride, i * 12)
        }
        GLES30.glBindVertexArray(0)
    }

    private fun rebuildFbos() {
        if (hdrPipelineReady) {
            deleteHdrFbos()
            val scale = when (qualityLevel) {
                StarQualityLevel.ULTRA -> 1.0f
                StarQualityLevel.BALANCED -> 0.85f
                StarQualityLevel.SAVER -> 0.65f
            }
            renderW = (width * scale).toInt().coerceAtLeast(64)
            renderH = (height * scale).toInt().coerceAtLeast(64)

            val (hf, ht) = createRgba16fFbo(renderW, renderH)
            hdrFbo = hf; hdrTex = ht

            if (msaaSamples > 1 && qualityLevel != StarQualityLevel.SAVER) {
                val fboArr = IntArray(1)
                val rbArr = IntArray(1)
                GLES20.glGenFramebuffers(1, fboArr, 0)
                GLES20.glGenRenderbuffers(1, rbArr, 0)
                GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, rbArr[0])
                GLES30.glRenderbufferStorageMultisample(GLES20.GL_RENDERBUFFER, msaaSamples, GLES30.GL_RGBA16F, renderW, renderH)
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboArr[0])
                GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_RENDERBUFFER, rbArr[0])
                if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                    msaaFbo = fboArr[0]
                    msaaColorRb = rbArr[0]
                } else {
                    GLES20.glDeleteFramebuffers(1, fboArr, 0)
                    GLES20.glDeleteRenderbuffers(1, rbArr, 0)
                }
            }

            val bw = ((renderW + 3) / 4).coerceAtLeast(16)
            val bh = ((renderH + 3) / 4).coerceAtLeast(16)
            for (i in 0 until 4) {
                val (bf, bt) = createRgba16fFbo(bw, bh)
                bloomFbos[i] = bf
                bloomTexs[i] = bt
            }
        }
        if (progGem != 0) {
            deleteFallbackFbos()
            val s = createRgba8Fbo(width, height, withDepth = true)
            fbSceneFbo = s.first; fbSceneTex = s.second; fbSceneDepthRb = s.third
            val bw = (width / 2).coerceAtLeast(64)
            val bh = (height / 2).coerceAtLeast(64)
            val a = createRgba8Fbo(bw, bh, withDepth = false)
            fbBloomFboA = a.first; fbBloomTexA = a.second
            val b = createRgba8Fbo(bw, bh, withDepth = false)
            fbBloomFboB = b.first; fbBloomTexB = b.second
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    private fun createRgba16fFbo(w: Int, h: Int): Pair<Int, Int> {
        val fbo = IntArray(1)
        val tex = IntArray(1)
        GLES20.glGenFramebuffers(1, fbo, 0)
        GLES20.glGenTextures(1, tex, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
        GLES30.glTexStorage2D(GLES20.GL_TEXTURE_2D, 1, GLES30.GL_RGBA16F, w, h)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0])
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex[0], 0)
        return fbo[0] to tex[0]
    }

    private fun createRgba8Fbo(w: Int, h: Int, withDepth: Boolean): Triple<Int, Int, Int> {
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
        return Triple(fbo[0], tex[0], depthRb)
    }

    private fun gaussianWeights(sigma: Float): Pair<Int, FloatArray> {
        val key = (sigma * 4f).toInt().coerceIn(1, 200)
        gaussianCache[key]?.let { return it }
        val r = min(16, maxOf(1, ceil(sigma * 3f).toInt()))
        val w = FloatArray(97)
        val invTwoS2 = 1f / (2f * sigma * sigma)
        for (i in -r..r) {
            w[i + r] = exp(-(i * i) * invTwoS2)
        }
        return (r to w).also { gaussianCache[key] = it }
    }

    private fun deleteHdrFbos() {
        if (hdrFbo != 0) { GLES20.glDeleteFramebuffers(1, intArrayOf(hdrFbo), 0); hdrFbo = 0 }
        if (hdrTex != 0) { GLES20.glDeleteTextures(1, intArrayOf(hdrTex), 0); hdrTex = 0 }
        if (msaaFbo != 0) { GLES20.glDeleteFramebuffers(1, intArrayOf(msaaFbo), 0); msaaFbo = 0 }
        if (msaaColorRb != 0) { GLES20.glDeleteRenderbuffers(1, intArrayOf(msaaColorRb), 0); msaaColorRb = 0 }
        for (i in 0 until 4) {
            if (bloomFbos[i] != 0) { GLES20.glDeleteFramebuffers(1, intArrayOf(bloomFbos[i]), 0); bloomFbos[i] = 0 }
            if (bloomTexs[i] != 0) { GLES20.glDeleteTextures(1, intArrayOf(bloomTexs[i]), 0); bloomTexs[i] = 0 }
        }
    }

    private fun deleteFallbackFbos() {
        if (fbSceneFbo != 0) { GLES30.glDeleteFramebuffers(1, intArrayOf(fbSceneFbo), 0); fbSceneFbo = 0 }
        if (fbSceneTex != 0) { GLES30.glDeleteTextures(1, intArrayOf(fbSceneTex), 0); fbSceneTex = 0 }
        if (fbSceneDepthRb != 0) { GLES30.glDeleteRenderbuffers(1, intArrayOf(fbSceneDepthRb), 0); fbSceneDepthRb = 0 }
        if (fbBloomFboA != 0) { GLES30.glDeleteFramebuffers(1, intArrayOf(fbBloomFboA), 0); fbBloomFboA = 0 }
        if (fbBloomTexA != 0) { GLES30.glDeleteTextures(1, intArrayOf(fbBloomTexA), 0); fbBloomTexA = 0 }
        if (fbBloomFboB != 0) { GLES30.glDeleteFramebuffers(1, intArrayOf(fbBloomFboB), 0); fbBloomFboB = 0 }
        if (fbBloomTexB != 0) { GLES30.glDeleteTextures(1, intArrayOf(fbBloomTexB), 0); fbBloomTexB = 0 }
    }

    fun release() {
        specialGemRenderer?.close()
        specialGemRenderer = null
        deleteHdrFbos()
        deleteFallbackFbos()
        intArrayOf(studioCubeTex, showcaseShapeCubeTex).filter { it != 0 }.forEach {
            GLES20.glDeleteTextures(1, intArrayOf(it), 0)
        }
        studioCubeTex = 0
        showcaseShapeCubeTex = 0
        intArrayOf(emptyVao, diamondVao, gemVao).filter { it != 0 }.forEach {
            GLES30.glDeleteVertexArrays(1, intArrayOf(it), 0)
        }
        intArrayOf(diamondVbo, gemVbo).filter { it != 0 }.forEach {
            GLES20.glDeleteBuffers(1, intArrayOf(it), 0)
        }
        intArrayOf(
            progDiamondShowcase, progShowcaseBloom, progShowcaseComposite,
            progBg, progGem, progExtract, progBlur, progComposite,
        ).filter { it != 0 }.forEach { GLES20.glDeleteProgram(it) }
    }

    private fun readRaw(resId: Int): String =
        context.resources.openRawResource(resId).use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }

    private fun linkProgram(vs: String, fs: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) Log.e(TAG, "Showcase program link 失败: ${GLES20.glGetProgramInfoLog(p)}")
        GLES20.glDeleteShader(v)
        GLES20.glDeleteShader(f)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) Log.e(TAG, "Showcase shader compile 失败: ${GLES20.glGetShaderInfoLog(s)}")
        return s
    }

    private fun loc(p: Int, name: String) = GLES20.glGetUniformLocation(p, name)
}
