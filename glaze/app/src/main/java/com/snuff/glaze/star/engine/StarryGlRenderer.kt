package com.snuff.glaze.star.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import com.snuff.glaze.R
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.astronomy.AstronomyCalculator
import com.snuff.glaze.star.astronomy.SkyEphemerisSnapshot
import com.snuff.glaze.star.astronomy.SkyTimeMode
import com.snuff.glaze.star.astronomy.StarryBinaryCatalogLoader
import com.snuff.glaze.star.astronomy.StarryCatalog
import com.snuff.glaze.star.astronomy.StarryEnvironmentState
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

/**
 * 1:1 电影级 OpenGL ES 3.0 实时星空渲染引擎。
 * 对标 StarPause 原始着色器与二进制全天星表管线，彻底移除每像素 3D FBM 噪声开销，
 * 同时驱动「星空」主 Tab、「专注计时器」3D 星轨背景与系统动态壁纸。
 */
class StarryGlRenderer(private val context: Context? = null) {

    private val tag = "StarryGlRenderer"

    /** 带 uniform location 缓存的轻量 GLSL 程序封装（零每帧驱动查询）。 */
    private class GlProgram(val id: Int) {
        private val cache = HashMap<String, Int>(48)
        fun loc(name: String): Int = cache.getOrPut(name) { GLES30.glGetUniformLocation(id, name) }
        fun use() = GLES30.glUseProgram(id)
        fun u1i(name: String, v: Int) { val l = loc(name); if (l >= 0) GLES30.glUniform1i(l, v) }
        fun u1f(name: String, v: Float) { val l = loc(name); if (l >= 0) GLES30.glUniform1f(l, v) }
        fun u2f(name: String, x: Float, y: Float) { val l = loc(name); if (l >= 0) GLES30.glUniform2f(l, x, y) }
        fun u3f(name: String, x: Float, y: Float, z: Float) { val l = loc(name); if (l >= 0) GLES30.glUniform3f(l, x, y, z) }
        fun u4f(name: String, x: Float, y: Float, z: Float, w: Float) { val l = loc(name); if (l >= 0) GLES30.glUniform4f(l, x, y, z, w) }
        fun u4fv(name: String, v: FloatArray) { val l = loc(name); if (l >= 0) GLES30.glUniform4fv(l, 1, v, 0) }
        fun u3fv(name: String, v: FloatArray) { val l = loc(name); if (l >= 0) GLES30.glUniform3fv(l, 1, v, 0) }
        fun u1b(name: String, v: Boolean) { val l = loc(name); if (l >= 0) GLES30.glUniform1i(l, if (v) 1 else 0) }
        fun delete() { if (id != 0) GLES30.glDeleteProgram(id) }
    }

    private data class RenderTarget(
        val fbo: Int,
        val tex: Int,
        val width: Int,
        val height: Int,
    ) {
        fun delete() {
            if (fbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
            if (tex != 0) GLES30.glDeleteTextures(1, intArrayOf(tex), 0)
        }
    }

    // 核心着色器程序
    private var progEnv: GlProgram? = null
    private var progEnvSolarDisc: GlProgram? = null
    private var progAurora: GlProgram? = null
    private var progStars: GlProgram? = null
    private var progLines: GlProgram? = null
    private var progMeteors: GlProgram? = null
    private var progLegend: GlProgram? = null
    private var progFocusTrail: GlProgram? = null
    private var progTrailResolve: GlProgram? = null
    private var progBloomDown: GlProgram? = null
    private var progBloomUp: GlProgram? = null
    private var progComposite: GlProgram? = null

    private var auroraUseNoiseLookup = false
    private var useFloatFbo = true

    // 子引擎
    private val waterRipple = StarryWaterRippleSolver()
    private val planetRenderer = StarryPlanetRenderer(context)
    private val ghostCompanion: StarryGhostCompanionRenderer? = context?.let { StarryGhostCompanionRenderer(it) }
    private val envState = StarryEnvironmentState()

    // 空 VAO
    private var emptyVao = 0

    // 预烘焙纹理
    private var auroraNoiseTex = 0
    private var blackFallbackTex = 0
    private var m45PlateTex = 0
    private var bgSpriteTex = 0
    private var focusSpriteTex = 0
    private var scatterSpriteTex = 0

    // 星表数据与缓冲
    private var binaryCatalog: StarryBinaryCatalogLoader.BinarySkyCatalog? = null
    private var starVao = 0
    private var starVbo0 = 0
    private var starVbo1 = 0
    private var starVbo2 = 0
    private var starVboRecv = 0
    private var starCount = 0
    private var reflectionStarCount = 0
    private var starData2Array = FloatArray(0)
    private var starData2Buf: FloatBuffer? = null
    private var starMetaConstellationIdx = IntArray(0)
    private var starMetaFocusOrdinal = IntArray(0)
    private var starMetaKind = FloatArray(0)
    private var starLitDirty = true

    // 专注星轨专用 VAO（仅含 FOCUS + SCATTER）
    private var trailVao = 0
    private var trailVbo0 = 0
    private var trailVbo1 = 0
    private var trailVbo2 = 0
    private var trailCount = 0

    // 星座连线 VBO/VAO
    private var lineVao = 0
    private var lineVbo0 = 0
    private var lineVbo1 = 0
    private var lineVbo2 = 0
    private var lineCount = 0

    // 流星 VBO/VAO
    private var meteorVao = 0
    private var meteorVbo = 0
    private val meteorCount = 4

    // 星座传说插画状态
    @Volatile private var pendingLegendGlazeIdx = -1
    private var activeLegendGlazeIdx = -1
    private var activeLegendTex = 0
    private var activeLegendAgeSec = 99f
    private var activeLegendCenter = floatArrayOf(0f, 0.5f, -0.86f)
    private var activeLegendWest = floatArrayOf(-1f, 0f, 0f)
    private var activeLegendSouth = floatArrayOf(0f, -0.86f, -0.5f)
    private var activeLegendScale = 0.28f

    // 离屏 FBOs
    private var auroraTarget: RenderTarget? = null
    private var reflectionTarget: RenderTarget? = null
    private var sceneTarget: RenderTarget? = null
    private var sceneSwapTarget: RenderTarget? = null
    private var trailExposureTarget: RenderTarget? = null
    private val bloomDown = ArrayList<RenderTarget>(4)
    private val bloomUp = ArrayList<RenderTarget>(4)

    // 视口尺寸
    private var screenWidth = 1
    private var screenHeight = 1
    private var renderWidth = 1
    private var renderHeight = 1
    private var fboDirty = true

    // 对外状态（线程安全 volatile）
    @Volatile var qualityLevel: StarQualityLevel = StarQualityLevel.ULTRA
        set(value) {
            if (field != value) {
                field = value
                fboDirty = true
            }
        }
    @Volatile var skyTimeMode: SkyTimeMode = SkyTimeMode.REALTIME
    @Volatile var focusTrailMode: Boolean = false
    @Volatile var planetMode: Boolean = false
    @Volatile var activePlanetId: String = "earth"
    @Volatile var litStarTotal: Int = 0
        set(value) {
            if (field != value) {
                field = value
                starLitDirty = true
            }
        }
    @Volatile var focusedConstellationIdx: Int = -1
    @Volatile var ephemeris: SkyEphemerisSnapshot = AstronomyCalculator.computeSnapshot()
    @Volatile private var sceneActiveState: Boolean = false
    @Volatile var activeCompanionId: String = "cat"
        set(value) {
            field = value
            ghostCompanion?.activeCompanionId = value
        }
    @Volatile var companionMode: StarCompanionMode = StarCompanionMode.SINGLE
        set(value) {
            field = value
            ghostCompanion?.companionMode = value
        }
    @Volatile var onCompanionGreeting: ((String) -> Unit)? = null
        set(value) {
            field = value
            ghostCompanion?.onGreetingCallback = value
        }

    // 相机姿态与惯性（默认 0.08f 低仰角：上半天穹极光银河星座，下半波光海面倒影）
    private var yaw = 0f
    private var pitch = 0.08f
    private var velYaw = 0f
    private var velPitch = 0f
    private var targetYaw: Float? = null
    private var targetPitch: Float? = null
    private var planetBlend = 0f
    private var arrivalProgress = 1.0f
    private var elapsedSec = 0f
    private var trailSweepRad = 0f

    // 预分配相机基向量
    private val camForward = FloatArray(3)
    private val camRight = FloatArray(3)
    private val camUp = FloatArray(3)
    private val reflForward = FloatArray(3)
    private val reflUp = FloatArray(3)

    // 触摸涟漪海面拖尾状态
    private var prevRippleWorldX: Float? = null
    private var prevRippleWorldZ: Float? = null

    // 截图回调
    @Volatile private var pendingCaptureCallback: ((Bitmap?) -> Unit)? = null

    // M45Placement 默认四元数（对齐 StarPause oc.c）
    private val m45Placement = computeM45Placement()
    private val m45Light = floatArrayOf(0.55f, 1.07f, 0.53f, 1.64f)
    private val m45Veil = floatArrayOf(0.0f, 0.25f, 1.29f, 1.5f)
    private val zeroWake = FloatArray(32 * 4)
    private val zeroVec4 = FloatArray(4)
    private val rippleOptionsVec = FloatArray(4)
    private val rippleDetailVec = floatArrayOf(0.18f, 0f, 0f, 0f)

    // 静态 0 位缓冲用于可选 uniform 占位
    private val identityQuat = floatArrayOf(0f, 0f, 0f, 1f)

    fun onSurfaceCreated() {
        val ctx = context ?: run {
            Log.e(tag, "Context is null; cannot load raw GLSL shaders")
            return
        }

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glClearColor(0.01f, 0.02f, 0.05f, 1f)

        val vaoArr = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        emptyVao = vaoArr[0]

        blackFallbackTex = createSolidTexture(0, 0, 0, 255)

        val exts = GLES30.glGetString(GLES30.GL_EXTENSIONS).orEmpty()
        useFloatFbo = exts.contains("GL_EXT_color_buffer_float") || exts.contains("GL_EXT_color_buffer_half_float")

        val fullVert = loadRawText(ctx, R.raw.glaze_starry_fullscreen_vert)
        val envFrag = loadRawText(ctx, R.raw.glaze_starry_environment_frag)
        val rippleStep = loadRawText(ctx, R.raw.glaze_starry_water_ripple_step)
        val rippleClear = loadRawText(ctx, R.raw.glaze_starry_water_ripple_clear)
        val fgVert = loadRawText(ctx, R.raw.glaze_starry_foreground_vert)
        val fgFrag = loadRawText(ctx, R.raw.glaze_starry_foreground_frag)
        val legendVert = loadRawText(ctx, R.raw.glaze_starry_legend_vert)
        val legendFrag = loadRawText(ctx, R.raw.glaze_starry_legend_frag)
        val planetVert = loadRawText(ctx, R.raw.glaze_starry_planet_vert)
        val planetFrag = loadRawText(ctx, R.raw.glaze_starry_planet_frag)
        val particleVert = loadRawText(ctx, R.raw.glaze_starry_planet_particle_vert)
        val particleFrag = loadRawText(ctx, R.raw.glaze_starry_planet_particle_frag)
        val trailVert = loadRawText(ctx, R.raw.glaze_starry_focus_trail_vert)
        val trailFrag = loadRawText(ctx, R.raw.glaze_starry_focus_trail_frag)
        val trailResolveFrag = loadRawText(ctx, R.raw.glaze_starry_focus_trail_resolve_frag)
        val bloomFrag = loadRawText(ctx, R.raw.glaze_starry_bloom_frag)
        val bloomUpFrag = loadRawText(ctx, R.raw.glaze_starry_bloom_upsample_frag)
        val compositeFrag = loadRawText(ctx, R.raw.glaze_starry_composite_frag)

        // 1. 水波求解器 + 海浪周期法线
        waterRipple.init(fullVert, rippleStep, rippleClear)

        // 2. 极光噪声查表预烘焙（仅当浮点 FBO 支持）
        if (useFloatFbo) {
            val latticeProg = buildProgram(fullVert, injectDefines(envFrag, "NOISE_LATTICE_PASS"))
            if (latticeProg != null) {
                val target = createRenderTarget(257, 290, floatFmt = true, nearest = true)
                if (target != null) {
                    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, target.fbo)
                    GLES30.glViewport(0, 0, 257, 290)
                    latticeProg.use()
                    GLES30.glBindVertexArray(emptyVao)
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
                    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
                    GLES30.glDeleteFramebuffers(1, intArrayOf(target.fbo), 0)
                    auroraNoiseTex = target.tex
                    auroraUseNoiseLookup = true
                }
                latticeProg.delete()
            }
        }

        // 3. 编译核心着色器
        progEnv = buildProgram(fullVert, envFrag)
        progEnvSolarDisc = buildProgram(fullVert, injectDefines(envFrag, "SOLAR_DISC_PASS"))
        progAurora = buildProgram(
            fullVert,
            injectDefines(
                envFrag,
                if (auroraUseNoiseLookup) "AURORA_PASS\n#define AURORA_NOISE_LOOKUP" else "AURORA_PASS",
            ),
        )
        progStars = buildProgram(fgVert, fgFrag)
        progLines = buildProgram(injectDefines(fgVert, "LINE"), injectDefines(fgFrag, "LINE"))
        progMeteors = buildProgram(injectDefines(fgVert, "METEOR"), injectDefines(fgFrag, "METEOR"))
        progLegend = buildProgram(legendVert, legendFrag)
        progFocusTrail = buildProgram(trailVert, trailFrag)
        progTrailResolve = buildProgram(fullVert, trailResolveFrag)
        progBloomDown = buildProgram(fullVert, bloomFrag)
        progBloomUp = buildProgram(fullVert, bloomUpFrag)
        progComposite = buildProgram(fullVert, compositeFrag)

        // 绑定静态纹理槽位
        progEnv?.apply {
            use()
            u1i("normalTexture", 0)
            u1i("reflectionTexture", 1)
            u1i("auroraTexture", 2)
            u1i("waterRippleTexture", 3)
            u1i("companionTexture", 4)
            u1b("kStarryAuroraVariationEnabled", true)
            u1b("kStarrySpecularEnabled", true)
        }
        progEnvSolarDisc?.apply {
            use()
            u1i("sourceTexture", 0)
            u1i("normalTexture", 1)
            u1i("reflectionTexture", 2)
            u1i("auroraTexture", 3)
            u1i("waterRippleTexture", 4)
            u1i("companionTexture", 5)
        }
        progAurora?.apply {
            use()
            u1i("normalTexture", 0)
            u1i("reflectionTexture", 1)
            u1i("auroraTexture", 2)
            u1i("companionTexture", 4)
            if (auroraUseNoiseLookup) u1i("auroraNoiseTexture", 5)
            u1b("kStarryAuroraVariationEnabled", true)
            u1b("kStarrySpecularEnabled", false)
        }
        progStars?.apply {
            use()
            u1i("backgroundSprite", 0)
            u1i("focusSprite", 1)
            u1i("scatterSprite", 2)
            u1i("m45Plate", 3)
        }
        progLegend?.apply { use(); u1i("artwork", 0) }
        progTrailResolve?.apply { use(); u1i("exposureTexture", 0) }
        progBloomDown?.apply { use(); u1i("sourceTexture", 0) }
        progBloomUp?.apply { use(); u1i("coarseTexture", 0); u1i("levelTexture", 1) }
        progComposite?.apply { use(); u1i("scene", 0); u1i("bloomTexture", 1) }

        // 4. 初始化行星与湖畔活体动物子引擎
        planetRenderer.init(planetVert, planetFrag, particleVert, particleFrag)
        ghostCompanion?.apply {
            activeCompanionId = this@StarryGlRenderer.activeCompanionId
            companionMode = this@StarryGlRenderer.companionMode
            onGreetingCallback = this@StarryGlRenderer.onCompanionGreeting
            setSceneActive(sceneActiveState)
            init()
        }

        // 5. 生成锋利针状四角星芒精灵与加载 M45 反射星云
        bgSpriteTex = createStarSpriteTexture(32, spikeStrength = 0.0f, sharpness = 8.5f, haloStrength = 0.14f)
        focusSpriteTex = createStarSpriteTexture(128, spikeStrength = 0.95f, sharpness = 11.0f, haloStrength = 0.18f)
        scatterSpriteTex = createStarSpriteTexture(64, spikeStrength = 0.65f, sharpness = 9.0f, haloStrength = 0.16f)
        m45PlateTex = uploadM45PlateTexture(ctx)

        // 6. 解析二进制星表并构建 VBO/VAO
        binaryCatalog = StarryBinaryCatalogLoader.loadCatalog(ctx)
        initStarAndLineBuffers()
        initMeteorBuffers()

        // 仅在显式指定聚焦星座时才对准，默认保留地平线黄金构图（上半星空极光、下半波光海面）
        if (focusedConstellationIdx >= 0) {
            alignCameraToConstellation(focusedConstellationIdx, snap = true)
        }

        fboDirty = true
        val err = GLES30.glGetError()
        if (err != GLES30.GL_NO_ERROR) {
            Log.w(tag, "GL error after init: 0x${err.toString(16)}")
        } else {
            Log.i(tag, "StarryGlRenderer initialized (floatFbo=$useFloatFbo, auroraLookup=$auroraUseNoiseLookup, stars=$starCount)")
        }
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        screenWidth = width.coerceAtLeast(1)
        screenHeight = height.coerceAtLeast(1)
        fboDirty = true
    }

    fun dragBy(dxPx: Float, dyPx: Float) {
        targetYaw = null
        targetPitch = null
        val scale = 2.0f / screenHeight.coerceAtLeast(320)
        // 手指右拖看左侧天球、上拖抬头看天顶、下拖低头看海面
        velYaw = -dxPx * scale * 0.38f
        velPitch = dyPx * scale * 0.30f
        yaw += -dxPx * scale
        pitch = (pitch + dyPx * scale).coerceIn(-0.18f, 1.08f)
    }

    fun resetRippleStroke() {
        prevRippleWorldX = null
        prevRippleWorldZ = null
    }

    fun setParallaxOffset(xOffset: Float, yOffset: Float) {
        targetYaw = (xOffset - 0.5f) * 1.4f
        targetPitch = 0.22f + (0.5f - yOffset) * 0.22f
    }

    /** 将归一化屏幕坐标经当前相机投影至海平面 (y=0) 注入真实色散水波。 */
    fun triggerRipple(normX: Float, normY: Float, strength: Float = 0.85f) {
        if (planetBlend > 0.65f || focusTrailMode) return
        updateCameraBasis()
        val aspect = screenWidth.toFloat() / screenHeight.coerceAtLeast(1)
        val tanHalf = tan(32.0 * PI / 180.0).toFloat()
        val projX = tanHalf * aspect
        val projY = tanHalf
        val px = (normX.coerceIn(0f, 1f) * 2f - 1f) * projX
        val py = ((1f - normY.coerceIn(0f, 1f)) * 2f - 1f) * projY
        val rx = camForward[0] + camRight[0] * px + camUp[0] * py
        val ry = camForward[1] + camRight[1] * px + camUp[1] * py
        val rz = camForward[2] + camRight[2] * px + camUp[2] * py
        val len = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-5f)
        val dirY = ry / len
        // 仅海平面以下射线触发涟漪
        val clampedDirY = if (dirY < -0.015f) dirY else -0.06f
        val dist = -2.0f / clampedDirY
        val wx = (rx / len) * dist
        val wz = 0.01f + (rz / len) * dist
        waterRipple.addWorldDrop(wx, wz, prevRippleWorldX, prevRippleWorldZ, strength)
        prevRippleWorldX = wx
        prevRippleWorldZ = wz
    }

    fun focusConstellation(index: Int) {
        val safeIdx = index.coerceIn(0, StarryCatalog.CONSTELLATIONS.lastIndex)
        focusedConstellationIdx = safeIdx
        planetMode = false
        alignCameraToConstellation(safeIdx, snap = false)
        showConstellationLegend(safeIdx)
    }

    fun showConstellationLegend(index: Int) {
        pendingLegendGlazeIdx = index.coerceIn(0, StarryCatalog.CONSTELLATIONS.lastIndex)
    }

    fun switchPlanet(planetId: String, triggerArrival: Boolean = true) {
        activePlanetId = planetId
        planetMode = true
        if (triggerArrival) arrivalProgress = 0.001f
    }

    fun captureNextFrame(callback: (Bitmap?) -> Unit) {
        pendingCaptureCallback = callback
    }

    fun onSceneActiveChanged(active: Boolean) {
        sceneActiveState = active
        ghostCompanion?.setSceneActive(active)
    }

    fun hitTestCompanion(touchX: Float, touchY: Float, density: Float): Boolean {
        val gc = ghostCompanion ?: return false
        if (planetBlend > 0.35f || focusTrailMode) return false
        updateCameraBasis()
        val tanHalf = tan(32.0 * PI / 180.0).toFloat()
        val aspect = screenWidth.toFloat() / screenHeight.coerceAtLeast(1)
        return gc.hitTestScreen(
            touchX = touchX,
            touchY = touchY,
            viewW = screenWidth,
            viewH = screenHeight,
            density = density,
            camRight = camRight,
            camUp = camUp,
            camForward = camForward,
            projX = tanHalf * aspect,
            projY = tanHalf,
        )
    }

    fun tapCompanion(): String? = ghostCompanion?.onTapCompanion(waterRipple)

    fun beginLiftCompanion() {
        ghostCompanion?.beginLift()
    }

    fun updateLiftCompanion(touchX: Float, touchY: Float) {
        val gc = ghostCompanion ?: return
        updateCameraBasis()
        val tanHalf = tan(32.0 * PI / 180.0).toFloat()
        val aspect = screenWidth.toFloat() / screenHeight.coerceAtLeast(1)
        gc.updateLiftTarget(
            touchX = touchX,
            touchY = touchY,
            viewW = screenWidth,
            viewH = screenHeight,
            camRight = camRight,
            camUp = camUp,
            camForward = camForward,
            projX = tanHalf * aspect,
            projY = tanHalf,
        )
    }

    fun endLiftCompanion() {
        ghostCompanion?.endLift()
    }

    private fun alignCameraToConstellation(glazeIdx: Int, snap: Boolean) {
        val cat = binaryCatalog
        val targetY: Float
        val targetP: Float
        if (cat != null && glazeIdx in cat.glazeIndexToCatalogIndex.indices) {
            val c = cat.constellations[cat.glazeIndexToCatalogIndex[glazeIdx]]
            targetY = atan2(c.centerDir.x, -c.centerDir.z)
            targetP = asin(c.centerDir.y.coerceIn(-1f, 1f)).coerceIn(0.14f, 0.92f)
        } else {
            val c = StarryCatalog.CONSTELLATIONS[glazeIdx.coerceIn(0, StarryCatalog.CONSTELLATIONS.lastIndex)]
            targetY = c.domeYawRad
            targetP = c.domePitchRad.coerceIn(0.14f, 0.92f)
        }
        if (snap) {
            yaw = targetY
            pitch = targetP
            targetYaw = null
            targetPitch = null
        } else {
            targetYaw = targetY
            targetPitch = targetP
        }
    }

    /** 渲染单帧（由 EGL 线程调用）。 */
    fun drawFrame(dtSec: Float) {
        val progEnv = this.progEnv ?: return
        val dt = dtSec.coerceIn(0.001f, 0.08f)
        elapsedSec += dt

        if (fboDirty) {
            rebuildFbos()
            fboDirty = false
        }

        // 相机平滑聚焦与阻尼惯性
        val ty = targetYaw
        val tp = targetPitch
        if (ty != null && tp != null) {
            val diffY = shortestAngleDiff(yaw, ty)
            val diffP = tp - pitch
            val alpha = (dt * 4.8f).coerceIn(0f, 1f)
            yaw += diffY * alpha
            pitch += diffP * alpha
            if (abs(diffY) < 0.002f && abs(diffP) < 0.002f) {
                targetYaw = null
                targetPitch = null
            }
        } else {
            yaw += velYaw
            pitch = (pitch + velPitch).coerceIn(-0.08f, 1.18f)
            val damp = exp(-dt * 4.8f)
            velYaw *= damp
            velPitch *= damp
            if (!planetMode && !focusTrailMode && abs(velYaw) < 0.0004f) {
                yaw += dt * 0.006f
            }
        }

        if (focusTrailMode) {
            trailSweepRad = (trailSweepRad + dt * 0.085f).coerceAtMost(0.95f)
            yaw += dt * 0.025f
        }

        val pTarget = if (planetMode && !focusTrailMode) 1f else 0f
        planetBlend += (pTarget - planetBlend) * (dt * 5.2f).coerceIn(0f, 1f)
        if (arrivalProgress < 1.0f) {
            arrivalProgress = (arrivalProgress + dt * 0.68f).coerceAtMost(1.0f)
        }

        if (starLitDirty) {
            uploadStarLitStates()
            starLitDirty = false
        }
        updateLegendIfNeeded(dt)
        updateCameraBasis()
        envState.update(skyTimeMode, ephemeris, yaw)

        val fovRad = 64f * PI.toFloat() / 180f
        val tanHalf = tan(fovRad * 0.5f)
        val aspect = renderWidth.toFloat() / renderHeight.coerceAtLeast(1)
        val projX = tanHalf * aspect
        val projY = tanHalf
        val solarPixelStep = (2.0f * projY / renderHeight.coerceAtLeast(1))
        val pixelScale = (renderHeight / 1080f).coerceIn(0.65f, 1.9f)

        // Pass 0: 色散水波仿真与湖畔活体动物漫步/视频帧更新（静默自动休眠）
        val showCompanion = !focusTrailMode && planetBlend < 0.72f
        if (!focusTrailMode && planetBlend < 0.96f) {
            ghostCompanion?.update(dt, yaw, showCompanion, emptyVao, waterRipple)
            waterRipple.step(dt, emptyVao)
        }

        val drawAurora = envState.auroraActive && !focusTrailMode && auroraTarget != null && progAurora != null
        val auroraTargetLocal = auroraTarget

        // Pass 1: 极光离屏低分渲染（约 0.25x）
        if (drawAurora && auroraTargetLocal != null) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, auroraTargetLocal.fbo)
            GLES30.glViewport(0, 0, auroraTargetLocal.width, auroraTargetLocal.height)
            GLES30.glDisable(GLES30.GL_BLEND)
            val pa = progAurora!!
            pa.use()
            bindCommonEnvUniforms(pa, projX, projY, solarPixelStep, reflectionPass = 0, waterEnabled = false, auroraEnabled = true)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, waterRipple.normalTexture)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, blackFallbackTex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, blackFallbackTex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, blackFallbackTex)
            if (auroraUseNoiseLookup && auroraNoiseTex != 0) {
                GLES30.glActiveTexture(GLES30.GL_TEXTURE5)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, auroraNoiseTex)
            }
            GLES30.glBindVertexArray(emptyVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        }

        val auroraTexId = if (drawAurora && auroraTargetLocal != null) auroraTargetLocal.tex else blackFallbackTex

        val horizonNdcY = -(camForward[1] / camUp[1].coerceAtLeast(0.2f)) / projY

        // Pass 2: 镜像反射 Pass（渲染到半分辨率 reflectionFbo，供水面菲涅尔折射采样）
        val reflTarget = reflectionTarget
        val showWater = !focusTrailMode && reflTarget != null
        if (showWater && reflTarget != null) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, reflTarget.fbo)
            GLES30.glViewport(0, 0, reflTarget.width, reflTarget.height)
            GLES30.glDisable(GLES30.GL_BLEND)
            progEnv.use()
            bindCommonEnvUniforms(progEnv, projX, projY, solarPixelStep, reflectionPass = 1, waterEnabled = false, auroraEnabled = drawAurora)
            bindEnvTextures(auroraTexId)
            GLES30.glBindVertexArray(emptyVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

            // 反射天穹中的恒星/传说/行星/活体星灵（使用镜像相机基，跳过密集星座线避免水面锯齿噪线）
            drawForegroundLayer(
                reflTarget.width, reflTarget.height, projX, projY, pixelScale,
                camR = camRight, camU = reflUp, camF = reflForward,
                reflected = true,
            )
            if (showCompanion) {
                ghostCompanion?.draw(
                    camRight = camRight,
                    camUp = camUp,
                    camForward = camForward,
                    projX = projX,
                    projY = projY,
                    lightAppearance = envState.daylightFactor > 0.5f,
                    reflected = true,
                    elapsedSec = elapsedSec,
                )
            }
            if (planetBlend > 0.01f) {
                planetRenderer.draw(
                    planetId = activePlanetId,
                    qualityLevel = qualityLevel,
                    elapsedSec = elapsedSec,
                    planetBlend = planetBlend,
                    arrivalProgress = arrivalProgress,
                    viewportW = reflTarget.width,
                    viewportH = reflTarget.height,
                    projScaleX = projX,
                    projScaleY = projY,
                    camRight = camRight,
                    camUp = reflUp,
                    camForward = reflForward,
                    horizonNdcY = horizonNdcY,
                    reflected = true,
                    emptyVao = emptyVao,
                )
            }
        }

        // Pass 3: 主场景 FBO
        val sceneT = sceneTarget ?: return
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneT.fbo)
        GLES30.glViewport(0, 0, sceneT.width, sceneT.height)
        GLES30.glDisable(GLES30.GL_BLEND)
        progEnv.use()
        bindCommonEnvUniforms(progEnv, projX, projY, solarPixelStep, reflectionPass = 0, waterEnabled = showWater, auroraEnabled = drawAurora)
        bindEnvTextures(auroraTexId, reflectionTexId = if (showWater && reflTarget != null) reflTarget.tex else blackFallbackTex)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        // 叠加锐利太阳/月亮圆盘（仅当太阳或月亮可见时才执行，避免深空无日月多跑一次全屏 HDR）
        val swapT = sceneSwapTarget
        val hasSolarDisc = envState.solarDisc[3] > 0f &&
            (envState.solarSkySun[3] > 0.01f || envState.solarLunarLimb[3] > 0.01f)
        val activeSceneTarget: RenderTarget
        if (swapT != null && progEnvSolarDisc != null && !focusTrailMode && hasSolarDisc) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, swapT.fbo)
            GLES30.glViewport(0, 0, swapT.width, swapT.height)
            GLES30.glDisable(GLES30.GL_BLEND)
            val sd = progEnvSolarDisc!!
            sd.use()
            bindCommonEnvUniforms(sd, projX, projY, solarPixelStep, reflectionPass = 0, waterEnabled = showWater, auroraEnabled = false)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneT.tex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, waterRipple.normalTexture)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (showWater && reflTarget != null) reflTarget.tex else blackFallbackTex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, auroraTexId)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (waterRipple.isActive) waterRipple.activeTextureId else blackFallbackTex)
            val companionShadowTex = ghostCompanion?.shadowTextureId?.takeIf { it != 0 } ?: blackFallbackTex
            GLES30.glActiveTexture(GLES30.GL_TEXTURE5)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, companionShadowTex)
            GLES30.glBindVertexArray(emptyVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            activeSceneTarget = swapT
        } else {
            activeSceneTarget = sceneT
        }

        // 前景星表、星座连线、传说插画、M45、流星
        if (!focusTrailMode) {
            drawForegroundLayer(
                activeSceneTarget.width, activeSceneTarget.height, projX, projY, pixelScale,
                camR = camRight, camU = camUp, camF = camForward,
                reflected = false,
            )
            if (showCompanion) {
                ghostCompanion?.draw(
                    camRight = camRight,
                    camUp = camUp,
                    camForward = camForward,
                    projX = projX,
                    projY = projY,
                    lightAppearance = envState.daylightFactor > 0.5f,
                    reflected = false,
                    elapsedSec = elapsedSec,
                )
            }
            if (planetBlend > 0.01f) {
                planetRenderer.draw(
                    planetId = activePlanetId,
                    qualityLevel = qualityLevel,
                    elapsedSec = elapsedSec,
                    planetBlend = planetBlend,
                    arrivalProgress = arrivalProgress,
                    viewportW = activeSceneTarget.width,
                    viewportH = activeSceneTarget.height,
                    projScaleX = projX,
                    projScaleY = projY,
                    camRight = camRight,
                    camUp = camUp,
                    camForward = camForward,
                    horizonNdcY = horizonNdcY,
                    reflected = false,
                    emptyVao = emptyVao,
                )
            }
        } else {
            drawFocusTrailPass(activeSceneTarget, projX, projY, pixelScale)
        }

        // Pass 4: 多级 HDR Bloom 金字塔
        val bloomTexId = renderBloomPyramid(activeSceneTarget)

        // Pass 5: 最终合成上屏 + 3x3 色彩分级 + skyCurve + sRGB
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, screenWidth, screenHeight)
        GLES30.glDisable(GLES30.GL_BLEND)
        val pc = progComposite ?: return
        pc.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, activeSceneTarget.tex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexId)
        pc.u4fv("bloom", envState.bloom)
        pc.u3fv("gradeRed", envState.gradeRed)
        pc.u3fv("gradeGreen", envState.gradeGreen)
        pc.u3fv("gradeBlue", envState.gradeBlue)
        pc.u1f("gradingStrength", envState.gradingStrength)
        pc.u1b("flipForReadback", false)
        pc.u3f("cameraRight", camRight[0], camRight[1], camRight[2])
        pc.u3f("cameraUp", camUp[0], camUp[1], camUp[2])
        pc.u3f("cameraForward", camForward[0], camForward[1], camForward[2])
        pc.u2f("projectionScale", projX, projY)
        pc.u4fv("solarDisc", envState.solarDisc)
        pc.u4fv("solarSkySun", envState.solarSkySun)
        pc.u4fv("solarSkyBlend", envState.solarSkyBlend)
        pc.u4fv("solarSea", envState.solarSea)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        // 截图请求
        val cb = pendingCaptureCallback
        if (cb != null) {
            pendingCaptureCallback = null
            cb(readCurrentFrameBitmap())
        }
    }

    private fun drawForegroundLayer(
        vw: Int,
        vh: Int,
        projX: Float,
        projY: Float,
        pixelScale: Float,
        camR: FloatArray,
        camU: FloatArray,
        camF: FloatArray,
        reflected: Boolean,
    ) {
        val starVis = envState.solarAir[2]
        if (starVis <= 0.02f && planetBlend > 0.8f) return

        // 1. 星座传说插画（天穹流光神话轮廓）
        val legendOpacity = computeLegendOpacity()
        if (activeLegendTex != 0 && legendOpacity > 0.005f && planetBlend < 0.7f && progLegend != null) {
            val pl = progLegend!!
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
            pl.use()
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, activeLegendTex)
            pl.u1f("opacity", legendOpacity * (if (reflected) 0.55f else 0.92f) * (1f - planetBlend))
            pl.u1f("animationTime", elapsedSec)
            pl.u1f("haloPixelScale", 1.15f)
            pl.u1f("haloMipBias", 0.0f)
            pl.u1f("flowSpeed", 0.55f)
            pl.u1b("lightAppearance", envState.daylightFactor > 0.5f)
            pl.u3f("colorBlue", 0.52f, 0.74f, 1.0f)
            pl.u3f("colorViolet", 0.74f, 0.62f, 1.0f)
            pl.u4f("strength", 1.15f, 0.75f, 0.55f, 0.16f)
            pl.u3fv("legendCenter", activeLegendCenter)
            pl.u3fv("legendWest", activeLegendWest)
            pl.u3fv("legendSouth", activeLegendSouth)
            pl.u4f("legendTransform", activeLegendScale, 0f, -0.5f * activeLegendScale, -0.5f * activeLegendScale)
            pl.u1b("legendReflected", reflected)
            pl.u3fv("cameraRight", camR)
            pl.u3fv("cameraUp", camU)
            pl.u3fv("cameraForward", camF)
            pl.u2f("projectionScale", projX, projY)
            pl.u1f("lensBlend", 0f)
            GLES30.glBindVertexArray(emptyVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        }

        // 2. 星座连线（加色星光混合；水面反射 Pass 跳过密集连线，还原丝绸般的紫蓝镜面海面）
        if (!reflected && lineCount > 0 && planetBlend < 0.85f && progLines != null) {
            val pl = progLines!!
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
            pl.use()
            bindCommonFgUniforms(pl, vw, vh, projX, projY, pixelScale, camR, camU, camF)
            val focusLineIdx = if (focusedConstellationIdx >= 0) {
                binaryCatalog?.glazeIndexToCatalogIndex?.getOrNull(focusedConstellationIdx)?.toFloat() ?: focusedConstellationIdx.toFloat()
            } else -1f
            val dayAtten = 0.22f + 0.78f * (1f - envState.daylightFactor)
            val lineOpacity = (if (litStarTotal > 0) 0.62f else 0.18f) * dayAtten * (1f - planetBlend)
            pl.u4f("lineAnimation", if (litStarTotal > 7) -1f else focusLineIdx, -1e9f, lineOpacity, elapsedSec)
            pl.u1f("lineFlicker", 0.14f)
            pl.u3f("opacityExemption", -1f, -1f, focusLineIdx)
            pl.u1f("constellationLineOpacity", 0.64f * dayAtten * (1f - planetBlend))
            GLES30.glBindVertexArray(lineVao)
            GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLE_STRIP, 0, 4, lineCount)
        }

        // 3. 真实星表恒星 + 星座主星 + M45 星云 + 北极星
        if (starCount > 0 && progStars != null) {
            val ps = progStars!!
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
            ps.use()
            bindCommonFgUniforms(ps, vw, vh, projX, projY, pixelScale, camR, camU, camF)
            ps.u1i("starPass", 0)
            ps.u1b("glassStars", false)
            ps.u1i("glassPaletteOverride", -1)
            ps.u1f("mirror", if (reflected) -1f else 1f)
            ps.u1f("constellationOpacity", (1f - planetBlend * 0.7f))
            ps.u1f("starFaceOpacity", 1f)
            ps.u1f("skyIsolationOpacity", 1f)
            ps.u1f("scatterPreviewOpacity", 0.90f * (1f - planetBlend * 0.5f))
            ps.u1f("focusSizeScale", 1.12f)
            ps.u4fv("m45Light", m45Light)
            ps.u4fv("m45Veil", m45Veil)
            ps.u4fv("m45Placement", m45Placement)
            ps.u1f("pleiadesOpacity", (1f - planetBlend * 0.7f) * starVis)

            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bgSpriteTex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, focusSpriteTex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, scatterSpriteTex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (m45PlateTex != 0) m45PlateTex else blackFallbackTex)

            GLES30.glBindVertexArray(starVao)
            val drawCount = if (reflected) reflectionStarCount else starCount
            GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLE_STRIP, 0, 4, drawCount)
        }

        // 4. 偶发流星
        if (!reflected && planetBlend < 0.5f && starVis > 0.35f && progMeteors != null) {
            val pm = progMeteors!!
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
            pm.use()
            bindCommonFgUniforms(pm, vw, vh, projX, projY, pixelScale, camR, camU, camF)
            pm.u4f("meteorTiming", elapsedSec * 0.085f, 11.5f, 1.15f, starVis * 0.95f)
            GLES30.glBindVertexArray(meteorVao)
            GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLE_STRIP, 0, 4, meteorCount)
        }

        GLES30.glBindVertexArray(0)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawFocusTrailPass(target: RenderTarget, projX: Float, projY: Float, pixelScale: Float) {
        val exposure = trailExposureTarget ?: return
        val pt = progFocusTrail ?: return
        val pr = progTrailResolve ?: return

        // 渲染真 3D 球面星轨到 RGBA16F 累加器
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, exposure.fbo)
        GLES30.glViewport(0, 0, exposure.width, exposure.height)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)

        pt.use()
        pt.u3fv("cameraRight", camRight)
        pt.u3fv("cameraUp", camUp)
        pt.u3fv("cameraForward", camForward)
        pt.u2f("projectionScale", projX, projY)
        pt.u2f("viewport", exposure.width.toFloat(), exposure.height.toFloat())
        pt.u1f("lensBlend", 0f)
        pt.u1f("animationTime", elapsedSec)
        pt.u1f("pixelScale", pixelScale)
        pt.u1f("focusSizeScale", 1.15f)
        pt.u1f("scatterSizeScale", 1.0f)
        pt.u1b("glassStars", false)
        pt.u1i("glassPaletteOverride", -1)
        pt.u4fv("worldRotation", identityQuat)
        pt.u1i("rewardBirthCount", 0)
        pt.u4f("rewardOptions", -1f, -1f, 0f, 0f)
        pt.u4f("orbit", 0f, 0.88f, -0.475f, trailSweepRad)
        val steps = 32
        pt.u4f("trailOptions", 1f / steps, 0.92f, 0.85f, 1.35f)
        pt.u4f("trailTimer", 0f, 0f, 0f, 0f)
        pt.u3f("trailStyle", 0.04f, 1.35f, 0.45f)
        pt.u4fv("solarDisc", envState.solarDisc)
        pt.u4fv("solarMoonDisc", envState.solarMoonDisc)
        pt.u4fv("solarLunarLimb", envState.solarLunarLimb)
        pt.u4fv("solarSkySun", envState.solarSkySun)
        pt.u1i("reflectedPass", 0)

        GLES30.glBindVertexArray(trailVao)
        GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLE_STRIP, 0, (steps + 2) * 2, trailCount)
        GLES30.glBindVertexArray(0)

        // 解析累加 HDR 能量并叠回主场景
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, target.fbo)
        GLES30.glViewport(0, 0, target.width, target.height)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
        pr.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, exposure.tex)
        pr.u1f("trailOpacity", 0.95f)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderBloomPyramid(scene: RenderTarget): Int {
        val pd = progBloomDown ?: return blackFallbackTex
        val pu = progBloomUp ?: return blackFallbackTex
        if (bloomDown.isEmpty() || bloomUp.isEmpty()) return blackFallbackTex

        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glBindVertexArray(emptyVao)

        // 逐级降采样
        pd.use()
        pd.u4fv("bloom", envState.bloom)
        var prevTex = scene.tex
        var prevW = scene.width
        var prevH = scene.height
        for (i in bloomDown.indices) {
            val dst = bloomDown[i]
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dst.fbo)
            GLES30.glViewport(0, 0, dst.width, dst.height)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, prevTex)
            pd.u2f("texel", 1f / prevW.coerceAtLeast(1), 1f / prevH.coerceAtLeast(1))
            pd.u1i("extractHighlights", if (i == 0) 1 else 0)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            prevTex = dst.tex
            prevW = dst.width
            prevH = dst.height
        }

        // 自底向上 3x3 tent 融合
        pu.use()
        pu.u1f("bloomMix", envState.bloom[3])
        var coarseTex = bloomDown.last().tex
        var coarseW = bloomDown.last().width
        var coarseH = bloomDown.last().height
        for (i in bloomDown.lastIndex - 1 downTo 0) {
            val level = bloomDown[i]
            val dst = bloomUp[i]
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dst.fbo)
            GLES30.glViewport(0, 0, dst.width, dst.height)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, coarseTex)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, level.tex)
            pu.u2f("texel", 1f / coarseW.coerceAtLeast(1), 1f / coarseH.coerceAtLeast(1))
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            coarseTex = dst.tex
            coarseW = dst.width
            coarseH = dst.height
        }
        return coarseTex
    }

    private fun bindCommonEnvUniforms(
        p: GlProgram,
        projX: Float,
        projY: Float,
        solarPixelStep: Float,
        reflectionPass: Int,
        waterEnabled: Boolean,
        auroraEnabled: Boolean,
    ) {
        p.u3fv("cameraRight", camRight)
        p.u3fv("cameraUp", camUp)
        p.u3fv("cameraForward", camForward)
        p.u2f("projectionScale", projX, projY)
        p.u1f("animationTime", elapsedSec)
        p.u1f("waterSpeedScale", 1.0f)
        p.u1f("solarPixelStep", solarPixelStep)
        p.u1i("reflectionPass", reflectionPass)
        p.u1b("auroraEnabled", auroraEnabled)
        p.u1b("waterEnabled", waterEnabled)
        p.u1b("kStarryAuroraVariationEnabled", true)
        p.u1b("kStarrySpecularEnabled", true)

        for ((k, v) in envState.fields) {
            p.u4fv("configuration.$k", v)
        }
        p.u4fv("configuration.bloom", envState.bloom)
        p.u4f("configuration.renderOptions", 0f, 0f, 0f, 0f)
        for ((k, v) in envState.outerFields) {
            p.u4fv("outerConfig.$k", v)
        }

        p.u4fv("solarDisc", envState.solarDisc)
        p.u4fv("solarSkySun", envState.solarSkySun)
        p.u4fv("solarLight", envState.solarLight)
        p.u4fv("solarAir", envState.solarAir)
        p.u4fv("solarMoonDisc", envState.solarMoonDisc)
        p.u4fv("solarMoonLight", envState.solarMoonLight)
        p.u4fv("solarLunarLimb", envState.solarLunarLimb)
        p.u4fv("solarSkyBlend", envState.solarSkyBlend)
        p.u4fv("solarShadows", envState.solarShadows)
        p.u4fv("solarSea", envState.solarSea)

        // 涟漪与尾迹（严格对齐原版 o8.java:192-194, 373-380）
        val rippleActive = waterRipple.isActive
        if (rippleActive) {
            rippleOptionsVec[0] = 1.0f
            rippleOptionsVec[1] = 1.0f
            rippleOptionsVec[2] = if (envState.daylightFactor > 0.5f) 1.0f else 2.0f
            rippleOptionsVec[3] = 1.4222223f
            rippleDetailVec[0] = 1.0f
        } else {
            rippleOptionsVec[0] = 0.0f
            rippleOptionsVec[1] = 0.0f
            rippleOptionsVec[2] = 0.0f
            rippleOptionsVec[3] = 1.4222223f
            rippleDetailVec[0] = 0.0f
        }
        p.u4fv("waterRippleOptions", rippleOptionsVec)
        p.u4fv("waterRippleDetail", rippleDetailVec)
        p.u4fv("wake[0]", zeroVec4)
        p.u4f("wakeBounds", 0f, 0f, 0f, 0f)
        val gc = ghostCompanion
        if (gc != null && gc.casterAspectVec[2] > 0.005f) {
            p.u4fv("casterFoot", gc.casterFootVec)
            p.u4fv("casterAspectAndFlip", gc.casterAspectVec)
            envState.solarShadows[1] = 0.65f
            p.u4fv("solarShadows", envState.solarShadows)
        } else {
            p.u4f("casterFoot", 0f, 0f, 0f, 0f)
            p.u4f("casterAspectAndFlip", 1f, 0f, 0f, 0f)
        }
    }

    private fun bindEnvTextures(auroraTexId: Int, reflectionTexId: Int = blackFallbackTex) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, waterRipple.normalTexture)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, reflectionTexId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, auroraTexId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (waterRipple.isActive) waterRipple.activeTextureId else blackFallbackTex)
        val shadowTex = ghostCompanion?.shadowTextureId?.takeIf { it != 0 } ?: blackFallbackTex
        GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
    }

    private fun bindCommonFgUniforms(
        p: GlProgram,
        vw: Int,
        vh: Int,
        projX: Float,
        projY: Float,
        pixelScale: Float,
        camR: FloatArray,
        camU: FloatArray,
        camF: FloatArray,
    ) {
        p.u3fv("cameraRight", camR)
        p.u3fv("cameraUp", camU)
        p.u3fv("cameraForward", camF)
        p.u2f("projectionScale", projX, projY)
        p.u2f("viewport", vw.toFloat(), vh.toFloat())
        p.u1f("lensBlend", 0f)
        p.u1f("animationTime", elapsedSec)
        p.u1f("pixelScale", pixelScale)
        p.u1b("lightAppearance", envState.daylightFactor > 0.5f)
        p.u4fv("worldRotation", identityQuat)
        p.u1f("chartOpacity", 1f)
        p.u4f("demoReveal", 0f, 0f, 1f, 0f)
        p.u4f("demoRevisit", 0f, 0f, 0f, -1f)
        p.u3f("opacityExemption", -1f, -1f, -1f)
        p.u1i("rewardBirthCount", 0)
        p.u1i("rewardRippleCount", 0)
        p.u4f("rewardOptions", -1f, -1f, 0f, 0f)
        p.u4f("withheldTargets", -1f, -1f, -1f, -1f)
        p.u4f("showcaseStar", -1f, 1f, 1f, 0f)
        p.u4f("showcaseFlight", 0f, 0f, 1f, 0f)
        p.u4f("dailyLimitTiming", -1f, 0f, 1f, 0f)
        p.u1b("fixedAmbientStars", false)
        p.u2f("poseTarget", -1f, -1f)
        p.u4fv("solarDisc", envState.solarDisc)
        p.u4fv("solarSkySun", envState.solarSkySun)
        p.u4fv("solarAir", envState.solarAir)
        p.u4fv("solarMoonDisc", envState.solarMoonDisc)
        p.u4fv("solarMoonLight", envState.solarMoonLight)
        p.u4fv("solarLunarLimb", envState.solarLunarLimb)
        p.u4fv("solarSkyBlend", envState.solarSkyBlend)
        p.u4fv("solarSea", envState.solarSea)
    }

    private fun updateCameraBasis() {
        val cp = cos(pitch); val sp = sin(pitch)
        val cy = cos(yaw); val sy = sin(yaw)
        // 右手正交基，cameraRight.y == 0（保证地平线水平无滚转）
        camForward[0] = sy * cp
        camForward[1] = sp
        camForward[2] = -cy * cp

        camRight[0] = cy
        camRight[1] = 0f
        camRight[2] = sy

        camUp[0] = -sy * sp
        camUp[1] = cp
        camUp[2] = cy * sp

        reflForward[0] = camForward[0]
        reflForward[1] = -camForward[1]
        reflForward[2] = camForward[2]

        reflUp[0] = camUp[0]
        reflUp[1] = -camUp[1]
        reflUp[2] = camUp[2]
    }

    private fun updateLegendIfNeeded(dt: Float) {
        val pending = pendingLegendGlazeIdx
        if (pending >= 0) {
            pendingLegendGlazeIdx = -1
            if (pending != activeLegendGlazeIdx || activeLegendTex == 0) {
                loadLegendTexture(pending)
            }
            activeLegendAgeSec = 0f
        } else if (activeLegendTex != 0) {
            activeLegendAgeSec += dt
        }
    }

    private fun computeLegendOpacity(): Float {
        val age = activeLegendAgeSec
        if (age > 9.0f) return 0f
        return when {
            age < 0.8f -> (age / 0.8f).coerceIn(0f, 1f)
            age < 6.5f -> 1f
            else -> (1f - (age - 6.5f) / 2.5f).coerceIn(0f, 1f)
        }
    }

    private fun loadLegendTexture(glazeIdx: Int) {
        if (activeLegendTex != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(activeLegendTex), 0)
            activeLegendTex = 0
        }
        activeLegendGlazeIdx = glazeIdx
        val ctx = context ?: return
        val cat = binaryCatalog ?: return
        if (glazeIdx !in cat.glazeIndexToCatalogIndex.indices) return
        val c = cat.constellations[cat.glazeIndexToCatalogIndex[glazeIdx]]

        val stream = StarPauseAssetLocator.openStreamOrNull(ctx, "legends/legend-${c.legendSlug}.webp") ?: return
        val bmp = runCatching {
            stream.use {
                val opts = BitmapFactory.Options().apply {
                    inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
                }
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull() ?: return

        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
        activeLegendTex = tex[0]

        // 切平面投影基：west = normalize(cross(up, center))，south = cross(center, west)
        activeLegendCenter = floatArrayOf(c.centerDir.x, c.centerDir.y, c.centerDir.z)
        var wx = 1f * c.centerDir.z - 0f * c.centerDir.y
        var wy = 0f
        var wz = 0f * c.centerDir.y - 1f * c.centerDir.x
        var wLen = sqrt(wx * wx + wy * wy + wz * wz)
        if (wLen < 1e-4f) { wx = 1f; wy = 0f; wz = 0f; wLen = 1f }
        activeLegendWest = floatArrayOf(wx / wLen, wy / wLen, wz / wLen)
        val sx = c.centerDir.y * activeLegendWest[2] - c.centerDir.z * activeLegendWest[1]
        val sy = c.centerDir.z * activeLegendWest[0] - c.centerDir.x * activeLegendWest[2]
        val sz = c.centerDir.x * activeLegendWest[1] - c.centerDir.y * activeLegendWest[0]
        activeLegendSouth = floatArrayOf(sx, sy, sz)
        activeLegendScale = 0.34f
    }

    private fun initStarAndLineBuffers() {
        val cat = binaryCatalog
        val rng = Random(20260901L)

        val d0 = ArrayList<Float>(16000)
        val d1 = ArrayList<Float>(16000)
        val d2 = ArrayList<Float>(16000)
        val recv = ArrayList<Float>(4000)
        val cIdxList = ArrayList<Int>(4000)
        val ordList = ArrayList<Int>(4000)
        val kindList = ArrayList<Float>(4000)

        val t0 = ArrayList<Float>(4000)
        val t1 = ArrayList<Float>(4000)
        val t2 = ArrayList<Float>(4000)

        val l0 = ArrayList<Float>(6000)
        val l1 = ArrayList<Float>(6000)
        val l2 = ArrayList<Float>(6000)

        fun pushStar(
            x: Float, y: Float, z: Float, kind: Float,
            size: Float, brightness: Float, seed: Float, order: Float,
            style: Float, opacity: Float, rewardIdx: Float,
            cIdx: Int = -1, focusOrd: Int = -1,
        ) {
            d0.add(x); d0.add(y); d0.add(z); d0.add(kind)
            d1.add(size); d1.add(brightness); d1.add(seed); d1.add(order)
            d2.add(style); d2.add(opacity); d2.add(rewardIdx); d2.add(-1f)
            recv.add(0f)
            cIdxList.add(cIdx)
            ordList.add(focusOrd)
            kindList.add(kind)
            if (kind == 1f || kind == 2f) {
                t0.add(x); t0.add(y); t0.add(z); t0.add(kind)
                t1.add(size); t1.add(brightness); t1.add(seed); t1.add(order)
                t2.add(style); t2.add(opacity); t2.add(rewardIdx); t2.add(-1f)
            }
        }

        if (cat != null) {
            // 先推入亮星（星座主星 + 散射宝石星 + M45 星云），反射 Pass 仅绘制这部分，跳过 6757 颗暗弱背景星
            // 1. 真实 88 星座主星与连线
            var focusOrdinal = 0
            cat.constellations.forEachIndexed { catIdx, c ->
                val figSet = c.figureStarIndices.toSet()
                c.stars.forEachIndexed { sIdx, s ->
                    if (sIdx !in figSet) return@forEachIndexed
                    focusOrdinal++
                    val dir = StarryBinaryCatalogLoader.starDirection(s.raHours, s.decDeg)
                    val bright = (1.35f + (4.5f - s.magnitude).coerceIn(0f, 4.5f) * 0.36f)
                    val size = (11.5f + (4.0f - s.magnitude).coerceIn(0f, 4.0f) * 2.8f)
                    val style = ((catIdx + sIdx) % 5).toFloat()
                    pushStar(
                        dir.x, dir.y, dir.z, 1f,
                        size, bright, rng.nextFloat(), focusOrdinal.toFloat(),
                        style, 0.90f, focusOrdinal.toFloat(),
                        cIdx = cat.catalogIndexToGlazeIndex[catIdx],
                        focusOrd = focusOrdinal,
                    )
                }
                c.links.forEachIndexed { lIdx, link ->
                    val sa = c.stars.getOrNull(link.startIdx) ?: return@forEachIndexed
                    val sb = c.stars.getOrNull(link.endIdx) ?: return@forEachIndexed
                    val da = StarryBinaryCatalogLoader.starDirection(sa.raHours, sa.decDeg)
                    val db = StarryBinaryCatalogLoader.starDirection(sb.raHours, sb.decDeg)
                    l0.add(da.x); l0.add(da.y); l0.add(da.z); l0.add(1f)
                    l1.add(db.x); l1.add(db.y); l1.add(db.z); l1.add(-1f)
                    l2.add(catIdx.toFloat()); l2.add(lIdx.toFloat()); l2.add(0f); l2.add(0.5f)
                }
            }
            // 2. 散射宝石星（x, y, z 已是单位方向向量，size 为星点大小，revealOrder 为顺序）
            cat.scatterStars.forEachIndexed { idx, s ->
                val len = sqrt(s.x * s.x + s.y * s.y + s.z * s.z).coerceAtLeast(1e-5f)
                pushStar(
                    s.x / len, s.y / len, s.z / len, 2f,
                    s.size.coerceIn(0.4f, 2.5f) * 9.5f, 1.15f, rng.nextFloat(), s.revealOrder.toFloat(),
                    (idx % 5).toFloat(), 0.72f, idx.toFloat(),
                )
            }
            // 3. M45 昴星团星云底板（kind = 4）
            val m45Dir = StarryBinaryCatalogLoader.starDirection(3.79f, 24.12f)
            pushStar(m45Dir.x, m45Dir.y, m45Dir.z, 4f, 150f, 1.35f, 0.25f, 0f, 0f, 0.90f, -1f)
            reflectionStarCount = kindList.size

            // 4. 真实背景 HYG 恒星（~6757 颗，仅主 Pass 绘制，提亮 20% 增强深空繁星层次）
            cat.ambientStars.forEachIndexed { idx, s ->
                val dir = StarryBinaryCatalogLoader.starDirection(s.raHours, s.decDeg)
                val bright = ((6.5f - s.magnitude) / 4.5f).coerceIn(0.18f, 1.0f)
                val size = (2.2f + bright * 4.8f) * s.size.coerceIn(0.6f, 1.35f)
                pushStar(
                    dir.x, dir.y, dir.z, 0f,
                    size, bright * 0.92f, rng.nextFloat(), idx.toFloat(),
                    0f, 0.88f, -1f,
                )
            }
        } else {
            // 无资产包兜底：程序化星座 + 背景星
            val fallbackStars = StarryCatalog.buildStarVertices()
            fallbackStars.forEachIndexed { idx, s ->
                val isConst = s.constellationIndex >= 0
                val ord = if (isConst) s.constellationIndex * 7 + s.slotIndex + 1 else -1
                pushStar(
                    s.dirX, s.dirY, s.dirZ, if (isConst) 1f else 0f,
                    if (isConst) 16f else (3.5f + s.isHero * 5.0f),
                    if (isConst) 1.6f else 0.82f,
                    s.phase / 6.283f, idx.toFloat(),
                    (idx % 5).toFloat(), if (isConst) 0.85f else 0.86f, ord.toFloat(),
                    cIdx = s.constellationIndex, focusOrd = ord,
                )
            }
            StarryCatalog.buildConstellationEdges().forEachIndexed { idx, e ->
                l0.add(e.ax); l0.add(e.ay); l0.add(e.az); l0.add(1f)
                l1.add(e.bx); l1.add(e.by); l1.add(e.bz); l1.add(-1f)
                l2.add(e.constellationIndex.toFloat()); l2.add(idx.toFloat()); l2.add(0f); l2.add(0.5f)
            }
            val m45Dir = StarryBinaryCatalogLoader.starDirection(3.79f, 24.12f)
            pushStar(m45Dir.x, m45Dir.y, m45Dir.z, 4f, 150f, 1.35f, 0.25f, 0f, 0f, 0.90f, -1f)
            reflectionStarCount = kindList.size
        }

        starCount = kindList.size
        starData2Array = d2.toFloatArray()
        starData2Buf = floatBufferOf(starData2Array)
        starMetaConstellationIdx = cIdxList.toIntArray()
        starMetaFocusOrdinal = ordList.toIntArray()
        starMetaKind = kindList.toFloatArray()

        val vaos = IntArray(2)
        val vbos = IntArray(10)
        GLES30.glGenVertexArrays(2, vaos, 0)
        GLES30.glGenBuffers(10, vbos, 0)
        starVao = vaos[0]; trailVao = vaos[1]
        starVbo0 = vbos[0]; starVbo1 = vbos[1]; starVbo2 = vbos[2]; starVboRecv = vbos[3]
        trailVbo0 = vbos[4]; trailVbo1 = vbos[5]; trailVbo2 = vbos[6]

        GLES30.glBindVertexArray(starVao)
        uploadAttrib(starVbo0, 0, 4, d0.toFloatArray(), divisor = 1)
        uploadAttrib(starVbo1, 1, 4, d1.toFloatArray(), divisor = 1)
        uploadAttrib(starVbo2, 2, 4, starData2Array, divisor = 1, dynamic = true)
        uploadAttrib(starVboRecv, 3, 1, recv.toFloatArray(), divisor = 1)
        uploadAttrib(vbos[7], 4, 1, recv.toFloatArray(), divisor = 1)

        trailCount = t0.size / 4
        GLES30.glBindVertexArray(trailVao)
        uploadAttrib(trailVbo0, 0, 4, t0.toFloatArray(), divisor = 1)
        uploadAttrib(trailVbo1, 1, 4, t1.toFloatArray(), divisor = 1)
        uploadAttrib(trailVbo2, 2, 4, t2.toFloatArray(), divisor = 1)

        // 星座连线 VAO
        lineCount = l0.size / 4
        val lVao = IntArray(1)
        val lVbos = IntArray(3)
        GLES30.glGenVertexArrays(1, lVao, 0)
        GLES30.glGenBuffers(3, lVbos, 0)
        lineVao = lVao[0]; lineVbo0 = lVbos[0]; lineVbo1 = lVbos[1]; lineVbo2 = lVbos[2]
        GLES30.glBindVertexArray(lineVao)
        uploadAttrib(lineVbo0, 0, 4, l0.toFloatArray(), divisor = 1)
        uploadAttrib(lineVbo1, 1, 4, l1.toFloatArray(), divisor = 1)
        uploadAttrib(lineVbo2, 2, 4, l2.toFloatArray(), divisor = 1)

        GLES30.glBindVertexArray(0)
        starLitDirty = true
    }

    private fun uploadStarLitStates() {
        if (starCount == 0 || starVbo2 == 0) return
        val buf = starData2Buf ?: return
        val lit = litStarTotal
        for (i in 0 until starCount) {
            if (starMetaKind[i] == 1f) {
                val ord = starMetaFocusOrdinal[i]
                // 未点亮的星座主星也保持柔和微光，已点亮的璀璨发光
                starData2Array[i * 4 + 1] = if (ord <= lit) 1.0f else 0.38f
            }
        }
        buf.clear()
        buf.put(starData2Array)
        buf.flip()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, starVbo2)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, starData2Array.size * 4, buf)
    }

    private fun initMeteorBuffers() {
        val data = floatArrayOf(
            1.7f, 0.12f, 1.0f, 0f,
            4.3f, 0.48f, 1.25f, 0f,
            8.9f, 0.77f, 0.90f, 0f,
            13.1f, 0.31f, 1.45f, 0f,
        )
        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        meteorVao = vao[0]; meteorVbo = vbo[0]
        GLES30.glBindVertexArray(meteorVao)
        uploadAttrib(meteorVbo, 0, 4, data, divisor = 1)
        GLES30.glBindVertexArray(0)
    }

    private fun uploadAttrib(vbo: Int, index: Int, size: Int, data: FloatArray, divisor: Int, dynamic: Boolean = false) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER, data.size * 4, floatBufferOf(data),
            if (dynamic) GLES30.GL_DYNAMIC_DRAW else GLES30.GL_STATIC_DRAW,
        )
        GLES30.glEnableVertexAttribArray(index)
        GLES30.glVertexAttribPointer(index, size, GLES30.GL_FLOAT, false, size * 4, 0)
        GLES30.glVertexAttribDivisor(index, divisor)
    }

    private fun rebuildFbos() {
        deleteFbos()
        val sceneScale = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 0.72f
            StarQualityLevel.BALANCED -> 0.65f
            StarQualityLevel.SAVER -> 0.55f
        }
        val reflScale = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 0.50f
            StarQualityLevel.BALANCED -> 0.40f
            StarQualityLevel.SAVER -> 0.30f
        }
        val auroraScale = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 0.22f
            StarQualityLevel.BALANCED -> 0.20f
            StarQualityLevel.SAVER -> 0.16f
        }
        val bloomLevels = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 3
            StarQualityLevel.BALANCED -> 3
            StarQualityLevel.SAVER -> 2
        }

        renderWidth = (screenWidth * sceneScale).toInt().coerceAtLeast(160)
        renderHeight = (screenHeight * sceneScale).toInt().coerceAtLeast(160)

        sceneTarget = createRenderTarget(renderWidth, renderHeight, useFloatFbo)
        sceneSwapTarget = createRenderTarget(renderWidth, renderHeight, useFloatFbo)
        trailExposureTarget = createRenderTarget(renderWidth, renderHeight, useFloatFbo)
        reflectionTarget = createRenderTarget(
            (screenWidth * reflScale).toInt().coerceAtLeast(120),
            (screenHeight * reflScale).toInt().coerceAtLeast(120),
            useFloatFbo,
        )
        auroraTarget = createRenderTarget(
            (screenWidth * auroraScale).toInt().coerceAtLeast(64),
            (screenHeight * auroraScale).toInt().coerceAtLeast(64),
            useFloatFbo,
        )

        var bw = (renderWidth / 2).coerceAtLeast(32)
        var bh = (renderHeight / 2).coerceAtLeast(32)
        repeat(bloomLevels) {
            createRenderTarget(bw, bh, useFloatFbo)?.let { bloomDown.add(it) }
            createRenderTarget(bw, bh, useFloatFbo)?.let { bloomUp.add(it) }
            bw = (bw / 2).coerceAtLeast(16)
            bh = (bh / 2).coerceAtLeast(16)
        }
    }

    private fun createRenderTarget(w: Int, h: Int, floatFmt: Boolean, nearest: Boolean = false): RenderTarget? {
        val fbo = IntArray(1)
        val tex = IntArray(1)
        GLES30.glGenFramebuffers(1, fbo, 0)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        val filter = if (nearest) GLES30.GL_NEAREST else GLES30.GL_LINEAR
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, filter)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, filter)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        if (floatFmt) {
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA16F, w, h, 0, GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, null)
        } else {
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, tex[0], 0)
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            if (floatFmt) {
                GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
                if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
                    GLES30.glDeleteFramebuffers(1, fbo, 0)
                    GLES30.glDeleteTextures(1, tex, 0)
                    return null
                }
            } else {
                GLES30.glDeleteFramebuffers(1, fbo, 0)
                GLES30.glDeleteTextures(1, tex, 0)
                return null
            }
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return RenderTarget(fbo[0], tex[0], w, h)
    }

    private fun deleteFbos() {
        auroraTarget?.delete(); auroraTarget = null
        reflectionTarget?.delete(); reflectionTarget = null
        sceneTarget?.delete(); sceneTarget = null
        sceneSwapTarget?.delete(); sceneSwapTarget = null
        trailExposureTarget?.delete(); trailExposureTarget = null
        bloomDown.forEach { it.delete() }; bloomDown.clear()
        bloomUp.forEach { it.delete() }; bloomUp.clear()
    }

    private fun uploadM45PlateTexture(ctx: Context): Int {
        val bytes = StarryBinaryCatalogLoader.loadM45ReflectionBytes(ctx) ?: return 0
        val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buf.put(bytes)
        val tex = IntArray(1)
        val prevAlign = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_UNPACK_ALIGNMENT, prevAlign, 0)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        var offset = 0
        for (level in 0 until 11) {
            val dim = 1024 shr level
            val end = offset + dim * dim
            buf.limit(end)
            buf.position(offset)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, level, GLES30.GL_R8, dim, dim, 0, GLES30.GL_RED, GLES30.GL_UNSIGNED_BYTE, buf)
            offset = end
        }
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, prevAlign[0].coerceAtLeast(1))
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_BASE_LEVEL, 0)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAX_LEVEL, 10)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return tex[0]
    }

    private fun createStarSpriteTexture(size: Int, spikeStrength: Float, sharpness: Float, haloStrength: Float): Int {
        val bytes = ByteBuffer.allocateDirect(size * size * 4)
        for (y in 0 until size) {
            val ny = (y + 0.5f) / size * 2f - 1f
            for (x in 0 until size) {
                val nx = (x + 0.5f) / size * 2f - 1f
                val r = sqrt(nx * nx + ny * ny)
                val core = exp(-r * r * sharpness * sharpness * 0.75f)
                val halo = haloStrength * exp(-r * 6.2f)
                val spikeX = exp(-abs(ny) * 62f) * exp(-abs(nx) * 4.4f)
                val spikeY = exp(-abs(nx) * 62f) * exp(-abs(ny) * 4.4f)
                val v = ((core + halo + (spikeX + spikeY) * spikeStrength) * (1f - smoothstep(0.70f, 1.0f, r)))
                    .coerceIn(0f, 1f)
                val c = (v * 255f).toInt().coerceIn(0, 255).toByte()
                bytes.put(c); bytes.put(c); bytes.put(c); bytes.put(c)
            }
        }
        bytes.flip()
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, size, size, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, bytes)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return id[0]
    }

    private fun createSolidTexture(r: Int, g: Int, b: Int, a: Int): Int {
        val buf = ByteBuffer.allocateDirect(4).apply {
            put(r.toByte()); put(g.toByte()); put(b.toByte()); put(a.toByte()); flip()
        }
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, 1, 1, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        return id[0]
    }

    private fun readCurrentFrameBitmap(): Bitmap? = runCatching {
        val w = screenWidth; val h = screenHeight
        val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.LITTLE_ENDIAN)
        GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
        GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
        val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(buf)
        val matrix = android.graphics.Matrix().apply { postScale(1f, -1f) }
        val flipped = Bitmap.createBitmap(raw, 0, 0, w, h, matrix, true)
        raw.recycle()
        flipped
    }.getOrNull()

    fun release() {
        deleteFbos()
        waterRipple.release()
        planetRenderer.release()
        ghostCompanion?.release()
        intArrayOf(auroraNoiseTex, blackFallbackTex, m45PlateTex, bgSpriteTex, focusSpriteTex, scatterSpriteTex, activeLegendTex)
            .filter { it != 0 }
            .forEach { GLES30.glDeleteTextures(1, intArrayOf(it), 0) }
        auroraNoiseTex = 0; blackFallbackTex = 0; m45PlateTex = 0
        bgSpriteTex = 0; focusSpriteTex = 0; scatterSpriteTex = 0; activeLegendTex = 0
        intArrayOf(emptyVao, starVao, trailVao, lineVao, meteorVao).filter { it != 0 }.forEach {
            GLES30.glDeleteVertexArrays(1, intArrayOf(it), 0)
        }
        intArrayOf(starVbo0, starVbo1, starVbo2, starVboRecv, trailVbo0, trailVbo1, trailVbo2, lineVbo0, lineVbo1, lineVbo2, meteorVbo)
            .filter { it != 0 }
            .forEach { GLES30.glDeleteBuffers(1, intArrayOf(it), 0) }
        listOf(
            progEnv, progEnvSolarDisc, progAurora, progStars, progLines, progMeteors,
            progLegend, progFocusTrail, progTrailResolve, progBloomDown, progBloomUp, progComposite,
        ).forEach { it?.delete() }
        progEnv = null; progEnvSolarDisc = null; progAurora = null
        progStars = null; progLines = null; progMeteors = null
        progLegend = null; progFocusTrail = null; progTrailResolve = null
        progBloomDown = null; progBloomUp = null; progComposite = null
    }

    private fun computeM45Placement(): FloatArray {
        val yawRad = (-3.025 * PI / 12.0).toFloat()
        val pitchRad = (16.0 * PI / 180.0).toFloat()
        val srcDir = floatArrayOf(sin(yawRad) * cos(pitchRad), sin(pitchRad), -cos(yawRad) * cos(pitchRad))
        val targetYaw = (-3.79 * PI / 12.0).toFloat()
        val targetPitch = (24.12 * PI / 180.0).toFloat()
        val dstDir = floatArrayOf(sin(targetYaw) * cos(targetPitch), sin(targetPitch), -cos(targetYaw) * cos(targetPitch))
        // quat rotating dst -> src
        val cx = dstDir[1] * srcDir[2] - dstDir[2] * srcDir[1]
        val cy = dstDir[2] * srcDir[0] - dstDir[0] * srcDir[2]
        val cz = dstDir[0] * srcDir[1] - dstDir[1] * srcDir[0]
        val w = 1f + (dstDir[0] * srcDir[0] + dstDir[1] * srcDir[1] + dstDir[2] * srcDir[2])
        val len = sqrt(cx * cx + cy * cy + cz * cz + w * w).coerceAtLeast(1e-6f)
        return floatArrayOf(cx / len, cy / len, cz / len, w / len)
    }

    private fun loadRawText(ctx: Context, resId: Int): String =
        ctx.resources.openRawResource(resId).bufferedReader(Charsets.UTF_8).use { it.readText() }

    /** 在 GLSL ES 3.00 `#version 300 es` 首行之后安全注入 `#define`。 */
    private fun injectDefines(src: String, defines: String): String {
        val nl = src.indexOf('\n')
        return if (nl > 0 && src.startsWith("#version")) {
            src.substring(0, nl + 1) + "#define $defines\n" + src.substring(nl + 1)
        } else {
            "#version 300 es\n#define $defines\n$src"
        }
    }

    private fun buildProgram(vertSrc: String, fragSrc: String): GlProgram? {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES30.glDeleteShader(vs)
            if (fs != 0) GLES30.glDeleteShader(fs)
            return null
        }
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        if (status[0] == 0) {
            Log.e(tag, "Program link failed: ${GLES30.glGetProgramInfoLog(prog)}")
            GLES30.glDeleteProgram(prog)
            return null
        }
        return GlProgram(prog)
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val status = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val kind = if (type == GLES30.GL_VERTEX_SHADER) "VS" else "FS"
            Log.e(tag, "$kind compile failed: ${GLES30.glGetShaderInfoLog(s)}")
            GLES30.glDeleteShader(s)
            return 0
        }
        return s
    }

    private fun floatBufferOf(array: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(array.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(array)
            flip()
        }

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun shortestAngleDiff(from: Float, to: Float): Float {
        var diff = (to - from) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return diff
    }
}
