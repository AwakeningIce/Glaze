package com.snuff.glaze.star.crystal

import com.snuff.glaze.data.model.RareGemType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 程序化高精度切面水晶/宝石网格与凸多面体切面方程。
 * 每个顶点携带：position(3) + faceNormal(3) + smoothNormal(3) + barycentric(3) = 12 floats。
 * 同时导出最多 32 个凸切面平面 vec4(nx, ny, nz, d)，供片元着色器做精确解析 6 次内部反射/折射追踪。
 */
class CrystalMesh(
    val vertexData: FloatArray,
    val vertexCount: Int,
    /** 长度为 MAX_PLANES * 4 的平铺数组，对应 vec4(nx, ny, nz, d)，满足 dot(n, p) <= d 为内部。 */
    val planeData: FloatArray,
    val planeCount: Int,
) {
    companion object {
        const val FLOATS_PER_VERTEX = 12
        const val MAX_PLANES = 32
    }
}

/** 每颗稀有宝石的物理光学与色彩参数。 */
data class GemOpticalProfile(
    val gem: RareGemType?,
    val title: String,
    val bodyColor: FloatArray,
    val accentColor: FloatArray,
    val ior: Float,
    val dispersion: Float,
    val absorption: Float,
    val rimStrength: Float,
    val iridescence: Float,
    val crownSides: Int,
    val crownHeight: Float,
    val tableRadius: Float,
    val pavilionDepth: Float,
)

object CrystalGeometry {

    fun profileForGem(gem: RareGemType?): GemOpticalProfile = when (gem) {
        RareGemType.OBSIDIAN -> GemOpticalProfile(
            gem = gem,
            title = "黑曜石 · 北极星",
            bodyColor = floatArrayOf(0.24f, 0.28f, 0.42f),
            accentColor = floatArrayOf(0.56f, 0.68f, 1.0f),
            ior = 1.62f,
            dispersion = 0.036f,
            absorption = 1.45f,
            rimStrength = 1.35f,
            iridescence = 0.55f,
            crownSides = 8,
            crownHeight = 0.34f,
            tableRadius = 0.56f,
            pavilionDepth = 0.88f,
        )
        RareGemType.PARAIBA -> GemOpticalProfile(
            gem = gem,
            title = "帕拉伊巴碧玺 · 天狼星",
            bodyColor = floatArrayOf(0.14f, 0.90f, 0.96f),
            accentColor = floatArrayOf(0.58f, 1.0f, 1.0f),
            ior = 1.72f,
            dispersion = 0.058f,
            absorption = 0.62f,
            rimStrength = 1.28f,
            iridescence = 0.42f,
            crownSides = 10,
            crownHeight = 0.32f,
            tableRadius = 0.52f,
            pavilionDepth = 0.94f,
        )
        RareGemType.PINK_DIAMOND -> GemOpticalProfile(
            gem = gem,
            title = "粉钻 · 织女星",
            bodyColor = floatArrayOf(0.98f, 0.56f, 0.78f),
            accentColor = floatArrayOf(1.0f, 0.82f, 0.94f),
            ior = 2.42f,
            dispersion = 0.088f,
            absorption = 0.44f,
            rimStrength = 1.48f,
            iridescence = 0.68f,
            crownSides = 10,
            crownHeight = 0.36f,
            tableRadius = 0.50f,
            pavilionDepth = 0.96f,
        )
        RareGemType.RUBY -> GemOpticalProfile(
            gem = gem,
            title = "红宝石 · 参宿四",
            bodyColor = floatArrayOf(0.94f, 0.22f, 0.32f),
            accentColor = floatArrayOf(1.0f, 0.62f, 0.66f),
            ior = 1.77f,
            dispersion = 0.048f,
            absorption = 0.92f,
            rimStrength = 1.32f,
            iridescence = 0.38f,
            crownSides = 8,
            crownHeight = 0.30f,
            tableRadius = 0.58f,
            pavilionDepth = 0.90f,
        )
        RareGemType.TANZANITE -> GemOpticalProfile(
            gem = gem,
            title = "坦桑石 · 牛郎与织女",
            bodyColor = floatArrayOf(0.42f, 0.40f, 1.0f),
            accentColor = floatArrayOf(0.76f, 0.70f, 1.0f),
            ior = 1.69f,
            dispersion = 0.062f,
            absorption = 0.76f,
            rimStrength = 1.40f,
            iridescence = 0.72f,
            crownSides = 9,
            crownHeight = 0.33f,
            tableRadius = 0.53f,
            pavilionDepth = 0.95f,
        )
        null -> GemOpticalProfile(
            gem = null,
            title = "星辉水晶",
            bodyColor = floatArrayOf(0.68f, 0.84f, 1.0f),
            accentColor = floatArrayOf(0.90f, 0.96f, 1.0f),
            ior = 2.10f,
            dispersion = 0.072f,
            absorption = 0.35f,
            rimStrength = 1.35f,
            iridescence = 0.58f,
            crownSides = 8,
            crownHeight = 0.36f,
            tableRadius = 0.48f,
            pavilionDepth = 0.92f,
        )
    }

    /** 生成标准明亮式多面切割宝石网格与精确凸切面平面数组。 */
    fun buildBrilliantGem(profile: GemOpticalProfile): CrystalMesh {
        val n = profile.crownSides.coerceIn(6, 12)
        val girdleR = 0.96f
        val girdleHalfH = 0.045f
        val tableR = profile.tableRadius * girdleR
        val crownTopY = girdleHalfH + profile.crownHeight
        val pavilionBottomY = -girdleHalfH - profile.pavilionDepth

        val tableCenter = floatArrayOf(0f, crownTopY, 0f)
        val culet = floatArrayOf(0f, pavilionBottomY, 0f)

        val tableRing = Array(n) { i ->
            val a = (i * 2.0 * PI / n + PI / n)
            floatArrayOf((cos(a) * tableR).toFloat(), crownTopY, (sin(a) * tableR).toFloat())
        }
        val girdleTop = Array(n) { i ->
            val a = (i * 2.0 * PI / n)
            floatArrayOf((cos(a) * girdleR).toFloat(), girdleHalfH, (sin(a) * girdleR).toFloat())
        }
        val girdleBot = Array(n) { i ->
            val a = (i * 2.0 * PI / n)
            floatArrayOf((cos(a) * girdleR).toFloat(), -girdleHalfH, (sin(a) * girdleR).toFloat())
        }

        val tris = ArrayList<Triple<FloatArray, FloatArray, FloatArray>>(n * 6)
        for (i in 0 until n) {
            val next = (i + 1) % n
            // 台面
            tris += Triple(tableCenter, tableRing[next], tableRing[i])
            // 冠部三角刻面（主风筝面与星形小面近似）
            tris += Triple(tableRing[i], tableRing[next], girdleTop[next])
            tris += Triple(tableRing[i], girdleTop[next], girdleTop[i])
            // 腰棱窄带
            tris += Triple(girdleTop[i], girdleTop[next], girdleBot[next])
            tris += Triple(girdleTop[i], girdleBot[next], girdleBot[i])
            // 亭部收束至底尖（确保全内反射闪亮）
            tris += Triple(girdleBot[i], girdleBot[next], culet)
        }

        return compileMeshAndPlanes(tris)
    }

    /** 生成用于奖励仪式的五芒切面星形双棱锥（简洁锋利、闪耀通透）。 */
    fun buildCutStar(): CrystalMesh {
        val points = 5
        val verts = points * 2
        val ring = Array(verts) { i ->
            val a = i * PI / points - PI / 2.0
            val r = if (i % 2 == 0) 1.0f else 0.44f
            floatArrayOf((cos(a) * r).toFloat(), (sin(a) * r).toFloat(), 0f)
        }
        val frontApex = floatArrayOf(0f, 0f, 0.42f)
        val backApex = floatArrayOf(0f, 0f, -0.42f)
        val tris = ArrayList<Triple<FloatArray, FloatArray, FloatArray>>(verts * 2)
        for (i in 0 until verts) {
            val next = (i + 1) % verts
            tris += Triple(frontApex, ring[i], ring[next])
            tris += Triple(backApex, ring[next], ring[i])
        }
        // 星形本体用近似多面宝石外包凸体做内部折射切面，确保 6 次弹射绝不穿透
        val convexRef = buildBrilliantGem(profileForGem(null))
        val built = compileMeshAndPlanes(tris, overridePlanes = convexRef.planeData to convexRef.planeCount)
        return built
    }

    private fun compileMeshAndPlanes(
        tris: List<Triple<FloatArray, FloatArray, FloatArray>>,
        overridePlanes: Pair<FloatArray, Int>? = null,
    ): CrystalMesh {
        val out = FloatArray(tris.size * 3 * CrystalMesh.FLOATS_PER_VERTEX)
        val uniquePlanes = ArrayList<FloatArray>(CrystalMesh.MAX_PLANES)

        tris.forEachIndexed { tIdx, (a, b, c) ->
            val nRaw = cross(sub(b, a), sub(c, a))
            val n = normalize(nRaw)
            // 确保法线朝外（相对于原点）
            val center = floatArrayOf((a[0] + b[0] + c[0]) / 3f, (a[1] + b[1] + c[1]) / 3f, (a[2] + b[2] + c[2]) / 3f)
            val faceN = if (dot(n, center) < 0f) floatArrayOf(-n[0], -n[1], -n[2]) else n

            if (overridePlanes == null && uniquePlanes.size < CrystalMesh.MAX_PLANES) {
                val d = dot(faceN, a)
                val exists = uniquePlanes.any { p ->
                    dot(p, faceN) > 0.992f && kotlin.math.abs(p[3] - d) < 0.015f
                }
                if (!exists && d > 0.05f) {
                    uniquePlanes += floatArrayOf(faceN[0], faceN[1], faceN[2], d)
                }
            }

            val verts = arrayOf(a, b, c)
            val bary = arrayOf(
                floatArrayOf(1f, 0f, 0f),
                floatArrayOf(0f, 1f, 0f),
                floatArrayOf(0f, 0f, 1f),
            )
            for (k in 0..2) {
                val v = verts[k]
                val smoothN = normalize(floatArrayOf(v[0] * 0.45f + faceN[0] * 0.55f, v[1] * 0.45f + faceN[1] * 0.55f, v[2] * 0.45f + faceN[2] * 0.55f))
                val o = (tIdx * 3 + k) * CrystalMesh.FLOATS_PER_VERTEX
                out[o] = v[0]; out[o + 1] = v[1]; out[o + 2] = v[2]
                out[o + 3] = faceN[0]; out[o + 4] = faceN[1]; out[o + 5] = faceN[2]
                out[o + 6] = smoothN[0]; out[o + 7] = smoothN[1]; out[o + 8] = smoothN[2]
                out[o + 9] = bary[k][0]; out[o + 10] = bary[k][1]; out[o + 11] = bary[k][2]
            }
        }

        val planeBuf = FloatArray(CrystalMesh.MAX_PLANES * 4)
        val planeCount: Int
        if (overridePlanes != null) {
            System.arraycopy(overridePlanes.first, 0, planeBuf, 0, planeBuf.size)
            planeCount = overridePlanes.second
        } else {
            planeCount = uniquePlanes.size
            uniquePlanes.forEachIndexed { idx, p ->
                planeBuf[idx * 4] = p[0]
                planeBuf[idx * 4 + 1] = p[1]
                planeBuf[idx * 4 + 2] = p[2]
                planeBuf[idx * 4 + 3] = p[3]
            }
        }

        return CrystalMesh(
            vertexData = out,
            vertexCount = tris.size * 3,
            planeData = planeBuf,
            planeCount = planeCount,
        )
    }

    private fun sub(a: FloatArray, b: FloatArray) = floatArrayOf(a[0] - b[0], a[1] - b[1], a[2] - b[2])
    private fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )
    private fun normalize(v: FloatArray): FloatArray {
        val len = sqrt((v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-8f))
        return floatArrayOf(v[0] / len, v[1] / len, v[2] / len)
    }
}
