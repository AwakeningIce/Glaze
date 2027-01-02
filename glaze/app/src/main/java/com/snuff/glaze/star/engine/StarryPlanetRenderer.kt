package com.snuff.glaze.star.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import com.snuff.glaze.data.model.StarQualityLevel
import com.snuff.glaze.star.astronomy.SolarPlanetCatalog
import com.snuff.glaze.star.astronomy.StarryBinaryCatalogLoader
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 1:1 电影级八大行星渲染子引擎：
 * - 完整对齐 StarPause `starry_planet_vert/frag` 的 `uMaterial[40]` 材质模型；
 * - 按需懒加载单颗行星 2K/1K `.webp` 漫反射贴图、云层贴图、海王星法线与共享 `cloud-noise`；
 * - 生成土星/天王星 1D 冰环带纹理（含卡西尼环缝）；
 * - 驱动行星抵达粒子风暴（`glaze_starry_planet_particle_vert/frag`）。
 */
class StarryPlanetRenderer(private val context: Context?) {

    private val tag = "StarryPlanetRenderer"

    private var progPlanet = 0
    private var progParticle = 0

    // cached uniform locations
    private var locMaterial = -1
    private var locPlacement = -1
    private var locAxes = -1
    private var locViewport = -1
    private var locTime = -1
    private var locReflected = -1
    private var locFrameOutput = -1
    private var locHorizonLens = -1
    private var locHorizonCamY = -1
    private var locWaterCenter = -1
    private var locWaterTanR = -1
    private var locWaterCamRight = -1
    private var locWaterCamUp = -1
    private var locWaterCamForward = -1
    private var locSurface = -1
    private var locRingBand = -1
    private var locCloudMap = -1
    private var locCloudNoise = -1
    private var locNormalMap = -1

    private var locPCamFwd = -1
    private var locPCamRight = -1
    private var locPCamUp = -1
    private var locPWorldRot = -1
    private var locPProjScale = -1
    private var locPViewport = -1
    private var locPLensBlend = -1
    private var locPMirror = -1
    private var locPFlip = -1
    private var locPSrgbOut = -1
    private var locPTipColor = -1

    // 纹理状态
    private var fallbackBlackTex = 0
    private var fallbackFlatNormalTex = 0
    private var cloudNoiseTex = 0
    private var loadedPlanetId: String? = null
    private var loadedPrefer2k: Boolean = false
    private var surfaceTex = 0
    private var cloudTex = 0
    private var normalTex = 0
    private var ringTex = 0

    // 预分配 40 * vec4 材质数组
    private val material = FloatArray(40 * 4)

    // 粒子缓冲
    private var particleVao = 0
    private var particleDirVbo = 0
    private var particleAppVbo = 0
    private val maxParticles = 180
    private val pDirData = FloatArray(maxParticles * 4)
    private val pAppData = FloatArray(maxParticles * 4)
    private val pDirBuf = ByteBuffer.allocateDirect(pDirData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val pAppBuf = ByteBuffer.allocateDirect(pAppData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val pSeeds = FloatArray(maxParticles * 4)
    private var arrivalCurves: Array<StarryBinaryCatalogLoader.PlanetArrivalCurve>? = null

    private data class RingStop(val t: Float, val alpha: Float, val rgb: Int)

    private val SATURN_STOPS = listOf(
        RingStop(0.0f, 0.0f, 16771264),
        RingStop(0.035f, 0.55f, 16768168),
        RingStop(0.17f, 0.64f, 16772300),
        RingStop(0.22f, 0.97f, 16767126),
        RingStop(0.40f, 0.99f, 16773848),
        RingStop(0.53f, 0.95f, 16765068),
        RingStop(0.58f, 0.40f, 16304328),
        RingStop(0.63f, 0.35f, 16304328),
        RingStop(0.67f, 0.90f, 16769192),
        RingStop(0.82f, 0.97f, 16773332),
        RingStop(0.88f, 0.55f, 16307384),
        RingStop(0.93f, 0.81f, 16771268),
        RingStop(0.97f, 0.55f, 16771268),
        RingStop(1.0f, 0.0f, 16771268),
    )

    private val URANUS_STOPS = listOf(
        RingStop(0.0f, 0.0f, 13172724),
        RingStop(0.10f, 0.95f, 15269882),
        RingStop(0.30f, 0.50f, 10283236),
        RingStop(0.70f, 0.50f, 10283236),
        RingStop(0.90f, 0.95f, 15269882),
        RingStop(1.0f, 0.0f, 13172724),
    )

    fun init(planetVert: String, planetFrag: String, particleVert: String, particleFrag: String) {
        progPlanet = buildProgram(planetVert, planetFrag)
        progParticle = buildProgram(particleVert, particleFrag)

        locMaterial = GLES30.glGetUniformLocation(progPlanet, "uMaterial")
        locPlacement = GLES30.glGetUniformLocation(progPlanet, "uPlacement")
        locAxes = GLES30.glGetUniformLocation(progPlanet, "uAxes")
        locViewport = GLES30.glGetUniformLocation(progPlanet, "uViewport")
        locTime = GLES30.glGetUniformLocation(progPlanet, "uTime")
        locReflected = GLES30.glGetUniformLocation(progPlanet, "uReflected")
        locFrameOutput = GLES30.glGetUniformLocation(progPlanet, "uFrameOutput")
        locHorizonLens = GLES30.glGetUniformLocation(progPlanet, "uHorizonLens")
        locHorizonCamY = GLES30.glGetUniformLocation(progPlanet, "uHorizonCamY")
        locWaterCenter = GLES30.glGetUniformLocation(progPlanet, "uWaterCenter")
        locWaterTanR = GLES30.glGetUniformLocation(progPlanet, "uWaterTanR")
        locWaterCamRight = GLES30.glGetUniformLocation(progPlanet, "uWaterCamRight")
        locWaterCamUp = GLES30.glGetUniformLocation(progPlanet, "uWaterCamUp")
        locWaterCamForward = GLES30.glGetUniformLocation(progPlanet, "uWaterCamForward")
        locSurface = GLES30.glGetUniformLocation(progPlanet, "surface")
        locRingBand = GLES30.glGetUniformLocation(progPlanet, "ringBand")
        locCloudMap = GLES30.glGetUniformLocation(progPlanet, "cloudMap")
        locCloudNoise = GLES30.glGetUniformLocation(progPlanet, "cloudNoise")
        locNormalMap = GLES30.glGetUniformLocation(progPlanet, "normalMap")

        locPCamFwd = GLES30.glGetUniformLocation(progParticle, "cameraForward")
        locPCamRight = GLES30.glGetUniformLocation(progParticle, "cameraRight")
        locPCamUp = GLES30.glGetUniformLocation(progParticle, "cameraUp")
        locPWorldRot = GLES30.glGetUniformLocation(progParticle, "worldRotation")
        locPProjScale = GLES30.glGetUniformLocation(progParticle, "projectionScale")
        locPViewport = GLES30.glGetUniformLocation(progParticle, "viewport")
        locPLensBlend = GLES30.glGetUniformLocation(progParticle, "lensBlend")
        locPMirror = GLES30.glGetUniformLocation(progParticle, "mirror")
        locPFlip = GLES30.glGetUniformLocation(progParticle, "flipForReadback")
        locPSrgbOut = GLES30.glGetUniformLocation(progParticle, "srgbOutput")
        locPTipColor = GLES30.glGetUniformLocation(progParticle, "tipColor")

        GLES30.glUseProgram(progPlanet)
        if (locSurface >= 0) GLES30.glUniform1i(locSurface, 0)
        if (locRingBand >= 0) GLES30.glUniform1i(locRingBand, 1)
        if (locCloudMap >= 0) GLES30.glUniform1i(locCloudMap, 2)
        if (locCloudNoise >= 0) GLES30.glUniform1i(locCloudNoise, 3)
        if (locNormalMap >= 0) GLES30.glUniform1i(locNormalMap, 4)

        fallbackBlackTex = createSolidTex(0, 0, 0, 255)
        fallbackFlatNormalTex = createSolidTex(128, 128, 255, 255)
        cloudNoiseTex = context?.let { loadPackTexture(it, "planets/planets/sky-planet-cloud-noise.webp", wrapRepeat = true) }
            ?: fallbackBlackTex
        arrivalCurves = context?.let { StarryBinaryCatalogLoader.loadPlanetArrivalCurves(it) }

        initParticleBuffers()
    }

    /** 绘制行星（支持主 pass 与反射 pass）与抵达粒子风暴。 */
    fun draw(
        planetId: String,
        qualityLevel: StarQualityLevel,
        elapsedSec: Float,
        planetBlend: Float,
        arrivalProgress: Float,
        viewportW: Int,
        viewportH: Int,
        projScaleX: Float,
        projScaleY: Float,
        camRight: FloatArray,
        camUp: FloatArray,
        camForward: FloatArray,
        horizonNdcY: Float,
        reflected: Boolean,
        emptyVao: Int,
    ) {
        if (progPlanet == 0 || planetBlend <= 0.005f) return

        val prefer2k = qualityLevel == StarQualityLevel.ULTRA
        ensurePlanetTextures(planetId, prefer2k)

        val spec = SolarPlanetCatalog.byId(planetId)
        val hasRing = planetId == "saturn" || planetId == "uranus"
        val hasClouds = planetId == "earth" || planetId == "venus"
        val hasNormal = planetId == "neptune"

        // 计算自转矩阵（围绕倾斜轴旋转）
        val tiltXDeg = when (planetId) {
            "mercury" -> 8f; "venus" -> 10f; "earth" -> 10f; "mars" -> 17f
            "jupiter" -> 6f; "saturn" -> 20f; "uranus" -> 8f; "neptune" -> 12f
            else -> 10f
        }
        val rollDeg = when (planetId) {
            "mercury" -> -0.03f; "venus" -> -177.4f; "earth" -> -23.4f; "mars" -> -25.2f
            "jupiter" -> -3.1f; "saturn" -> -26.7f; "uranus" -> -97.8f; "neptune" -> -28.3f
            else -> -23.4f
        }
        val spinSpeed = when (planetId) {
            "jupiter" -> 0.14f; "saturn" -> 0.12f; "venus" -> -0.04f; else -> 0.08f
        }
        val frontAngle = when (planetId) {
            "earth" -> 0.85f; "neptune" -> 0.60f; "mars" -> 0.50f; else -> 0.30f
        }
        val spinAngle = elapsedSec * spinSpeed + frontAngle * 6.2831855f
        fillBodyBasis(tiltXDeg, rollDeg, spinAngle)

        // 构建 40 * vec4 uMaterial
        fillPlanetMaterial(planetId, elapsedSec, planetBlend, hasRing, hasClouds, hasNormal)

        // 行星悬浮于地平线之上，并在反射 Pass 以地平线严格对称投下海面倒影
        val minDim = min(viewportW, viewportH).toFloat()
        val arrivalScale = 0.62f + 0.38f * smoothstep(0f, 1f, arrivalProgress)
        val radiusPx = minDim * (if (hasRing) 0.20f else 0.245f) * spec.displayScale * arrivalScale
        val radiusNdcY = radiusPx * 2f / viewportH.coerceAtLeast(1)
        val mainCenterNdcY = (horizonNdcY + radiusNdcY * 1.18f).coerceIn(0.10f, 0.34f)
        val centerNdcY = if (reflected) (2f * horizonNdcY - mainCenterNdcY) else mainCenterNdcY

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        GLES30.glUseProgram(progPlanet)
        if (locMaterial >= 0) GLES30.glUniform4fv(locMaterial, 40, material, 0)
        if (locPlacement >= 0) GLES30.glUniform4f(locPlacement, 0.0f, centerNdcY, radiusPx, 1.0f)
        if (locAxes >= 0) GLES30.glUniform4f(locAxes, 1.0f, 0.0f, 0.0f, if (reflected) -1.0f else 1.0f)
        if (locViewport >= 0) GLES30.glUniform2f(locViewport, viewportW.toFloat(), viewportH.toFloat())
        if (locTime >= 0) GLES30.glUniform1f(locTime, elapsedSec)
        if (locReflected >= 0) GLES30.glUniform1f(locReflected, if (reflected) 1f else 0f)
        if (locFrameOutput >= 0) GLES30.glUniform4f(locFrameOutput, 1.0f, 0.0f, 0.0f, 1.0f)
        if (locHorizonLens >= 0) GLES30.glUniform4f(locHorizonLens, projScaleX, projScaleY, 0f, if (reflected) 0f else 1f)
        if (locHorizonCamY >= 0) GLES30.glUniform2f(locHorizonCamY, camForward[1], camUp[1])
        if (locWaterCenter >= 0) GLES30.glUniform4f(locWaterCenter, 0f, 0f, 0f, 0f)
        if (locWaterTanR >= 0) GLES30.glUniform1f(locWaterTanR, 0f)
        if (locWaterCamRight >= 0) GLES30.glUniform3f(locWaterCamRight, camRight[0], camRight[1], camRight[2])
        if (locWaterCamUp >= 0) GLES30.glUniform3f(locWaterCamUp, camUp[0], camUp[1], camUp[2])
        if (locWaterCamForward >= 0) GLES30.glUniform3f(locWaterCamForward, camForward[0], camForward[1], camForward[2])

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (surfaceTex != 0) surfaceTex else fallbackBlackTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (ringTex != 0) ringTex else fallbackBlackTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (cloudTex != 0) cloudTex else fallbackBlackTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (cloudNoiseTex != 0) cloudNoiseTex else fallbackBlackTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (normalTex != 0) normalTex else fallbackFlatNormalTex)

        GLES30.glBindVertexArray(emptyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        // 行星抵达粒子风暴（主 pass 且动画进行中）
        if (!reflected && arrivalProgress < 0.995f && progParticle != 0) {
            drawArrivalParticles(
                spec.atmosphereColorArgb,
                arrivalProgress,
                elapsedSec,
                viewportW,
                viewportH,
                projScaleX,
                projScaleY,
                camRight,
                camUp,
                camForward,
                planetId,
            )
        }
    }

    private fun drawArrivalParticles(
        atmoArgb: Long,
        progress: Float,
        elapsedSec: Float,
        viewportW: Int,
        viewportH: Int,
        projScaleX: Float,
        projScaleY: Float,
        camRight: FloatArray,
        camUp: FloatArray,
        camForward: FloatArray,
        planetId: String,
    ) {
        val count = arrivalCurves?.firstOrNull {
            it.planetIndex == SolarPlanetCatalog.PLANETS.indexOfFirst { p -> p.id == planetId }
        }?.particleCountHint?.coerceAtMost(maxParticles) ?: 140

        val fade = sin(progress.coerceIn(0f, 1f) * PI).toFloat()
        for (i in 0 until count) {
            val s0 = pSeeds[i * 4]
            val s1 = pSeeds[i * 4 + 1]
            val s2 = pSeeds[i * 4 + 2]
            val s3 = pSeeds[i * 4 + 3]
            val angle = s0 + elapsedSec * (0.45f + s1 * 0.6f) + progress * 2.4f
            val spread = (0.14f + (1f - progress) * 0.58f) * (0.4f + 0.9f * s2)
            val rx = cos(angle) * spread
            val ry = sin(angle * 0.9f + s3) * spread * 0.65f + 0.05f
            val dirX = camForward[0] + camRight[0] * rx + camUp[0] * ry
            val dirY = camForward[1] + camRight[1] * rx + camUp[1] * ry
            val dirZ = camForward[2] + camRight[2] * rx + camUp[2] * ry
            val len = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(1e-5f)

            val doff = i * 4
            pDirData[doff] = dirX / len
            pDirData[doff + 1] = dirY / len
            pDirData[doff + 2] = dirZ / len
            pDirData[doff + 3] = (0.0022f + 0.0042f * s3) * (0.65f + 0.6f * fade)

            pAppData[doff] = fade * (0.35f + 0.65f * s1)
            pAppData[doff + 1] = elapsedSec * 1.4f + s0
            pAppData[doff + 2] = if (i % 5 == 0) 6.0f else if (i % 13 == 0) 7.0f else 4.0f
            pAppData[doff + 3] = 0f
        }

        pDirBuf.clear(); pDirBuf.put(pDirData, 0, count * 4); pDirBuf.flip()
        pAppBuf.clear(); pAppBuf.put(pAppData, 0, count * 4); pAppBuf.flip()

        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glUseProgram(progParticle)
        if (locPCamFwd >= 0) GLES30.glUniform3f(locPCamFwd, camForward[0], camForward[1], camForward[2])
        if (locPCamRight >= 0) GLES30.glUniform3f(locPCamRight, camRight[0], camRight[1], camRight[2])
        if (locPCamUp >= 0) GLES30.glUniform3f(locPCamUp, camUp[0], camUp[1], camUp[2])
        if (locPWorldRot >= 0) GLES30.glUniform4f(locPWorldRot, 0f, 0f, 0f, 1f)
        if (locPProjScale >= 0) GLES30.glUniform2f(locPProjScale, projScaleX, projScaleY)
        if (locPViewport >= 0) GLES30.glUniform2f(locPViewport, viewportW.toFloat(), viewportH.toFloat())
        if (locPLensBlend >= 0) GLES30.glUniform1f(locPLensBlend, 0f)
        if (locPMirror >= 0) GLES30.glUniform1f(locPMirror, 1f)
        if (locPFlip >= 0) GLES30.glUniform1f(locPFlip, 1f)
        if (locPSrgbOut >= 0) GLES30.glUniform1i(locPSrgbOut, 0)
        val atmo = SolarPlanetCatalog.rgbTriple(atmoArgb)
        if (locPTipColor >= 0) GLES30.glUniform4f(locPTipColor, atmo[0], atmo[1], atmo[2], 1f)

        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleDirVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, count * 16, pDirBuf)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleAppVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, count * 16, pAppBuf)
        GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLE_STRIP, 0, 4, count)
        GLES30.glBindVertexArray(0)
    }

    private fun ensurePlanetTextures(planetId: String, prefer2k: Boolean) {
        if (loadedPlanetId == planetId && loadedPrefer2k == prefer2k && surfaceTex != 0) return
        deletePlanetTextures()
        loadedPlanetId = planetId
        loadedPrefer2k = prefer2k

        val ctx = context
        if (ctx != null) {
            val suffix = if (prefer2k) "-2k" else ""
            surfaceTex = loadPackTexture(ctx, "planets/planets/sky-planet-$planetId$suffix.webp")
                ?: loadPackTexture(ctx, "planets/planets/sky-planet-$planetId.webp")
                ?: createProceduralPlanetTexture(planetId)

            cloudTex = when (planetId) {
                "earth" -> loadPackTexture(ctx, "planets/planets/sky-planet-earth-clouds$suffix.webp", wrapRepeat = true)
                    ?: loadPackTexture(ctx, "planets/planets/sky-planet-earth-clouds.webp", wrapRepeat = true) ?: 0
                "venus" -> loadPackTexture(ctx, "planets/planets/sky-planet-venus-clouds$suffix.webp", wrapRepeat = true)
                    ?: loadPackTexture(ctx, "planets/planets/sky-planet-venus-clouds.webp", wrapRepeat = true) ?: 0
                else -> 0
            }

            normalTex = if (planetId == "neptune") {
                loadPackTexture(ctx, "planets/planets/sky-planet-neptune-normal$suffix.webp", wrapRepeat = true)
                    ?: loadPackTexture(ctx, "planets/planets/sky-planet-neptune-normal.webp", wrapRepeat = true) ?: 0
            } else {
                0
            }
        } else {
            surfaceTex = createProceduralPlanetTexture(planetId)
        }

        ringTex = when (planetId) {
            "saturn" -> createRingBandTexture(SATURN_STOPS)
            "uranus" -> createRingBandTexture(URANUS_STOPS)
            else -> 0
        }
    }

    private fun setVec4(slot: Int, x: Float, y: Float, z: Float, w: Float) {
        val o = slot * 4
        material[o] = x; material[o + 1] = y; material[o + 2] = z; material[o + 3] = w
    }

    private fun fillBodyBasis(tiltXDeg: Float, rollDeg: Float, spinRad: Float) {
        val tx = (tiltXDeg * PI / 180.0).toFloat()
        val rz = (rollDeg * PI / 180.0).toFloat()
        val cy = cos(spinRad); val sy = sin(spinRad)
        val cx = cos(tx); val sx = sin(tx)
        val cz = cos(rz); val sz = sin(rz)

        // R = Rz * Rx * Ry（行星本体正交基）
        fun mul(v: FloatArray): FloatArray {
            // Ry
            val x1 = v[0] * cy + v[2] * sy
            val y1 = v[1]
            val z1 = -v[0] * sy + v[2] * cy
            // Rx
            val x2 = x1
            val y2 = y1 * cx - z1 * sx
            val z2 = y1 * sx + z1 * cx
            // Rz
            return floatArrayOf(x2 * cz - y2 * sz, x2 * sz + y2 * cz, z2)
        }
        val bx = mul(floatArrayOf(1f, 0f, 0f))
        val by = mul(floatArrayOf(0f, 1f, 0f))
        val bz = mul(floatArrayOf(0f, 0f, 1f))
        setVec4(1, bx[0], bx[1], bx[2], 0f)
        setVec4(2, by[0], by[1], by[2], 0f)
        setVec4(3, bz[0], bz[1], bz[2], 0f)
        // ring normal = by
        setVec4(22, by[0], by[1], by[2], 0.45f)
        setVec4(25, bx[0], bx[1], bx[2], 0f)
        setVec4(26, bz[0], bz[1], bz[2], 0f)
    }

    private fun fillPlanetMaterial(
        planetId: String,
        time: Float,
        opacity: Float,
        hasRing: Boolean,
        hasClouds: Boolean,
        hasNormal: Boolean,
    ) {
        material.fill(0f)
        // 复用基础球面 basis（避免被 fill 清空）
        val tiltXDeg = when (planetId) {
            "mercury" -> 8f; "venus" -> 10f; "earth" -> 10f; "mars" -> 17f
            "jupiter" -> 6f; "saturn" -> 20f; "uranus" -> 8f; "neptune" -> 12f
            else -> 10f
        }
        val rollDeg = when (planetId) {
            "mercury" -> -0.03f; "venus" -> -177.4f; "earth" -> -23.4f; "mars" -> -25.2f
            "jupiter" -> -3.1f; "saturn" -> -26.7f; "uranus" -> -97.8f; "neptune" -> -28.3f
            else -> -23.4f
        }
        val spinSpeed = when (planetId) {
            "jupiter" -> 0.14f; "saturn" -> 0.12f; "venus" -> -0.04f; else -> 0.08f
        }
        fillBodyBasis(tiltXDeg, rollDeg, time * spinSpeed)

        val quadExtent = if (hasRing) 2.25f else 1.50f
        setVec4(0, quadExtent, 0f, opacity.coerceIn(0f, 1f), 0f)

        // 主光源（左上方暖白太阳光）
        val lLen = sqrt((-0.55f) * (-0.55f) + 0.50f * 0.50f + 0.67f * 0.67f)
        val relief = if (planetId == "mercury" || planetId == "earth" || planetId == "mars") 0.007f else 0f
        setVec4(4, -0.55f / lLen, 0.50f / lLen, 0.67f / lLen, relief)

        // 色彩增益矩阵（饱和度 + 对比度）
        val spec = SolarPlanetCatalog.byId(planetId)
        val gain = when (planetId) {
            "earth" -> 0.78f; "mars" -> 0.90f; "saturn" -> 0.92f; "jupiter" -> 0.88f; else -> 0.86f
        }
        val sat = when (planetId) {
            "jupiter" -> 1.38f; "uranus" -> 1.32f; "saturn" -> 1.22f; else -> 1.18f
        }
        val c = 1.04f * gain
        val bias = 0.5f * (1f - 1.04f) * gain
        val lr = 0.299f * (1f - sat); val lg = 0.587f * (1f - sat); val lb = 0.114f * (1f - sat)
        setVec4(5, (lr + sat) * c, lg * c, lb * c, bias)
        setVec4(6, lr * c, (lg + sat) * c, lb * c, bias)
        setVec4(7, lr * c, lg * c, (lb + sat) * c, bias)

        val shadowRgb = rgbOf(
            when (planetId) {
                "earth" -> 0x3A5878; "mars" -> 0x6E3C32; "jupiter" -> 0x7A6050
                "saturn" -> 0x8A7662; "neptune" -> 0x263E7A; "uranus" -> 0x306878
                "venus" -> 0x8A6440; else -> 0x58565E
            },
        )
        setVec4(8, shadowRgb[0], shadowRgb[1], shadowRgb[2], 0.35f) // shadowTint + sheen
        setVec4(9, 0.02f, 0.02f, 0.04f, 0.08f)                     // shadowLift + iridescence

        val hazeRgb = SolarPlanetCatalog.rgbTriple(spec.atmosphereColorArgb)
        setVec4(10, shadowRgb[0], shadowRgb[1], shadowRgb[2], 0.08f) // limbTint + rainbow
        setVec4(11, hazeRgb[0], hazeRgb[1], hazeRgb[2], 0.72f)       // hazeLit + rim
        setVec4(12, shadowRgb[0], shadowRgb[1], shadowRgb[2], 0.52f) // hazeDark + hazeAmount
        setVec4(13, hazeRgb[0] * 0.9f + 0.1f, hazeRgb[1] * 0.9f + 0.1f, hazeRgb[2] * 0.9f + 0.1f, 0.18f) // rim + spot
        setVec4(14, 0.30f, 0.59f, 0.11f, 0.65f)                      // heightWeights + spotRough

        // 地球海洋微闪 / 木星内部暖光
        if (planetId == "jupiter") {
            setVec4(15, 1.0f, 0.85f, 0.62f, 0.16f)
            setVec4(16, 0.5f, 0.4f, 0.1f, 0.55f)
            setVec4(17, 0f, 0f, 0f, 0f)
        } else {
            setVec4(15, 0f, 0f, 0f, 0f)
        }

        // 外光晕
        val haloReach = if (hasRing) 1.50f else 1.42f
        setVec4(20, hazeRgb[0], hazeRgb[1], hazeRgb[2], 0.42f)
        setVec4(21, haloReach, 1.0f / (haloReach - 0.95f), if (hasRing) 0.55f else 0f, if (hasRing) 1.0f else 0.0f)

        // 星环
        if (hasRing) {
            val inner = if (planetId == "saturn") 1.17f else 1.40f
            val outer = if (planetId == "saturn") 1.85f else 1.54f
            setVec4(23, inner, outer, 1.0f / (outer - inner), 0.95f)
            setVec4(24, 0.25f, 0.22f, 0.28f, 1.0f)
            setVec4(27, (inner + outer) * 0.5f, 0.28f, 1.5f, 1.0f)
            setVec4(28, time * 0.6f, time * 0.3f, 0.55f, 0.45f)
            setVec4(29, 1.3f, 2.7f, 4.1f, 5.9f)
        }

        // 3 层视差云层（地球 / 金星）
        if (hasClouds) {
            val drift = time * (if (planetId == "venus") 0.018f else 0.011f)
            if (planetId == "earth") {
                setVec4(30, 0.86f, 0.91f, 0.96f, 1.0f)
                setVec4(31, 0.56f, 0.64f, 0.78f, 0.022f)
                setVec4(32, drift, 0.018f, 0.34f, if (hasNormal) 1.2f else 0f)
                setVec4(33, 6.0f, 3.0f, 0.005f, 0.55f)
                setVec4(34, 1.020f, 0.02f, 1.8f, 0.24f)
                setVec4(35, 1.037f, 0.12f, 2.2f, 0.42f)
                setVec4(36, 1.054f, 0.28f, 2.5f, 0.62f)
                setVec4(37, 2.2f, 0.55f, 0f, 0f)
                setVec4(38, 1.3f, 0.72f, 0f, 0f)
                setVec4(39, 0.4f, 0.88f, 0f, 0f)
            } else {
                setVec4(30, 1.0f, 0.96f, 0.86f, 1.0f)
                setVec4(31, 0.84f, 0.68f, 0.48f, 0.045f)
                setVec4(32, drift, 0.014f, 0.25f, 0f)
                setVec4(33, 5.0f, 2.5f, 0.006f, 0.70f)
                setVec4(34, 1.018f, 0.05f, 1.8f, 0.30f)
                setVec4(35, 1.034f, 0.10f, 2.1f, 0.50f)
                setVec4(36, 1.050f, 0.24f, 2.5f, 0.60f)
                setVec4(37, 2.0f, 0.50f, 0f, 0f)
                setVec4(38, 1.2f, 0.66f, 0f, 0f)
                setVec4(39, 0.4f, 0.85f, 0f, 0f)
            }
        } else {
            setVec4(32, 0f, 0f, 0f, if (hasNormal) 1.4f else 0f)
            setVec4(30, 0f, 0f, 0f, 0f)
        }
    }

    private fun initParticleBuffers() {
        val rng = Random(20260808)
        for (i in 0 until maxParticles) {
            pSeeds[i * 4] = rng.nextFloat() * 6.2831855f
            pSeeds[i * 4 + 1] = rng.nextFloat()
            pSeeds[i * 4 + 2] = rng.nextFloat()
            pSeeds[i * 4 + 3] = rng.nextFloat()
        }
        val vao = IntArray(1)
        val vbos = IntArray(2)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(2, vbos, 0)
        particleVao = vao[0]
        particleDirVbo = vbos[0]
        particleAppVbo = vbos[1]

        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleDirVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, pDirData.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 4, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glVertexAttribDivisor(0, 1)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleAppVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, pAppData.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glVertexAttribDivisor(1, 1)
        GLES30.glBindVertexArray(0)
    }

    private fun loadPackTexture(ctx: Context, relPath: String, wrapRepeat: Boolean = false): Int? {
        val stream = StarPauseAssetLocator.openStreamOrNull(ctx, relPath) ?: return null
        val bmp = runCatching {
            stream.use {
                val opts = BitmapFactory.Options().apply {
                    inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
                    inPremultiplied = false
                }
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull() ?: return null
        return uploadBitmap(bmp, wrapRepeat)
    }

    private fun uploadBitmap(bmp: Bitmap, wrapRepeat: Boolean): Int {
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S,
            if (wrapRepeat) GLES30.GL_REPEAT else GLES30.GL_REPEAT,
        )
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T,
            if (wrapRepeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
        return id[0]
    }

    private fun createRingBandTexture(stops: List<RingStop>): Int {
        val w = 256
        val bytes = ByteBuffer.allocateDirect(w * 4)
        for (i in 0 until w) {
            val t = i.toFloat() / (w - 1)
            var a = stops.first()
            var b = stops.last()
            for (k in 0 until stops.lastIndex) {
                if (t >= stops[k].t && t <= stops[k + 1].t) {
                    a = stops[k]; b = stops[k + 1]; break
                }
            }
            val span = (b.t - a.t).coerceAtLeast(1e-5f)
            val f = ((t - a.t) / span).coerceIn(0f, 1f)
            val rA = (a.rgb shr 16) and 0xFF; val rB = (b.rgb shr 16) and 0xFF
            val gA = (a.rgb shr 8) and 0xFF; val gB = (b.rgb shr 8) and 0xFF
            val bA = a.rgb and 0xFF; val bB = b.rgb and 0xFF
            val ripple = 0.90f + 0.10f * sin(t * 140f)
            bytes.put(((rA + (rB - rA) * f) * ripple).toInt().coerceIn(0, 255).toByte())
            bytes.put(((gA + (gB - gA) * f) * ripple).toInt().coerceIn(0, 255).toByte())
            bytes.put(((bA + (bB - bA) * f) * ripple).toInt().coerceIn(0, 255).toByte())
            bytes.put(((a.alpha + (b.alpha - a.alpha) * f) * 255f).toInt().coerceIn(0, 255).toByte())
        }
        bytes.flip()
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            w, 1, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, bytes,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return id[0]
    }

    private fun createProceduralPlanetTexture(planetId: String): Int {
        val spec = SolarPlanetCatalog.byId(planetId)
        val c1 = SolarPlanetCatalog.rgbTriple(spec.baseColorArgb)
        val c2 = SolarPlanetCatalog.rgbTriple(spec.bandColorArgb)
        val w = 128; val h = 64
        val buf = ByteBuffer.allocateDirect(w * h * 4)
        for (y in 0 until h) {
            val v = y.toFloat() / (h - 1)
            for (x in 0 until w) {
                val u = x.toFloat() / w
                val band = (sin(v * PI * spec.bandFreq + sin(u * PI * 4.0) * 0.45) * 0.5 + 0.5).toFloat()
                buf.put(((c1[0] + (c2[0] - c1[0]) * band) * 255f).toInt().coerceIn(0, 255).toByte())
                buf.put(((c1[1] + (c2[1] - c1[1]) * band) * 255f).toInt().coerceIn(0, 255).toByte())
                buf.put(((c1[2] + (c2[2] - c1[2]) * band) * 255f).toInt().coerceIn(0, 255).toByte())
                buf.put(255.toByte())
            }
        }
        buf.flip()
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return id[0]
    }

    private fun createSolidTex(r: Int, g: Int, b: Int, a: Int): Int {
        val buf = ByteBuffer.allocateDirect(4).apply {
            put(r.toByte()); put(g.toByte()); put(b.toByte()); put(a.toByte()); flip()
        }
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            1, 1, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        return id[0]
    }

    private fun deletePlanetTextures() {
        intArrayOf(surfaceTex, cloudTex, normalTex, ringTex).filter { it != 0 }.forEach {
            GLES30.glDeleteTextures(1, intArrayOf(it), 0)
        }
        surfaceTex = 0; cloudTex = 0; normalTex = 0; ringTex = 0
    }

    fun release() {
        deletePlanetTextures()
        if (cloudNoiseTex != 0 && cloudNoiseTex != fallbackBlackTex) {
            GLES30.glDeleteTextures(1, intArrayOf(cloudNoiseTex), 0)
        }
        if (fallbackBlackTex != 0) GLES30.glDeleteTextures(1, intArrayOf(fallbackBlackTex), 0)
        if (fallbackFlatNormalTex != 0) GLES30.glDeleteTextures(1, intArrayOf(fallbackFlatNormalTex), 0)
        cloudNoiseTex = 0; fallbackBlackTex = 0; fallbackFlatNormalTex = 0
        if (particleVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(particleVao), 0)
        intArrayOf(particleDirVbo, particleAppVbo).filter { it != 0 }.forEach {
            GLES30.glDeleteBuffers(1, intArrayOf(it), 0)
        }
        if (progPlanet != 0) GLES30.glDeleteProgram(progPlanet)
        if (progParticle != 0) GLES30.glDeleteProgram(progParticle)
        progPlanet = 0; progParticle = 0
    }

    private fun rgbOf(hex: Int): FloatArray = floatArrayOf(
        ((hex shr 16) and 0xFF) / 255f,
        ((hex shr 8) and 0xFF) / 255f,
        (hex and 0xFF) / 255f,
    )

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun buildProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, vs)
        GLES30.glAttachShader(p, fs)
        GLES30.glLinkProgram(p)
        val st = IntArray(1)
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, st, 0)
        if (st[0] == 0) Log.e(tag, "Link error: ${GLES30.glGetProgramInfoLog(p)}")
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return p
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val st = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, st, 0)
        if (st[0] == 0) Log.e(tag, "Compile error: ${GLES30.glGetShaderInfoLog(s)}")
        return s
    }
}
