package app.beansontoast.brume.core.sound

import app.beansontoast.brume.core.rng.Pcg32
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Soft tactile micro-chimes for quiet UI interactions (no audio files, deterministic pure DSP).
 * Every sound starts and ends on a raised-cosine taper so there is never an acoustic click.
 */
object ZenChime {
    const val TAP_SECONDS = 0.065
    const val CONFIRM_SECONDS = 0.145
    const val SETTLE_SECONDS = 0.21

    /** Velvety wooden-pebble micro-tone for taps and navigation (528 Hz + gentle octave overtone). */
    fun renderTap(rate: Int, gain: Float = 0.14f): FloatArray {
        val n = (rate * TAP_SECONDS).toInt().coerceAtLeast(1)
        val attack = (rate * 0.004).toInt().coerceAtLeast(1)
        val tail = (rate * 0.012).toInt().coerceAtLeast(1)
        val raw = DoubleArray(n) { i ->
            val t = i.toDouble() / rate
            val body = sin(2.0 * PI * 528.0 * t) * exp(-52.0 * t) +
                0.24 * sin(2.0 * PI * 1056.0 * t) * exp(-95.0 * t)
            val envIn = if (i < attack) (1.0 - cos(PI * i / attack)) * 0.5 else 1.0
            val envOut = if (i >= n - tail) (1.0 + cos(PI * (i - (n - tail)) / tail)) * 0.5 else 1.0
            body * envIn * envOut
        }
        return normalise(raw, gain)
    }

    /** Soft harmonic fifth micro-chime for starting a session or toggling a control (528 Hz + 792 Hz). */
    fun renderConfirm(rate: Int, gain: Float = 0.16f): FloatArray {
        val n = (rate * CONFIRM_SECONDS).toInt().coerceAtLeast(1)
        val attack = (rate * 0.008).toInt().coerceAtLeast(1)
        val tail = (rate * 0.028).toInt().coerceAtLeast(1)
        val raw = DoubleArray(n) { i ->
            val t = i.toDouble() / rate
            val body = sin(2.0 * PI * 528.0 * t) * exp(-20.0 * t) +
                0.55 * sin(2.0 * PI * 792.0 * t) * exp(-24.0 * t) +
                0.15 * sin(2.0 * PI * 1056.0 * t) * exp(-36.0 * t)
            val envIn = if (i < attack) (1.0 - cos(PI * i / attack)) * 0.5 else 1.0
            val envOut = if (i >= n - tail) (1.0 + cos(PI * (i - (n - tail)) / tail)) * 0.5 else 1.0
            body * envIn * envOut
        }
        return normalise(raw, gain)
    }

    /** Warm descending fourth micro-chime for pausing an ambience: settles gently from 528 Hz to 396 Hz. */
    fun renderSettle(rate: Int, gain: Float = 0.13f): FloatArray {
        val n = (rate * SETTLE_SECONDS).toInt().coerceAtLeast(1)
        val attack = (rate * 0.010).toInt().coerceAtLeast(1)
        val tail = (rate * 0.055).toInt().coerceAtLeast(1)
        val secondStart = 0.055
        val raw = DoubleArray(n) { i ->
            val t = i.toDouble() / rate
            val first = sin(2.0 * PI * 528.0 * t) * exp(-22.0 * t)
            val second = if (t >= secondStart) {
                val u = t - secondStart
                val in2 = if (u < 0.012) (1.0 - cos(PI * u / 0.012)) * 0.5 else 1.0
                (0.82 * sin(2.0 * PI * 396.0 * u) + 0.18 * sin(2.0 * PI * 792.0 * u)) * exp(-15.0 * u) * in2
            } else {
                0.0
            }
            val envIn = if (i < attack) (1.0 - cos(PI * i / attack)) * 0.5 else 1.0
            val envOut = if (i >= n - tail) (1.0 + cos(PI * (i - (n - tail)) / tail)) * 0.5 else 1.0
            (first + second) * envIn * envOut
        }
        return normalise(raw, gain)
    }

    private fun normalise(raw: DoubleArray, gain: Float): FloatArray {
        val peak = raw.maxOf { abs(it) }.takeIf { it > 0.0 } ?: 1.0
        val clampedGain = gain.coerceIn(0f, 1f).toDouble()
        return FloatArray(raw.size) { (raw[it] / peak * clampedGain).toFloat() }
    }
}

/**
 * Offline generative Zen ambient soundscape for Breathe and Meditate sessions (pure Kotlin DSP,
 * zero audio files, deterministic via [Pcg32]):
 *  - Six slow-breathing warm harmonic pad voices (D2 root warmth + D3, A3, D4, E4, F#4) with
 *    incommensurate 17–37 s swell cycles so the bed drifts organically without ever looping.
 *  - Subtle filtered misty-air texture breathing on a 21 s cycle for acoustic warmth.
 *  - Very sparse distant singing-bowl overtones blooming every 5.5–10.5 s with a silky 180 ms
 *    raised-cosine bloom and long 6.5 s decay, keeping the space calm and unhurried.
 */
class ZenMusic(private val rate: Int = 48_000, seed: Long = 0x5A454E4D55534943L) {
    private val rng = Pcg32.seeded(seed)
    private var sampleIndex = 0L

    // Warm harmonic pad voices: frequency (Hz), subtle detune (Hz), LFO period (s), phase offset, weight.
    private val padFreqs = doubleArrayOf(73.42, 146.83, 220.00, 293.66, 329.63, 369.99)
    private val padDetune = doubleArrayOf(0.09, 0.16, -0.19, 0.13, -0.15, 0.18)
    private val padLfoPeriods = doubleArrayOf(37.0, 23.0, 29.0, 17.0, 31.0, 19.0)
    private val padLfoPhases = doubleArrayOf(0.4, 0.0, 1.3, 2.7, 4.1, 5.2)
    private val padWeights = doubleArrayOf(0.18, 0.27, 0.22, 0.15, 0.10, 0.08)
    private val padPhasesA = DoubleArray(padFreqs.size)
    private val padPhasesB = DoubleArray(padFreqs.size)

    // Pentatonic singing-bowl palette: D4, E4, F#4, A4, B4, D5 (kept warm, below bright ringing highs).
    private val noteScale = doubleArrayOf(293.66, 329.63, 369.99, 440.00, 493.88, 587.33)

    private class Voice {
        var active = false
        var freq = 440.0
        var phase1 = 0.0
        var phase2 = 0.0
        var ageSamples = 0
        var maxSamples = 1
        var amp = 0.0
    }

    private val voices = Array(3) { Voice() }
    private var nextNoteIn = (rate * 2.8).toInt()
    private var lastNoteIndex = 0

    // Gentle two-stage low-pass filter state for warm, non-fatiguing acoustic rounding (~1.15 kHz).
    private var lp1 = 0.0
    private var lp2 = 0.0
    private val lpAlpha = (2.0 * PI * 1_150.0 / (2.0 * PI * 1_150.0 + rate)).coerceIn(0.02, 0.9)

    // Soft misty air bed (low-passed noise) so the pad feels spacious and organic, never synthetic.
    private var airState = 0.0
    private val airAlpha = (2.0 * PI * 650.0 / (2.0 * PI * 650.0 + rate)).coerceIn(0.01, 0.5)

    /** Fills [out] (mono PCM floats) with [frames] samples, bounded strictly within [-gain, +gain]. */
    fun fill(out: FloatArray, frames: Int = out.size, gain: Float = 0.22f) {
        val clampedGain = gain.coerceIn(0f, 1f).toDouble()
        val twoPiOverRate = 2.0 * PI / rate
        val attackSamples = (rate * 0.180).coerceAtLeast(1.0)
        for (i in 0 until frames) {
            val t = sampleIndex.toDouble() / rate
            sampleIndex++

            // 1. Slow breathing harmonic pad.
            var pad = 0.0
            for (v in padFreqs.indices) {
                val f = padFreqs[v]
                padPhasesA[v] = (padPhasesA[v] + twoPiOverRate * f) % (2.0 * PI)
                padPhasesB[v] = (padPhasesB[v] + twoPiOverRate * (f + padDetune[v])) % (2.0 * PI)
                val swell = 0.38 + 0.62 * (0.5 - 0.5 * cos(2.0 * PI * t / padLfoPeriods[v] + padLfoPhases[v]))
                pad += padWeights[v] * swell * (0.62 * sin(padPhasesA[v]) + 0.38 * sin(padPhasesB[v]))
            }

            // 2. Very soft misty-air room breath.
            airState += airAlpha * (rng.nextSigned().toDouble() - airState)
            val airSwell = 0.55 + 0.45 * (0.5 - 0.5 * cos(2.0 * PI * t / 21.0))
            val air = airState * 0.075 * airSwell

            // 3. Very sparse distant singing-bowl overtones.
            if (--nextNoteIn <= 0) {
                triggerNote()
                val waitSec = 5.5 + rng.nextFloat() * 5.0
                nextNoteIn = (rate * waitSec).toInt()
            }
            var bowl = 0.0
            for (voice in voices) {
                if (!voice.active) continue
                val age = voice.ageSamples++
                if (age >= voice.maxSamples) {
                    voice.active = false
                    continue
                }
                val ageSec = age.toDouble() / rate
                val envIn = if (age < attackSamples) (1.0 - cos(PI * age / attackSamples)) * 0.5 else 1.0
                val decay = exp(-0.62 * ageSec)
                val endRatio = (voice.maxSamples - age).toDouble() / (rate * 0.6).coerceAtLeast(1.0)
                val envOut = if (endRatio < 1.0) endRatio.coerceIn(0.0, 1.0) else 1.0
                voice.phase1 = (voice.phase1 + twoPiOverRate * voice.freq) % (2.0 * PI)
                voice.phase2 = (voice.phase2 + twoPiOverRate * (voice.freq * 2.0)) % (2.0 * PI)
                val tone = 0.86 * sin(voice.phase1) + 0.14 * sin(voice.phase2) * exp(-1.4 * ageSec)
                bowl += voice.amp * envIn * decay * envOut * tone
            }

            // Warm two-pole low-pass smoothing + soft saturation so nothing ever clips or punches.
            val mixed = pad * 0.72 + bowl * 0.30 + air
            lp1 += lpAlpha * (mixed - lp1)
            lp2 += lpAlpha * (lp1 - lp2)
            val shaped = tanh(lp2 * 1.15)
            out[i] = (shaped * clampedGain).toFloat()
        }
    }

    private fun triggerNote() {
        val slot = voices.firstOrNull { !it.active } ?: voices.maxBy { it.ageSamples }
        val step = (rng.nextInt() and 0x7FFF) % 3 - 1
        val idx = (lastNoteIndex + if (step == 0) 1 else step).coerceIn(0, noteScale.lastIndex)
        lastNoteIndex = idx
        slot.active = true
        slot.freq = noteScale[idx]
        slot.phase1 = 0.0
        slot.phase2 = 0.0
        slot.ageSamples = 0
        slot.maxSamples = (rate * 6.5).toInt()
        slot.amp = 0.24 + rng.nextFloat() * 0.10
    }
}
