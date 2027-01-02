package com.snuff.glaze.star.astronomy

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 观测者地理坐标（默认北京，仅本地使用，绝不上传网络）。
 */
data class ObserverLocation(
    val latitudeDeg: Double = DEFAULT_LAT_DEG,
    val longitudeDeg: Double = DEFAULT_LON_DEG,
    val isRealLocation: Boolean = false,
) {
    companion object {
        const val DEFAULT_LAT_DEG = 39.9042
        const val DEFAULT_LON_DEG = 116.4074
    }
}

/** 单个天体（太阳/月亮/行星）在当前时刻的地平坐标快照。 */
data class CelestialPosition(
    val id: String,
    val raDeg: Double,
    val decDeg: Double,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
    /** 仅太阳/月亮有意义：相对单位方向向量（x=东, y=上, z=-北）。 */
    val dirX: Float,
    val dirY: Float,
    val dirZ: Float,
)

/** 完整实时天象快照，供 GLES 3.0 渲染器直接消费。 */
data class SkyEphemerisSnapshot(
    val epochMillis: Long,
    val julianDay: Double,
    val localSiderealDeg: Double,
    val sun: CelestialPosition,
    val moon: CelestialPosition,
    /** 月相：0.0=新月, 0.25=上弦, 0.5=满月, 0.75=下弦。 */
    val moonPhase: Float,
    /** 8 大行星当前近似黄经与地平高度。 */
    val planetAltitudesDeg: Map<String, Float>,
    val planetEclipticLonDeg: Map<String, Float>,
    val observer: ObserverLocation,
)

/**
 * 离线天文星历计算器（J2000.0 低阶精密近似）。
 * 计算太阳、月球、月相、恒星时以及八大行星位置，完全离线零网络请求。
 */
object AstronomyCalculator {

    private const val DEG_TO_RAD = PI / 180.0
    private const val RAD_TO_DEG = 180.0 / PI
    private const val OBLIQUITY_DEG = 23.439291

    /** 是否有粗略定位权限。 */
    fun hasCoarseLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * 仅在用户主动授权 ACCESS_COARSE_LOCATION 后读取本地最后一次粗略位置。
     * 绝不发起网络请求或精确 GPS 轮询，无权限时安全回退北京。
     */
    @SuppressLint("MissingPermission")
    fun readLocalCoarseLocation(context: Context, enabled: Boolean): ObserverLocation {
        if (!enabled || !hasCoarseLocationPermission(context)) {
            return ObserverLocation()
        }
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return ObserverLocation()
            val providers = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            )
            val best = providers.mapNotNull { provider ->
                runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
            }.maxByOrNull { it.time }
            if (best != null) {
                ObserverLocation(
                    latitudeDeg = best.latitude.coerceIn(-89.5, 89.5),
                    longitudeDeg = best.longitude.coerceIn(-180.0, 180.0),
                    isRealLocation = true,
                )
            } else {
                ObserverLocation()
            }
        }.getOrDefault(ObserverLocation())
    }

    /** 计算指定时刻与观测地点的完整天象快照。 */
    fun computeSnapshot(
        epochMillis: Long = System.currentTimeMillis(),
        observer: ObserverLocation = ObserverLocation(),
    ): SkyEphemerisSnapshot {
        val jd = epochMillisToJulianDay(epochMillis)
        val d = jd - 2451545.0 // 距 J2000.0 的儒略日数
        val t = d / 36525.0

        // 格林尼治平均恒星时 (度)
        val gmst = normalizeDeg(
            280.46061837 + 360.98564736629 * d + 0.000387933 * t * t - (t * t * t) / 38710000.0
        )
        val lst = normalizeDeg(gmst + observer.longitudeDeg)

        // 太阳位置（黄经 -> 赤经/赤纬）
        val sunMeanLon = normalizeDeg(280.460 + 0.9856474 * d)
        val sunMeanAnom = normalizeDeg(357.528 + 0.9856003 * d)
        val sunEclLon = normalizeDeg(
            sunMeanLon + 1.915 * sin(sunMeanAnom * DEG_TO_RAD) +
                0.020 * sin(2.0 * sunMeanAnom * DEG_TO_RAD)
        )
        val eps = (OBLIQUITY_DEG - 0.0000004 * d) * DEG_TO_RAD
        val (sunRa, sunDec) = eclipticToEquatorial(sunEclLon, 0.0, eps)
        val sunPos = equatorialToHorizontal("sun", sunRa, sunDec, lst, observer.latitudeDeg)

        // 月球位置（含主要中心差与摄动项）
        val moonL0 = normalizeDeg(218.316 + 13.176396 * d)
        val moonM = normalizeDeg(134.963 + 13.064993 * d)
        val moonF = normalizeDeg(93.272 + 13.229350 * d)
        val moonEclLon = normalizeDeg(
            moonL0 + 6.289 * sin(moonM * DEG_TO_RAD) +
                1.274 * sin((2.0 * (moonL0 - sunMeanLon) - moonM) * DEG_TO_RAD) +
                0.658 * sin(2.0 * (moonL0 - sunMeanLon) * DEG_TO_RAD)
        )
        val moonEclLat = 5.128 * sin(moonF * DEG_TO_RAD)
        val (moonRa, moonDec) = eclipticToEquatorial(moonEclLon, moonEclLat, eps)
        val moonPos = equatorialToHorizontal("moon", moonRa, moonDec, lst, observer.latitudeDeg)

        // 月相角 (0=新月, 0.5=满月, 1.0=下次新月)
        val elongation = normalizeDeg(moonEclLon - sunEclLon)
        val moonPhase = (elongation / 360.0).toFloat()

        // 八大行星日心近似黄经 -> 地球相对位置
        val earthLon = normalizeDeg(sunEclLon + 180.0)
        val earthRad = 1.0 - 0.0167 * cos(sunMeanAnom * DEG_TO_RAD)
        val ex = earthRad * cos(earthLon * DEG_TO_RAD)
        val ey = earthRad * sin(earthLon * DEG_TO_RAD)

        val planetAltitudes = LinkedHashMap<String, Float>(8)
        val planetLons = LinkedHashMap<String, Float>(8)

        for (orbit in PLANET_ORBITS) {
            if (orbit.id == "earth") {
                planetAltitudes[orbit.id] = -90f
                planetLons[orbit.id] = earthLon.toFloat()
                continue
            }
            val meanLon = normalizeDeg(orbit.l0Deg + orbit.rateDegPerDay * d)
            val m = normalizeDeg(meanLon - orbit.periDeg)
            val eclLonH = normalizeDeg(
                meanLon + (2.0 * orbit.ecc * RAD_TO_DEG) * sin(m * DEG_TO_RAD)
            )
            val rH = orbit.semiMajorAu * (1.0 - orbit.ecc * cos(m * DEG_TO_RAD))
            val px = rH * cos(eclLonH * DEG_TO_RAD) - ex
            val py = rH * sin(eclLonH * DEG_TO_RAD) - ey
            val geoLon = normalizeDeg(atan2(py, px) * RAD_TO_DEG)
            val (pRa, pDec) = eclipticToEquatorial(geoLon, 0.0, eps)
            val pPos = equatorialToHorizontal(orbit.id, pRa, pDec, lst, observer.latitudeDeg)
            planetAltitudes[orbit.id] = pPos.altitudeDeg.toFloat()
            planetLons[orbit.id] = geoLon.toFloat()
        }

        return SkyEphemerisSnapshot(
            epochMillis = epochMillis,
            julianDay = jd,
            localSiderealDeg = lst,
            sun = sunPos,
            moon = moonPos,
            moonPhase = moonPhase,
            planetAltitudesDeg = planetAltitudes,
            planetEclipticLonDeg = planetLons,
            observer = observer,
        )
    }

    /** 将赤道坐标转为单位天球 3D 向量（供星表顶点着色器统一坐标系）。 */
    fun equatorialToUnitVec(raDeg: Double, decDeg: Double): FloatArray {
        val ra = raDeg * DEG_TO_RAD
        val dec = decDeg * DEG_TO_RAD
        val cosDec = cos(dec)
        return floatArrayOf(
            (cosDec * cos(ra)).toFloat(),
            sin(dec).toFloat(),
            (cosDec * sin(ra)).toFloat(),
        )
    }

    /** 赤道坐标转为当前观测者地平坐标与渲染方向向量。 */
    fun equatorialToHorizontal(
        id: String,
        raDeg: Double,
        decDeg: Double,
        lstDeg: Double,
        latDeg: Double,
    ): CelestialPosition {
        val ha = normalizeDeg(lstDeg - raDeg) * DEG_TO_RAD
        val dec = decDeg * DEG_TO_RAD
        val lat = latDeg * DEG_TO_RAD

        val sinAlt = (sin(dec) * sin(lat) + cos(dec) * cos(lat) * cos(ha)).coerceIn(-1.0, 1.0)
        val alt = asin(sinAlt)
        val cosAzNum = sin(dec) - sin(alt) * sin(lat)
        val cosAzDen = (cos(alt) * cos(lat)).let { if (kotlin.math.abs(it) < 1e-6) 1e-6 else it }
        var az = acos((cosAzNum / cosAzDen).coerceIn(-1.0, 1.0))
        if (sin(ha) > 0.0) az = 2.0 * PI - az

        val cosAlt = cos(alt)
        val dirX = (cosAlt * sin(az)).toFloat() // 东
        val dirY = sin(alt).toFloat()            // 天顶
        val dirZ = (-cosAlt * cos(az)).toFloat() // 北为 -Z（迎面望北/仰望）

        return CelestialPosition(
            id = id,
            raDeg = raDeg,
            decDeg = decDeg,
            altitudeDeg = alt * RAD_TO_DEG,
            azimuthDeg = az * RAD_TO_DEG,
            dirX = dirX,
            dirY = dirY,
            dirZ = dirZ,
        )
    }

    fun epochMillisToJulianDay(epochMillis: Long): Double =
        epochMillis / 86400000.0 + 2440587.5

    fun normalizeDeg(deg: Double): Double {
        var x = deg % 360.0
        if (x < 0.0) x += 360.0
        return x
    }

    private fun eclipticToEquatorial(lonDeg: Double, latDeg: Double, epsRad: Double): Pair<Double, Double> {
        val l = lonDeg * DEG_TO_RAD
        val b = latDeg * DEG_TO_RAD
        val sinDec = sin(b) * cos(epsRad) + cos(b) * sin(epsRad) * sin(l)
        val dec = asin(sinDec.coerceIn(-1.0, 1.0)) * RAD_TO_DEG
        val y = sin(l) * cos(epsRad) - (sin(b) / cos(b).coerceAtLeast(1e-6)) * sin(epsRad)
        val x = cos(l)
        val ra = normalizeDeg(atan2(y, x) * RAD_TO_DEG)
        return ra to dec
    }

    /** 基于太阳高度角计算夜景夜幕因子（0=白天/暮光, 1=深空午夜）。 */
    fun nightDepthFactor(sunAltDeg: Double): Float = when {
        sunAltDeg >= 6.0 -> 0.25f
        sunAltDeg >= -12.0 -> {
            val t = ((6.0 - sunAltDeg) / 18.0).toFloat().coerceIn(0f, 1f)
            0.25f + 0.75f * (t * t * (3f - 2f * t))
        }
        else -> 1.0f
    }

    /** 近似将 B-V 色指数映射为黑体辐射 RGB (0..1)。 */
    fun bvToRgb(bv: Float): Triple<Float, Float, Float> {
        val c = bv.coerceIn(-0.4f, 2.0f)
        val r = when {
            c < 0.0f -> 0.68f + (c + 0.4f) * 0.65f
            c < 0.4f -> 0.94f + c * 0.15f
            else -> 1.0f
        }
        val g = when {
            c < 0.0f -> 0.78f + (c + 0.4f) * 0.55f
            c < 0.6f -> 1.0f - (c * 0.18f)
            else -> (0.89f - (c - 0.6f) * 0.34f).coerceAtLeast(0.45f)
        }
        val b = when {
            c < 0.0f -> 1.0f
            c < 0.4f -> 1.0f - c * 0.35f
            c < 1.2f -> 0.86f - (c - 0.4f) * 0.65f
            else -> (0.34f - (c - 1.2f) * 0.18f).coerceAtLeast(0.18f)
        }
        val len = sqrt((r * r + g * g + b * b).coerceAtLeast(0.01f))
        val norm = 1.45f / len
        return Triple(
            (r * norm).coerceIn(0f, 1f),
            (g * norm).coerceIn(0f, 1f),
            (b * norm).coerceIn(0f, 1f),
        )
    }

    private data class PlanetOrbitParam(
        val id: String,
        val semiMajorAu: Double,
        val ecc: Double,
        val l0Deg: Double,
        val rateDegPerDay: Double,
        val periDeg: Double,
    )

    // J2000.0 低阶平均轨道根数（足以支撑肉眼星象与星空高度判断）
    private val PLANET_ORBITS = listOf(
        PlanetOrbitParam("mercury", 0.3871, 0.2056, 252.25, 4.092334, 77.46),
        PlanetOrbitParam("venus", 0.7233, 0.0068, 181.98, 1.602130, 131.56),
        PlanetOrbitParam("earth", 1.0000, 0.0167, 100.46, 0.985609, 102.94),
        PlanetOrbitParam("mars", 1.5237, 0.0934, 355.43, 0.524033, 336.06),
        PlanetOrbitParam("jupiter", 5.2034, 0.0489, 34.35, 0.083091, 14.33),
        PlanetOrbitParam("saturn", 9.5371, 0.0565, 50.08, 0.033459, 93.06),
        PlanetOrbitParam("uranus", 19.1913, 0.0457, 314.06, 0.011732, 173.01),
        PlanetOrbitParam("neptune", 30.0690, 0.0113, 304.35, 0.005981, 48.12),
    )
}
