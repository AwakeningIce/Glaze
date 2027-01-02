package com.snuff.glaze.star.badge

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.InflaterInputStream
import kotlin.math.max
import kotlin.math.min

/** 单个 3D 徽章子网格与其 PBR 材质属性。 */
class BadgeSubMeshData(
    val name: String,
    val vertices: FloatBuffer,
    val vertexCount: Int,
    val center: FloatArray,
    val lightingLayer: Int,
    val isGlass: Boolean,
    val isGem: Boolean,
    val dualLayer: Boolean,
    val highlightMode: Int,
    val highlightLimit: Float,
)

/** 完整加载后的单枚 3D `.mesh` PBR 徽章数据。 */
class Badge3DModelData(
    val requiredDays: Int,
    val subMeshes: List<BadgeSubMeshData>,
    val layerCount: Int,
    val lightingChartBytes: ByteBuffer,
    val boundsCenter: FloatArray,
    val boundsScale: Float,
    /** 仅 360 天时间之冠启用：宝石 `__2` 包围盒 `(minXYZ, maxXYZ)`。 */
    val gemBoundsMin: FloatArray?,
    val gemBoundsMax: FloatArray?,
)

/**
 * StarPause `badges/` 高精资产加载器：
 * 1. `loadStaticBadgeBitmap`：解压 512×512 预乘 HDR `.rgba.z`（保留 RGB > Alpha 超亮高光）；
 * 2. `loadBadge3DModel`：解析 `.mesh`（魔数 `826430278`）、`materials.json` 与 `lighting/<days>.rgba.z`；
 * 3. `loadGoldTexture`：加载 360 天时间之冠专用 `gold_facets/normals/sparkle.webp`。
 */
object BadgeAssetLoader {
    private const val TAG = "GlazeBadge"
    private const val MESH_MAGIC = 826430278
    private const val STATIC_BADGE_SIZE = 512
    private const val STATIC_BADGE_BYTES = STATIC_BADGE_SIZE * STATIC_BADGE_SIZE * 4 // 1_048_576
    const val LIGHTING_WIDTH = 256
    const val LIGHTING_HEIGHT = 128
    private const val LIGHTING_LAYER_BYTES = LIGHTING_WIDTH * LIGHTING_HEIGHT * 4 // 131_072

    private val staticCache = ConcurrentHashMap<String, Bitmap>()

    /** 探测某个里程碑的 3D 模型资产是否齐全。 */
    fun has3DModelAssets(context: Context, requiredDays: Int): Boolean =
        StarPauseAssetLocator.exists(context, "badges/$requiredDays.mesh") &&
            StarPauseAssetLocator.exists(context, "badges/materials.json") &&
            StarPauseAssetLocator.exists(context, "badges/lighting/$requiredDays.rgba.z")

    /**
     * 加载并缓存列表用 512×512 HDR 静态玻璃徽章位图。
     * 严禁经过 `BitmapFactory` 或 `setPixels`，直接 `copyPixelsFromBuffer` 保留 RGB > Alpha 超亮高光。
     */
    fun loadStaticBadgeBitmap(
        context: Context,
        requiredDays: Int,
        useClassic: Boolean = false,
    ): Bitmap? {
        val key = if (useClassic && requiredDays in setOf(3, 7, 21, 60, 180)) {
            "classic-$requiredDays"
        } else {
            requiredDays.toString()
        }
        staticCache[key]?.takeIf { !it.isRecycled }?.let { return it }

        val compressed = StarPauseAssetLocator.openBytesOrNull(context, "badges/static/$key.rgba.z")
            ?: return null
        val decoded = runCatching {
            InflaterInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
        }.onFailure {
            Log.e(TAG, "解压静态徽章 $key 失败", it)
        }.getOrNull() ?: return null

        if (decoded.size != STATIC_BADGE_BYTES) {
            Log.e(TAG, "静态徽章 $key 字节长度异常: ${decoded.size}")
            return null
        }

        val bitmap = runCatching {
            Bitmap.createBitmap(STATIC_BADGE_SIZE, STATIC_BADGE_SIZE, Bitmap.Config.ARGB_8888).apply {
                copyPixelsFromBuffer(ByteBuffer.wrap(decoded))
                isPremultiplied = true
                prepareToDraw()
            }
        }.onFailure {
            Log.e(TAG, "构建静态徽章位图 $key 失败", it)
        }.getOrNull() ?: return null

        staticCache.putIfAbsent(key, bitmap)?.let { existing ->
            bitmap.recycle()
            return existing
        }
        return bitmap
    }

    /** 加载单枚徽章的 3D `.mesh` + `materials.json` + `lighting/<days>.rgba.z`。 */
    fun loadBadge3DModel(context: Context, requiredDays: Int): Badge3DModelData? {
        val meshBytes = StarPauseAssetLocator.openBytesOrNull(context, "badges/$requiredDays.mesh") ?: return null
        val materialsText = StarPauseAssetLocator.openTextOrNull(context, "badges/materials.json") ?: return null
        val lightingCompressed = StarPauseAssetLocator.openBytesOrNull(context, "badges/lighting/$requiredDays.rgba.z")
            ?: return null

        return runCatching {
            parseBadge3DModel(requiredDays, meshBytes, materialsText, lightingCompressed)
        }.onFailure {
            Log.e(TAG, "加载 3D 徽章模型 $requiredDays 失败", it)
        }.getOrNull()
    }

    /** 加载 360 天时间之冠专用 `.webp` 贴图（如 `gold_facets`）。 */
    fun loadGoldTexture(context: Context, name: String): Bitmap? =
        StarPauseAssetLocator.openStreamOrNull(context, "badges/$name.webp")?.use { input ->
            runCatching { BitmapFactory.decodeStream(input) }.getOrNull()
        }

    private fun parseBadge3DModel(
        requiredDays: Int,
        meshBytes: ByteArray,
        materialsText: String,
        lightingCompressed: ByteArray,
    ): Badge3DModelData {
        val buf = ByteBuffer.wrap(meshBytes).order(ByteOrder.LITTLE_ENDIAN)
        require(buf.remaining() >= 8 && buf.getInt() == MESH_MAGIC) { "无效的徽章 .mesh 魔数" }
        val subCount = buf.getInt()
        require(subCount in 1..64) { "异常的徽章子网格数量: $subCount" }

        data class RawSubMesh(
            val name: String,
            val buffer: FloatBuffer,
            val vertexCount: Int,
            val center: FloatArray,
            val min: FloatArray,
            val max: FloatArray,
        )

        val rawSubs = ArrayList<RawSubMesh>(subCount)
        val totalMin = floatArrayOf(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        val totalMax = floatArrayOf(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY)

        for (s in 0 until subCount) {
            val nameLen = buf.getInt()
            require(nameLen in 1..256 && nameLen <= buf.remaining()) { "子网格名称长度异常" }
            val nameBytes = ByteArray(nameLen)
            buf.get(nameBytes)
            val name = String(nameBytes, Charsets.UTF_8)

            val vertCount = buf.getInt()
            require(vertCount in 3..1_000_000 && vertCount % 3 == 0) { "子网格顶点数异常: $vertCount" }
            val byteLen = vertCount shl 5 // 32 bytes per vertex (8 floats)
            require(byteLen <= buf.remaining()) { "子网格顶点数据截断: $name" }

            val floatLen = vertCount shl 3
            val floats = FloatArray(floatLen)
            buf.asFloatBuffer().get(floats)
            buf.position(buf.position() + byteLen)

            val center = FloatArray(3)
            val subMin = floatArrayOf(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            val subMax = floatArrayOf(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY)
            val invCount = 1f / vertCount
            var i = 0
            while (i < floatLen) {
                val x = floats[i]
                val y = floats[i + 1]
                val z = floats[i + 2]
                center[0] += x * invCount
                center[1] += y * invCount
                center[2] += z * invCount
                subMin[0] = min(subMin[0], x); subMax[0] = max(subMax[0], x)
                subMin[1] = min(subMin[1], y); subMax[1] = max(subMax[1], y)
                subMin[2] = min(subMin[2], z); subMax[2] = max(subMax[2], z)
                i += 8
            }
            for (k in 0..2) {
                totalMin[k] = min(totalMin[k], subMin[k])
                totalMax[k] = max(totalMax[k], subMax[k])
            }
            val direct = ByteBuffer.allocateDirect(byteLen).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(floats)
                rewind()
            }
            rawSubs.add(RawSubMesh(name, direct, vertCount, center, subMin, subMax))
        }

        // 解析 materials.json 材质映射并生成保序去重纹理层索引
        val rootJson = JSONObject(materialsText)
        val mappingJson = rootJson.getJSONObject("mapping").getJSONObject(requiredDays.toString())
        val materialsJson = rootJson.getJSONObject("materials")

        val layerNames = ArrayList<String>()
        val seenMat = HashSet<String>()
        for (sub in rawSubs) {
            val matKey = mappingJson.optString(sub.name, sub.name)
            if (seenMat.add(matKey)) {
                val matObj = materialsJson.optJSONObject(matKey)
                layerNames.add(matKey)
                if (matObj?.optString("kind") == "Gem") {
                    layerNames.add("$matKey.gray")
                }
            }
        }

        val lightingBytes = InflaterInputStream(ByteArrayInputStream(lightingCompressed)).use { it.readBytes() }
        val expectedBytes = layerNames.size * LIGHTING_LAYER_BYTES
        require(lightingBytes.size == expectedBytes) {
            "徽章光照图 $requiredDays 字节长度不匹配: actual=${lightingBytes.size}, expected=$expectedBytes"
        }
        val lightingBuf = ByteBuffer.allocateDirect(lightingBytes.size).order(ByteOrder.nativeOrder()).apply {
            put(lightingBytes)
            rewind()
        }

        val subMeshes = rawSubs.map { sub ->
            val matKey = mappingJson.optString(sub.name, sub.name)
            val matObj = materialsJson.optJSONObject(matKey)
            val kind = matObj?.optString("kind")
            val hlObj = matObj?.optJSONObject("highlightLimit")
            val hlMode = when (hlObj?.optString("mode")) {
                "perChannel" -> 1
                "whiteExcess" -> 2
                else -> 0
            }
            val hlLimit = hlObj?.optDouble("value", 0.0)?.toFloat() ?: 0f
            BadgeSubMeshData(
                name = sub.name,
                vertices = sub.buffer,
                vertexCount = sub.vertexCount,
                center = sub.center,
                lightingLayer = layerNames.indexOf(matKey).coerceAtLeast(0),
                isGlass = kind == "Glass",
                isGem = kind == "Gem",
                dualLayer = matObj?.optBoolean("dualLayer", false) == true,
                highlightMode = hlMode,
                highlightLimit = hlLimit,
            )
        }

        val boundsCenter = floatArrayOf(
            (totalMin[0] + totalMax[0]) * 0.5f,
            (totalMin[1] + totalMax[1]) * 0.5f,
            (totalMin[2] + totalMax[2]) * 0.5f,
        )
        val span = max(
            totalMax[0] - totalMin[0],
            max(totalMax[1] - totalMin[1], totalMax[2] - totalMin[2]),
        ).coerceAtLeast(1e-4f)
        val boundsScale = 1.68f / span

        val gemSub = if (requiredDays == 360) rawSubs.firstOrNull { it.name == "__2" } else null

        return Badge3DModelData(
            requiredDays = requiredDays,
            subMeshes = subMeshes,
            layerCount = layerNames.size,
            lightingChartBytes = lightingBuf,
            boundsCenter = boundsCenter,
            boundsScale = boundsScale,
            gemBoundsMin = gemSub?.min,
            gemBoundsMax = gemSub?.max,
        )
    }
}
