package com.snuff.glaze.star.crystal

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLES30
import android.util.Log
import com.snuff.glaze.R
import com.snuff.glaze.data.model.RareGemType
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 5 颗稀有宝石 18 通道高精特效栈渲染器（1:1 复刻 StarPause `l5.java` + `d5.java` + `z2.java case 13`）。
 *
 * 管线组成：
 * 1. GPU 形状立方体贴图烘焙（4 角星体与黑曜石 8 角星体各一份 RGBA16F CubeMap）
 * 2. 背面星环（宽晕环 + 细环 / 粉钻三股编织光环）+ 轨道星尘 + 绕转伴星
 * 3. 外缘距离场柔光（aura_glow，黑曜石启用）
 * 4. 6 次全内反射宝石主体（含色散、薄膜干涉、暗玻璃曲线、棱脊与核心内发光）
 * 5. 正面星环 + 星尘 + 伴星
 * 6. 边缘闪烁星芒（aura_glint，14 实例）
 * 7. 四向脉冲冲击波（howl，帕拉伊巴 / 点击触发）
 * 8. 8 芒中心耀斑（flare，黑曜石启用）
 */
class SpecialGemRenderer(private val context: Context) : AutoCloseable {
    companion object {
        private const val TAG = "GlazeCrystal"
        private const val OUTLINE_P = 0.54f
        private const val DUST_COUNT = 132
        private const val GLINT_COUNT = 14
        private const val AURA_GRID_SIZE = 56
        private const val AURA_TEX_SIZE = 320
        private const val FULLSCREEN_VERT = """#version 300 es
void main() {
    gl_Position = vec4((gl_VertexID == 1 || gl_VertexID == 3) ? 1.0 : -1.0, gl_VertexID >= 2 ? 1.0 : -1.0, 0.0, 1.0);
}"""
    }

    private data class RingSatellitesConfig(
        val count: Int,
        val fixedPhases: FloatArray? = null,
        val start: Float = 0.62f,
        val spacing: Float = 0.04f,
        val speed: Float = 0.022f,
        val size: Float,
        val color: FloatArray,
        val bob: Float = 0f,
    )

    private data class GemPreset(
        val gem: RareGemType,
        val slotIndex: Int,
        val baseColor: FloatArray,
        val ior: Float,
        val dispersion: Float,
        val absorption: Float,
        val milk: Float,
        val film: Float,
        val reflectivity: Float,
        val rimA: FloatArray,
        val rimB: FloatArray,
        val rimStrength: Float,
        val ridge: Float,
        val reflTint: FloatArray,
        val coreGlow: Float,
        val coreColor: FloatArray,
        val coreHalo: Float,
        val farBoost: Float,
        val farColor: FloatArray,
        val energy: Float,
        val aura: Float,
        val auraStroke: Float,
        val diagScale: Float,
        val diagExp: Float,
        val ringTiltXDeg: Float,
        val ringTiltZDeg: Float,
        val ringRadius: Float,
        val dustMul: Float,
        val braidedRing: Boolean,
        val flareColor: FloatArray?,
        val satellites: RingSatellitesConfig?,
        val hasHowl: Boolean,
    ) {
        val ringRotation: FloatArray by lazy {
            mulMat3(
                axisAngleMat3(0f, 0f, 1f, Math.toRadians(ringTiltXDeg.toDouble()).toFloat()),
                axisAngleMat3(1f, 0f, 0f, Math.toRadians(ringTiltZDeg.toDouble()).toFloat()),
            )
        }

        val phaseSeed: Float
            get() = when (gem) {
                RareGemType.PINK_DIAMOND -> 0.0f
                RareGemType.PARAIBA -> 0.33f
                RareGemType.TANZANITE -> 0.51f
                RareGemType.RUBY -> 0.68f
                RareGemType.OBSIDIAN -> 0.84f
            }
    }

    private data class GeneratedMesh(
        val vertices: FloatArray,
        val vertexCount: Int,
        val triData: FloatArray,
        val triCount: Int,
    )

    private val defaultRingRot: FloatArray = mulMat3(
        axisAngleMat3(0f, 0f, 1f, 0.20943952f),
        axisAngleMat3(1f, 0f, 0f, -1.2566371f),
    )

    private val white = floatArrayOf(1f, 1f, 1f)
    private val braidCol3 = hexLinear(0xFFF3F8)
    private val flareWarmWhite = hexLinear(0xFFF5E6)

    private val presets: Map<RareGemType, GemPreset> = mapOf(
        RareGemType.PINK_DIAMOND to GemPreset(
            gem = RareGemType.PINK_DIAMOND,
            slotIndex = 0,
            baseColor = hexLinear(0xFFC0D8),
            ior = 2.42f,
            dispersion = 0.06f,
            absorption = 1.6f,
            milk = 0.10f,
            film = 0.15f,
            reflectivity = 1.0f,
            rimA = hexLinear(0xFF7C94),
            rimB = hexLinear(0xFFD3CA),
            rimStrength = 1.0f,
            ridge = 0f,
            reflTint = white,
            coreGlow = 0f,
            coreColor = white,
            coreHalo = 1.0f,
            farBoost = 0f,
            farColor = white,
            energy = 0f,
            aura = 0f,
            auraStroke = 1.0f,
            diagScale = 0f,
            diagExp = 0.5f,
            ringTiltXDeg = 72f,
            ringTiltZDeg = 12f,
            ringRadius = 1.2f,
            dustMul = 1.2f,
            braidedRing = true,
            flareColor = null,
            satellites = null,
            hasHowl = false,
        ),
        RareGemType.PARAIBA to GemPreset(
            gem = RareGemType.PARAIBA,
            slotIndex = 2,
            baseColor = hexLinear(0x2FE6FF),
            ior = 1.62f,
            dispersion = 0.02f,
            absorption = 1.9f,
            milk = 0.26f,
            film = 0f,
            reflectivity = 1.0f,
            rimA = hexLinear(0x3FF7FF),
            rimB = hexLinear(0xA46BFF),
            rimStrength = 1.0f,
            ridge = 0f,
            reflTint = white,
            coreGlow = 0f,
            coreColor = white,
            coreHalo = 1.0f,
            farBoost = 0f,
            farColor = white,
            energy = 0f,
            aura = 0f,
            auraStroke = 1.0f,
            diagScale = 0f,
            diagExp = 0.5f,
            ringTiltXDeg = 72f,
            ringTiltZDeg = 12f,
            ringRadius = 1.2f,
            dustMul = 1.0f,
            braidedRing = false,
            flareColor = null,
            satellites = null,
            hasHowl = true,
        ),
        RareGemType.TANZANITE to GemPreset(
            gem = RareGemType.TANZANITE,
            slotIndex = 3,
            baseColor = hexLinear(0x6A5DFF),
            ior = 1.69f,
            dispersion = 0.03f,
            absorption = 3.1f,
            milk = 0.16f,
            film = 0f,
            reflectivity = 1.0f,
            rimA = hexLinear(0xA66BFF),
            rimB = hexLinear(0xFFB6E6),
            rimStrength = 1.0f,
            ridge = 0f,
            reflTint = white,
            coreGlow = 2.6f,
            coreColor = hexLinear(0x9587FF),
            coreHalo = 0.18f,
            farBoost = 2.0f,
            farColor = hexLinear(0x6A4BFF),
            energy = 0f,
            aura = 0f,
            auraStroke = 1.0f,
            diagScale = 0f,
            diagExp = 0.5f,
            ringTiltXDeg = 86f,
            ringTiltZDeg = -5f,
            ringRadius = 1.584f,
            dustMul = 0.6f,
            braidedRing = false,
            flareColor = null,
            satellites = RingSatellitesConfig(
                count = 2,
                fixedPhases = floatArrayOf(0.0f, 0.5f),
                start = 0f,
                spacing = 0f,
                speed = 0f,
                size = 0.17f,
                color = hexLinear(0xD4CAFF),
                bob = 0f,
            ),
            hasHowl = false,
        ),
        RareGemType.RUBY to GemPreset(
            gem = RareGemType.RUBY,
            slotIndex = 4,
            baseColor = hexLinear(0xFF7386),
            ior = 1.77f,
            dispersion = 0.03f,
            absorption = 1.9f,
            milk = 0.26f,
            film = 0f,
            reflectivity = 1.0f,
            rimA = hexLinear(0xFF7C8C),
            rimB = hexLinear(0xFFC7AA),
            rimStrength = 1.0f,
            ridge = 0f,
            reflTint = white,
            coreGlow = 0f,
            coreColor = white,
            coreHalo = 1.0f,
            farBoost = 0f,
            farColor = white,
            energy = 0f,
            aura = 0f,
            auraStroke = 1.0f,
            diagScale = 0f,
            diagExp = 0.5f,
            ringTiltXDeg = 72f,
            ringTiltZDeg = 12f,
            ringRadius = 1.2f,
            dustMul = 1.0f,
            braidedRing = false,
            flareColor = null,
            satellites = RingSatellitesConfig(
                count = 3,
                fixedPhases = null,
                start = 0.62f,
                spacing = 0.04f,
                speed = 0.022f,
                size = 0.085f,
                color = hexLinear(0xFFE5D6),
                bob = 0.035f,
            ),
            hasHowl = false,
        ),
        RareGemType.OBSIDIAN to GemPreset(
            gem = RareGemType.OBSIDIAN,
            slotIndex = 5,
            baseColor = hexLinear(0xFFF7F0),
            ior = 1.95f,
            dispersion = 0.012f,
            absorption = 0.3f,
            milk = 0.03f,
            film = 0f,
            reflectivity = 1.15f,
            rimA = hexLinear(0xFFE8AD),
            rimB = hexLinear(0xFFCB78),
            rimStrength = 1.2f,
            ridge = 0.28f,
            reflTint = hexLinear(0xFFF5DC),
            coreGlow = 1.6f,
            coreColor = hexLinear(0xFFD69A),
            coreHalo = 0.55f,
            farBoost = 0f,
            farColor = white,
            energy = 0.35f,
            aura = 0.30f,
            auraStroke = 0.0f,
            diagScale = 0.66f,
            diagExp = 0.46f,
            ringTiltXDeg = 72f,
            ringTiltZDeg = 12f,
            ringRadius = 1.2f,
            dustMul = 1.0f,
            braidedRing = false,
            flareColor = hexLinear(0xFFE1A6),
            satellites = null,
            hasHowl = false,
        ),
    )

    private val vbos = IntArray(7)
    private val vaos = IntArray(7)
    private val textures = IntArray(6) // 0=4pt shape256, 1=4pt shape512, 2=4pt aura, 3=8pt shape256, 4=8pt shape512, 5=8pt aura
    private val programs = ArrayList<Int>()
    private val uniformCache = HashMap<Int, HashMap<String, Int>>()
    private val satPositions = FloatArray(12)
    private val combinedRingRot = FloatArray(9)

    private val progBody: Int
    private val progRing: Int
    private val progDust: Int
    private val progAuraGlow: Int
    private val progAuraGlint: Int
    private val progFlare: Int
    private val progSatellite: Int
    private val progHowl: Int
    private var progShapeBake = 0
    private var emptyVao = 0

    private val fourPtVertexCount: Int
    private var eightPtVertexCount = 0
    private val thinRingVertexCount: Int
    private val wideRingVertexCount: Int

    private var fourPtMesh: GeneratedMesh?
    private var eightPtMesh: GeneratedMesh? = null
    private var fourPtHiResReady = false
    private var eightPtReady = false
    private var eightPtHiResReady = false

    init {
        val emptyVaoArr = IntArray(1)
        GLES30.glGenVertexArrays(1, emptyVaoArr, 0)
        emptyVao = emptyVaoArr[0]

        val bodyMesh = buildFourPointGemMesh()
        fourPtMesh = bodyMesh
        fourPtVertexCount = bodyMesh.vertexCount

        val thinRing = buildTorusRingMesh(0.011f, 10)
        thinRingVertexCount = thinRing.size / 8
        val wideRing = buildTorusRingMesh(0.1f, 12)
        wideRingVertexCount = wideRing.size / 8

        val dustData = buildDustInstances()
        val glint4Data = buildGlintInstances(0f, 0.5f)

        GLES20.glGenBuffers(vbos.size, vbos, 0)
        GLES30.glGenVertexArrays(vaos.size, vaos, 0)

        // VAO 0: 4pt body
        uploadBodyVao(vaos[0], vbos[0], bodyMesh.vertices)
        // VAO 1: thin ring
        uploadRingVao(vaos[1], vbos[1], thinRing)
        // VAO 2: wide ring
        uploadRingVao(vaos[2], vbos[2], wideRing)
        // VAO 3: dust instances
        uploadInstanceVao(vaos[3], vbos[3], dustData)
        // VAO 4: 4pt glint instances
        uploadInstanceVao(vaos[4], vbos[4], glint4Data)
        GLES30.glBindVertexArray(0)

        GLES20.glGenTextures(textures.size, textures, 0)

        progShapeBake = linkProgram(FULLSCREEN_VERT, readRaw(R.raw.glaze_gem_shape_bake_frag))
        progBody = linkProgram(readRaw(R.raw.glaze_gem_body_vert), readRaw(R.raw.glaze_gem_body_frag))
        progRing = linkProgram(readRaw(R.raw.glaze_gem_ring_vert), readRaw(R.raw.glaze_gem_ring_frag))
        progDust = linkProgram(readRaw(R.raw.glaze_gem_dust_vert), readRaw(R.raw.glaze_gem_dust_frag))
        progAuraGlow = linkProgram(readRaw(R.raw.glaze_gem_aura_glow_vert), readRaw(R.raw.glaze_gem_aura_glow_frag))
        progAuraGlint = linkProgram(readRaw(R.raw.glaze_gem_aura_glint_vert), readRaw(R.raw.glaze_gem_aura_glint_frag))
        progFlare = linkProgram(readRaw(R.raw.glaze_gem_flare_vert), readRaw(R.raw.glaze_gem_flare_frag))
        progSatellite = linkProgram(readRaw(R.raw.glaze_gem_satellite_vert), readRaw(R.raw.glaze_gem_satellite_frag))
        progHowl = linkProgram(readRaw(R.raw.glaze_gem_howl_vert), readRaw(R.raw.glaze_gem_howl_frag))

        // 预烘焙 4pt 基础形状立方体与距离场
        bakeShapeCube(bodyMesh, texIndex = 0, size = 256)
        uploadAuraDistanceField(0f, 0.5f, texIndex = 2)
    }

    /**
     * 在当前绑定的 HDR FBO（`GL_RGBA16F`）上绘制完整 18 通道稀有宝石。
     * 坐标系：宝石居中于原点，相机位于 `(0, 0, cameraDist)` 朝 `-Z` 观察。
     */
    fun draw(
        gem: RareGemType,
        studioCubeTex: Int,
        orientationMat3: FloatArray,
        timeSec: Float,
        opacity: Float,
        viewportW: Float,
        viewportH: Float,
        radius: Float,
        cameraDist: Float,
        tanHalfV: Float,
        pulseAmount: Float,
        howlAgeSec: Float,
        highResShape: Boolean = true,
    ) {
        val preset = presets[gem] ?: return
        val isEightPt = preset.diagScale > 0f
        if (isEightPt) ensureEightPointReady(preset.diagScale, preset.diagExp)

        val shapeTex = when {
            isEightPt && highResShape -> {
                ensureEightPointHiRes(preset.diagScale, preset.diagExp)
                textures[4]
            }
            isEightPt -> textures[3]
            highResShape -> {
                ensureFourPointHiRes()
                textures[1]
            }
            else -> textures[0]
        }
        val bodyVao = if (isEightPt) vaos[5] else vaos[0]
        val bodyCount = if (isEightPt) eightPtVertexCount else fourPtVertexCount
        val auraTex = if (isEightPt) textures[5] else textures[2]
        val glintVao = if (isEightPt) vaos[6] else vaos[4]

        val aspect = (viewportW / viewportH.coerceAtLeast(1f)).coerceAtLeast(0.1f)
        val tanHalfH = tanHalfV * aspect
        val camRight = floatArrayOf(1f, 0f, 0f)
        val camUp = floatArrayOf(0f, 1f, 0f)
        val camForward = floatArrayOf(0f, 0f, -1f)
        val camPos = floatArrayOf(0f, 0f, cameraDist, opacity)
        val centerAndRadius = floatArrayOf(0f, 0f, 0f, radius)
        val projScale = floatArrayOf(tanHalfH, tanHalfV)

        // 组合宝石旋转与星环倾角
        mulMat3Into(orientationMat3, preset.ringRotation, combinedRingRot)
        val ringWidthMul = 1.0f + 0.5f * 1.0f
        val blurPhase = preset.phaseSeed * 0.61f
        val dustCount = (110f * preset.dustMul).toInt().coerceIn(0, DUST_COUNT)

        // 伴星轨道位置
        val sat = preset.satellites
        if (sat != null) {
            val count = sat.count.coerceIn(0, 3)
            for (i in 0 until count) {
                val p = if (sat.fixedPhases != null && i < sat.fixedPhases.size) {
                    sat.fixedPhases[i]
                } else {
                    sat.start + sat.spacing * i + sat.speed * timeSec
                }
                val ang = p * 6.2831855f
                val bob = if (sat.bob > 0f) sin(i * PI.toFloat() + timeSec * 2.2f) * sat.bob else 0f
                val o = i * 4
                satPositions[o] = cos(ang)
                satPositions[o + 1] = sin(ang)
                satPositions[o + 2] = bob
                satPositions[o + 3] = i * 0.37f
            }
        }

        // howl 冲击波强度（自动循环脉冲 + 点击触发）
        var howlSince = 99f
        var howlPulseGlow = 0f
        if (preset.hasHowl) {
            val cycle = ((preset.phaseSeed * 2.3f + timeSec) % 3.8f + 3.8f) % 3.8f
            howlSince = if (howlAgeSec in 0f..2.2f) howlAgeSec else cycle
            for (k in 0 until 3) {
                val s = howlSince - k * 0.17f
                if (s > 0f) {
                    howlPulseGlow += min(1f, s / 0.03f) * exp(-s * 6f) * (1f - k * 0.25f)
                }
            }
            howlPulseGlow *= 0.32f
        } else if (howlAgeSec in 0f..1.6f) {
            howlSince = howlAgeSec
            howlPulseGlow = exp(-howlSince * 4.5f) * 0.24f
        }
        val activeShine = max(howlPulseGlow, pulseAmount * 0.36f)

        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)

        // 1. 背面星环 + 星尘 + 伴星
        drawRingsAndOrbiters(
            preset, opacity, timeSec, camRight, camUp, camForward, camPos, centerAndRadius, projScale,
            viewportW, viewportH, ringWidthMul, blurPhase, dustCount, depthPass = -1f,
        )

        // 2. 外缘距离场柔光
        if (preset.aura > 0f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFuncSeparate(GLES20.GL_ONE, GLES20.GL_ONE, GLES20.GL_ZERO, GLES20.GL_ONE)
            GLES20.glUseProgram(progAuraGlow)
            bindCamera(progAuraGlow, camRight, camUp, camForward, camPos, centerAndRadius, projScale)
            GLES20.glUniformMatrix3fv(loc(progAuraGlow, "orientation"), 1, false, orientationMat3, 0)
            GLES20.glUniform4f(loc(progAuraGlow, "colorA"), preset.rimA[0], preset.rimA[1], preset.rimA[2], 0f)
            GLES20.glUniform4f(loc(progAuraGlow, "colorB"), preset.rimB[0], preset.rimB[1], preset.rimB[2], 0f)
            GLES20.glUniform4f(loc(progAuraGlow, "auraParams"), preset.aura * opacity, timeSec, viewportH, preset.auraStroke)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, auraTex)
            GLES20.glUniform1i(loc(progAuraGlow, "field"), 0)
            GLES30.glBindVertexArray(emptyVao)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }

        // 3. 宝石主体（6 次全内反射 + 色散 + 薄膜 + 棱脊）
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUseProgram(progBody)
        bindCamera(progBody, camRight, camUp, camForward, camPos, centerAndRadius, projScale)
        GLES20.glUniformMatrix3fv(loc(progBody, "orientation"), 1, false, orientationMat3, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_CUBE_MAP, shapeTex)
        GLES20.glUniform1i(loc(progBody, "shapeMap"), 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_CUBE_MAP, studioCubeTex)
        GLES20.glUniform1i(loc(progBody, "studio"), 1)
        GLES20.glUniform4f(loc(progBody, "glass"), preset.baseColor[0], preset.baseColor[1], preset.baseColor[2], 1.0f)
        GLES20.glUniform4f(loc(progBody, "optics"), preset.ior, preset.dispersion, 1.15f, preset.absorption)
        GLES20.glUniform4f(loc(progBody, "emission"), preset.slotIndex.toFloat(), 0f, 0f, opacity)
        GLES20.glUniform4f(loc(progBody, "coreAppearance"), activeShine, 0f, timeSec, 0f)
        GLES20.glUniform4f(loc(progBody, "glassLook"), preset.milk, preset.film, preset.reflectivity, 0.8f)
        GLES20.glUniform4f(loc(progBody, "rimAAndStrength"), preset.rimA[0], preset.rimA[1], preset.rimA[2], preset.rimStrength * 1.4f)
        GLES20.glUniform4f(loc(progBody, "rimBAndRimVary"), preset.rimB[0], preset.rimB[1], preset.rimB[2], 0f)
        GLES20.glUniform4f(loc(progBody, "reflTintAndRimFacets"), preset.reflTint[0], preset.reflTint[1], preset.reflTint[2], 1f)
        GLES20.glUniform4f(loc(progBody, "coreColorAndGlow"), preset.coreColor[0], preset.coreColor[1], preset.coreColor[2], preset.coreGlow)
        GLES20.glUniform4f(loc(progBody, "farColorAndBoost"), preset.farColor[0], preset.farColor[1], preset.farColor[2], preset.farBoost)
        GLES20.glUniform4f(loc(progBody, "paramsA"), preset.coreHalo, 0f, preset.ridge, 0f)
        // sampleMode = 1.0 -> 4x 超采样预乘 HDR
        GLES20.glUniform4f(loc(progBody, "paramsB"), 1.0f, timeSec, opacity, 1.0f)
        GLES20.glUniform2f(loc(progBody, "shapeDiag"), preset.diagScale, preset.diagExp)
        GLES30.glBindVertexArray(bodyVao)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, bodyCount)

        // 4. 正面星环 + 星尘 + 伴星
        drawRingsAndOrbiters(
            preset, opacity, timeSec, camRight, camUp, camForward, camPos, centerAndRadius, projScale,
            viewportW, viewportH, ringWidthMul, blurPhase, dustCount, depthPass = 1f,
        )

        // 5. 边缘闪烁星芒（14 实例）
        if (preset.aura > 0f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFuncSeparate(GLES20.GL_ONE, GLES20.GL_ONE, GLES20.GL_ZERO, GLES20.GL_ONE)
            GLES20.glUseProgram(progAuraGlint)
            bindCamera(progAuraGlint, camRight, camUp, camForward, camPos, centerAndRadius, projScale)
            GLES20.glUniformMatrix3fv(loc(progAuraGlint, "orientation"), 1, false, orientationMat3, 0)
            GLES20.glUniform2f(loc(progAuraGlint, "viewportSize"), viewportW, viewportH)
            GLES20.glUniform4f(loc(progAuraGlint, "colorA"), preset.rimA[0], preset.rimA[1], preset.rimA[2], 0f)
            GLES20.glUniform4f(loc(progAuraGlint, "colorB"), preset.rimB[0], preset.rimB[1], preset.rimB[2], 0f)
            GLES20.glUniform4f(loc(progAuraGlint, "auraParams"), preset.aura * opacity, timeSec, viewportH, 0f)
            GLES30.glBindVertexArray(glintVao)
            GLES30.glDrawArraysInstanced(GLES20.GL_TRIANGLE_STRIP, 0, 4, GLINT_COUNT)
        }

        // 6. 四向脉冲冲击波
        if (howlSince in 0f..2.2f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFuncSeparate(GLES20.GL_ONE, GLES20.GL_ONE, GLES20.GL_ZERO, GLES20.GL_ONE)
            GLES20.glUseProgram(progHowl)
            bindCamera(progHowl, camRight, camUp, camForward, camPos, centerAndRadius, projScale)
            GLES20.glUniformMatrix3fv(loc(progHowl, "orientation"), 1, false, orientationMat3, 0)
            GLES20.glUniform3f(loc(progHowl, "colA"), preset.rimA[0], preset.rimA[1], preset.rimA[2])
            GLES20.glUniform3f(loc(progHowl, "colB"), preset.rimB[0], preset.rimB[1], preset.rimB[2])
            val strength = if (preset.hasHowl) 1.8f else 1.2f
            GLES20.glUniform4f(loc(progHowl, "howlParams"), opacity * strength, howlSince, 0f, 0f)
            GLES30.glBindVertexArray(emptyVao)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }

        // 7. 8 芒中心耀斑（黑曜石）
        preset.flareColor?.let { fCol ->
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFuncSeparate(GLES20.GL_ONE, GLES20.GL_ONE, GLES20.GL_ZERO, GLES20.GL_ONE)
            GLES20.glUseProgram(progFlare)
            bindCamera(progFlare, camRight, camUp, camForward, camPos, centerAndRadius, projScale)
            val spinC = abs(orientationMat3[0] * camRight[0] + orientationMat3[1] * camRight[1] + orientationMat3[2] * camRight[2]).coerceIn(0f, 1f)
            GLES20.glUniform4f(loc(progFlare, "colAAndIntensity"), flareWarmWhite[0], flareWarmWhite[1], flareWarmWhite[2], 0.6f * opacity)
            GLES20.glUniform4f(loc(progFlare, "colBAndTime"), fCol[0], fCol[1], fCol[2], timeSec)
            GLES20.glUniform4f(loc(progFlare, "flareGeom"), 1.21f, 8f, 1.1f, 0.7f)
            GLES20.glUniform1f(loc(progFlare, "spinC"), spinC)
            GLES30.glBindVertexArray(emptyVao)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }

        GLES20.glDisable(GLES20.GL_BLEND)
        GLES30.glBindVertexArray(0)
    }

    private fun drawRingsAndOrbiters(
        preset: GemPreset,
        opacity: Float,
        timeSec: Float,
        camRight: FloatArray,
        camUp: FloatArray,
        camForward: FloatArray,
        camPos: FloatArray,
        centerAndRadius: FloatArray,
        projScale: FloatArray,
        viewportW: Float,
        viewportH: Float,
        ringWidthMul: Float,
        blurPhase: Float,
        dustCount: Int,
        depthPass: Float,
    ) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFuncSeparate(GLES20.GL_ONE, GLES20.GL_ONE, GLES20.GL_ZERO, GLES20.GL_ONE)
        val intensity = opacity * 2.0f

        // 宽晕环
        GLES20.glUseProgram(progRing)
        bindRingUniforms(
            progRing, camRight, camUp, camForward, camPos, centerAndRadius, projScale,
            preset.ringRadius, 0.1f, ringWidthMul, preset.rimA, preset.rimB,
            intensity * 0.3f, timeSec, preset.phaseSeed, blurPhase, preset.energy,
            18f, 7f, 1.15f, 0.85f, 0.45f, depthPass, viewportH, 0f, 0f, 0f,
        )
        GLES30.glBindVertexArray(vaos[2])
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wideRingVertexCount)

        // 细环 / 粉钻三股编织环
        GLES30.glBindVertexArray(vaos[1])
        if (preset.braidedRing) {
            val pairs = arrayOf(
                preset.rimA to preset.rimB,
                preset.rimB to braidCol3,
                braidCol3 to preset.rimA,
            )
            for (i in 0 until 3) {
                val (cA, cB) = pairs[i]
                bindRingUniforms(
                    progRing, camRight, camUp, camForward, camPos, centerAndRadius, projScale,
                    preset.ringRadius, 0.011f, ringWidthMul, cA, cB,
                    intensity * 2.4f * 0.62f, timeSec, preset.phaseSeed + i * 0.29f, blurPhase, 0f,
                    1.5f, 3f, 1f, 0.12f, 1f, depthPass, viewportH,
                    0.034f, 9f, timeSec * 0.35f + (i / 3f) * 6.2831855f,
                )
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, thinRingVertexCount)
            }
        } else {
            bindRingUniforms(
                progRing, camRight, camUp, camForward, camPos, centerAndRadius, projScale,
                preset.ringRadius, 0.011f, ringWidthMul, preset.rimA, preset.rimB,
                intensity * 2.4f, timeSec, preset.phaseSeed, blurPhase, preset.energy,
                1.5f, 3f, 1f, 0.12f, 1f, depthPass, viewportH, 0f, 0f, 0f,
            )
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, thinRingVertexCount)
        }

        // 轨道星尘
        if (dustCount > 0) {
            GLES20.glUseProgram(progDust)
            bindRingUniforms(
                progDust, camRight, camUp, camForward, camPos, centerAndRadius, projScale,
                preset.ringRadius, 0f, ringWidthMul, preset.rimA, preset.rimB,
                intensity * 1.6f, timeSec, preset.phaseSeed, blurPhase, 0f,
                0f, 0f, 1f, 1f, 1f, depthPass, viewportH, 0f, 0f, 0f,
            )
            GLES20.glUniform2f(loc(progDust, "viewportSize"), viewportW, viewportH)
            GLES30.glBindVertexArray(vaos[3])
            GLES30.glDrawArraysInstanced(GLES20.GL_TRIANGLE_STRIP, 0, 4, dustCount)
        }

        // 绕转伴星
        val sat = preset.satellites
        if (sat != null && sat.count > 0) {
            GLES20.glUseProgram(progSatellite)
            bindCamera(progSatellite, camRight, camUp, camForward, camPos, centerAndRadius, projScale)
            GLES20.glUniformMatrix3fv(loc(progSatellite, "ringRotation"), 1, false, combinedRingRot, 0)
            GLES20.glUniform3f(loc(progSatellite, "ringDims"), preset.ringRadius, 0f, ringWidthMul)
            GLES20.glUniform2f(loc(progSatellite, "viewportSize"), viewportW, viewportH)
            GLES20.glUniform4fv(loc(progSatellite, "satPositions"), 3, satPositions, 0)
            GLES20.glUniform3f(loc(progSatellite, "colA"), sat.color[0], sat.color[1], sat.color[2])
            GLES20.glUniform4f(loc(progSatellite, "satParams"), ((sat.size * 2f) / 0.45f) / 1.2f, timeSec, opacity, depthPass)
            GLES30.glBindVertexArray(emptyVao)
            GLES30.glDrawArraysInstanced(GLES20.GL_TRIANGLE_STRIP, 0, 4, sat.count.coerceIn(1, 3))
        }
    }

    private fun bindCamera(
        prog: Int,
        camRight: FloatArray,
        camUp: FloatArray,
        camForward: FloatArray,
        camPos: FloatArray,
        centerAndRadius: FloatArray,
        projScale: FloatArray,
    ) {
        GLES20.glUniform3f(loc(prog, "cameraRight"), camRight[0], camRight[1], camRight[2])
        GLES20.glUniform3f(loc(prog, "cameraUp"), camUp[0], camUp[1], camUp[2])
        GLES20.glUniform3f(loc(prog, "cameraForward"), camForward[0], camForward[1], camForward[2])
        GLES20.glUniform4f(loc(prog, "cameraPosition"), camPos[0], camPos[1], camPos[2], camPos[3])
        GLES20.glUniform4fv(loc(prog, "centerAndRadius"), 1, centerAndRadius, 0)
        GLES20.glUniform2f(loc(prog, "projectionScale"), projScale[0], projScale[1])
        GLES20.glUniform2f(loc(prog, "lensParams"), 0f, 0f)
    }

    private fun bindRingUniforms(
        prog: Int,
        camRight: FloatArray,
        camUp: FloatArray,
        camForward: FloatArray,
        camPos: FloatArray,
        centerAndRadius: FloatArray,
        projScale: FloatArray,
        ringRadius: Float,
        tube: Float,
        widthMul: Float,
        colA: FloatArray,
        colB: FloatArray,
        intensity: Float,
        timeSec: Float,
        phase: Float,
        blurPhase: Float,
        energy: Float,
        profSharp: Float,
        profBlur: Float,
        sharpMul: Float,
        blurMul: Float,
        fadeMin: Float,
        depthPass: Float,
        viewportH: Float,
        braidAmp: Float,
        braidTwists: Float,
        braidPhase: Float,
    ) {
        bindCamera(prog, camRight, camUp, camForward, camPos, centerAndRadius, projScale)
        GLES20.glUniformMatrix3fv(loc(prog, "ringRotation"), 1, false, combinedRingRot, 0)
        GLES20.glUniform3f(loc(prog, "ringDims"), ringRadius, tube, widthMul)
        if (prog == progRing) {
            GLES20.glUniform4f(loc(prog, "braidParams"), braidAmp, braidTwists, braidPhase, 0f)
        }
        GLES20.glUniform4f(loc(prog, "colorAAndIntensity"), colA[0], colA[1], colA[2], intensity)
        GLES20.glUniform4f(loc(prog, "colorBAndTime"), colB[0], colB[1], colB[2], timeSec)
        GLES20.glUniform4f(loc(prog, "flowParams"), 0.6f, phase, blurPhase, energy)
        GLES20.glUniform4f(loc(prog, "profileParams"), profSharp, profBlur, sharpMul, blurMul)
        GLES20.glUniform4f(loc(prog, "miscParams"), fadeMin, if (energy > 0f) 1f else 0f, depthPass, viewportH)
    }

    private fun ensureFourPointHiRes() {
        if (fourPtHiResReady) return
        val m = fourPtMesh ?: buildFourPointGemMesh()
        bakeShapeCube(m, texIndex = 1, size = 512)
        fourPtHiResReady = true
        fourPtMesh = null
    }

    private fun ensureEightPointReady(diagScale: Float, diagExp: Float) {
        if (eightPtReady) return
        val m = eightPtMesh ?: buildEightPointGemMesh(diagScale, diagExp).also { eightPtMesh = it }
        eightPtVertexCount = m.vertexCount
        uploadBodyVao(vaos[5], vbos[5], m.vertices)
        uploadInstanceVao(vaos[6], vbos[6], buildGlintInstances(diagScale, diagExp))
        bakeShapeCube(m, texIndex = 3, size = 256)
        uploadAuraDistanceField(diagScale, diagExp, texIndex = 5)
        eightPtReady = true
    }

    private fun ensureEightPointHiRes(diagScale: Float, diagExp: Float) {
        if (eightPtHiResReady) return
        val m = eightPtMesh ?: buildEightPointGemMesh(diagScale, diagExp)
        bakeShapeCube(m, texIndex = 4, size = 512)
        eightPtHiResReady = true
        eightPtMesh = null
    }

    private fun bakeShapeCube(mesh: GeneratedMesh, texIndex: Int, size: Int) {
        val prevFbo = IntArray(1)
        val prevViewport = IntArray(4)
        val prevScissor = IntArray(4)
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, prevFbo, 0)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, prevViewport, 0)
        GLES20.glGetIntegerv(GLES20.GL_SCISSOR_BOX, prevScissor, 0)
        val wasScissor = GLES20.glIsEnabled(GLES20.GL_SCISSOR_TEST)
        val wasBlend = GLES20.glIsEnabled(GLES20.GL_BLEND)

        val triTex = IntArray(1)
        val fbo = IntArray(1)
        GLES20.glGenTextures(1, triTex, 0)
        GLES20.glGenFramebuffers(1, fbo, 0)

        try {
            val rows = (mesh.triData.size + 4095) / 4096
            val padded = FloatArray(rows * 4096)
            System.arraycopy(mesh.triData, 0, padded, 0, mesh.triData.size)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, triTex[0])
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES30.GL_RGBA32F, 1024, rows, 0,
                GLES20.GL_RGBA, GLES20.GL_FLOAT, toDirectFloatBuffer(padded),
            )
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)

            GLES20.glUseProgram(progShapeBake)
            GLES20.glUniform1i(loc(progShapeBake, "triData"), 0)
            GLES20.glUniform1i(loc(progShapeBake, "triCount"), mesh.triCount)
            GLES20.glUniform1i(loc(progShapeBake, "size"), size)

            val cubeTex = textures[texIndex]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_CUBE_MAP, cubeTex)
            GLES30.glTexStorage2D(GLES20.GL_TEXTURE_CUBE_MAP, 1, GLES30.GL_RGBA16F, size, size)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES30.GL_TEXTURE_WRAP_R, GLES20.GL_CLAMP_TO_EDGE)

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0])
            GLES20.glViewport(0, 0, size, size)
            GLES30.glBindVertexArray(emptyVao)
            val faceLoc = loc(progShapeBake, "face")
            for (face in 0 until 6) {
                GLES20.glFramebufferTexture2D(
                    GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                    GLES20.GL_TEXTURE_CUBE_MAP_POSITIVE_X + face, cubeTex, 0,
                )
                GLES20.glUniform1i(faceLoc, face)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            }
        } finally {
            GLES20.glDeleteFramebuffers(1, fbo, 0)
            GLES20.glDeleteTextures(1, triTex, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFbo[0])
            GLES20.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3])
            GLES20.glScissor(prevScissor[0], prevScissor[1], prevScissor[2], prevScissor[3])
            if (wasScissor) GLES20.glEnable(GLES20.GL_SCISSOR_TEST) else GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            if (wasBlend) GLES20.glEnable(GLES20.GL_BLEND)
            GLES30.glBindVertexArray(0)
        }
    }

    private fun uploadAuraDistanceField(diagScale: Float, diagExp: Float, texIndex: Int) {
        val samples = 512
        val xs = FloatArray(samples)
        val ys = FloatArray(samples)
        for (i in 0 until samples) {
            val theta = (i.toFloat() / samples) * 6.2831855f
            val r = outlineRadius(theta, diagScale, diagExp)
            xs[i] = cos(theta) * r
            ys[i] = sin(theta) * r
        }

        val grid = Array(AURA_GRID_SIZE * AURA_GRID_SIZE) { ArrayList<Int>(4) }
        for (i in 0 until samples) {
            val next = (i + 1) % samples
            val minX = auraGridCoord(min(xs[i], xs[next]) - 0.5f)
            val maxX = auraGridCoord(max(xs[i], xs[next]) + 0.5f)
            val minY = auraGridCoord(min(ys[i], ys[next]) - 0.5f)
            val maxY = auraGridCoord(max(ys[i], ys[next]) + 0.5f)
            for (gy in minY..maxY) {
                for (gx in minX..maxX) {
                    grid[gy * AURA_GRID_SIZE + gx].add(i)
                }
            }
        }

        val pixels = ByteArray(AURA_TEX_SIZE * AURA_TEX_SIZE)
        for (y in 0 until AURA_TEX_SIZE) {
            val qy = (((y + 0.5f) / AURA_TEX_SIZE) * 2f - 1f) * 1.4f
            val gyBase = auraGridCoord(qy) * AURA_GRID_SIZE
            for (x in 0 until AURA_TEX_SIZE) {
                val qx = (((x + 0.5f) / AURA_TEX_SIZE) * 2f - 1f) * 1.4f
                val inside = hypot(qx, qy) <= outlineRadius(atan2(qy, qx), diagScale, diagExp)
                var dist = 0f
                if (!inside) {
                    var bestSq = Float.POSITIVE_INFINITY
                    val segs = grid[gyBase + auraGridCoord(qx)]
                    for (k in segs.indices) {
                        val sIdx = segs[k]
                        val nIdx = (sIdx + 1) % samples
                        val ax = xs[sIdx]; val ay = ys[sIdx]
                        val abx = xs[nIdx] - ax; val aby = ys[nIdx] - ay
                        val apx = qx - ax; val apy = qy - ay
                        val t = ((apx * abx + apy * aby) / max(abx * abx + aby * aby, 1e-12f)).coerceIn(0f, 1f)
                        val dx = apx - abx * t; val dy = apy - aby * t
                        val dSq = dx * dx + dy * dy
                        if (dSq < bestSq) bestSq = dSq
                    }
                    dist = min(0.5f, sqrt(bestSq))
                }
                pixels[y * AURA_TEX_SIZE + x] = ((dist / 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
            }
        }

        val buf = ByteBuffer.allocateDirect(pixels.size).order(ByteOrder.nativeOrder()).apply {
            put(pixels)
            flip()
        }
        val prevAlign = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_UNPACK_ALIGNMENT, prevAlign, 0)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[texIndex])
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES30.GL_R8, AURA_TEX_SIZE, AURA_TEX_SIZE, 0,
            GLES30.GL_RED, GLES20.GL_UNSIGNED_BYTE, buf,
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, prevAlign[0])
    }

    private fun auraGridCoord(v: Float): Int =
        (((v + 1.4f) / 2.8f) * AURA_GRID_SIZE).toInt().coerceIn(0, AURA_GRID_SIZE - 1)

    private fun uploadBodyVao(vao: Int, vbo: Int, verts: FloatArray) {
        GLES30.glBindVertexArray(vao)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, verts.size * 4, toDirectFloatBuffer(verts), GLES20.GL_STATIC_DRAW)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 36, 0)
        GLES20.glEnableVertexAttribArray(1)
        GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, 36, 12)
        GLES20.glEnableVertexAttribArray(2)
        GLES20.glVertexAttribPointer(2, 3, GLES20.GL_FLOAT, false, 36, 24)
    }

    private fun uploadRingVao(vao: Int, vbo: Int, verts: FloatArray) {
        GLES30.glBindVertexArray(vao)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, verts.size * 4, toDirectFloatBuffer(verts), GLES20.GL_STATIC_DRAW)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glVertexAttribPointer(0, 4, GLES20.GL_FLOAT, false, 32, 0)
        GLES20.glEnableVertexAttribArray(1)
        GLES20.glVertexAttribPointer(1, 4, GLES20.GL_FLOAT, false, 32, 16)
    }

    private fun uploadInstanceVao(vao: Int, vbo: Int, data: FloatArray) {
        GLES30.glBindVertexArray(vao)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, toDirectFloatBuffer(data), GLES20.GL_STATIC_DRAW)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glVertexAttribPointer(0, 4, GLES20.GL_FLOAT, false, 20, 0)
        GLES30.glVertexAttribDivisor(0, 1)
        GLES20.glEnableVertexAttribArray(1)
        GLES20.glVertexAttribPointer(1, 1, GLES20.GL_FLOAT, false, 20, 16)
        GLES30.glVertexAttribDivisor(1, 1)
    }

    // ---- 几何生成（1:1 复刻 StarPause d5.java） ----

    private data class RingLayerSpec(val scale: Float, val height: Float, val phase: Float)

    private fun buildFourPointGemMesh(): GeneratedMesh {
        val verts = ArrayList<Float>(12096)
        val tris = ArrayList<Float>(7168)
        val frontSpecs = listOf(
            RingLayerSpec(0.4f, 0.1536f, 0.0f),
            RingLayerSpec(0.72f, 0.072f, 0.5f),
            RingLayerSpec(1.0f, 0.0f, 1.0f),
        )
        val backSpecs = listOf(
            RingLayerSpec(0.3f, 0.2448f, -0.5f),
            RingLayerSpec(0.58f, 0.136f, 0.0f),
            RingLayerSpec(0.84f, 0.0476f, 0.5f),
            RingLayerSpec(1.0f, 0.0f, 1.0f),
        )
        val frontRim = buildFourPointHalf(verts, tris, 1f, frontSpecs, 0.24f)
        val backRim = buildFourPointHalf(verts, tris, -1f, backSpecs, 0.34f)
        stitchRims(verts, tris, frontRim, backRim)
        return GeneratedMesh(verts.toFloatArray(), verts.size / 9, tris.toFloatArray(), tris.size / 16)
    }

    private fun buildFourPointHalf(
        verts: ArrayList<Float>,
        tris: ArrayList<Float>,
        sign: Float,
        specs: List<RingLayerSpec>,
        apexH: Float,
    ): List<FloatArray> {
        val rings = specs.map { spec ->
            val segs = 2048
            val angles = FloatArray(segs + 1)
            val arcLen = FloatArray(segs + 1)
            var px = 0f; var py = 0f
            for (i in 0..segs) {
                val th = (i.toFloat() / segs) * 1.5707964f - 0.7853982f
                val r = superEllipseRadius(th, OUTLINE_P)
                val cx = cos(th) * r; val cy = sin(th) * r
                if (i > 0) arcLen[i] = arcLen[i - 1] + hypot(cx - px, cy - py)
                angles[i] = th; px = cx; py = cy
            }
            val totalLen = arcLen[segs]
            val baseAngles = FloatArray(8)
            var cursor = 0
            for (i in 0 until 8) {
                val u = (i + spec.phase) / 8f
                val fl = floor(u)
                val target = (u - fl) * totalLen
                if (i == 0 || target < arcLen[cursor]) cursor = 0
                while (cursor < segs - 1 && arcLen[cursor + 1] < target) cursor++
                val frac = (target - arcLen[cursor]) / max(1e-9f, arcLen[cursor + 1] - arcLen[cursor])
                baseAngles[i] = fl * 1.5707964f + angles[cursor] + (angles[cursor + 1] - angles[cursor]) * frac
            }
            val ringPts = ArrayList<FloatArray>(32)
            for (q in 0 until 4) {
                val offset = q * 1.5707964f
                for (i in 0 until 8) {
                    val th = baseAngles[i] + offset
                    val r0 = superEllipseRadius(th, OUTLINE_P)
                    val rr = r0 * spec.scale
                    val zBase = profileHeight(r0)
                    val z = if (spec.scale >= 1f) {
                        zBase
                    } else {
                        val mod = ((th + 0.7853982f) % 1.5707964f + 1.5707964f) % 1.5707964f - 0.7853982f
                        val ridgeBoost = 1f + (spec.scale - 1f) * cos(abs(mod) * 4f) * 0.18f
                        max(spec.height * ridgeBoost, zBase)
                    }
                    ringPts.add(floatArrayOf(cos(th) * rr, sin(th) * rr, z * sign))
                }
            }
            ringPts
        }

        val apex = floatArrayOf(0f, 0f, sign * apexH)
        val first = rings[0]
        for (i in first.indices) {
            val a = first[i]
            val b = first[(i + 1) % first.size]
            if (sign > 0f) emitTri(verts, tris, apex, a, b) else emitTri(verts, tris, apex, b, a)
        }
        for (l in 0 until rings.size - 1) {
            val r0 = rings[l]
            val r1 = rings[l + 1]
            val n = r0.size
            val adv = specs[l + 1].phase > specs[l].phase
            for (i in 0 until n) {
                val next = (i + 1) % n
                val a = r0[i]; val b = r0[next]
                val c = if (adv) r1[i] else r1[(i + n - 1) % n]
                val d = if (adv) r1[next] else r1[i]
                if (sign > 0f) {
                    emitTri(verts, tris, a, c, b)
                    emitTri(verts, tris, b, c, d)
                } else {
                    emitTri(verts, tris, a, b, c)
                    emitTri(verts, tris, b, d, c)
                }
            }
        }
        return rings.last()
    }

    private data class SectorArc(
        val leftAngles: FloatArray,
        val leftArc: FloatArray,
        val rightAngles: FloatArray,
        val rightArc: FloatArray,
        val peakR: Float,
        val leftR: Float,
        val rightR: Float,
    )

    private fun buildEightPointGemMesh(diagScale: Float, diagExp: Float): GeneratedMesh {
        val peaks = FloatArray(8) { it * 0.7853982f }
        val valleys = FloatArray(8) { i ->
            var a = peaks[i]
            var b = peaks[(i + 1) % 8]
            if (b <= a) b += 6.2831855f
            a += 1e-4f; b -= 1e-4f
            repeat(80) {
                val step = (b - a) * 0.618034f
                val l = b - step
                val r = a + step
                if (outlineRadius(l, diagScale, diagExp) < outlineRadius(r, diagScale, diagExp)) b = r else a = l
            }
            (a + b) * 0.5f
        }
        val sectors = Array(8) { i ->
            val p = peaks[i]
            var lv = valleys[(i + 7) % 8]
            var rv = valleys[i]
            while (lv > p) lv -= 6.2831855f
            while (rv < p) rv += 6.2831855f
            val (la, lLen) = sampleArc(lv, p, diagScale, diagExp)
            val (ra, rLen) = sampleArc(p, rv, diagScale, diagExp)
            SectorArc(la, lLen, ra, rLen, outlineRadius(p, diagScale, diagExp), outlineRadius(lv, diagScale, diagExp), outlineRadius(rv, diagScale, diagExp))
        }
        val verts = ArrayList<Float>(24192)
        val tris = ArrayList<Float>(14336)
        val frontSpecs = listOf(
            RingLayerSpec(0.4f, 0.1536f, 0.0f),
            RingLayerSpec(0.72f, 0.072f, 0.5f),
            RingLayerSpec(1.0f, 0.0f, 1.0f),
        )
        val backSpecs = listOf(
            RingLayerSpec(0.3f, 0.2448f, -0.5f),
            RingLayerSpec(0.58f, 0.136f, 0.0f),
            RingLayerSpec(0.84f, 0.0476f, 0.5f),
            RingLayerSpec(1.0f, 0.0f, 1.0f),
        )
        val frontRim = buildEightPointHalf(verts, tris, sectors, diagScale, diagExp, 1f, frontSpecs, 0.24f)
        val backRim = buildEightPointHalf(verts, tris, sectors, diagScale, diagExp, -1f, backSpecs, 0.34f)
        stitchRims(verts, tris, frontRim, backRim)
        return GeneratedMesh(verts.toFloatArray(), verts.size / 9, tris.toFloatArray(), tris.size / 16)
    }

    private fun buildEightPointHalf(
        verts: ArrayList<Float>,
        tris: ArrayList<Float>,
        sectors: Array<SectorArc>,
        diagScale: Float,
        diagExp: Float,
        sign: Float,
        specs: List<RingLayerSpec>,
        apexH: Float,
    ): List<FloatArray> {
        val rings = specs.map { spec ->
            val pts = ArrayList<FloatArray>(64)
            for (secIdx in 0 until 8) {
                for (j in 0 until 8) {
                    val u = (j + spec.phase) / 8f
                    val fl = floor(u)
                    val frac = u - fl
                    val s = sectors[((fl.toInt() + secIdx) % 8 + 8) % 8]
                    val th = if (frac <= 0.5f) {
                        lookupArcAngle(s.leftAngles, s.leftArc, frac * 2f)
                    } else {
                        lookupArcAngle(s.rightAngles, s.rightArc, (frac - 0.5f) * 2f)
                    }
                    val r0 = outlineRadius(th, diagScale, diagExp)
                    val rr = r0 * spec.scale
                    val refValley = if (frac <= 0.5f) s.leftR else s.rightR
                    val normR = ((r0 - refValley) / max(1e-4f, s.peakR - refValley)) * 0.61f + 0.39f
                    var z = profileHeight(normR)
                    if (spec.scale < 1f) {
                        val ridgeBoost = 1f + (spec.scale - 1f) * cos(abs(frac - 0.5f) * 1.5707964f * 4f) * 0.18f
                        z = max(spec.height * ridgeBoost, z)
                    }
                    pts.add(floatArrayOf(cos(th) * rr, sin(th) * rr, z * sign))
                }
            }
            pts
        }
        val apex = floatArrayOf(0f, 0f, sign * apexH)
        val first = rings[0]
        for (i in first.indices) {
            val a = first[i]
            val b = first[(i + 1) % first.size]
            if (sign > 0f) emitTri(verts, tris, apex, a, b) else emitTri(verts, tris, apex, b, a)
        }
        for (l in 0 until rings.size - 1) {
            val r0 = rings[l]
            val r1 = rings[l + 1]
            val n = r0.size
            val adv = specs[l + 1].phase > specs[l].phase
            for (i in 0 until n) {
                val next = (i + 1) % n
                val a = r0[i]; val b = r0[next]
                val c = if (adv) r1[i] else r1[(i + n - 1) % n]
                val d = if (adv) r1[next] else r1[i]
                if (sign > 0f) {
                    emitTri(verts, tris, a, c, b)
                    emitTri(verts, tris, b, c, d)
                } else {
                    emitTri(verts, tris, a, b, c)
                    emitTri(verts, tris, b, d, c)
                }
            }
        }
        return rings.last()
    }

    private fun stitchRims(verts: ArrayList<Float>, tris: ArrayList<Float>, frontRim: List<FloatArray>, backRim: List<FloatArray>) {
        val n = frontRim.size
        for (i in 0 until n) {
            val next = (i + 1) % n
            emitTri(verts, tris, frontRim[i], backRim[i], frontRim[next])
            emitTri(verts, tris, frontRim[next], backRim[i], backRim[next])
        }
    }

    private fun emitTri(verts: ArrayList<Float>, tris: ArrayList<Float>, v0: FloatArray, v1: FloatArray, v2: FloatArray) {
        val e1x = v1[0] - v0[0]; val e1y = v1[1] - v0[1]; val e1z = v1[2] - v0[2]
        val e2x = v2[0] - v0[0]; val e2y = v2[1] - v0[1]; val e2z = v2[2] - v0[2]
        var nx = e1y * e2z - e1z * e2y
        var ny = e1z * e2x - e1x * e2z
        var nz = e1x * e2y - e1y * e2x
        val lenSq = nx * nx + ny * ny + nz * nz
        if (lenSq <= 1e-12f) return
        val inv = 1f / sqrt(lenSq)
        nx *= inv; ny *= inv; nz *= inv

        val arr = arrayOf(v0, v1, v2)
        for (v in arr) {
            verts.add(v[0]); verts.add(v[1]); verts.add(v[2])
            verts.add(nx); verts.add(ny); verts.add(nz)
            verts.add(nx); verts.add(ny); verts.add(nz)
        }
        val minX = min(v0[0], min(v1[0], v2[0]))
        val maxX = max(v0[0], max(v1[0], v2[0]))
        val minY = min(v0[1], min(v1[1], v2[1]))
        val maxY = max(v0[1], max(v1[1], v2[1]))
        var mask = 0
        if (maxX >= -0.02f && maxY >= -0.02f) mask = mask or 1
        if (minX <= 0.02f && maxY >= -0.02f) mask = mask or 2
        if (minX <= 0.02f && minY <= 0.02f) mask = mask or 4
        if (maxX >= -0.02f && minY <= 0.02f) mask = mask or 8
        tris.add(v0[0]); tris.add(v0[1]); tris.add(v0[2]); tris.add(mask.toFloat())
        tris.add(v1[0]); tris.add(v1[1]); tris.add(v1[2]); tris.add(0f)
        tris.add(v2[0]); tris.add(v2[1]); tris.add(v2[2]); tris.add(0f)
        tris.add(nx); tris.add(ny); tris.add(nz); tris.add(0f)
    }

    private fun buildTorusRingMesh(tube: Float, segs: Int): FloatArray {
        val majorSegs = 256
        val out = FloatArray(majorSegs * segs * 6 * 8)
        var cursor = 0
        fun put(i: Int, j: Int) {
            val u = i.toFloat() / majorSegs
            val v = j.toFloat() / segs
            val phi = u * 6.2831855f
            val theta = v * 6.2831855f
            val cp = cos(phi); val sp = sin(phi)
            val rad = 1f + tube * cos(theta)
            val x = rad * cp; val y = rad * sp; val z = tube * sin(theta)
            val nx = x - cp; val ny = y - sp
            val inv = 1f / max(sqrt(nx * nx + ny * ny + z * z), 1e-6f)
            out[cursor++] = x; out[cursor++] = y; out[cursor++] = z; out[cursor++] = u
            out[cursor++] = nx * inv; out[cursor++] = ny * inv; out[cursor++] = z * inv; out[cursor++] = v
        }
        for (j in 0 until segs) {
            for (i in 0 until majorSegs) {
                put(i, j); put(i + 1, j); put(i, j + 1)
                put(i + 1, j); put(i + 1, j + 1); put(i, j + 1)
            }
        }
        return out
    }

    private fun buildDustInstances(): FloatArray {
        var seed = 23L
        fun next(): Float {
            seed = (seed * 16807L) % 2147483647L
            return (seed - 1L) / 2.1474836E9f
        }
        val out = FloatArray(DUST_COUNT * 5)
        for (i in 0 until DUST_COUNT) {
            val a = next() * 6.2831855f
            val spread = if (next() < 0.8f) 0.05f else 0.14f
            val r = 1f + (next() - 0.5f) * 2f * spread
            val z = (next() - 0.5f) * spread * 1.2f
            val size = next().pow(3f) * 0.03f + 0.012f
            val phase = next()
            val o = i * 5
            out[o] = cos(a) * r
            out[o + 1] = sin(a) * r
            out[o + 2] = z
            out[o + 3] = size
            out[o + 4] = phase
        }
        return out
    }

    private fun buildGlintInstances(diagScale: Float, diagExp: Float): FloatArray {
        var seed = 91L
        fun next(): Float {
            seed = (seed * 16807L) % 2147483647L
            return (seed - 1L) / 2.1474836E9f
        }
        val out = FloatArray(GLINT_COUNT * 5)
        for (i in 0 until GLINT_COUNT) {
            val a = floor(next() * 4f) * 1.5707964f + (next() - 0.5f) * 0.5f * next().pow(0.6f)
            val r = (0.995f - next() * 0.02f) * outlineRadius(a, diagScale, diagExp)
            val size = next() * 0.1f + 0.09f
            val phase = next()
            val o = i * 5
            out[o] = cos(a) * r
            out[o + 1] = sin(a) * r
            out[o + 2] = 0.03f
            out[o + 3] = size
            out[o + 4] = phase
        }
        return out
    }

    private fun sampleArc(from: Float, to: Float, diagScale: Float, diagExp: Float): Pair<FloatArray, FloatArray> {
        val segs = 512
        val angles = FloatArray(segs + 1)
        val arc = FloatArray(segs + 1)
        var px = 0f; var py = 0f
        for (i in 0..segs) {
            val th = from + (i.toFloat() / segs) * (to - from)
            val r = outlineRadius(th, diagScale, diagExp)
            val cx = cos(th) * r; val cy = sin(th) * r
            if (i > 0) arc[i] = arc[i - 1] + hypot(cx - px, cy - py)
            angles[i] = th; px = cx; py = cy
        }
        return angles to arc
    }

    private fun lookupArcAngle(angles: FloatArray, arc: FloatArray, u: Float): Float {
        val target = u.coerceIn(0f, 1f) * arc.last()
        var lo = 0
        var hi = arc.lastIndex
        while (hi - lo > 1) {
            val mid = (lo + hi) / 2
            if (arc[mid] < target) lo = mid else hi = mid
        }
        val frac = (target - arc[lo]) / max(1e-9f, arc[hi] - arc[lo])
        return angles[lo] + (angles[hi] - angles[lo]) * frac
    }

    private fun superEllipseRadius(theta: Float, p: Float): Float =
        (abs(cos(theta)).pow(p) + abs(sin(theta)).pow(p)).pow(-1f / p)

    private fun outlineRadius(theta: Float, diagScale: Float, diagExp: Float): Float {
        val base = superEllipseRadius(theta, OUTLINE_P)
        return if (diagScale > 0f) max(base, superEllipseRadius(theta - 0.7853982f, diagExp) * diagScale) else base
    }

    private fun profileHeight(r: Float): Float {
        val t = ((r - 0.62f) / -0.23f).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t) * 0.03f + 0.012f
    }

    // ---- GL 工具 ----

    private fun readRaw(resId: Int): String =
        context.resources.openRawResource(resId).use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) {
            Log.e(TAG, "SpecialGem program link 失败: ${GLES20.glGetProgramInfoLog(p)}")
        }
        GLES20.glDeleteShader(v)
        GLES20.glDeleteShader(f)
        programs.add(p)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            Log.e(TAG, "SpecialGem shader compile 失败: ${GLES20.glGetShaderInfoLog(s)}")
        }
        return s
    }

    private fun loc(prog: Int, name: String): Int =
        uniformCache.getOrPut(prog) { HashMap() }.getOrPut(name) {
            GLES20.glGetUniformLocation(prog, name)
        }

    private fun toDirectFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data)
            flip()
        }

    override fun close() {
        GLES20.glDeleteTextures(textures.size, textures, 0)
        GLES20.glDeleteBuffers(vbos.size, vbos, 0)
        GLES30.glDeleteVertexArrays(vaos.size, vaos, 0)
        if (emptyVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(emptyVao), 0)
        programs.forEach { if (it != 0) GLES20.glDeleteProgram(it) }
        programs.clear()
        uniformCache.clear()
    }
}

private fun hexLinear(rgb: Int): FloatArray = floatArrayOf(
    srgbChannelToLinear((rgb ushr 16) and 0xFF),
    srgbChannelToLinear((rgb ushr 8) and 0xFF),
    srgbChannelToLinear(rgb and 0xFF),
)

private fun srgbChannelToLinear(c: Int): Float {
    val v = c / 255f
    return if (v < 0.04045f) v * 0.07739938f else (v * 0.9478673f + 0.0521327f).pow(2.4f)
}

private fun axisAngleMat3(ax: Float, ay: Float, az: Float, angleRad: Float): FloatArray {
    val len = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(1e-6f)
    val x = ax / len; val y = ay / len; val z = az / len
    val c = cos(angleRad); val s = sin(angleRad); val ic = 1f - c
    return floatArrayOf(
        c + x * x * ic, y * x * ic + z * s, z * x * ic - y * s,
        x * y * ic - z * s, c + y * y * ic, z * y * ic + x * s,
        x * z * ic + y * s, y * z * ic - x * s, c + z * z * ic,
    )
}

private fun mulMat3(a: FloatArray, b: FloatArray): FloatArray {
    val out = FloatArray(9)
    mulMat3Into(a, b, out)
    return out
}

private fun mulMat3Into(a: FloatArray, b: FloatArray, out: FloatArray) {
    for (col in 0 until 3) {
        val c = col * 3
        val b0 = b[c]; val b1 = b[c + 1]; val b2 = b[c + 2]
        out[c] = a[0] * b0 + a[3] * b1 + a[6] * b2
        out[c + 1] = a[1] * b0 + a[4] * b1 + a[7] * b2
        out[c + 2] = a[2] * b0 + a[5] * b1 + a[8] * b2
    }
}
