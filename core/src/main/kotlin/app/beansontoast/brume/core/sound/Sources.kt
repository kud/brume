package app.beansontoast.brume.core.sound

import app.beansontoast.brume.core.dsp.Biquad
import app.beansontoast.brume.core.rng.Pcg32
import kotlin.math.sqrt

/** A mono generator. Never allocates in [next]: it runs on the render thread. */
fun interface Source {
    fun next(): Float
}

enum class NoiseColour { WHITE, PINK, BROWN, GREY, BLUE }

/**
 * Recorded ambiences (Erwann, 2026-11-01: « j'ai pas envie de prétendre un wind ou la pluie »): CC0
 * field recordings, made into seamless loops by tools/sounds/build_loops.py and credited in
 * SOUNDS.md. [file] is the raw resource's name. RAIN and WIND keep their names from the synthesised
 * ones they replace, so a stored choice carries over; SURF became [SEA] ([stored]).
 */
enum class Ambience(val file: String, val isMusic: Boolean = false, val synthesized: Boolean = false) {
    RAIN("sound_rain"), RAIN_TERRACE("sound_rain_terrace"), STORM("sound_storm"), WIND("sound_wind"),
    SEA("sound_sea"), STREAM("sound_stream"), BIRDS("sound_birds"), NIGHT("sound_night"),
    FIRE("sound_fire"), CAFE("sound_cafe"), TRAIN("sound_train"),
    OM_HUM("synth_om_hum", synthesized = true),
    KISSATEN("sound_kissaten", isMusic = true),
    INTROSPECTION("sound_introspection", isMusic = true);

    companion object {
        /** A name stored by any version: the synthesised surf is now the recorded sea. */
        fun stored(name: String?): Ambience? = when (name) {
            "SURF" -> SEA
            else -> entries.firstOrNull { it.name == name }
        }
    }
}

/** One sound in the mix: a synthesised noise colour or a recorded ambience. Each plays at most once. */
sealed interface Sound {
    val key: String

    data class Noise(val colour: NoiseColour) : Sound {
        override val key get() = "noise:${colour.name}"
    }

    data class Recorded(val ambience: Ambience) : Sound {
        override val key get() = "nature:${ambience.name}"
    }

    /**
     * Soft noise in a band around the pitch someone found in « Mon acouphène »: a comfort layer, never
     * a tone pattern or a notch. Carries its own numbers, so a stored mix needs no profile to play.
     */
    data class Band(val centre: Int, val widthTenths: Int) : Sound {
        override val key get() = "band:$centre/$widthTenths"
    }

    companion object {
        val all: List<Sound> = NoiseColour.entries.map { Noise(it) } + Ambience.entries.map { Recorded(it) }

        fun parse(key: String?): Sound? {
            val (kind, name) = key?.split(':', limit = 2)?.takeIf { it.size == 2 } ?: return null
            return when (kind) {
                "noise" -> NoiseColour.entries.firstOrNull { it.name == name }?.let { Noise(it) }
                "nature" -> Ambience.stored(name)?.let { Recorded(it) }
                "band" -> name.split('/').takeIf { it.size == 2 }?.let { (c, w) ->
                    val centre = c.toIntOrNull() ?: return null
                    val width = w.toIntOrNull() ?: return null
                    if (centre in 125..16_000 && width in 1..40) Band(centre, width) else null
                }
                else -> null
            }
        }
    }
}

/** Every source plays at about this RMS, so changing sound never jumps in loudness. */
const val TARGET_RMS = 0.2f

private val calibrations = java.util.concurrent.ConcurrentHashMap<String, Float>()

/**
 * Runs a twin of the source (same recipe, fixed seed) and returns the gain that brings it to
 * [TARGET_RMS]. Long enough to hold several waves or gusts; deterministic, and computed once per
 * sound per process, never on the per-sample path.
 */
internal fun calibrate(key: String, rate: Int, seconds: Int, make: (Long) -> Source): Float =
    calibrations.getOrPut("$key@$rate") {
        val twin = make(CALIBRATION_SEED)
        var sum = 0.0
        val n = rate * seconds
        repeat(n) { val x = twin.next(); sum += x * x }
        val rms = sqrt(sum / n)
        if (rms > 0) (TARGET_RMS / rms).toFloat() else 0f
    }

private const val CALIBRATION_SEED = 0x5EEDL

fun noiseSource(colour: NoiseColour, rate: Int, seed: Long): Source {
    val make: (Long) -> Source = { s -> rawNoise(colour, rate, s) }
    val gain = calibrate(colour.name, rate, 4, make)
    val raw = make(seed)
    return Source { raw.next() * gain }
}

internal fun rawNoise(colour: NoiseColour, rate: Int, seed: Long): Source {
    val rng = Pcg32.seeded(seed)
    return when (colour) {
        NoiseColour.WHITE -> Source { rng.nextSigned() }
        NoiseColour.PINK -> pink(rng)
        NoiseColour.BROWN -> brown(rng, rate)
        NoiseColour.GREY -> {
            // Generic grey: pink shaped by a rough inverse of a mid-level equal-loudness contour
            // (more low end, a dip where the ear is most sensitive, a little air). Not ISO 226 data,
            // and not his own hearing: v0.2's threshold curve replaces it.
            val p = pink(rng)
            val low = Biquad().lowShelf(rate, 150.0, 9.0)
            val dip = Biquad().peaking(rate, 3500.0, -6.0, 1.0)
            val air = Biquad().highShelf(rate, 9000.0, 4.0)
            Source { air.process(dip.process(low.process(p.next().toDouble()))).toFloat() }
        }
        NoiseColour.BLUE -> {
            // Soft blue: rises gently toward the treble for high-pitched tinnitus while rolling off
            // above 8.5 kHz so it stays airy rather than sharp.
            val tilt = Biquad().highShelf(rate, 1200.0, 9.0)
            val softTop = Biquad().lowPass(rate, 8500.0)
            val dc = Biquad().highPass(rate, 80.0)
            Source { softTop.process(tilt.process(dc.process(rng.nextSigned().toDouble()))).toFloat() }
        }
    }
}

/** Paul Kellet's refined pink filter: within about 0.5 dB of -3 dB/octave across the audible band. */
private fun pink(rng: Pcg32): Source {
    var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
    return Source {
        val w = rng.nextSigned().toDouble()
        b0 = 0.99886 * b0 + w * 0.0555179
        b1 = 0.99332 * b1 + w * 0.0750759
        b2 = 0.96900 * b2 + w * 0.1538520
        b3 = 0.86650 * b3 + w * 0.3104856
        b4 = 0.55000 * b4 + w * 0.5329522
        b5 = -0.7616 * b5 - w * 0.0168980
        val out = b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362
        b6 = w * 0.115926
        out.toFloat()
    }
}

/** A leaky integrator of white noise (-6 dB/octave), high-passed at 20 Hz so it never drifts. */
private fun brown(rng: Pcg32, rate: Int): Source {
    var level = 0.0
    val dc = Biquad().highPass(rate, 20.0)
    return Source {
        level = 0.998 * level + 0.05 * rng.nextSigned()
        dc.process(level).toFloat()
    }
}

/**
 * White noise through two band-passes at [centre] Hz, [widthTenths] tenths of an octave wide,
 * brought to [TARGET_RMS] like every other sound. A soft hiss shaped around a pitch.
 */
fun bandSource(centre: Int, widthTenths: Int, rate: Int, seed: Long): Source {
    val make: (Long) -> Source = { s -> rawBand(centre, widthTenths, rate, s) }
    val gain = calibrate("band$centre/$widthTenths", rate, 2, make)
    val raw = make(seed)
    return Source { raw.next() * gain }
}

private fun rawBand(centre: Int, widthTenths: Int, rate: Int, seed: Long): Source {
    val rng = Pcg32.seeded(seed)
    val n = widthTenths / 10.0
    val q = Math.pow(2.0, n / 2) / (Math.pow(2.0, n) - 1)
    val hz = centre.toDouble().coerceAtMost(rate * 0.45)
    val a = Biquad().bandPass(rate, hz, q)
    val b = Biquad().bandPass(rate, hz, q)
    return Source { b.process(a.process(rng.nextSigned().toDouble())).toFloat() }
}

/**
 * Synthesised continuous ambiences (e.g. [Ambience.OM_HUM]): calibrated to [TARGET_RMS] like every
 * other layer, infinite and gapless with zero external asset dependency.
 */
fun synthesizedAmbienceSource(ambience: Ambience, rate: Int, seed: Long): Source {
    val make: (Long) -> Source = { s -> rawSynthesizedAmbience(ambience, rate, s) }
    val gain = calibrate("synth:${ambience.name}", rate, 6, make)
    val raw = make(seed)
    return Source { raw.next() * gain }
}

private fun rawSynthesizedAmbience(ambience: Ambience, rate: Int, seed: Long): Source = when (ambience) {
    Ambience.OM_HUM -> rawMonasticHum(rate, seed)
    else -> Source { 0f }
}

/**
 * Warm, slowly undulating Buddhist monastic chant / Om drone (136.1 Hz fundamental): two softly
 * detuned voices, a gentle sub-octave chest hum, natural fifth & vowel overtones modulated by
 * incommensurate slow breath LFOs (23 s & 37 s), plus a whisper of filtered breath air.
 */
private fun rawMonasticHum(rate: Int, seed: Long): Source {
    val rng = Pcg32.seeded(seed)
    val air = pink(rng)
    val airLp = Biquad().lowPass(rate, 580.0)
    val airHp = Biquad().highPass(rate, 180.0)
    val warmLp = Biquad().lowPass(rate, 540.0)
    val dcHp = Biquad().highPass(rate, 35.0)

    val twoPi = 2.0 * kotlin.math.PI
    val invRate = 1.0 / rate
    var phSub = (seed % 997) * 0.006
    var phA = ((seed / 3) % 991) * 0.006
    var phB = ((seed / 7) % 983) * 0.006
    var phFifth = 0.0
    var ph2 = 0.0
    var ph3 = 0.0
    var lfoPitch1 = ((seed / 11) % 628) * 0.01
    var lfoPitch2 = ((seed / 17) % 628) * 0.01
    var lfoBreath = ((seed / 23) % 628) * 0.01
    var lfoOvertone = ((seed / 29) % 628) * 0.01

    return Source {
        // Ultra-slow incommensurate LFOs: organic monastic sway without mechanical repetition.
        lfoPitch1 += twoPi * 0.043 * invRate; if (lfoPitch1 >= twoPi) lfoPitch1 -= twoPi
        lfoPitch2 += twoPi * 0.027 * invRate; if (lfoPitch2 >= twoPi) lfoPitch2 -= twoPi
        lfoBreath += twoPi * 0.068 * invRate; if (lfoBreath >= twoPi) lfoBreath -= twoPi
        lfoOvertone += twoPi * 0.051 * invRate; if (lfoOvertone >= twoPi) lfoOvertone -= twoPi

        val pitchDrift = 0.42 * kotlin.math.sin(lfoPitch1) + 0.25 * kotlin.math.sin(lfoPitch2)
        val f0 = 136.1 + pitchDrift
        val fA = f0 - 0.38
        val fB = f0 + 0.38

        phSub += twoPi * (f0 * 0.5) * invRate; if (phSub >= twoPi) phSub -= twoPi
        phA += twoPi * fA * invRate; if (phA >= twoPi) phA -= twoPi
        phB += twoPi * fB * invRate; if (phB >= twoPi) phB -= twoPi
        phFifth += twoPi * (f0 * 1.5) * invRate; if (phFifth >= twoPi) phFifth -= twoPi
        ph2 += twoPi * (f0 * 2.0) * invRate; if (ph2 >= twoPi) ph2 -= twoPi
        ph3 += twoPi * (f0 * 3.0) * invRate; if (ph3 >= twoPi) ph3 -= twoPi

        val breathEnv = 0.88 + 0.12 * kotlin.math.sin(lfoBreath)
        val overtoneEnv = 0.055 + 0.045 * (0.5 + 0.5 * kotlin.math.sin(lfoOvertone))
        val fifthEnv = 0.13 + 0.07 * (0.5 + 0.5 * kotlin.math.cos(lfoPitch2))

        val voice = 0.24 * kotlin.math.sin(phSub) +
            0.52 * kotlin.math.sin(phA) +
            0.48 * kotlin.math.sin(phB) +
            fifthEnv * kotlin.math.sin(phFifth) +
            0.22 * kotlin.math.sin(ph2) +
            overtoneEnv * kotlin.math.sin(ph3)
        val whisper = airHp.process(airLp.process(air.next().toDouble())) * 0.032
        dcHp.process(warmLp.process(voice * breathEnv + whisper)).toFloat()
    }
}
