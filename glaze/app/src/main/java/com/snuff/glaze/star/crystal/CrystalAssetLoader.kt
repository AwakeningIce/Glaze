package com.snuff.glaze.star.crystal

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLES30
import android.util.Log
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.lang.ref.SoftReference
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.security.MessageDigest
import kotlin.math.sqrt

/**
 * 水晶星 `diamond.mesh` 打包后的顶点数据：
 * 每顶点 15 个 Float（60 字节）：
 * - position(3)      -> location 0
 * - normal(3)        -> location 1
 * - barycentric(3)   -> location 2
 * - edgeMask(3)      -> location 3
 * - faceNormal(3)    -> location 4
 */
class DiamondMeshData(
    val vertexCount: Int,
    val interleavedVertices: FloatArray,
)

/**
 * StarPause `crystal/` 高精资产加载器：
 * - 解析 `diamond.mesh` 与 `diamond_edge_masks.bin`（含 DEM1 校验）
 * - 解析 `showcase-presets.json` 5 组线性玻璃色板
 * - 解码 8-stride byte-plane delta 压缩的 `.rgba16f` 立方体贴图并上传为 `GL_TEXTURE_CUBE_MAP`
 */
object CrystalAssetLoader {
    private const val TAG = "GlazeCrystal"
    private const val CACHE_DIR_NAME = "glaze-crystal-cubes-v1"
    private const val STRIDE_LANES = 8

    private val meshLock = Any()
    @Volatile
    private var cachedDiamondMesh: SoftReference<DiamondMeshData>? = null

    /** 默认 5 组星辉线性色板（紫 / 黄 / 蓝 / 绿 / 粉），用于资产缺失兜底。 */
    val DEFAULT_GLASS_PALETTE: List<FloatArray> = listOf(
        floatArrayOf(0.67954247f, 0.50888132f, 1.0f, 1.0f),
        floatArrayOf(1.0f, 0.88792312f, 0.50888132f, 1.0f),
        floatArrayOf(0.45078578f, 0.72305513f, 1.0f, 1.0f),
        floatArrayOf(0.57112483f, 1.0f, 0.53947949f, 1.0f),
        floatArrayOf(1.0f, 0.57112483f, 0.6653873f, 1.0f),
    )

    val DEFAULT_ABSORPTIONS: FloatArray = floatArrayOf(1.2f, 1.7f, 1.3f, 1.7f, 1.2f)

    /** 探测展台所需的基础立方体环境贴图是否就绪。 */
    fun hasStudioEnvironment(context: Context): Boolean =
        StarPauseAssetLocator.exists(context, "crystal/showcase_environment.rgba16f")

    /** 探测 `stars-v2` 玻璃水晶星所需全部资产是否就绪。 */
    fun hasDiamondShowcaseAssets(context: Context): Boolean =
        StarPauseAssetLocator.exists(context, "crystal/diamond.mesh") &&
            StarPauseAssetLocator.exists(context, "crystal/diamond_edge_masks.bin") &&
            StarPauseAssetLocator.exists(context, "crystal/showcase_shape_map.rgba16f") &&
            StarPauseAssetLocator.exists(context, "crystal/showcase_environment.rgba16f")

    /** 读取并缓存 `diamond.mesh` + `diamond_edge_masks.bin`。 */
    fun loadDiamondMesh(context: Context): DiamondMeshData? {
        synchronized(meshLock) {
            cachedDiamondMesh?.get()?.let { return it }
            val meshBytes = StarPauseAssetLocator.openBytesOrNull(context, "crystal/diamond.mesh") ?: return null
            val edgeBytes = StarPauseAssetLocator.openBytesOrNull(context, "crystal/diamond_edge_masks.bin") ?: return null
            val parsed = runCatching { parseDiamondMesh(meshBytes, edgeBytes) }
                .onFailure { Log.e(TAG, "解析 diamond.mesh 失败", it) }
                .getOrNull() ?: return null
            cachedDiamondMesh = SoftReference(parsed)
            return parsed
        }
    }

    private fun parseDiamondMesh(meshBytes: ByteArray, edgeBytes: ByteArray): DiamondMeshData {
        val meshBuf = ByteBuffer.wrap(meshBytes).order(ByteOrder.LITTLE_ENDIAN)
        require(meshBuf.remaining() >= 8) { "diamond.mesh 头部过短" }
        val vertexCount = meshBuf.getInt()
        val indexCount = meshBuf.getInt()
        require(vertexCount > 0 && vertexCount % 3 == 0 && indexCount == vertexCount) {
            "diamond.mesh 顶点数异常: v=$vertexCount i=$indexCount"
        }
        val floatCount = vertexCount * 6
        require(meshBuf.remaining() >= floatCount * 4) { "diamond.mesh 数据截断" }
        val rawVerts = FloatArray(floatCount)
        for (i in 0 until floatCount) {
            rawVerts[i] = meshBuf.getFloat()
        }

        val edgeMasks = parseEdgeMasks(edgeBytes, meshBytes, vertexCount)
        val faceNormals = computeOutwardFaceNormals(rawVerts)

        val interleaved = FloatArray(vertexCount * 15)
        for (i in 0 until vertexCount) {
            val dst = i * 15
            val src = i * 6
            System.arraycopy(rawVerts, src, interleaved, dst, 6)
            interleaved[dst + 6 + (i % 3)] = 1.0f
            val triBase = (i / 3) * 3
            interleaved[dst + 9] = edgeMasks[triBase]
            interleaved[dst + 10] = edgeMasks[triBase + 1]
            interleaved[dst + 11] = edgeMasks[triBase + 2]
            interleaved[dst + 12] = faceNormals[triBase]
            interleaved[dst + 13] = faceNormals[triBase + 1]
            interleaved[dst + 14] = faceNormals[triBase + 2]
        }
        return DiamondMeshData(vertexCount = vertexCount, interleavedVertices = interleaved)
    }

    private fun parseEdgeMasks(edgeBytes: ByteArray, meshBytes: ByteArray, expectedCount: Int): FloatArray {
        val buf = ByteBuffer.wrap(edgeBytes).order(ByteOrder.LITTLE_ENDIAN)
        require(buf.remaining() >= 40) { "diamond_edge_masks.bin 头部过短" }
        val magic = ByteArray(4)
        buf.get(magic)
        require(magic.contentEquals("DEM1".toByteArray(Charsets.US_ASCII))) {
            "diamond_edge_masks.bin magic 不匹配"
        }
        val hash = ByteArray(32)
        buf.get(hash)
        val actualHash = MessageDigest.getInstance("SHA-256").digest(meshBytes)
        require(hash.contentEquals(actualHash)) { "diamond_edge_masks.bin 与 diamond.mesh 哈希不一致" }
        val count = buf.getInt()
        require(count == expectedCount && buf.remaining() == count * 4) {
            "diamond_edge_masks.bin 长度不匹配: $count vs $expectedCount"
        }
        val masks = FloatArray(count)
        for (i in 0 until count) {
            masks[i] = buf.getFloat()
        }
        return masks
    }

    private fun computeOutwardFaceNormals(rawVerts: FloatArray): FloatArray {
        val triCount = rawVerts.size / 18
        val out = FloatArray(triCount * 3)
        for (t in 0 until triCount) {
            val b0 = t * 18
            val b1 = b0 + 6
            val b2 = b0 + 12

            val e1x = rawVerts[b1] - rawVerts[b0]
            val e1y = rawVerts[b1 + 1] - rawVerts[b0 + 1]
            val e1z = rawVerts[b1 + 2] - rawVerts[b0 + 2]

            val e2x = rawVerts[b2] - rawVerts[b0]
            val e2y = rawVerts[b2 + 1] - rawVerts[b0 + 1]
            val e2z = rawVerts[b2 + 2] - rawVerts[b0 + 2]

            var nx = e1y * e2z - e1z * e2y
            var ny = e1z * e2x - e1x * e2z
            var nz = e1x * e2y - e1y * e2x

            // 参考三顶点法线之和，若退化则回退质心方向
            var refX = rawVerts[b0 + 3] + rawVerts[b1 + 3] + rawVerts[b2 + 3]
            var refY = rawVerts[b0 + 4] + rawVerts[b1 + 4] + rawVerts[b2 + 4]
            var refZ = rawVerts[b0 + 5] + rawVerts[b1 + 5] + rawVerts[b2 + 5]
            if (refX * refX + refY * refY + refZ * refZ <= 1e-12f) {
                refX = (rawVerts[b0] + rawVerts[b1] + rawVerts[b2]) / 3f
                refY = (rawVerts[b0 + 1] + rawVerts[b1 + 1] + rawVerts[b2 + 1]) / 3f
                refZ = (rawVerts[b0 + 2] + rawVerts[b1 + 2] + rawVerts[b2 + 2]) / 3f
            }

            val lenSq = nx * nx + ny * ny + nz * nz
            if (lenSq > 1e-12f) {
                val inv = 1f / sqrt(lenSq)
                nx *= inv; ny *= inv; nz *= inv
            } else {
                val rLenSq = refX * refX + refY * refY + refZ * refZ
                if (rLenSq > 1e-12f) {
                    val inv = 1f / sqrt(rLenSq)
                    nx = refX * inv; ny = refY * inv; nz = refZ * inv
                } else {
                    nx = 0f; ny = 0f; nz = 1f
                }
            }
            if (nx * refX + ny * refY + nz * refZ < 0f) {
                nx = -nx; ny = -ny; nz = -nz
            }
            out[t * 3] = nx
            out[t * 3 + 1] = ny
            out[t * 3 + 2] = nz
        }
        return out
    }

    /** 读取 `showcase-presets.json` 中 5 组线性玻璃色板。 */
    fun loadShowcasePalette(context: Context): List<FloatArray> {
        val jsonText = StarPauseAssetLocator.openTextOrNull(context, "crystal/showcase-presets.json")
            ?: return DEFAULT_GLASS_PALETTE
        return runCatching {
            val arr = JSONObject(jsonText)
                .getJSONObject("presets")
                .getJSONObject("night")
                .getJSONArray("colored")
                .getJSONObject(0)
                .getJSONArray("customPaletteColors")
            List(arr.length()) { i ->
                val c = arr.getJSONArray(i)
                floatArrayOf(
                    c.getDouble(0).toFloat(),
                    c.getDouble(1).toFloat(),
                    c.getDouble(2).toFloat(),
                    c.getDouble(3).toFloat(),
                )
            }.ifEmpty { DEFAULT_GLASS_PALETTE }
        }.onFailure {
            Log.w(TAG, "解析 showcase-presets.json 失败，使用默认色板", it)
        }.getOrDefault(DEFAULT_GLASS_PALETTE)
    }

    /**
     * 解码 8-stride byte-plane delta 压缩的 `.rgba16f` 立方体贴图并上传到 `GL_TEXTURE_CUBE_MAP`。
     * 必须在当前有效的 GLES 3.0 线程上调用。返回纹理句柄，失败返回 0。
     */
    fun decodeAndUploadCubeMap(
        context: Context,
        relPath: String,
        size: Int,
        generateMipmaps: Boolean,
    ): Int {
        val expectedBytes = size * size * 6 * 8
        val decodedBuf = loadDecodedCubeBuffer(context, relPath, expectedBytes) ?: return 0

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        if (texId == 0) return 0

        val levels = if (generateMipmaps) 32 - Integer.numberOfLeadingZeros(size) else 1
        GLES20.glBindTexture(GLES20.GL_TEXTURE_CUBE_MAP, texId)
        GLES30.glTexStorage2D(GLES20.GL_TEXTURE_CUBE_MAP, levels, GLES30.GL_RGBA16F, size, size)

        val faceBytes = size * size * 8
        for (face in 0 until 6) {
            decodedBuf.position(face * faceBytes)
            decodedBuf.limit((face + 1) * faceBytes)
            GLES20.glTexSubImage2D(
                GLES20.GL_TEXTURE_CUBE_MAP_POSITIVE_X + face,
                0,
                0,
                0,
                size,
                size,
                GLES20.GL_RGBA,
                GLES30.GL_HALF_FLOAT,
                decodedBuf,
            )
        }
        decodedBuf.clear()

        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_CUBE_MAP,
            GLES20.GL_TEXTURE_MIN_FILTER,
            if (generateMipmaps) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR,
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_CUBE_MAP, GLES30.GL_TEXTURE_WRAP_R, GLES20.GL_CLAMP_TO_EDGE)
        if (generateMipmaps) {
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_CUBE_MAP)
        }
        val err = GLES20.glGetError()
        if (err != GLES20.GL_NO_ERROR) {
            Log.e(TAG, "上传立方体贴图 $relPath 出现 GL 错误: 0x${err.toString(16)}")
            GLES20.glDeleteTextures(1, intArrayOf(texId), 0)
            return 0
        }
        return texId
    }

    private fun loadDecodedCubeBuffer(context: Context, relPath: String, expectedBytes: Int): ByteBuffer? {
        val safeName = relPath.replace('/', '_').replace('.', '_')
        val updateTag = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
        }.getOrDefault("0")
        val cacheDir = File(context.cacheDir, CACHE_DIR_NAME)
        val cacheFile = File(cacheDir, "${safeName}_${expectedBytes}_$updateTag.raw")

        mapFileReadOnly(cacheFile, expectedBytes)?.let { return it }

        val raw = StarPauseAssetLocator.openBytesOrNull(context, relPath) ?: return null
        if (raw.size != expectedBytes) {
            Log.e(TAG, "$relPath 字节数不匹配: expected=$expectedBytes, actual=${raw.size}")
            return null
        }
        val decoded = decodeDeltaPlanes(raw)

        // 原子写入缓存，下次直接零拷贝 mmap
        val written = runCatching {
            cacheDir.mkdirs()
            cacheDir.listFiles()?.forEach { old ->
                if (old.isFile && old.name.startsWith("${safeName}_") && old.name != cacheFile.name) {
                    old.delete()
                }
            }
            val tmp = File(cacheDir, "${cacheFile.name}.${System.nanoTime()}.tmp")
            FileOutputStream(tmp).use { it.write(decoded) }
            if (!tmp.renameTo(cacheFile)) {
                tmp.delete()
                false
            } else {
                true
            }
        }.getOrDefault(false)

        if (written) {
            mapFileReadOnly(cacheFile, expectedBytes)?.let { return it }
        }
        return ByteBuffer.allocateDirect(decoded.size).order(ByteOrder.nativeOrder()).apply {
            put(decoded)
            flip()
        }
    }

    /** 严格对齐 StarPause `o5.java` 的 8-stride byte-plane delta 解码。 */
    private fun decodeDeltaPlanes(raw: ByteArray): ByteArray {
        val pixelCount = raw.size / STRIDE_LANES
        val decoded = ByteArray(raw.size)
        var acc = 0
        var src = 0
        for (lane in 0 until STRIDE_LANES) {
            var dst = lane
            for (p in 0 until pixelCount) {
                acc = (acc + (raw[src].toInt() and 0xFF)) and 0xFF
                decoded[dst] = acc.toByte()
                dst += STRIDE_LANES
                src++
            }
        }
        return decoded
    }

    private fun mapFileReadOnly(file: File, expectedBytes: Int): ByteBuffer? {
        if (!file.isFile || file.length() != expectedBytes.toLong()) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                raf.channel.map(FileChannel.MapMode.READ_ONLY, 0L, expectedBytes.toLong())
                    .order(ByteOrder.nativeOrder())
            }
        }.getOrNull()
    }
}
