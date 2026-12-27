package app.beansontoast.brume.playback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import app.beansontoast.brume.core.sound.Bell
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Rings the meditation bell, synthesised in `:core` (no audio file), on a short track of its own,
 * so it sounds with or without a background sound playing and never touches the sound's levels.
 * The caller passes [Bell.gain], which never exceeds the session's level; the bell swells in.
 */
class Bells(private val rate: Int = 48_000) {
    private val ringing = CopyOnWriteArrayList<AudioTrack>()
    private val threads = CopyOnWriteArrayList<Thread>()
    private val generation = AtomicInteger(0)
    @Volatile private var unitWave: FloatArray? = null

    private fun rendered(gain: Float): FloatArray {
        val base = unitWave ?: Bell.render(rate, 1f).also { unitWave = it }
        return FloatArray(base.size) { i -> base[i] * gain }
    }

    fun ring(gain: Float) {
        if (gain <= 0f) return
        val gen = generation.get()
        val worker = Thread {
            val samples = rendered(gain)
            if (generation.get() != gen) return@Thread
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(samples.size * 4)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull()?.takeIf { it.state == AudioTrack.STATE_INITIALIZED } ?: return@Thread
            if (generation.get() != gen) {
                runCatching { track.release() }
                return@Thread
            }
            ringing += track
            try {
                runCatching {
                    track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                    if (generation.get() == gen) {
                        track.play()
                        Thread.sleep((Bell.SECONDS * 1000).toLong() + 200)
                    }
                }
            } finally {
                ringing -= track
                threads -= Thread.currentThread()
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }.apply { isDaemon = true; name = "brume-bell" }
        threads += worker
        worker.start()
    }

    /**
     * Gentle double singing-bowl wake-up for the end of a meditation: a first whisper-soft bowl
     * followed 2.1 s later by a slightly fuller bloom, so the return feels unhurried and never abrupt.
     */
    fun ringGentleClose(gain: Float) {
        if (gain <= 0f) return
        val gen = generation.get()
        ring(gain * 0.72f)
        val echo = Thread {
            try {
                Thread.sleep(2_100L)
                if (generation.get() == gen) ring(gain)
            } catch (_: InterruptedException) {
                // Session closed before the second bloom.
            } finally {
                threads -= Thread.currentThread()
            }
        }.apply { isDaemon = true; name = "brume-bell-close" }
        threads += echo
        echo.start()
    }

    /** Silences any bell still ringing or preparing to ring: the session ended. */
    fun stop() {
        generation.incrementAndGet()
        ringing.forEach { runCatching { it.pause(); it.flush() } }
        threads.forEach { it.interrupt() }
    }
}
