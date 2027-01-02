package com.snuff.glaze.star.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.snuff.glaze.data.model.RareGemType
import com.snuff.glaze.star.pack.StarPauseAssetLocator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * 星光音效引擎（优先播放 StarPause 真实录音音效，缺失资产包时无缝回退 PCM 钟琴合成）。
 * - 88 座星座完成曲：`sounds/constellation_complete_01..88.m4a`
 * - 点亮星星与宝石轻触：`sounds/gem_star_note_1..4.m4a`
 * - 稀有宝石获得：`sounds/gem_star_rise.m4a` + `sounds/gem_star_outro_1..7.m4a`
 * - 八大行星抵达：`sounds/planet_arrival_<planet>.m4a`
 */
object StarChimeSynth {

    private const val SAMPLE_RATE = 44100
    private const val MAX_ACTIVE_PLAYERS = 4
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null
    private val activePlayers = ArrayDeque<MediaPlayer>()
    private val playerLock = Any()

    // 大调五声音阶频率（C5..A6）
    private val PENTATONIC = floatArrayOf(
        523.25f, 587.33f, 659.25f, 783.99f, 880.00f,
        1046.50f, 1174.66f, 1318.51f, 1567.98f, 1760.00f,
    )

    /** 注入 ApplicationContext 以启用真实录音音效播放。 */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** 点亮普通星星时的清澈音效。 */
    fun playStarLitChime(ordinal: Int) {
        val noteIdx = (ordinal.coerceAtLeast(0) % 4) + 1
        playAssetOrFallback(
            relPath = "sounds/gem_star_note_$noteIdx.m4a",
            volume = 0.80f,
        ) {
            val freq = PENTATONIC[ordinal.coerceAtLeast(0) % PENTATONIC.size]
            playBuffer(
                renderNotes(
                    notes = listOf(NoteEvent(freq = freq, startSec = 0f, durationSec = 1.05f, amp = 0.28f)),
                    totalSec = 1.45f,
                ),
            )
        }
    }

    /** 完成一整座星座时的专属乐曲（1..88）。 */
    fun playConstellationCompleteChord(constellationIndex: Int = 0) {
        val num = (constellationIndex.coerceIn(0, 87) + 1)
        val path = String.format(Locale.US, "sounds/constellation_complete_%02d.m4a", num)
        playAssetOrFallback(
            relPath = path,
            volume = 0.90f,
        ) {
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

    /** 5 颗稀有宝石各具特色的专属起升与尾音和弦。 */
    fun playRareGemFanfare(gem: RareGemType) {
        val ctx = appContext
        val risePath = "sounds/gem_star_rise.m4a"
        val outroIdx = (gem.ordinal % 7) + 1
        val outroPath = "sounds/gem_star_outro_$outroIdx.m4a"
        if (ctx != null && StarPauseAssetLocator.exists(ctx, risePath)) {
            scope.launch {
                val riseOk = startAssetPlayer(ctx, risePath, 0.85f)
                if (riseOk && StarPauseAssetLocator.exists(ctx, outroPath)) {
                    delay(260L)
                    startAssetPlayer(ctx, outroPath, 0.88f)
                } else if (!riseOk) {
                    playFallbackGemFanfare(gem)
                }
            }
            return
        }
        scope.launch { playFallbackGemFanfare(gem) }
    }

    /** 展示台轻触宝石晶面或陪伴星灵时的晶莹音符。 */
    fun playGemFacetTap(noteIndex: Int) {
        val idx = (noteIndex.coerceAtLeast(0) % 4) + 1
        playAssetOrFallback(
            relPath = "sounds/gem_star_note_$idx.m4a",
            volume = 0.62f,
        ) {
            val freq = PENTATONIC[(noteIndex.coerceAtLeast(0) + 3) % PENTATONIC.size]
            playBuffer(
                renderNotes(
                    notes = listOf(NoteEvent(freq = freq, startSec = 0f, durationSec = 0.65f, amp = 0.20f)),
                    totalSec = 0.90f,
                ),
            )
        }
    }

    /** 切换八大行星观赏模式时的专属行星抵达音效。 */
    fun playPlanetArrival(planetId: String) {
        val safeId = planetId.trim().lowercase(Locale.US)
        playAssetOrFallback(
            relPath = "sounds/planet_arrival_$safeId.m4a",
            volume = 0.85f,
        ) {
            val hash = safeId.hashCode() and 0x7FFFFFFF
            val freq = PENTATONIC[hash % PENTATONIC.size] * 0.5f
            playBuffer(
                renderNotes(
                    notes = listOf(
                        NoteEvent(freq = freq, startSec = 0f, durationSec = 1.15f, amp = 0.18f),
                        NoteEvent(freq = freq * 1.5f, startSec = 0.08f, durationSec = 1.25f, amp = 0.14f),
                    ),
                    totalSec = 1.6f,
                ),
            )
        }
    }

    private fun playAssetOrFallback(
        relPath: String,
        volume: Float = 0.85f,
        fallback: () -> Unit,
    ) {
        val ctx = appContext
        scope.launch {
            if (ctx != null && StarPauseAssetLocator.exists(ctx, relPath)) {
                if (startAssetPlayer(ctx, relPath, volume)) return@launch
            }
            fallback()
        }
    }

    private fun startAssetPlayer(ctx: Context, relPath: String, volume: Float): Boolean {
        return runCatching {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            val ok = StarPauseAssetLocator.applyToMediaPlayer(ctx, relPath, mp)
            if (!ok) {
                mp.release()
                return false
            }
            val v = volume.coerceIn(0f, 1f)
            mp.setVolume(v, v)
            mp.setOnCompletionListener { finished -> removeAndRelease(finished) }
            mp.setOnErrorListener { failed, _, _ ->
                removeAndRelease(failed)
                true
            }
            mp.prepare()
            synchronized(playerLock) {
                while (activePlayers.size >= MAX_ACTIVE_PLAYERS) {
                    val oldest = activePlayers.pollFirst()
                    runCatching { oldest?.stop() }
                    runCatching { oldest?.release() }
                }
                activePlayers.addLast(mp)
            }
            mp.start()
            true
        }.getOrDefault(false)
    }

    private fun removeAndRelease(mp: MediaPlayer) {
        synchronized(playerLock) { activePlayers.remove(mp) }
        runCatching { mp.release() }
    }

    private fun playFallbackGemFanfare(gem: RareGemType) {
        val root = when (gem) {
            RareGemType.OBSIDIAN -> 392.00f      // G4 深邃星鸣
            RareGemType.PARAIBA -> 523.25f       // C5 清澈天狼
            RareGemType.PINK_DIAMOND -> 659.25f  // E5 柔粉织女
            RareGemType.RUBY -> 440.00f          // A4 温暖参宿四
            RareGemType.TANZANITE -> 587.33f     // D5 幽紫牛郎
        }
        val events = listOf(
            NoteEvent(root, 0.00f, 1.5f, 0.22f),
            NoteEvent(root * 1.25f, 0.10f, 1.5f, 0.20f),
            NoteEvent(root * 1.50f, 0.20f, 1.6f, 0.20f),
            NoteEvent(root * 2.00f, 0.32f, 1.9f, 0.22f),
            NoteEvent(root * 2.50f, 0.45f, 2.0f, 0.14f),
        )
        playBuffer(renderNotes(events, totalSec = 2.8f))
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
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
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
