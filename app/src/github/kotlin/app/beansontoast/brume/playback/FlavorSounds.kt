package app.beansontoast.brume.playback

import androidx.annotation.RawRes
import app.beansontoast.brume.R
import app.beansontoast.brume.core.sound.Ambience

/**
 * Author-owned ambient music tracks (Google Flow Music tracks generated under the author's paid
 * Google AI plan, SynthID watermark preserved; user-toggleable under Settings › Activities › Music
 * and declared under `NonFreeAssets` in the F-Droid recipe).
 */
internal object FlavorSounds {
    val music: List<Ambience> = listOf(Ambience.KISSATEN, Ambience.INTROSPECTION)

    fun isAvailable(ambience: Ambience): Boolean = true

    @RawRes fun rawOrNull(ambience: Ambience): Int? = when (ambience) {
        Ambience.KISSATEN -> R.raw.sound_kissaten
        Ambience.INTROSPECTION -> R.raw.sound_introspection
        else -> null
    }
}
