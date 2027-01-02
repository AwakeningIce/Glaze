package com.snuff.glaze.star.engine

import android.opengl.GLES30
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 1:1 移植 StarPause `li.java` + `ji.java` + `aj.java`/`zi.java`：
 * 1. 512×512 `GL_RG16F`（回退 `GL_RGBA16F`）半隐式欧拉色散双调和水波求解器（log-polar 坐标系）；
 * 2. 256×256 四阶周期海浪无缝法线纹理（`normalTexture`，含完整 mipmap）；
 * 3. 无触控衰减后自动静默至 0 GPU 开销。
 */
class StarryWaterRippleSolver {

    private val tag = "StarryWaterRipple"
    private val simSize = 512
    private val cameraY = 2.0f
    private val cameraZ = 0.01f
    private val logRMin = -1.609438f // ln(0.2)
    private val logRSpan = 6.2831855f
    private val baseRadiusCells = max(0.5f, 1.4222223f)
    private val waveSpeed = 11.377778f

    private var progStep = 0
    private var progClear = 0
    private var locDrops = -1
    private var locParams = -1
    private var locState = -1
    private var locRows = -1

    private val fbos = IntArray(2)
    private val texs = IntArray(2)
    private var currentIdx = 0
    private var rowsTex = 0
    var normalTexture = 0
        private set

    var supported = false
        private set
    private var cleared = false
    private var hasActiveEnergy = false
    private var quietTimeSec = 0f

    private val dropLock = Any()
    private val pendingDrops = ArrayList<WaterDrop>(24)
    private val dropsUniform = FloatArray(32) // 8 * vec4
    private val paramsUniform = FloatArray(4)

    private data class WaterDrop(val u: Float, val v: Float, val amp: Float, val radiusCells: Float)

    /** 活跃纹理 ID（直接绑定到环境着色器的 `waterRippleTexture`）。 */
    val activeTextureId: Int get() = texs[currentIdx]

    /** 是否有可见涟漪正在演化。 */
    val isActive: Boolean get() = supported && hasActiveEnergy

    fun init(fullscreenVertSrc: String, stepFragSrc: String, clearFragSrc: String) {
        progStep = compileAndLink(fullscreenVertSrc, stepFragSrc)
        progClear = compileAndLink(fullscreenVertSrc, clearFragSrc)
        if (progStep != 0) {
            locDrops = GLES30.glGetUniformLocation(progStep, "drops")
            locParams = GLES30.glGetUniformLocation(progStep, "parameters")
            locState = GLES30.glGetUniformLocation(progStep, "state")
            locRows = GLES30.glGetUniformLocation(progStep, "rows")
            GLES30.glUseProgram(progStep)
            if (locState >= 0) GLES30.glUniform1i(locState, 0)
            if (locRows >= 0) GLES30.glUniform1i(locRows, 1)
        }

        normalTexture = createPeriodicWaveNormalTexture()

        // 先尝试 RG16F（显存减半、带宽最佳），不支持则回退 RGBA16F
        supported = setupPingPong(GLES30.GL_RG16F, GLES30.GL_RG)
        if (!supported) {
            deletePingPong()
            while (GLES30.glGetError() != GLES30.GL_NO_ERROR) { /* drain */ }
            supported = setupPingPong(GLES30.GL_RGBA16F, GLES30.GL_RGBA)
        }
        if (supported) {
            rowsTex = createRowsParameterTexture()
            Log.i(tag, "Water ripple solver initialized (${simSize}x${simSize})")
        } else {
            Log.w(tag, "Floating-point ripple targets unsupported; ripples disabled")
        }
    }

    /** 将世界海平面坐标 `(worldX, worldZ)` 转为 log-polar `(u, v)` 并注入水滴。 */
    fun addWorldDrop(worldX: Float, worldZ: Float, prevX: Float? = null, prevZ: Float? = null, strength: Float = 1.0f) {
        if (!supported) return
        val x0 = prevX ?: worldX
        val z0 = prevZ ?: worldZ
        val dx = worldX - x0
        val dz = worldZ - z0
        val dist = hypot(dx, dz)
        val dropRadiusWorld = 0.42f
        val steps = if (prevX != null && prevZ != null) {
            ceil(dist / (0.5f * dropRadiusWorld)).toInt().coerceIn(1, 4)
        } else {
            1
        }
        val ampBase = -1.85f * strength.coerceIn(0.30f, 1.35f)
        synchronized(dropLock) {
            for (i in 1..steps) {
                if (pendingDrops.size >= 24) break
                val t = i.toFloat() / steps
                val jitterAng = Random.nextFloat() * 6.2831855f
                val jitterR = Random.nextFloat() * 0.22f * dropRadiusWorld
                val px = x0 + dx * t + cos(jitterAng) * jitterR
                val pz = z0 + dz * t + sin(jitterAng) * jitterR
                val uv = worldToLogPolar(px, pz) ?: continue
                val r = max(hypot(px, pz - cameraZ), 0.2f)
                val rCells = max(dropRadiusWorld / (r * 0.012271847f * 1.4142135f), baseRadiusCells)
                val amp = ampBase * (0.85f + Random.nextFloat() * 0.30f) / (if (steps > 1) 1.3f else 1.0f)
                pendingDrops.add(WaterDrop(uv.first, uv.second, amp, rCells))
            }
        }
    }

    /** 推进波动方程；静默超过阈值自动清零并跳过 GPU pass。 */
    fun step(dtSec: Float, emptyVao: Int) {
        if (!supported || progStep == 0 || progClear == 0) return

        val hasPending: Boolean
        synchronized(dropLock) { hasPending = pendingDrops.isNotEmpty() }

        if (!cleared) {
            clearBoth(emptyVao)
            cleared = true
        }

        if (!hasPending && !hasActiveEnergy) return

        val batchCount: Int
        synchronized(dropLock) {
            batchCount = min(pendingDrops.size, 8)
            for (i in 0 until batchCount) {
                val d = pendingDrops.removeAt(0)
                val o = i * 4
                dropsUniform[o] = d.u
                dropsUniform[o + 1] = d.v
                dropsUniform[o + 2] = d.amp
                dropsUniform[o + 3] = d.radiusCells
            }
        }

        if (batchCount > 0) {
            hasActiveEnergy = true
            quietTimeSec = 0f
        } else {
            quietTimeSec += dtSec
            if (quietTimeSec > 7.5f) {
                clearBoth(emptyVao)
                hasActiveEnergy = false
                return
            }
        }

        // 计算色散稳定性子步数（与 StarPause li.java 完全一致）
        val fMin = min(dtSec, 0.05f).coerceAtLeast(0.001f)
        val f4 = waveSpeed * 2.5f * 0.6075267f
        val f6 = 0.5059644f * baseRadiusCells * 2.5f
        val f7 = f4 * f4
        val dtLimit = min(
            1.6f / sqrt(f7 * f6 * f6 * 4.0f + f7 * 8.0f),
            0.2f / (f4 * 0.06f * baseRadiusCells * 2.5f),
        )
        val subSteps = ceil(fMin / dtLimit).toInt().coerceIn(1, 2)
        val subDt = min(fMin / subSteps, dtLimit)
        val damping = exp(-1.0f * subDt)

        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glViewport(0, 0, simSize, simSize)
        GLES30.glUseProgram(progStep)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, rowsTex)
        if (batchCount > 0 && locDrops >= 0) {
            GLES30.glUniform4fv(locDrops, batchCount, dropsUniform, 0)
        }
        GLES30.glBindVertexArray(emptyVao)

        for (i in 0 until subSteps) {
            val dropCount = if (i == 0) batchCount else 0
            paramsUniform[0] = subDt
            paramsUniform[1] = damping
            paramsUniform[2] = 0.0005f
            paramsUniform[3] = dropCount.toFloat()
            if (locParams >= 0) GLES30.glUniform4fv(locParams, 1, paramsUniform, 0)

            val src = currentIdx
            val dst = 1 - currentIdx
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texs[src])
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos[dst])
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            currentIdx = dst
        }
    }

    private fun worldToLogPolar(worldX: Float, worldZ: Float): Pair<Float, Float>? {
        val dx = worldX
        val dz = worldZ - cameraZ
        val v = (ln(max(hypot(dx, dz), 1e-6f)) - logRMin) / logRSpan
        if (v <= 0.01f || v >= 0.99f) return null
        val uRaw = atan2(dz, dx) / logRSpan
        val u = uRaw - floor(uRaw)
        return u to v
    }

    private fun clearBoth(emptyVao: Int) {
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glUseProgram(progClear)
        GLES30.glViewport(0, 0, simSize, simSize)
        GLES30.glBindVertexArray(emptyVao)
        for (i in 0 until 2) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos[i])
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        }
    }

    private fun setupPingPong(internalFmt: Int, fmt: Int): Boolean {
        GLES30.glGenTextures(2, texs, 0)
        GLES30.glGenFramebuffers(2, fbos, 0)
        var ok = true
        for (i in 0 until 2) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texs[i])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, internalFmt,
                simSize, simSize, 0, fmt, GLES30.GL_HALF_FLOAT, null,
            )
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos[i])
            GLES30.glFramebufferTexture2D(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, texs[i], 0,
            )
            if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
                ok = false
            }
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return ok
    }

    private fun createRowsParameterTexture(): Int {
        val data = FloatArray(simSize * 4)
        for (row in 0 until simSize) {
            val r = max(exp(((row + 0.5f) / simSize) * logRSpan + logRMin), 1e-4f)
            val ratio = cameraY / r
            val nearScale = min(sqrt(ratio * ratio + 1.0f), 2.5f)
            val fSqrt = 0.8f / sqrt(nearScale)
            val f10 = 2.0f * fSqrt * fSqrt
            val c = (waveSpeed * nearScale * sqrt(f10 + 1.0f)) / (2.0f * f10 + 1.0f)
            val beta = fSqrt * baseRadiusCells * nearScale
            val c2 = c * c
            val o = row * 4
            data[o] = c2
            data[o + 1] = (c2 * beta * beta) / 16.0f
            data[o + 2] = c * 0.06f * baseRadiusCells * nearScale
            data[o + 3] = 0f
        }
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data).flip()
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA32F,
            simSize, 1, 0, GLES30.GL_RGBA, GLES30.GL_FLOAT, buf,
        )
        return id[0]
    }

    /** 1:1 复刻 StarPause `of.java (case 10)` + `zi.java` + `aj.java` 四阶周期法线纹理。 */
    private fun createPeriodicWaveNormalTexture(): Int {
        val size = 256
        val octaves = listOf(4, 8, 16, 32).map { freq ->
            val grid = DoubleArray(freq * freq)
            for (idx in grid.indices) {
                val y = idx / freq
                val x = idx % freq
                val v = sin(y * 311.7 + x * 127.1) * 43758.5453
                grid[idx] = v - floor(v)
            }
            freq to grid
        }

        fun sampleOctave(freq: Int, grid: DoubleArray, u: Double, v: Double): Double {
            val fx = u * freq
            val fy = v * freq
            val ix = fx.toInt()
            val iy = iyOf(fy)
            val tx = fx - ix
            val ty = fy - iy
            val sx = tx * tx * (3.0 - 2.0 * tx)
            val sy = ty * ty * (3.0 - 2.0 * ty)
            val x0 = ix % freq
            val x1 = (ix + 1) % freq
            val y0 = iy % freq
            val y1 = (iy + 1) % freq
            val n00 = grid[x0 + y0 * freq]
            val n10 = grid[x1 + y0 * freq]
            val n01 = grid[x0 + y1 * freq]
            val n11 = grid[x1 + y1 * freq]
            val top = n00 + (n10 - n00) * sx
            val bot = n01 + (n11 - n01) * sx
            return top + (bot - top) * sy
        }

        val heights = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toDouble() / size
            for (x in 0 until size) {
                val u = x.toDouble() / size
                val h = sampleOctave(octaves[0].first, octaves[0].second, u, v) +
                    sampleOctave(octaves[1].first, octaves[1].second, u, v) * 0.5 +
                    sampleOctave(octaves[2].first, octaves[2].second, u, v) * 0.25 +
                    sampleOctave(octaves[3].first, octaves[3].second, u, v) * 0.125
                heights[x + y * size] = (h / 1.875).toFloat()
            }
        }

        fun hAt(x: Int, y: Int): Float = heights[((x + size) % size) + (((y + size) % size) * size)]
        fun pack(v: Float): Byte = (((v * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)).toByte()

        val bytes = ByteBuffer.allocateDirect(size * size * 4)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (hAt(x + 1, y) - hAt(x - 1, y)) * 3.0f
                val dy = (hAt(x, y + 1) - hAt(x, y - 1)) * 3.0f
                val len = sqrt(dx * dx + dy * dy + 1.0f)
                bytes.put(pack(-dx / len))
                bytes.put(pack(-dy / len))
                bytes.put(pack(1.0f / len))
                bytes.put(255.toByte())
            }
        }
        bytes.flip()

        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            size, size, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, bytes,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        return id[0]
    }

    private fun iyOf(v: Double): Int = v.toInt()

    private fun deletePingPong() {
        GLES30.glDeleteFramebuffers(2, fbos, 0)
        GLES30.glDeleteTextures(2, texs, 0)
        fbos[0] = 0; fbos[1] = 0
        texs[0] = 0; texs[1] = 0
    }

    fun release() {
        deletePingPong()
        if (rowsTex != 0) GLES30.glDeleteTextures(1, intArrayOf(rowsTex), 0)
        if (normalTexture != 0) GLES30.glDeleteTextures(1, intArrayOf(normalTexture), 0)
        if (progStep != 0) GLES30.glDeleteProgram(progStep)
        if (progClear != 0) GLES30.glDeleteProgram(progClear)
        rowsTex = 0; normalTexture = 0; progStep = 0; progClear = 0
        supported = false; cleared = false; hasActiveEnergy = false
    }

    private fun compileAndLink(vertSrc: String, fragSrc: String): Int {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(tag, "Link error: ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val status = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(tag, "Compile error: ${GLES30.glGetShaderInfoLog(s)}")
        }
        return s
    }
}
