package com.snuff.glaze.star.engine

import android.graphics.Bitmap
import android.opengl.GLES30
import android.util.Log
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.astronomy.AstronomyCalculator
import com.snuff.glaze.star.astronomy.SkyEphemerisSnapshot
import com.snuff.glaze.star.astronomy.SolarPlanetCatalog
import com.snuff.glaze.star.astronomy.StarVertex
import com.snuff.glaze.star.astronomy.StarryCatalog
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 共享 OpenGL ES 3.0 实时星空渲染引擎。
 * 同时驱动「星空」主 Tab、「专注计时器」星轨背景与系统动态壁纸，保证视觉完全一致。
 */
class StarryGlRenderer {

    private val tag = "StarryGlRenderer"

    // 渲染目标与程序
    private var progWater = 0
    private var progEnv = 0
    private var progStars = 0
    private var progLines = 0
    private var progPlanet = 0
    private var progParticle = 0
    private var progBloomExtract = 0
    private var progBloomBlur = 0
    private var progComposite = 0

    // 空 VAO（供 gl_VertexID 全屏三角形使用）
    private var emptyVao = 0

    // 恒星与星座连线 VBO/VAO
    private var starVao = 0
    private var starVbo = 0
    private var starLitVbo = 0
    private var starCount = 0
    private lateinit var starVerticesMeta: List<StarVertex>
    private lateinit var starLitBuffer: FloatBuffer
    private var starLitDirty = true

    private var lineVao = 0
    private var lineVbo = 0
    private var lineVertexCount = 0
    private lateinit var lineEdgesMeta: List<StarryCatalog.ConstellationEdgeData>
    private lateinit var lineBuffer: FloatBuffer
    private var lineDirty = true

    // 行星抵达粒子 VBO/VAO
    private var particleVao = 0
    private var particleVbo = 0
    private val particleCount = 160

    // FBO 与纹理
    private val waterFbos = IntArray(2)
    private val waterTexs = IntArray(2)
    private var waterIdx = 0
    private val waterSize = 128

    private var sceneFbo = 0
    private var sceneTex = 0
    private var bloomFboA = 0
    private var bloomTexA = 0
    private var bloomFboB = 0
    private var bloomTexB = 0

    private var screenWidth = 1
    private var screenHeight = 1
    private var renderWidth = 1
    private var renderHeight = 1
    private var pointScale = 1.0f

    // 场景状态（线程安全 volatile）
    @Volatile var qualityLevel: StarQualityLevel = StarQualityLevel.ULTRA
        set(value) {
            if (field != value) {
                field = value
                fboDirty = true
            }
        }
    @Volatile var focusTrailMode: Boolean = false
    @Volatile var planetMode: Boolean = false
    @Volatile var activePlanetId: String = "earth"
    @Volatile var litStarTotal: Int = 0
        set(value) {
            if (field != value) {
                field = value
                starLitDirty = true
                lineDirty = true
            }
        }
    @Volatile var focusedConstellationIdx: Int = -1
        set(value) {
            if (field != value) {
                field = value
                lineDirty = true
            }
        }
    @Volatile var ephemeris: SkyEphemerisSnapshot = AstronomyCalculator.computeSnapshot()

    // 相机姿态与惯性
    private var yaw = 0f
    private var pitch = 0.24f
    private var velYaw = 0f
    private var velPitch = 0f
    private var targetYaw: Float? = null
    private var targetPitch: Float? = null
    private var planetBlend = 0f
    private var arrivalProgress = 1.0f
    private var elapsedSec = 0f
    private var fboDirty = true

    // 待处理的触摸涟漪队列（GL 线程消费）
    @Volatile private var pendingDropX = -1f
    @Volatile private var pendingDropY = -1f
    @Volatile private var pendingDropStrength = 0f

    // 待截取的下一帧回调
    @Volatile private var pendingCaptureCallback: ((Bitmap?) -> Unit)? = null

    fun onSurfaceCreated() {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glClearColor(0.01f, 0.02f, 0.05f, 1f)

        val vaoArr = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        emptyVao = vaoArr[0]

        progWater = buildProgram(StarryShaders.FULLSCREEN_VERT, StarryShaders.WATER_RIPPLE_STEP_FRAG)
        progEnv = buildProgram(StarryShaders.FULLSCREEN_VERT, StarryShaders.STARRY_ENV_FRAG)
        progStars = buildProgram(StarryShaders.STARRY_STARS_VERT, StarryShaders.STARRY_STARS_FRAG)
        progLines = buildProgram(StarryShaders.STARRY_LINES_VERT, StarryShaders.STARRY_LINES_FRAG)
        progPlanet = buildProgram(StarryShaders.FULLSCREEN_VERT, StarryShaders.STARRY_PLANET_FRAG)
        progParticle = buildProgram(StarryShaders.STARRY_PARTICLE_VERT, StarryShaders.STARRY_PARTICLE_FRAG)
        progBloomExtract = buildProgram(StarryShaders.FULLSCREEN_VERT, StarryShaders.STARRY_BLOOM_EXTRACT_FRAG)
        progBloomBlur = buildProgram(StarryShaders.FULLSCREEN_VERT, StarryShaders.STARRY_BLOOM_BLUR_FRAG)
        progComposite = buildProgram(StarryShaders.FULLSCREEN_VERT, StarryShaders.STARRY_COMPOSITE_FRAG)

        initWaterBuffers()
        initStarBuffers()
        initLineBuffers()
        initParticleBuffers()
        fboDirty = true
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        screenWidth = width.coerceAtLeast(1)
        screenHeight = height.coerceAtLeast(1)
        fboDirty = true
    }

    fun dragBy(dxPx: Float, dyPx: Float) {
        targetYaw = null
        targetPitch = null
        val scale = 2.2f / screenHeight.coerceAtLeast(320)
        velYaw = -dxPx * scale * 0.45f
        velPitch = dyPx * scale * 0.35f
        yaw += -dxPx * scale
        pitch = (pitch + dyPx * scale).coerceIn(-0.08f, 1.18f)
    }

    fun setParallaxOffset(xOffset: Float, yOffset: Float) {
        // 桌面动态壁纸翻页视差
        targetYaw = (xOffset - 0.5f) * 1.4f
        targetPitch = 0.24f + (0.5f - yOffset) * 0.22f
    }

    fun triggerRipple(normX: Float, normY: Float, strength: Float = 0.65f) {
        pendingDropX = normX.coerceIn(0f, 1f)
        pendingDropY = (1f - normY).coerceIn(0f, 1f)
        pendingDropStrength = strength.coerceIn(0.1f, 1.0f)
    }

    fun focusConstellation(index: Int) {
        val safeIdx = index.coerceIn(0, StarryCatalog.CONSTELLATIONS.lastIndex)
        val c = StarryCatalog.CONSTELLATIONS[safeIdx]
        focusedConstellationIdx = safeIdx
        targetYaw = c.domeYawRad
        targetPitch = c.domePitchRad.coerceIn(0.12f, 1.05f)
        planetMode = false
    }

    fun switchPlanet(planetId: String, triggerArrival: Boolean = true) {
        activePlanetId = planetId
        planetMode = true
        if (triggerArrival) {
            arrivalProgress = 0.001f
        }
    }

    fun captureNextFrame(callback: (Bitmap?) -> Unit) {
        pendingCaptureCallback = callback
    }

    /** 渲染单帧（由 EGL 线程调用）。 */
    fun drawFrame(dtSec: Float) {
        val dt = dtSec.coerceIn(0.001f, 0.1f)
        elapsedSec += dt

        if (fboDirty) {
            rebuildSceneFbos()
            fboDirty = false
        }

        // 平滑聚焦相机动画 / 惯性阻尼
        val ty = targetYaw
        val tp = targetPitch
        if (ty != null && tp != null) {
            val diffY = shortestAngleDiff(yaw, ty)
            val diffP = tp - pitch
            val alpha = (dt * 4.5f).coerceIn(0f, 1f)
            yaw += diffY * alpha
            pitch += diffP * alpha
            if (abs(diffY) < 0.002f && abs(diffP) < 0.002f) {
                targetYaw = null
                targetPitch = null
            }
        } else {
            yaw += velYaw
            pitch = (pitch + velPitch).coerceIn(-0.08f, 1.18f)
            val damp = kotlin.math.exp(-dt * 4.6f)
            velYaw *= damp
            velPitch *= damp
            // 无人操作时极其舒缓的地球自转星空微漂
            if (!planetMode && !focusTrailMode && abs(velYaw) < 0.0005f) {
                yaw += dt * 0.008f
            }
        }

        // 行星过渡与抵达粒子推进
        val pTarget = if (planetMode && !focusTrailMode) 1f else 0f
        planetBlend += (pTarget - planetBlend) * (dt * 5.2f).coerceIn(0f, 1f)
        if (arrivalProgress < 1.0f) {
            arrivalProgress = (arrivalProgress + dt * 0.72f).coerceAtMost(1.0f)
        }

        if (starLitDirty) {
            uploadStarLitStates()
            starLitDirty = false
        }
        if (lineDirty) {
            uploadLineVertices()
            lineDirty = false
        }

        // Pass 1: 湖面涟漪仿真（专注星轨与行星舞台模式下跳过省电）
        if (!focusTrailMode && planetBlend < 0.98f) {
            renderWaterStep()
        }

        // Pass 2..4: 渲染到离屏场景 FBO
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glViewport(0, 0, renderWidth, renderHeight)
        GLES30.glDisable(GLES30.GL_BLEND)

        val snap = ephemeris
        val nightDepth = AstronomyCalculator.nightDepthFactor(snap.sun.altitudeDeg)
        val fovRad = (64f * PI.toFloat() / 180f)

        // Pass 2: 天穹 + 银河 + 月亮 + 远山 + 湖面倒影
        GLES30.glUseProgram(progEnv)
        GLES30.glUniform2f(loc(progEnv, "uResolution"), renderWidth.toFloat(), renderHeight.toFloat())
        GLES30.glUniform1f(loc(progEnv, "uTime"), elapsedSec)
        GLES30.glUniform1f(loc(progEnv, "uYaw"), yaw)
        GLES30.glUniform1f(loc(progEnv, "uPitch"), pitch)
        GLES30.glUniform1f(loc(progEnv, "uFov"), fovRad)
        GLES30.glUniform1f(loc(progEnv, "uNightDepth"), nightDepth)
        GLES30.glUniform1f(loc(progEnv, "uSunAltRad"), (snap.sun.altitudeDeg * PI / 180.0).toFloat())
        GLES30.glUniform3f(loc(progEnv, "uMoonDir"), snap.moon.dirX, snap.moon.dirY, snap.moon.dirZ)
        GLES30.glUniform1f(loc(progEnv, "uMoonPhase"), snap.moonPhase)
        GLES30.glUniform1f(loc(progEnv, "uFocusTrailMode"), if (focusTrailMode) 1f else 0f)
        GLES30.glUniform1f(loc(progEnv, "uPlanetMode"), planetBlend)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, waterTexs[waterIdx])
        GLES30.glUniform1i(loc(progEnv, "uWaterTex"), 0)

        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        // Pass 3: 恒星点 + 星座连线（加色混合，天穹 + 湖面镜像各一遍）
        if (!focusTrailMode) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)

            val passes = if (planetBlend > 0.85f) 1 else 2
            for (p in 0 until passes) {
                val refl = p.toFloat()
                // 星座连线
                if (lineVertexCount > 0 && planetBlend < 0.85f) {
                    GLES30.glUseProgram(progLines)
                    GLES30.glUniform2f(loc(progLines, "uResolution"), renderWidth.toFloat(), renderHeight.toFloat())
                    GLES30.glUniform1f(loc(progLines, "uYaw"), yaw)
                    GLES30.glUniform1f(loc(progLines, "uPitch"), pitch)
                    GLES30.glUniform1f(loc(progLines, "uFov"), fovRad)
                    GLES30.glUniform1f(loc(progLines, "uReflectPass"), refl)
                    GLES30.glBindVertexArray(lineVao)
                    GLES30.glDrawArrays(GLES30.GL_LINES, 0, lineVertexCount)
                }

                // 恒星与星芒
                GLES30.glUseProgram(progStars)
                GLES30.glUniform2f(loc(progStars, "uResolution"), renderWidth.toFloat(), renderHeight.toFloat())
                GLES30.glUniform1f(loc(progStars, "uTime"), elapsedSec)
                GLES30.glUniform1f(loc(progStars, "uYaw"), yaw)
                GLES30.glUniform1f(loc(progStars, "uPitch"), pitch)
                GLES30.glUniform1f(loc(progStars, "uFov"), fovRad)
                GLES30.glUniform1f(loc(progStars, "uReflectPass"), refl)
                GLES30.glUniform1f(loc(progStars, "uPointScale"), pointScale)
                GLES30.glBindVertexArray(starVao)
                GLES30.glDrawArrays(GLES30.GL_POINTS, 0, starCount)
            }
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        // Pass 4: 解析光线求交行星与抵达粒子
        if (planetBlend > 0.01f && !focusTrailMode) {
            val spec = SolarPlanetCatalog.byId(activePlanetId)
            val base = SolarPlanetCatalog.rgbTriple(spec.baseColorArgb)
            val band = SolarPlanetCatalog.rgbTriple(spec.bandColorArgb)
            val atmo = SolarPlanetCatalog.rgbTriple(spec.atmosphereColorArgb)
            val ring = SolarPlanetCatalog.rgbTriple(spec.ringColorArgb)

            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glUseProgram(progPlanet)
            GLES30.glUniform2f(loc(progPlanet, "uResolution"), renderWidth.toFloat(), renderHeight.toFloat())
            GLES30.glUniform1f(loc(progPlanet, "uTime"), elapsedSec)
            GLES30.glUniform1f(loc(progPlanet, "uPlanetBlend"), planetBlend)
            GLES30.glUniform1f(loc(progPlanet, "uPlanetScale"), spec.displayScale)
            GLES30.glUniform3f(loc(progPlanet, "uBaseColor"), base[0], base[1], base[2])
            GLES30.glUniform3f(loc(progPlanet, "uBandColor"), band[0], band[1], band[2])
            GLES30.glUniform3f(loc(progPlanet, "uAtmoColor"), atmo[0], atmo[1], atmo[2])
            GLES30.glUniform1f(loc(progPlanet, "uBandFreq"), spec.bandFreq)
            GLES30.glUniform1f(loc(progPlanet, "uCloudStrength"), spec.cloudStrength)
            GLES30.glUniform1f(loc(progPlanet, "uHasRings"), if (spec.hasRings) 1f else 0f)
            GLES30.glUniform1f(loc(progPlanet, "uRingInner"), spec.ringInnerRadius)
            GLES30.glUniform1f(loc(progPlanet, "uRingOuter"), spec.ringOuterRadius)
            GLES30.glUniform3f(loc(progPlanet, "uRingColor"), ring[0], ring[1], ring[2])
            GLES30.glUniform1f(loc(progPlanet, "uAxialTiltRad"), (spec.axialTiltDeg * PI / 180.0).toFloat())
            GLES30.glUniform1f(loc(progPlanet, "uRotSpeed"), spec.rotationSpeed)
            GLES30.glBindVertexArray(emptyVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

            if (arrivalProgress < 1.0f) {
                GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
                GLES30.glUseProgram(progParticle)
                GLES30.glUniform1f(loc(progParticle, "uProgress"), arrivalProgress)
                GLES30.glUniform1f(loc(progParticle, "uTime"), elapsedSec)
                GLES30.glUniform2f(loc(progParticle, "uResolution"), renderWidth.toFloat(), renderHeight.toFloat())
                GLES30.glUniform3f(loc(progParticle, "uAtmoColor"), atmo[0], atmo[1], atmo[2])
                GLES30.glBindVertexArray(particleVao)
                GLES30.glDrawArrays(GLES30.GL_POINTS, 0, particleCount)
            }
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        // Pass 5: HDR Bloom 提取 + 分离式高斯模糊
        val bw = (renderWidth / 2).coerceAtLeast(1)
        val bh = (renderHeight / 2).coerceAtLeast(1)
        GLES30.glViewport(0, 0, bw, bh)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
        GLES30.glUseProgram(progBloomExtract)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        GLES30.glUniform1i(loc(progBloomExtract, "uSceneTex"), 0)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        val blurPasses = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 2
            StarQualityLevel.BALANCED -> 1
            StarQualityLevel.SAVER -> 1
        }
        for (i in 0 until blurPasses) {
            val radiusScale = 1.0f + i * 0.9f
            // 水平
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB)
            GLES30.glUseProgram(progBloomBlur)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
            GLES30.glUniform1i(loc(progBloomBlur, "uTex"), 0)
            GLES30.glUniform2f(loc(progBloomBlur, "uDir"), radiusScale / bw, 0f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

            // 垂直
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexB)
            GLES30.glUniform2f(loc(progBloomBlur, "uDir"), 0f, radiusScale / bh)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        }

        // Pass 6: 合成上屏 + ACES Filmic 色调映射
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, screenWidth, screenHeight)
        GLES30.glUseProgram(progComposite)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        GLES30.glUniform1i(loc(progComposite, "uSceneTex"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
        GLES30.glUniform1i(loc(progComposite, "uBloomTex"), 1)
        val bloomStrength = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 0.58f
            StarQualityLevel.BALANCED -> 0.45f
            StarQualityLevel.SAVER -> 0.30f
        }
        GLES30.glUniform1f(loc(progComposite, "uBloomStrength"), bloomStrength)
        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        // 若外部请求截图，直接从当前默认帧缓冲读取高清位图
        val cb = pendingCaptureCallback
        if (cb != null) {
            pendingCaptureCallback = null
            cb(readCurrentFrameBitmap())
        }
    }

    private fun renderWaterStep() {
        val nextIdx = 1 - waterIdx
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, waterFbos[nextIdx])
        GLES30.glViewport(0, 0, waterSize, waterSize)
        GLES30.glUseProgram(progWater)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, waterTexs[waterIdx])
        GLES30.glUniform1i(loc(progWater, "uPrevTex"), 0)
        GLES30.glUniform2f(loc(progWater, "uTexelSize"), 1f / waterSize, 1f / waterSize)
        GLES30.glUniform2f(loc(progWater, "uDropUv"), pendingDropX, pendingDropY)
        GLES30.glUniform1f(loc(progWater, "uDropStrength"), pendingDropStrength)
        GLES30.glUniform1f(loc(progWater, "uTime"), elapsedSec)
        pendingDropX = -1f
        pendingDropY = -1f
        pendingDropStrength = 0f

        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        waterIdx = nextIdx
    }

    private fun readCurrentFrameBitmap(): Bitmap? = runCatching {
        val w = screenWidth
        val h = screenHeight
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

    private fun initWaterBuffers() {
        GLES30.glGenFramebuffers(2, waterFbos, 0)
        GLES30.glGenTextures(2, waterTexs, 0)
        val initData = ByteBuffer.allocateDirect(waterSize * waterSize * 4)
        for (i in 0 until waterSize * waterSize) {
            initData.put(128.toByte())
            initData.put(128.toByte())
            initData.put(0)
            initData.put(255.toByte())
        }
        initData.flip()

        for (i in 0 until 2) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, waterTexs[i])
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
                waterSize, waterSize, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, initData,
            )
            initData.rewind()
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, waterFbos[i])
            GLES30.glFramebufferTexture2D(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, waterTexs[i], 0,
            )
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun initStarBuffers() {
        starVerticesMeta = StarryCatalog.buildStarVertices()
        starCount = starVerticesMeta.size
        val strideFloats = 9 // dir(3) + color(3) + mag(1) + phase(1) + isHero(1)
        val data = FloatArray(starCount * strideFloats)
        starVerticesMeta.forEachIndexed { i, s ->
            val o = i * strideFloats
            data[o] = s.dirX
            data[o + 1] = s.dirY
            data[o + 2] = s.dirZ
            data[o + 3] = s.r
            data[o + 4] = s.g
            data[o + 5] = s.b
            data[o + 6] = s.magnitude
            data[o + 7] = s.phase
            data[o + 8] = s.isHero
        }
        val fb = floatBufferOf(data)
        starLitBuffer = ByteBuffer.allocateDirect(starCount * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

        val vao = IntArray(1)
        val vbos = IntArray(2)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(2, vbos, 0)
        starVao = vao[0]
        starVbo = vbos[0]
        starLitVbo = vbos[1]

        GLES30.glBindVertexArray(starVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, starVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, fb, GLES30.GL_STATIC_DRAW)

        val strideBytes = strideFloats * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, strideBytes, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, strideBytes, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, strideBytes, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, strideBytes, 7 * 4)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, strideBytes, 8 * 4)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, starLitVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, starCount * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, 4, 0)

        GLES30.glBindVertexArray(0)
        starLitDirty = true
    }

    private fun uploadStarLitStates() {
        val lit = litStarTotal
        starLitBuffer.clear()
        for (s in starVerticesMeta) {
            val v = if (s.constellationIndex < 0) {
                1.0f
            } else {
                val ordinal = s.constellationIndex * 7 + s.slotIndex + 1
                if (ordinal <= lit) 1.25f else 0.34f
            }
            starLitBuffer.put(v)
        }
        starLitBuffer.flip()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, starLitVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, starCount * 4, starLitBuffer)
    }

    private fun initLineBuffers() {
        lineEdgesMeta = StarryCatalog.buildConstellationEdges()
        lineVertexCount = lineEdgesMeta.size * 2
        lineBuffer = ByteBuffer.allocateDirect(lineVertexCount * 4 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        lineVao = vao[0]
        lineVbo = vbo[0]

        GLES30.glBindVertexArray(lineVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, lineVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, lineVertexCount * 4 * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, 16, 12)
        GLES30.glBindVertexArray(0)
        lineDirty = true
    }

    private fun uploadLineVertices() {
        val litConstellations = (litStarTotal + 6) / 7
        val focused = focusedConstellationIdx
        lineBuffer.clear()
        for (edge in lineEdgesMeta) {
            val alpha = when {
                edge.constellationIndex == focused -> 0.72f
                edge.constellationIndex < litConstellations -> 0.34f
                else -> 0.085f
            }
            lineBuffer.put(edge.ax).put(edge.ay).put(edge.az).put(alpha)
            lineBuffer.put(edge.bx).put(edge.by).put(edge.bz).put(alpha)
        }
        lineBuffer.flip()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, lineVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, lineVertexCount * 16, lineBuffer)
    }

    private fun initParticleBuffers() {
        val rng = Random(7788)
        val data = FloatArray(particleCount * 2)
        for (i in 0 until particleCount) {
            data[i * 2] = rng.nextFloat() * 6.28318f
            data[i * 2 + 1] = rng.nextFloat()
        }
        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        particleVao = vao[0]
        particleVbo = vbo[0]

        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, floatBufferOf(data), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun rebuildSceneFbos() {
        val scale = when (qualityLevel) {
            StarQualityLevel.ULTRA -> 1.0f
            StarQualityLevel.BALANCED -> 0.80f
            StarQualityLevel.SAVER -> 0.65f
        }
        renderWidth = (screenWidth * scale).toInt().coerceAtLeast(160)
        renderHeight = (screenHeight * scale).toInt().coerceAtLeast(160)
        pointScale = (renderHeight / 1080f).coerceIn(0.65f, 1.85f)

        deleteFboPair(sceneFbo, sceneTex)
        deleteFboPair(bloomFboA, bloomTexA)
        deleteFboPair(bloomFboB, bloomTexB)

        val s = createColorFbo(renderWidth, renderHeight)
        sceneFbo = s.first
        sceneTex = s.second

        val bw = (renderWidth / 2).coerceAtLeast(80)
        val bh = (renderHeight / 2).coerceAtLeast(80)
        val a = createColorFbo(bw, bh)
        bloomFboA = a.first
        bloomTexA = a.second

        val b = createColorFbo(bw, bh)
        bloomFboB = b.first
        bloomTexB = b.second
    }

    private fun createColorFbo(w: Int, h: Int): Pair<Int, Int> {
        val fbo = IntArray(1)
        val tex = IntArray(1)
        GLES30.glGenFramebuffers(1, fbo, 0)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        // 使用 RGBA8 保证全设备兼容；HDR 高光靠亮星与 Bloom 提取阈值控制
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo[0])
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D, tex[0], 0,
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return fbo[0] to tex[0]
    }

    private fun deleteFboPair(fbo: Int, tex: Int) {
        if (fbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
        if (tex != 0) GLES30.glDeleteTextures(1, intArrayOf(tex), 0)
    }

    fun release() {
        deleteFboPair(sceneFbo, sceneTex)
        deleteFboPair(bloomFboA, bloomTexA)
        deleteFboPair(bloomFboB, bloomTexB)
        sceneFbo = 0; sceneTex = 0; bloomFboA = 0; bloomTexA = 0; bloomFboB = 0; bloomTexB = 0
        GLES30.glDeleteFramebuffers(2, waterFbos, 0)
        GLES30.glDeleteTextures(2, waterTexs, 0)
        intArrayOf(emptyVao, starVao, lineVao, particleVao).filter { it != 0 }.forEach {
            GLES30.glDeleteVertexArrays(1, intArrayOf(it), 0)
        }
        intArrayOf(starVbo, starLitVbo, lineVbo, particleVbo).filter { it != 0 }.forEach {
            GLES30.glDeleteBuffers(1, intArrayOf(it), 0)
        }
        intArrayOf(
            progWater, progEnv, progStars, progLines,
            progPlanet, progParticle, progBloomExtract, progBloomBlur, progComposite,
        ).filter { it != 0 }.forEach { GLES30.glDeleteProgram(it) }
    }

    private fun buildProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(tag, "Program link failed: ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(tag, "Shader compile failed: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    private fun loc(program: Int, name: String): Int = GLES30.glGetUniformLocation(program, name)

    private fun floatBufferOf(array: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(array.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(array)
            flip()
        }

    private fun shortestAngleDiff(from: Float, to: Float): Float {
        var diff = (to - from) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return diff
    }
}
