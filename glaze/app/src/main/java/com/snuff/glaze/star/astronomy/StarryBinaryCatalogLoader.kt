package com.snuff.glaze.star.astronomy

import android.content.Context
import android.util.Log
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 真实 HYG 全天星表与 StarPause 二进制资产加载器。
 *
 * 严格对齐 StarPause `SSKY` v3 (`catalog/starry_sky_catalog.bin`)、
 * `M45Reflection.dat` (1024×1024 R8 11 级 mipmap) 与
 * `PACV` v2 (`catalog/planet_arrival_curves.bin`)。
 * 资产缺失时返回 null，由调用方安全回退程序化星表，绝不崩溃。
 */
object StarryBinaryCatalogLoader {

    private const val TAG = "StarryCatalogLoader"
    private const val SSKY_MAGIC = 1397967705 // "SSKY"
    private const val SSKY_VERSION = 3
    private const val PACV_MAGIC = 1346454358 // "PACV"
    private const val PACV_VERSION = 2
    const val M45_EXPECTED_BYTES = 1_398_101 // 1024^2 + 512^2 + ... + 1^2

    data class Vec3(val x: Float, val y: Float, val z: Float)

    data class CatalogStar(
        val raHours: Float,
        val decDeg: Float,
        val magnitude: Float,
        val colorIndexBV: Float,
        val size: Float,
        val hip: Int,
        val name: String? = null,
    )

    data class CatalogLink(val startIdx: Int, val endIdx: Int)

    data class CatalogConstellation(
        val abbr: String,
        val cn: String,
        val en: String,
        val stars: List<CatalogStar>,
        val links: List<CatalogLink>,
        val previewRotationDeg: Float,
        val figureStarIndices: List<Int>,
        val centerDir: Vec3,
    ) {
        /** 对应 `starpause_pack/legends/legend-<slug>.webp` 的文件名（不含路径）。 */
        val legendSlug: String
            get() = en.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
    }

    data class CatalogScatterStar(
        val x: Float,
        val y: Float,
        val z: Float,
        val size: Float,
        val revealOrder: Int,
    )

    data class BinarySkyCatalog(
        val openSkySlots: List<Vec3>,
        val ambientStars: List<CatalogStar>,
        val constellations: List<CatalogConstellation>,
        val scatterStars: List<CatalogScatterStar>,
        /** Glaze `StarConstellationCatalog` 索引 -> `constellations` 索引映射表。 */
        val glazeIndexToCatalogIndex: IntArray,
        /** `constellations` 索引 -> Glaze 索引。 */
        val catalogIndexToGlazeIndex: IntArray,
    )

    /** 单个行星抵达曲线快照（仅提取主曲线与粒子爆发所需字段）。 */
    data class PlanetArrivalCurve(
        val planetIndex: Int,
        val positionKeys: FloatArray, // N * 3
        val scaleKeys: FloatArray,    // M * 2
        val particleCountHint: Int,
    )

    @Volatile
    private var cachedCatalog: BinarySkyCatalog? = null

    /** 赤道坐标 (raHours, decDeg) -> 天球单位向量（严格对齐 StarPause `pe.c`）。 */
    fun starDirection(raHours: Float, decDeg: Float): Vec3 {
        val yaw = (-raHours * PI / 12.0).toFloat()
        val pitch = (decDeg * PI / 180.0).toFloat()
        val cp = cos(pitch)
        return Vec3(
            x = sin(yaw) * cp,
            y = sin(pitch),
            z = -cos(yaw) * cp,
        )
    }

    /** 加载并缓存 `catalog/starry_sky_catalog.bin`；缺失或损坏返回 null。 */
    fun loadCatalog(context: Context): BinarySkyCatalog? {
        cachedCatalog?.let { return it }
        val stream = StarPauseAssetLocator.openStreamOrNull(context, "catalog/starry_sky_catalog.bin")
            ?: return null
        return runCatching {
            stream.use(::parseSskyCatalog)
        }.onFailure {
            Log.w(TAG, "Failed to parse starry_sky_catalog.bin", it)
        }.getOrNull()?.also {
            cachedCatalog = it
        }
    }

    /** 读取 `catalog/M45Reflection.dat`（1024×1024 R8 11 级 mipmap 原始字节）。 */
    fun loadM45ReflectionBytes(context: Context): ByteArray? {
        val bytes = StarPauseAssetLocator.openBytesOrNull(context, "catalog/M45Reflection.dat")
            ?: return null
        if (bytes.size != M45_EXPECTED_BYTES) {
            Log.w(TAG, "Unexpected M45Reflection.dat size: ${bytes.size}")
            return null
        }
        return bytes
    }

    /** 读取并解析 `catalog/planet_arrival_curves.bin`（PACV v2）。 */
    fun loadPlanetArrivalCurves(context: Context): Array<PlanetArrivalCurve>? {
        val stream = StarPauseAssetLocator.openStreamOrNull(context, "catalog/planet_arrival_curves.bin")
            ?: return null
        return runCatching {
            stream.use(::parsePacvCurves)
        }.onFailure {
            Log.w(TAG, "Failed to parse planet_arrival_curves.bin", it)
        }.getOrNull()
    }

    private fun parseSskyCatalog(input: InputStream): BinarySkyCatalog? {
        val dis = DataInputStream(BufferedInputStream(input, 32768))
        if (dis.readInt() != SSKY_MAGIC) return null
        if (dis.readInt() != SSKY_VERSION) return null

        val slotCount = dis.readInt()
        val slots = ArrayList<Vec3>(slotCount)
        repeat(slotCount) {
            slots.add(Vec3(dis.readFloat(), dis.readFloat(), dis.readFloat()))
        }

        val ambientCount = dis.readInt()
        val ambient = ArrayList<CatalogStar>(ambientCount)
        repeat(ambientCount) {
            ambient.add(readCatalogStar(dis, extended = false))
        }

        val constCount = dis.readInt()
        val constellations = ArrayList<CatalogConstellation>(constCount)
        repeat(constCount) {
            val abbr = readUtfString(dis)
            val cn = readUtfString(dis)
            val en = readUtfString(dis)
            val starCount = dis.readInt()
            val stars = ArrayList<CatalogStar>(starCount)
            repeat(starCount) {
                stars.add(readCatalogStar(dis, extended = true))
            }
            val linkCount = dis.readInt()
            val links = ArrayList<CatalogLink>(linkCount)
            repeat(linkCount) {
                links.add(CatalogLink(dis.readInt(), dis.readInt()))
            }
            skipStringMap(dis)
            val previewCount = dis.readInt()
            if (previewCount > 0) {
                repeat(previewCount) {
                    val pathLen = dis.readInt()
                    repeat(pathLen) { dis.readInt() }
                }
            }
            val previewRot = dis.readFloat()

            // 计算参与连线的主星索引集合（按出现顺序去重）
            val figSet = LinkedHashSet<Int>(stars.size)
            for (l in links) {
                if (l.startIdx in stars.indices) figSet.add(l.startIdx)
                if (l.endIdx in stars.indices) figSet.add(l.endIdx)
            }
            val figIndices = if (figSet.isNotEmpty()) figSet.toList() else stars.indices.toList()

            var sx = 0.0
            var sy = 0.0
            var sz = 0.0
            for (idx in figIndices) {
                val d = starDirection(stars[idx].raHours, stars[idx].decDeg)
                sx += d.x
                sy += d.y
                sz += d.z
            }
            val len = sqrt(sx * sx + sy * sy + sz * sz)
            val center = if (len > 1e-6) {
                Vec3((sx / len).toFloat(), (sy / len).toFloat(), (sz / len).toFloat())
            } else {
                Vec3(0f, 0f, -1f)
            }

            constellations.add(
                CatalogConstellation(
                    abbr = abbr,
                    cn = cn,
                    en = en,
                    stars = stars,
                    links = links,
                    previewRotationDeg = previewRot,
                    figureStarIndices = figIndices,
                    centerDir = center,
                ),
            )
        }

        val scatterCount = dis.readInt()
        val scatter = ArrayList<CatalogScatterStar>(scatterCount)
        repeat(scatterCount) {
            scatter.add(
                CatalogScatterStar(
                    x = dis.readFloat(),
                    y = dis.readFloat(),
                    z = dis.readFloat(),
                    size = dis.readFloat(),
                    revealOrder = dis.readInt(),
                ),
            )
        }

        // 建立 Glaze 88 星座与 StarPause 星表的双向索引映射
        val glazeSize = StarryCatalog.CONSTELLATIONS.size
        val glazeToCat = IntArray(glazeSize) { it.coerceIn(0, (constellations.size - 1).coerceAtLeast(0)) }
        val catToGlaze = IntArray(constellations.size) { it.coerceIn(0, (glazeSize - 1).coerceAtLeast(0)) }

        val byEn = HashMap<String, Int>(constellations.size)
        val byCn = HashMap<String, Int>(constellations.size)
        constellations.forEachIndexed { idx, c ->
            byEn[normalizeName(c.en)] = idx
            byCn[c.cn.trim()] = idx
        }
        StarryCatalog.CONSTELLATIONS.forEachIndexed { gIdx, info ->
            val match = byEn[normalizeName(info.nameLatin)] ?: byCn[info.nameZh.trim()]
            if (match != null) {
                glazeToCat[gIdx] = match
                catToGlaze[match] = gIdx
            }
        }

        Log.i(
            TAG,
            "Loaded SSKY v3: ambient=${ambient.size}, constellations=${constellations.size}, scatter=${scatter.size}",
        )
        return BinarySkyCatalog(
            openSkySlots = slots,
            ambientStars = ambient,
            constellations = constellations,
            scatterStars = scatter,
            glazeIndexToCatalogIndex = glazeToCat,
            catalogIndexToGlazeIndex = catToGlaze,
        )
    }

    private fun parsePacvCurves(input: InputStream): Array<PlanetArrivalCurve>? {
        val dis = DataInputStream(BufferedInputStream(input, 16384))
        if (dis.readInt() != PACV_MAGIC) return null
        if (dis.readInt() != PACV_VERSION) return null
        val planetCount = dis.readInt()
        if (planetCount <= 0 || planetCount > 16) return null

        val result = ArrayList<PlanetArrivalCurve>(planetCount)
        for (i in 0 until planetCount) {
            val ordinal = dis.readInt()
            if (ordinal != i) return null

            val posCount = dis.readInt()
            val posArr = FloatArray(posCount * 8) // i2 = 3 -> << 3 = * 8
            for (k in posArr.indices) posArr[k] = dis.readFloat()

            val scaleCount = dis.readInt()
            val scaleArr = FloatArray(scaleCount * 4) // i3 = 2 -> << 2 = * 4
            for (k in scaleArr.indices) scaleArr[k] = dis.readFloat()

            // Optional float + kb(3 floats)
            if (dis.readUnsignedByte() != 0) dis.readFloat()
            dis.readFloat(); dis.readFloat(); dis.readFloat()

            // xa list: 14 floats + 1 u8
            val xaCount = dis.readInt()
            repeat(xaCount) {
                repeat(14) { dis.readFloat() }
                dis.readUnsignedByte()
            }
            // Optional wp (2 floats)
            if (dis.readUnsignedByte() != 0) {
                dis.readFloat(); dis.readFloat()
            }
            // nb list: 2 floats
            val nbCount = dis.readInt()
            repeat(nbCount) {
                dis.readFloat(); dis.readFloat()
            }
            // Optional cb (4 floats)
            if (dis.readUnsignedByte() != 0) {
                repeat(4) { dis.readFloat() }
            }
            // Optional wp2 (2 floats)
            if (dis.readUnsignedByte() != 0) {
                dis.readFloat(); dis.readFloat()
            }
            // db list: n * 7 floats
            val dbCount = dis.readInt()
            if (dbCount > 0) {
                repeat(dbCount * 7) { dis.readFloat() }
            }
            // ub list: m * (len * 4 floats)
            val ubCount = dis.readInt()
            repeat(ubCount) {
                val len = dis.readInt()
                repeat(len * 4) { dis.readFloat() }
            }
            // bb list: 14 floats + u8 flags + optional (6 floats) + optional (5 floats)
            val bbCount = dis.readInt()
            repeat(bbCount) {
                repeat(14) { dis.readFloat() }
                val flags = dis.readUnsignedByte()
                if ((flags and 2) != 0) repeat(6) { dis.readFloat() }
                if ((flags and 4) != 0) repeat(5) { dis.readFloat() }
            }

            result.add(
                PlanetArrivalCurve(
                    planetIndex = ordinal,
                    positionKeys = posArr,
                    scaleKeys = scaleArr,
                    particleCountHint = (xaCount * 12 + bbCount * 6).coerceIn(64, 240),
                ),
            )
        }
        Log.i(TAG, "Loaded PACV v2: planets=${result.size}")
        return result.toTypedArray()
    }

    private fun readCatalogStar(dis: DataInputStream, extended: Boolean): CatalogStar {
        val ra = dis.readFloat()
        val dec = dis.readFloat()
        val mag = dis.readFloat()
        val bv = dis.readFloat()
        val size = dis.readFloat()
        val hip = dis.readInt()
        if (!extended) {
            return CatalogStar(ra, dec, mag, bv, size, hip)
        }
        val name = readNullableUtfString(dis)
        skipStringMap(dis)
        readNullableUtfString(dis) // bayer
        dis.readInt()              // flamsteed (-1 if null)
        readNullableUtfString(dis) // designationConstellation
        return CatalogStar(ra, dec, mag, bv, size, hip, name)
    }

    private fun skipStringMap(dis: DataInputStream) {
        val count = dis.readInt()
        if (count <= 0) return
        repeat(count) {
            skipUtfString(dis)
            skipUtfString(dis)
        }
    }

    private fun readUtfString(dis: DataInputStream): String {
        val len = dis.readInt()
        if (len <= 0) return ""
        val bytes = ByteArray(len)
        dis.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private fun readNullableUtfString(dis: DataInputStream): String? {
        val len = dis.readInt()
        if (len < 0) return null
        if (len == 0) return ""
        val bytes = ByteArray(len)
        dis.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private fun skipUtfString(dis: DataInputStream) {
        val len = dis.readInt()
        if (len <= 0) return
        var remaining = len.toLong()
        while (remaining > 0) {
            val skipped = dis.skip(remaining)
            if (skipped <= 0) {
                dis.readByte()
                remaining -= 1
            } else {
                remaining -= skipped
            }
        }
    }

    private fun normalizeName(raw: String): String =
        raw.lowercase()
            .replace("ö", "o")
            .replace(Regex("[^a-z0-9]"), "")
}
