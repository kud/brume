package app.beansontoast.brume.playback

import androidx.annotation.RawRes
import app.beansontoast.brume.core.sound.Ambience

/**
 * Musical soundscapes bundled only in flavours that permit them. The F-Droid build ships strictly
 * CC0 field recordings and pure-Kotlin synthesis, so no extra music loops are registered here.
 */
internal object FlavorSounds {
    val music: List<Ambience> = emptyList()

    fun isAvailable(ambience: Ambience): Boolean = !ambience.isMusic

    @RawRes fun rawOrNull(ambience: Ambience): Int? = null
}
