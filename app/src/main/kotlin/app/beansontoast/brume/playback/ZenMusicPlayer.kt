package app.beansontoast.brume.playback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import app.beansontoast.brume.core.sound.ZenMusic
import app.beansontoast.brume.diagnostic.BrumeLog
import java.util.concurrent.atomic.AtomicInteger

/**
 * Streams `:core`'s offline generative [ZenMusic] bed during Breathe and Meditate sessions when
 * the user turns Zen music on. Fades smoothly in on start and smoothly out on stop; never raises
 * the system volume and uses zero network or external audio files.
 */
class ZenMusicPlayer(private val rate: Int = 48_000) {
    private val generation = AtomicInteger(0)
    @Volatile private var worker: Thread? = null

    fun start(gain: Float = 0.62f) {
        val gen = generation.incrementAndGet()
        val safeGain = gain.coerceIn(0.25f, 0.78f)
        BrumeLog.record("zen_music", "start gain=${"%.2f".format(safeGain)}")
        val thread = Thread {
            val engine = ZenMusic(rate, seed = System.nanoTime())
            val blockFrames = (rate / 25).coerceAtLeast(1024) // ~40 ms chunks
            val minBytes = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
                .coerceAtLeast(blockFrames * 4 * 2)
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()?.takeIf { it.state == AudioTrack.STATE_INITIALIZED } ?: return@Thread

            val buf = FloatArray(blockFrames)
            val fadeInSamples = (rate * 1.6f).coerceAtLeast(1f)
            var written = 0L
            try {
                track.play()
                while (generation.get() == gen && !Thread.currentThread().isInterrupted) {
                    engine.fill(buf, blockFrames, gain = safeGain)
                    if (written < fadeInSamples) {
                        for (i in 0 until blockFrames) {
                            val k = ((written + i) / fadeInSamples).coerceIn(0f, 1f)
                            buf[i] *= k
                        }
                    }
                    written += blockFrames
                    val res = track.write(buf, 0, blockFrames, AudioTrack.WRITE_BLOCKING)
                    if (res < 0) break
                }
                // Gentle ~1.2 s fade-out tail so stopping or finishing a timer melts away smoothly.
                val fadeOutBlocks = ((rate * 1.2f) / blockFrames).toInt().coerceIn(1, 40)
                val fadeOutTotal = (fadeOutBlocks * blockFrames).toFloat()
                for (b in 0 until fadeOutBlocks) {
                    if (Thread.currentThread().isInterrupted) break
                    engine.fill(buf, blockFrames, gain = safeGain)
                    val base = b * blockFrames
                    for (i in 0 until blockFrames) {
                        val remain = (1f - (base + i) / fadeOutTotal).coerceIn(0f, 1f)
                        buf[i] *= remain * remain
                    }
                    val res = runCatching { track.write(buf, 0, blockFrames, AudioTrack.WRITE_BLOCKING) }.getOrDefault(-1)
                    if (res < 0) break
                }
            } catch (_: Throwable) {
                // Interrupted or audio focus changed: exit cleanly.
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }.apply { isDaemon = true; name = "brume-zen-music" }
        worker = thread
        thread.start()
    }

    fun stop() {
        generation.incrementAndGet()
        worker = null
    }
}
