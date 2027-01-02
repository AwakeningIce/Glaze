package com.snuff.glaze.star.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.snuff.glaze.data.model.RareGemType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * 零外部音频依赖的晶莹星光音效合成引擎。
 * 基于原生 AudioTrack (44.1kHz PCM16 Mono) 在后台协程异步生成带泛音衰减与轻柔回声的钟琴音色。
 */
object StarChimeSynth {

    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // 大调五声音阶频率（C5..A6）
    private val PENTATONIC = floatArrayOf(
        523.25f, 587.33f, 659.25f, 783.99f, 880.00f,
        1046.50f, 1174.66f, 1318.51f, 1567.98f, 1760.00f,
    )

    /** 点亮普通星星时的清澈五声音阶单音。 */
    fun playStarLitChime(ordinal: Int) {
        val freq = PENTATONIC[ordinal.coerceAtLeast(0) % PENTATONIC.size]
        scope.launch {
            playBuffer(
                renderNotes(
                    notes = listOf(NoteEvent(freq = freq, startSec = 0f, durationSec = 1.05f, amp = 0.28f)),
                    totalSec = 1.45f,
                )
            )
        }
    }

    /** 完成一整座星座时的上行琶音和弦。 */
    fun playConstellationCompleteChord() {
        scope.launch {
            val events = listOf(
                NoteEvent(523.25f, 0.00f, 1.3f, 0.20f),
                NoteEvent(659.25f, 0.11f, 1.3f, 0.20f),
                NoteEvent(783.99f, 0.22f, 1.4f, 0.22f),
                NoteEvent(1046.50f, 0.34f, 1.6f, 0.24f),
                NoteEvent(1318.51f, 0.48f, 1.8f, 0.18f),
            )
            playBuffer(renderNotes(events, totalSec = 2.5f))
        }
    }

    /** 5 颗稀有宝石各具特色的专属高泛音和弦。 */
    fun playRareGemFanfare(gem: RareGemType) {
        val root = when (gem) {
            RareGemType.OBSIDIAN -> 392.00f      // G4 深邃星鸣
            RareGemType.PARAIBA -> 523.25f       // C5 清澈天狼
            RareGemType.PINK_DIAMOND -> 659.25f  // E5 柔粉织女
            RareGemType.RUBY -> 440.00f          // A4 温暖参宿四
            RareGemType.TANZANITE -> 587.33f     // D5 幽紫牛郎
        }
        scope.launch {
            val events = listOf(
                NoteEvent(root, 0.00f, 1.5f, 0.22f),
                NoteEvent(root * 1.25f, 0.10f, 1.5f, 0.20f),
                NoteEvent(root * 1.50f, 0.20f, 1.6f, 0.20f),
                NoteEvent(root * 2.00f, 0.32f, 1.9f, 0.22f),
                NoteEvent(root * 2.50f, 0.45f, 2.0f, 0.14f),
            )
            playBuffer(renderNotes(events, totalSec = 2.8f))
        }
    }

    /** 展示台旋转或轻触宝石晶面时的晶莹弹拨音阶。 */
    fun playGemFacetTap(noteIndex: Int) {
        val freq = PENTATONIC[(noteIndex.coerceAtLeast(0) + 3) % PENTATONIC.size]
        scope.launch {
            playBuffer(
                renderNotes(
                    notes = listOf(NoteEvent(freq = freq, startSec = 0f, durationSec = 0.65f, amp = 0.20f)),
                    totalSec = 0.90f,
                )
            )
        }
    }

    private data class NoteEvent(
        val freq: Float,
        val startSec: Float,
        val durationSec: Float,
        val amp: Float,
    )

    private fun renderNotes(notes: List<NoteEvent>, totalSec: Float): ShortArray {
        val totalSamples = (SAMPLE_RATE * totalSec).toInt().coerceAtLeast(1)
        val mix = FloatArray(totalSamples)

        for (n in notes) {
            val startIdx = (n.startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
            val len = (n.durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val endIdx = (startIdx + len).coerceAtMost(totalSamples)
            val w = 2.0 * PI * n.freq / SAMPLE_RATE
            for (i in startIdx until endIdx) {
                val t = (i - startIdx).toFloat() / SAMPLE_RATE
                val attack = (t / 0.006f).coerceIn(0f, 1f)
                val env1 = exp(-t * 3.1f)
                val env2 = exp(-t * 6.8f)
                val env3 = exp(-t * 11.0f)
                // 钟琴泛音配比：基频 + 2.0x 明亮 + 3.01x 微微晶体闪烁
                val s = (
                    sin(w * (i - startIdx)) * env1 * 0.68 +
                        sin(w * 2.0 * (i - startIdx)) * env2 * 0.22 +
                        sin(w * 3.01 * (i - startIdx)) * env3 * 0.10
                    ).toFloat()
                mix[i] += s * attack * n.amp
            }
        }

        // 轻柔双抽头星光延迟回声
        val delay1 = (SAMPLE_RATE * 0.19f).toInt()
        val delay2 = (SAMPLE_RATE * 0.37f).toInt()
        for (i in mix.indices) {
            var wet = mix[i]
            if (i >= delay1) wet += mix[i - delay1] * 0.24f
            if (i >= delay2) wet += mix[i - delay2] * 0.11f
            mix[i] = wet.coerceIn(-0.95f, 0.95f)
        }

        return ShortArray(totalSamples) { idx ->
            (mix[idx] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun playBuffer(pcm: ShortArray) {
        var track: AudioTrack? = null
        try {
            val bytes = pcm.size * 2
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / SAMPLE_RATE) + 60L)
        } catch (_: Throwable) {
            // 静默忽略音频通道占用或低内存异常，绝不影响主流程
        } finally {
            track?.let { t ->
                try { t.stop() } catch (_: Throwable) {}
                try { t.release() } catch (_: Throwable) {}
            }
        }
    }
}
