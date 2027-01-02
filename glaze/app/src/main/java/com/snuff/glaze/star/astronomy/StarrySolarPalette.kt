package com.snuff.glaze.star.astronomy

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 星空天时显示模式。
 * 默认 [REALTIME] 遵循真实昼夜与离线天文星历；
 * [DAY] / [DUSK] / [NIGHT] 用于一键预览晴日、暮霞与深夜深空银河极光。
 */
enum class SkyTimeMode(val label: String) {
    REALTIME("实时"),
    DAY("晴日"),
    DUSK("暮霞"),
    NIGHT("深空"),
    ;

    fun next(): SkyTimeMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

/**
 * 1:1 对齐 StarPause `i8.java` + `j6.H(z)` + `solar/d0.java` 的环境配置与太阳/月亮 uniform 集合。
 */
class StarryEnvironmentState {
    // 28 个环境与极光 vec4（用于 configuration.* 与 outerConfig.*）
    val fields = HashMap<String, FloatArray>(36)
    val outerFields = HashMap<String, FloatArray>(32)

    // Bloom: x=strength, y=threshold, z=knee, w=radius
    val bloom = FloatArray(4)

    // 3x3 色彩分级矩阵（按行）
    val gradeRed = FloatArray(3)
    val gradeGreen = FloatArray(3)
    val gradeBlue = FloatArray(3)

    // 10 个 solar* vec4
    val solarDisc = FloatArray(4)
    val solarSkySun = FloatArray(4)
    val solarLight = FloatArray(4)
    val solarAir = FloatArray(4)
    val solarMoonDisc = FloatArray(4)
    val solarMoonLight = FloatArray(4)
    val solarLunarLimb = FloatArray(4)
    val solarSkyBlend = FloatArray(4)
    val solarShadows = FloatArray(4)
    val solarSea = FloatArray(4)

    var daylightFactor: Float = 0f
    var gradingStrength: Float = 0f
    var auroraActive: Boolean = true
    var moonPhase: Float = 0.25f

    companion object {
        private val INTERP_KEYS = arrayOf(
            "skyZenith", "skyMid", "skyHorizon", "skyGlow",
            "oceanA", "waterColor", "lightColor", "light", "shininess", "fog",
            "auroraGlobalA", "auroraGlobalB",
            "auroraLayer1A", "auroraLayer1B", "auroraLayer1Bottom", "auroraLayer1Mid", "auroraLayer1Top",
            "auroraLayer2A", "auroraLayer2B", "auroraLayer2Bottom", "auroraLayer2Mid", "auroraLayer2Top",
            "auroraLayer3A", "auroraLayer3B", "auroraLayer3Bottom", "auroraLayer3Mid", "auroraLayer3Top",
        )

        private val NIGHT_BASE = buildPreset(isLight = false)
        private val DAY_BASE = buildPreset(isLight = true)
        private val NIGHT_GRADE = buildColorMatrix(isLight = false)
        private val DAY_GRADE = buildColorMatrix(isLight = true)

        private fun linearize1(v: Float): Float =
            if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()

        /** 严格复刻 StarPause `j6.v(int)`：双重 sRGB → linear（匹配 web() 色彩空间）。 */
        private fun webColor(rgb: Int): FloatArray {
            val r = linearize1(linearize1(((rgb shr 16) and 0xFF) / 255f))
            val g = linearize1(linearize1(((rgb shr 8) and 0xFF) / 255f))
            val b = linearize1(linearize1((rgb and 0xFF) / 255f))
            return floatArrayOf(r, g, b, 1f)
        }

        private fun degToRad(deg: Float): Float = (deg * PI / 180.0).toFloat()

        private fun buildColorMatrix(isLight: Boolean): Array<FloatArray> {
            if (!isLight) {
                return arrayOf(
                    floatArrayOf(1f, 0f, 0f),
                    floatArrayOf(0f, 1f, 0f),
                    floatArrayOf(0f, 0f, 1f),
                )
            }
            val angle = degToRad(-5f)
            val c = cos(angle)
            val s = sin(angle)
            val gTerm = 0.7152f - c * 0.7152f
            val gSin = s * 0.7152f
            val bTerm = 0.0722f - c * 0.0722f
            val rTerm = 0.2126f - c * 0.2126f
            val rot = arrayOf(
                floatArrayOf(c * 0.7874f + 0.2126f - s * 0.2126f, gTerm - gSin, s * 0.9278f + bTerm),
                floatArrayOf(0.143f * s + rTerm, 0.14f * s + 0.2848f * c + 0.7152f, bTerm - 0.283f * s),
                floatArrayOf(rTerm - s * 0.7874f, gTerm + gSin, s * 0.0722f + c * 0.9278f + 0.0722f),
            )
            val lum = floatArrayOf(0.2126f, 0.7152f, 0.0722f)
            return Array(3) { r ->
                FloatArray(3) { col ->
                    rot[r][col] * 1.55f + lum[col] * -0.55f
                }
            }
        }

        private data class PresetData(
            val fields: Map<String, FloatArray>,
            val bloom: FloatArray,
        )

        private fun addAuroraLayer(
            map: MutableMap<String, FloatArray>,
            idx: Int,
            amp: Float,
            angleDeg: Float,
            bottomDeg: Float,
            height: Float,
            spanDeg: Float,
            borderJitter: Float,
            borderPeriod: Float,
            midPos: Float,
            radius: Float,
            bottomRgb: Int,
            midRgb: Int,
            topRgb: Int,
        ) {
            val prefix = "auroraLayer$idx"
            val aRad = degToRad(angleDeg)
            map["${prefix}A"] = floatArrayOf(amp, cos(aRad), sin(aRad), height)
            map["${prefix}B"] = floatArrayOf(spanDeg / 360f, borderJitter, borderPeriod, midPos)
            val bottom = webColor(bottomRgb)
            bottom[3] = kotlin.math.tan(degToRad(bottomDeg)) * radius
            map["${prefix}Bottom"] = bottom
            map["${prefix}Mid"] = webColor(midRgb)
            map["${prefix}Top"] = webColor(topRgb)
        }

        private fun buildPreset(isLight: Boolean): PresetData {
            val m = LinkedHashMap<String, FloatArray>(36)
            val zenith = webColor(if (isLight) 10793441 else 2304876)
            zenith[3] = if (isLight) 0.75f else 1.0f
            m["skyZenith"] = zenith
            m["skyMid"] = webColor(if (isLight) 11517416 else 4146061)
            m["skyHorizon"] = webColor(if (isLight) 14342896 else 5722537)
            m["skyGlow"] = webColor(if (isLight) 15327217 else 10916338)
            m["skyAboveHorizon"] = if (isLight) webColor(13685745) else floatArrayOf(0f, 0f, 0f, 0f)

            m["auroraGlobalA"] = if (isLight) {
                floatArrayOf(3.0f, 0.7f, 60f, 0.048f)
            } else {
                floatArrayOf(1.2f, 1.85f, 48f, 0.066f)
            }
            m["auroraGlobalB"] = if (isLight) floatArrayOf(4.6f, 0f, 0f, 0f) else floatArrayOf(6.5f, 1f, 0f, 0f)

            addAuroraLayer(
                m, 1,
                amp = if (isLight) 1.35f else 1.4f,
                angleDeg = 145f, bottomDeg = -8f, height = 180f,
                spanDeg = 149f, borderJitter = 0f, borderPeriod = 5f, midPos = 0.27f, radius = 320f,
                bottomRgb = 3735501, midRgb = 6922731, topRgb = 9069567,
            )
            addAuroraLayer(
                m, 2,
                amp = 0.15f,
                angleDeg = 15f, bottomDeg = 9f, height = 450f,
                spanDeg = 360f, borderJitter = 0.61f, borderPeriod = 10f, midPos = 0.66f, radius = 430f,
                bottomRgb = if (isLight) 3732223 else 3735501,
                midRgb = if (isLight) 7334883 else 6922731,
                topRgb = if (isLight) 6422495 else 9069567,
            )
            addAuroraLayer(
                m, 3,
                amp = if (isLight) 0.5f else 0.65f,
                angleDeg = 52f, bottomDeg = -4f, height = 382.5f,
                spanDeg = 360f, borderJitter = 0f, borderPeriod = 5f, midPos = 0.18f, radius = 560f,
                bottomRgb = if (isLight) 16760888 else 3735501,
                midRgb = if (isLight) 15440751 else 6922731,
                topRgb = if (isLight) 16736609 else 9069567,
            )

            m["oceanA"] = floatArrayOf(1.0f, if (isLight) 7.5f else 6.1f, if (isLight) 0.47f else 1.0f, 5.0f)
            m["waterColor"] = webColor(if (isLight) 5209776 else 1317450)
            m["lightColor"] = webColor(if (isLight) 15397887 else 6051471)

            val az = degToRad(210f)
            val el = degToRad(if (isLight) 40f else 45f)
            m["light"] = floatArrayOf(
                cos(el) * cos(az),
                sin(el),
                if (isLight) 0.66f else 0.5f,
                if (isLight) 0.0f else 0.62f,
            )
            m["shininess"] = floatArrayOf(if (isLight) 90f else 80f, cos(el) * sin(az), 0f, 0f)
            m["wave1"] = floatArrayOf(0.05f, 0.5f, 0.075f, 0f)
            m["wave2"] = floatArrayOf(0.4f, 0.0f, 0.45f, 0f)
            m["wave3"] = floatArrayOf(0.8f, 0.11f, 0.45f, 0f)
            m["fog"] = floatArrayOf(0f, 0f, 0f, 0f)

            val bloom = if (isLight) {
                floatArrayOf(0.65f, 0.75f, 0.30f, 0.60f)
            } else {
                floatArrayOf(0.95f, 0.45f, 0.25f, 0.70f)
            }
            return PresetData(m, bloom)
        }

        private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        private fun norm3(x: Float, y: Float, z: Float): FloatArray {
            val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
            return floatArrayOf(x / len, y / len, z / len)
        }

        private fun wrapMinutes(m: Double): Double {
            val r = m % 1440.0
            return if (r < 0.0) r + 1440.0 else r
        }

        /** 按原版 `solar/q.java` 轨迹计算合成太阳/月亮方向向量（俯仰舒适、正对镜头前方略偏东）。 */
        private fun syntheticOrbitDir(minutesOfDay: Double, sunriseMin: Double, daylightMin: Double, maxHeightDeg: Double, headingRad: Double): FloatArray {
            val d3 = (daylightMin * PI) / 1440.0
            val mid = wrapMinutes(sunriseMin + daylightMin * 0.5)
            val dQ = ((wrapMinutes(minutesOfDay) - mid) * PI) / 720.0
            val dSin = sin(dQ) * ((PI * 0.5 - d3) / sin(d3)) + dQ
            val d4 = (maxHeightDeg * PI) / 180.0
            val vx = -sin(dSin)
            val vz = cos(d4) * cos(dSin)
            return norm3(
                (cos(headingRad) * vz + sin(headingRad) * vx).toFloat(),
                (cos(dSin) * sin(d4)).toFloat(),
                (sin(headingRad) * vz - cos(headingRad) * vx).toFloat(),
            )
        }
    }

    init {
        for ((k, v) in NIGHT_BASE.fields) {
            fields[k] = v.copyOf()
            if (k in INTERP_KEYS || k == "skyAboveHorizon") {
                outerFields[k] = v.copyOf()
            }
        }
        NIGHT_BASE.bloom.copyInto(bloom)
        gradeRed[0] = 1f; gradeGreen[1] = 1f; gradeBlue[2] = 1f
    }

    /** 根据当前天时模式与天文星历快照，更新全部环境/极光/太阳/月亮 uniform。 */
    fun update(mode: SkyTimeMode, ephemeris: SkyEphemerisSnapshot, cameraYawRad: Float) {
        val sunDir: FloatArray
        val moonDir: FloatArray
        val phase: Float
        val isRealOverride = mode != SkyTimeMode.REALTIME

        val twilight: Float
        when (mode) {
            SkyTimeMode.DAY -> {
                val sunYaw = (cameraYawRad + 0.22f).toDouble()
                val sunEl = 0.34
                sunDir = norm3(
                    (sin(sunYaw) * cos(sunEl)).toFloat(),
                    sin(sunEl).toFloat(),
                    (-cos(sunYaw) * cos(sunEl)).toFloat(),
                )
                moonDir = norm3(-sunDir[0], -0.45f, -sunDir[2])
                phase = 0.25f
                twilight = 0f
            }
            SkyTimeMode.DUSK -> {
                // 日落金霞：太阳位于镜头正前方略偏右地平线之上，与水面碎金完美同框
                val sunYaw = (cameraYawRad + 0.08f).toDouble()
                val sunEl = 0.036
                sunDir = norm3(
                    (sin(sunYaw) * cos(sunEl)).toFloat(),
                    sin(sunEl).toFloat(),
                    (-cos(sunYaw) * cos(sunEl)).toFloat(),
                )
                val moonYaw = (cameraYawRad + 0.55f).toDouble()
                moonDir = norm3(
                    (sin(moonYaw) * 0.94).toFloat(),
                    0.34f,
                    (-cos(moonYaw) * 0.94).toFloat(),
                )
                phase = 0.34f
                twilight = 0.95f
            }
            SkyTimeMode.NIGHT -> {
                sunDir = norm3(sin(cameraYawRad.toDouble()).toFloat(), -0.55f, -cos(cameraYawRad.toDouble()).toFloat())
                val moonYaw = (cameraYawRad - 0.24f).toDouble()
                val moonEl = 0.34
                moonDir = norm3(
                    (sin(moonYaw) * cos(moonEl)).toFloat(),
                    sin(moonEl).toFloat(),
                    (-cos(moonYaw) * cos(moonEl)).toFloat(),
                )
                phase = 0.42f
                twilight = 0f
            }
            SkyTimeMode.REALTIME -> {
                sunDir = norm3(ephemeris.sun.dirX, ephemeris.sun.dirY, ephemeris.sun.dirZ)
                moonDir = norm3(ephemeris.moon.dirX, ephemeris.moon.dirY, ephemeris.moon.dirZ)
                phase = ephemeris.moonPhase
                val sy = sunDir[1]
                twilight = smoothstep(-0.24f, -0.012f, sy) * (1f - smoothstep(0.025f, 0.37f, sy))
            }
        }

        val sunY = sunDir[1]
        val dayMix = smoothstep(-0.08f, 0.14f, sunY)
        val outerDayMix = smoothstep(-0.02f, 0.18f, sunY)
        val starsVis = when (mode) {
            SkyTimeMode.DAY -> 0.10f
            SkyTimeMode.DUSK -> 0.62f
            SkyTimeMode.NIGHT -> 1.0f
            SkyTimeMode.REALTIME -> 1f - smoothstep(-0.04f, 0.14f, sunY) * 0.92f
        }
        val auroraGain = when (mode) {
            SkyTimeMode.DAY -> 0.12f
            SkyTimeMode.DUSK -> 0.52f
            SkyTimeMode.NIGHT -> 1.0f
            SkyTimeMode.REALTIME -> 1f - smoothstep(-0.02f, 0.16f, sunY) * 0.85f
        }

        val sunDiameterDeg = if (mode == SkyTimeMode.DUSK) 1.7f else 1.3f
        val sunChord = (sin((sunDiameterDeg * PI) / 720.0) * 2.0).toFloat()
        val moonChord = (sin((1.35 * PI) / 720.0) * 2.0).toFloat()
        val illuminated = (0.5 * (1.0 - cos(phase * 2.0 * PI))).toFloat()
        val moonShow = when (mode) {
            SkyTimeMode.DAY -> 0.08f
            SkyTimeMode.DUSK -> 0.70f
            SkyTimeMode.NIGHT -> 1.0f
            SkyTimeMode.REALTIME -> smoothstep(-0.06f, 0.08f, moonDir[1])
        }

        // 填充 10 个 solar* uniform
        solarDisc[0] = sunDir[0]; solarDisc[1] = sunDir[1]; solarDisc[2] = sunDir[2]; solarDisc[3] = sunChord
        solarSkySun[0] = sunDir[0]; solarSkySun[1] = sunDir[1]; solarSkySun[2] = sunDir[2]
        solarSkySun[3] = if (isRealOverride && mode == SkyTimeMode.NIGHT) 0f else smoothstep(-0.05f, 0.02f, sunY)

        solarLight[0] = 2.5f  // radiance
        solarLight[1] = 0.42f // corona
        solarLight[2] = 1.15f // spread
        solarLight[3] = 0.84f // warmth

        solarAir[0] = 1.0f          // twilight strength
        solarAir[1] = auroraGain    // aurora gain
        solarAir[2] = starsVis      // star visibility multiplier during daytime
        solarAir[3] = 1.45f         // atmospheric reach

        solarMoonDisc[0] = moonDir[0]; solarMoonDisc[1] = moonDir[1]; solarMoonDisc[2] = moonDir[2]; solarMoonDisc[3] = moonChord
        solarMoonLight[0] = phase
        solarMoonLight[1] = 1.0f
        solarMoonLight[2] = 0.88f
        solarMoonLight[3] = if (mode == SkyTimeMode.NIGHT) illuminated.coerceAtLeast(0.55f) else illuminated

        solarLunarLimb[0] = 0f; solarLunarLimb[1] = 0f; solarLunarLimb[2] = 0f; solarLunarLimb[3] = moonShow

        // twilightSector 着色权重
        val twilightTint = if (mode == SkyTimeMode.DUSK) {
            0.85f
        } else {
            (smoothstep(-0.20f, -0.02f, sunY) * (1f - smoothstep(0.06f, 0.24f, sunY)) * 0.82f).coerceIn(0f, 1f)
        }
        solarSkyBlend[0] = twilightTint
        solarSkyBlend[1] = if (mode == SkyTimeMode.DUSK) 0.22f else dayMix * 0.88f
        solarSkyBlend[2] = outerDayMix
        solarSkyBlend[3] = 0.43f

        solarShadows[0] = 0.50f // wave shade
        solarShadows[1] = 0.0f  // companion shadow off in P2-2
        solarShadows[2] = 0.75f
        solarShadows[3] = 2.0f

        solarSea[0] = 1.36f // reflection
        solarSea[1] = when (mode) {
            SkyTimeMode.DUSK -> 0.95f
            SkyTimeMode.DAY -> 0.85f
            SkyTimeMode.NIGHT -> 0.75f
            SkyTimeMode.REALTIME -> 0.78f
        }
        solarSea[2] = dayMix
        solarSea[3] = twilight

        daylightFactor = dayMix
        gradingStrength = dayMix
        auroraActive = auroraGain > 0.05f
        moonPhase = phase

        // 插值主环境与外圈调色板
        interpolatePreset(dayMix, auroraGain, fields)
        interpolatePreset(outerDayMix, auroraGain, outerFields)

        // Bloom 与色彩分级矩阵
        for (i in 0 until 4) {
            bloom[i] = NIGHT_BASE.bloom[i] * (1f - dayMix) + DAY_BASE.bloom[i] * dayMix
        }
        for (i in 0 until 3) {
            gradeRed[i] = NIGHT_GRADE[0][i] * (1f - dayMix) + DAY_GRADE[0][i] * dayMix
            gradeGreen[i] = NIGHT_GRADE[1][i] * (1f - dayMix) + DAY_GRADE[1][i] * dayMix
            gradeBlue[i] = NIGHT_GRADE[2][i] * (1f - dayMix) + DAY_GRADE[2][i] * dayMix
        }
    }

    private fun interpolatePreset(t: Float, auroraGain: Float, target: MutableMap<String, FloatArray>) {
        val clamped = t.coerceIn(0f, 1f)
        val inv = 1f - clamped
        for (key in INTERP_KEYS) {
            val a = NIGHT_BASE.fields[key] ?: continue
            val b = DAY_BASE.fields[key] ?: continue
            val dst = target.getOrPut(key) { FloatArray(4) }
            dst[0] = a[0] * inv + b[0] * clamped
            dst[1] = a[1] * inv + b[1] * clamped
            dst[2] = a[2] * inv + b[2] * clamped
            dst[3] = a[3] * inv + b[3] * clamped
        }
        val above = DAY_BASE.fields["skyAboveHorizon"]!!
        val dstAbove = target.getOrPut("skyAboveHorizon") { FloatArray(4) }
        dstAbove[0] = above[0]
        dstAbove[1] = above[1]
        dstAbove[2] = above[2]
        dstAbove[3] = clamped

        val nightAg = NIGHT_BASE.fields["auroraGlobalA"]!!
        val ag = target["auroraGlobalA"] ?: return
        ag[0] *= auroraGain
        ag[1] = nightAg[1]
        ag[2] = nightAg[2]
    }
}
