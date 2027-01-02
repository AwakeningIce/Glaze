package com.snuff.glaze.audio.spectrum

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 离线 30fps × 6 频段音频频谱提取器（零原生 .so、零录音权限）。
 *
 * - 使用 Android 原生 `MediaExtractor` + `MediaCodec` 解码 PCM；
 * - 使用 6 个对数分布频段（120 / 300 / 750 / 1800 / 4200 / 9500 Hz）的轻量 Goertzel 能量分析；
 * - 产物存储于 `filesDir/audio_spectra/<hash>.u8`，每帧 6 个 unsigned byte；
 * - 运行时播放阶段直接按 `currentPosition` 查表，零 FFT CPU 开销。
 */
object OfflineSpectrumExtractor {

    const val FPS = 30
    const val BAND_COUNT = 6
    private val BAND_FREQS_HZ = floatArrayOf(120f, 300f, 750f, 1800f, 4200f, 9500f)
    private const val MAX_ANALYZE_SECONDS = 180

    data class SpectrumData(
        val bytes: ByteArray,
        val fps: Int = FPS,
        val bandCount: Int = BAND_COUNT,
        val durationMs: Long,
        val filePath: String,
    ) {
        val frameCount: Int get() = bytes.size / bandCount
    }

    fun spectrumDir(context: Context): File =
        File(context.filesDir, "audio_spectra").apply { if (!exists()) mkdirs() }

    fun cacheFileFor(context: Context, audioKey: String): File {
        val safeHash = (audioKey.hashCode() and 0x7FFFFFFF).toString(16)
        return File(spectrumDir(context), "sp_$safeHash.u8")
    }

    /**
     * 优先从 StarPause 预计算 `.u8` 频谱资产（30fps × 5 频段平滑重采样至 6 频段）直读，
     * 否则从磁盘缓存读取；若无则异步解码提取（失败自动生成柔和确定性回退曲线）。
     */
    suspend fun loadOrExtract(
        context: Context,
        audioKey: String,
        resId: Int?,
        uriStr: String,
        precomputedAssetPath: String? = null,
    ): SpectrumData = withContext(Dispatchers.IO) {
        if (!precomputedAssetPath.isNullOrBlank()) {
            val raw5 = StarPauseAssetLocator.openBytesOrNull(context, precomputedAssetPath)
            if (raw5 != null && raw5.size >= 5 * 10) {
                val resampled = resampleFiveToSixBands(raw5)
                val frames = resampled.size / BAND_COUNT
                return@withContext SpectrumData(
                    bytes = resampled,
                    fps = FPS,
                    bandCount = BAND_COUNT,
                    durationMs = (frames * 1000L) / FPS,
                    filePath = precomputedAssetPath,
                )
            }
        }

        val outFile = cacheFileFor(context, audioKey)
        if (outFile.exists() && outFile.length() >= BAND_COUNT * 10L) {
            val bytes = outFile.readBytes()
            val frames = bytes.size / BAND_COUNT
            return@withContext SpectrumData(
                bytes = bytes,
                durationMs = (frames * 1000L) / FPS,
                filePath = outFile.absolutePath,
            )
        }

        val extracted = runCatching { extractViaMediaCodec(context, resId, uriStr) }.getOrNull()
        val finalBytes = if (extracted != null && extracted.size >= BAND_COUNT * 10) {
            extracted
        } else {
            generateFallbackOrganicSpectrum(seed = audioKey.hashCode(), seconds = 24)
        }
        runCatching { outFile.writeBytes(finalBytes) }
        val frames = finalBytes.size / BAND_COUNT
        SpectrumData(
            bytes = finalBytes,
            durationMs = (frames * 1000L) / FPS,
            filePath = outFile.absolutePath,
        )
    }

    /** 将 StarPause `manifest.json` 定义的 30fps × 5 频段 `.u8` 平滑插值映射至 6 频段。 */
    private fun resampleFiveToSixBands(raw5: ByteArray): ByteArray {
        val frameCount = raw5.size / 5
        val out = ByteArray(frameCount * BAND_COUNT)
        for (f in 0 until frameCount) {
            val src = f * 5
            val b0 = raw5[src].toInt() and 0xFF
            val b1 = raw5[src + 1].toInt() and 0xFF
            val b2 = raw5[src + 2].toInt() and 0xFF
            val b3 = raw5[src + 3].toInt() and 0xFF
            val b4 = raw5[src + 4].toInt() and 0xFF
            val dst = f * BAND_COUNT
            out[dst] = b0.toByte()
            out[dst + 1] = (b0 * 0.35f + b1 * 0.65f).toInt().coerceIn(0, 255).toByte()
            out[dst + 2] = (b1 * 0.65f + b2 * 0.35f).toInt().coerceIn(0, 255).toByte()
            out[dst + 3] = (b2 * 0.45f + b3 * 0.55f).toInt().coerceIn(0, 255).toByte()
            out[dst + 4] = (b3 * 0.70f + b4 * 0.30f).toInt().coerceIn(0, 255).toByte()
            out[dst + 5] = b4.toByte()
        }
        return out
    }

    private fun extractViaMediaCodec(
        context: Context,
        resId: Int?,
        uriStr: String,
    ): ByteArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            when {
                resId != null && resId != 0 -> {
                    val afd = context.resources.openRawResourceFd(resId) ?: return null
                    afd.use { extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                }
                uriStr.isNotBlank() -> {
                    extractor.setDataSource(context, Uri.parse(uriStr), null)
                }
                else -> return null
            }

            var audioTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    format = f
                    break
                }
            }
            if (audioTrack < 0 || format == null) return null
            extractor.selectTrack(audioTrack)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else 1
            val samplesPerFrame = (sampleRate / FPS).coerceAtLeast(64)
            val maxSamples = sampleRate * MAX_ANALYZE_SECONDS

            val coeffs = FloatArray(BAND_COUNT) { idx ->
                val omega = 2.0 * PI * BAND_FREQS_HZ[idx].coerceAtMost(sampleRate * 0.45f) / sampleRate
                (2.0 * cos(omega)).toFloat()
            }

            val windowBuf = FloatArray(samplesPerFrame)
            var windowPos = 0
            var totalSamples = 0
            val rawFrames = ArrayList<FloatArray>(512)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val maxBandSeen = FloatArray(BAND_COUNT) { 0.001f }

            while (!outputDone && totalSamples < maxSamples) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortCount = bufferInfo.size / 2
                        var s = 0
                        while (s + channels <= shortCount && totalSamples < maxSamples) {
                            var mono = 0f
                            for (c in 0 until channels) {
                                mono += outBuf.getShort(bufferInfo.offset + (s + c) * 2) / 32768f
                            }
                            mono /= channels
                            windowBuf[windowPos++] = mono
                            totalSamples++
                            if (windowPos >= samplesPerFrame) {
                                val energies = computeGoertzelBands(windowBuf, samplesPerFrame, coeffs)
                                for (b in 0 until BAND_COUNT) {
                                    if (energies[b] > maxBandSeen[b]) maxBandSeen[b] = energies[b]
                                }
                                rawFrames.add(energies)
                                windowPos = 0
                            }
                            s += channels
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    outputDone = true
                }
            }

            if (rawFrames.isEmpty()) return null
            val out = ByteArray(rawFrames.size * BAND_COUNT)
            for (fIdx in rawFrames.indices) {
                val frame = rawFrames[fIdx]
                for (b in 0 until BAND_COUNT) {
                    val norm = (frame[b] / maxBandSeen[b]).coerceIn(0f, 1f)
                    // 轻度伽马提升，让柔和白噪音也能呈现丰富起伏层次
                    val boosted = sqrt(norm)
                    out[fIdx * BAND_COUNT + b] = (boosted * 255f).toInt().coerceIn(0, 255).toByte()
                }
            }
            return out
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun computeGoertzelBands(
        samples: FloatArray,
        count: Int,
        coeffs: FloatArray,
    ): FloatArray {
        val out = FloatArray(BAND_COUNT)
        for (b in 0 until BAND_COUNT) {
            val coeff = coeffs[b]
            var q0: Float
            var q1 = 0f
            var q2 = 0f
            for (i in 0 until count) {
                q0 = coeff * q1 - q2 + samples[i]
                q2 = q1
                q1 = q0
            }
            val magSq = q1 * q1 + q2 * q2 - q1 * q2 * coeff
            out[b] = sqrt(magSq.coerceAtLeast(0f)) / count
        }
        return out
    }

    /** 解码器不可用时的柔和有机频谱回退曲线（保证视觉连续自然、零崩溃）。 */
    private fun generateFallbackOrganicSpectrum(seed: Int, seconds: Int): ByteArray {
        val frames = FPS * seconds
        val out = ByteArray(frames * BAND_COUNT)
        val phaseOffset = (seed and 0xFF) / 255f * 6.283f
        for (f in 0 until frames) {
            val t = f.toFloat() / FPS
            for (b in 0 until BAND_COUNT) {
                val speed = 0.7f + b * 0.28f
                val wave = (sin(t * speed * 2.1f + phaseOffset + b * 0.9f) * 0.5f + 0.5f) * 0.65f +
                    (cos(t * speed * 0.9f + b * 1.4f) * 0.5f + 0.5f) * 0.35f
                val energy = (0.18f + 0.72f * wave).coerceIn(0f, 1f)
                out[f * BAND_COUNT + b] = (energy * 255f).toInt().toByte()
            }
        }
        return out
    }
}
