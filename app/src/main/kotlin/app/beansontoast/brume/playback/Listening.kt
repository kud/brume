package app.beansontoast.brume.playback

import app.beansontoast.brume.Settings
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The two mixes Brume always has. Each keeps the last sounds, tones and timer it was given. */
enum class House(val first: Mix) {
    SLEEP(Mix(listOf(MixLayer(Sound.Noise(NoiseColour.BROWN)), MixLayer(Sound.Recorded(Ambience.RAIN))), 45)),
    SETTLE(Mix(listOf(MixLayer(Sound.Noise(NoiseColour.PINK)), MixLayer(Sound.Recorded(Ambience.SEA))), null)),
}

/** The mix as it stands: its sounds, their tones and the timer. Levels stay with each output. */
val PlayerUi.asMix get() = Mix(mix, timerMinutes)

/**
 * Which mix is being listened to, and what a touch does to it. Sleep and Settle remember every change
 * made while they are on; anything started from the tiles is free and changes neither.
 */
class Listening(private val player: Player, private val settings: Settings) {
    private val _current = MutableStateFlow<String?>(null)
    /** A [House] name while one of them is on; null for a free mix. */
    val current: StateFlow<String?> = _current

    /** What [house] would start: what it was last left with, or its first mix. Never empty. */
    fun mixOf(house: House): Mix = Mix.decode(settings.sceneMix(house.name))?.takeIf { it.layers.isNotEmpty() } ?: house.first

    fun start(house: House) = start(house.name, mixOf(house))

    private fun start(id: String?, mix: Mix) {
        _current.value = id
        player.selectMode(Mode.SOUNDS)
        player.setMix(mix.layers)
        player.setTimer(mix.timer)
        if (!player.ui.value.playing) player.play()
    }

    /** A touch on a tile. Silent, it starts that sound alone; otherwise it puts it in the mix, or takes it out. */
    fun touch(sound: Sound) {
        val ui = player.ui.value
        when {
            !ui.held || ui.mode == Mode.TONES -> start(null, Mix(listOf(MixLayer(sound)), ui.timerMinutes))
            sound in ui.sounds -> remove(sound)
            else -> { player.add(sound); if (!ui.playing) player.play(); keep() }
        }
    }

    fun remove(sound: Sound) {
        player.remove(sound)
        if (player.ui.value.sounds.isEmpty()) _current.value = null else keep()
    }

    fun setTone(sound: Sound, tone: Float) { player.setTone(sound, tone); keep() }
    fun setTimer(minutes: Int?) { player.setTimer(minutes); if (player.ui.value.mode == Mode.SOUNDS) keep() }

    /** Sleep and Settle take each change as it is made. */
    private fun keep() {
        val house = House.entries.firstOrNull { it.name == _current.value } ?: return
        settings.setSceneMix(house.name, player.ui.value.asMix.encode())
    }
}
