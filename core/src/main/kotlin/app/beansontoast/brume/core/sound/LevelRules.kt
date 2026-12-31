package app.beansontoast.brume.core.sound

import kotlin.math.pow

/**
 * How loud Brume plays (Erwann, 2026-12-28): the phone or the television sets the loudness, and
 * nothing in the app does. What is left here is the balance between sounds that play together, one
 * percentage each, and the rules that keep a start gentle.
 */
object LevelRules {
    /** A sound's level is 0..1, its percentage. 0 is silence; a sound alone, or just added, is at full. */
    const val FULL = 1f

    const val FADE_IN_SECONDS = 3.0
    /** The first start after the update that plays at full level: long enough to reach for the volume keys. */
    const val FIRST_FULL_FADE_SECONDS = 12.0
    /** Graceful exhale when the user pauses the soundscape. */
    const val PAUSE_FADE_SECONDS = 1.8
    /** Prompt fade-out when audio focus is lost or headphones disconnect. */
    const val QUICK_PAUSE_FADE_SECONDS = 0.25
    /** A layer taken out of the mix fades away over this, so the others are left in peace. */
    const val REMOVE_FADE_SECONDS = 1.0
    const val GAIN_RAMP_SECONDS = 0.02
    const val SLEEP_FADE_SECONDS = 300.0

    /** Sleep timer choices in minutes; null is off. "Until morning" waits for the night-level rules. */
    val SLEEP_MINUTES = listOf(20, 45, 90)

    private const val FLOOR_DB = -48.0
    private const val TOP_DB = -6.0

    /** Slider to linear gain: an even step in dB, so the slider feels even to the ear. */
    fun gainFor(level: Float): Float {
        val l = level.coerceIn(0f, 1f)
        if (l == 0f) return 0f
        val db = FLOOR_DB + (TOP_DB - FLOOR_DB) * l
        return 10.0.pow(db / 20).toFloat()
    }

    fun clampLevel(level: Float): Float = level.coerceIn(0f, 1f)

    /** What a sound with no level of its own played at, before percentages. */
    const val OLD_DEFAULT = 0.3f

    /**
     * The percentages for a mix stored with the [old] absolute levels: the loudest at 100 %, the
     * others as far below it as they were. Levels are even in dB, so that is the same step for all,
     * and the balance sounds exactly as it did. Silence stays silence. [set] holds the percentages
     * some of these sounds already have: they are kept, and the others are placed around them.
     */
    fun <S> percentages(old: Map<S, Float>, set: Map<S, Float> = emptyMap()): Map<S, Float> {
        val anchor = old.filter { (s, l) -> l > 0f && (set[s] ?: 0f) > 0f }.maxByOrNull { it.value }
        val loudest = old.values.maxOrNull() ?: 0f
        val step = if (anchor != null) set.getValue(anchor.key) - anchor.value else FULL - loudest
        return old.mapValues { (s, l) -> set[s] ?: if (l == 0f && loudest > 0f) 0f else clampLevel(l + step) }
    }
}
