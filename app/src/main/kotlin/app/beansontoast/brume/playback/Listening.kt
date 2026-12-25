package app.beansontoast.brume.playback

import app.beansontoast.brume.Settings
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.SavedMix
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import app.beansontoast.brume.data.Journal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

/** The two mixes Brume always has. Each keeps the last sounds, tones and timer it was given. */
enum class House(val first: Mix) {
    SLEEP(Mix(listOf(MixLayer(Sound.Noise(NoiseColour.BROWN)), MixLayer(Sound.Recorded(Ambience.RAIN))), 45)),
    SETTLE(Mix(listOf(MixLayer(Sound.Noise(NoiseColour.PINK)), MixLayer(Sound.Recorded(Ambience.SEA))), null)),
}

/** The mix as it stands: its sounds, their tones and when it stops. Levels stay with each output. */
val PlayerUi.asMix get() = Mix(mix, timerMinutes, timerUntil)

/**
 * Which mix is being listened to, and what a touch does to it. Sleep and Settle remember every change
 * made while they are on; anything started from the tiles is free and changes neither. A saved mix
 * only changes when asked to ([replace]).
 */
class Listening(private val player: Player, private val settings: Settings, private val journal: Journal, private val scope: CoroutineScope) {
    private val _current = MutableStateFlow<String?>(null)
    /** A [House] name or a saved mix's id while one of them is on; null for a free mix. */
    val current: StateFlow<String?> = _current

    val saved: Flow<List<SavedMix>> = journal.mixes

    /** What [house] would start: what it was last left with, or its first mix. Never empty. */
    fun mixOf(house: House): Mix = Mix.decode(settings.sceneMix(house.name))?.takeIf { it.layers.isNotEmpty() } ?: house.first

    fun start(house: House) = start(house.name, mixOf(house))

    /** Starts a saved mix. Its levels come back only on the output they were set for. */
    fun start(saved: SavedMix) {
        start(saved.id, saved.mix) {
            val here = player.ui.value.output?.key
            saved.mix.sounds.forEach { s -> saved.levelOn(here, s)?.let { player.setLevel(s, it) } }
        }
    }

    private fun start(id: String?, mix: Mix, levels: () -> Unit = {}) {
        _current.value = id
        player.selectMode(Mode.SOUNDS)
        player.setMix(mix.layers)
        levels()
        player.setTimer(mix.timer, mix.until)
        if (!player.ui.value.playing) player.play()
    }

    /** What a session would put under itself: what is on, else the mix last on, else [house]'s. */
    fun underneath(house: House): List<Sound> = player.ui.value.sounds.ifEmpty { mixOf(house).sounds }

    /** Starts the sound under a session, fading in as ever. Already playing, it plays on. True when this started it. */
    fun startUnderneath(house: House): Boolean {
        val ui = player.ui.value
        if (ui.playing && ui.mode == Mode.SOUNDS) return false
        if (ui.sounds.isEmpty()) start(house) else { player.selectMode(Mode.SOUNDS); player.play() }
        return true
    }

    /** A touch on a tile. Silent, it starts that sound alone; otherwise it puts it in the mix, or takes it out. */
    fun touch(sound: Sound) {
        val ui = player.ui.value
        when {
            !ui.held || ui.mode == Mode.TONES -> start(null, Mix(listOf(MixLayer(sound)), ui.timerMinutes, ui.timerUntil))
            sound in ui.sounds -> remove(sound)
            else -> { player.add(sound); if (!ui.playing) player.play(); keep() }
        }
    }

    fun remove(sound: Sound) {
        player.remove(sound)
        if (player.ui.value.sounds.isEmpty()) _current.value = null else keep()
    }

    fun setTone(sound: Sound, tone: Float) { player.setTone(sound, tone); keep() }

    fun setTimer(minutes: Int?, until: Int? = null) {
        player.setTimer(minutes, until)
        if (player.ui.value.mode == Mode.SOUNDS) keep()
    }

    /** Silence at once, and a softer next start: for a saved mix too, whose own levels would undo it. */
    fun tooLoud() {
        player.tooLoud()
        val id = _current.value ?: return
        val levels = player.ui.value.levels
        scope.launch { saved.first().firstOrNull { it.id == id }?.let { journal.saveMix(it.softened(levels)) } }
    }

    /** Sleep and Settle take each change as it is made. */
    private fun keep() {
        val house = House.entries.firstOrNull { it.name == _current.value } ?: return
        settings.setSceneMix(house.name, player.ui.value.asMix.encode())
    }

    /** Keeps what is on under [name], or « [name] 2 » when it is taken, and returns it. */
    suspend fun keepAs(name: String): SavedMix {
        val now = System.currentTimeMillis()
        val mix = SavedMix(UUID.randomUUID().toString(), SavedMix.freeName(name, saved.first().map { it.name }), Mix(emptyList()), createdAt = now).filled()
        journal.saveMix(mix)
        _current.value = mix.id
        return mix
    }

    /** What is on takes the place of what [saved] held; its name stays. */
    suspend fun replace(saved: SavedMix) { journal.saveMix(saved.filled()); _current.value = saved.id }

    /** Sleep or Settle becomes what is on. */
    fun replace(house: House) { _current.value = house.name; keep() }

    /** An empty name keeps the old one. */
    suspend fun rename(saved: SavedMix, name: String) { if (name.isNotBlank()) journal.saveMix(saved.copy(name = name.trim())) }

    suspend fun delete(saved: SavedMix) { journal.deleteMix(saved); if (_current.value == saved.id) _current.value = null }

    /** Undoes [delete]: the mix comes back where it was. */
    suspend fun restore(saved: SavedMix) = journal.saveMix(saved)

    private fun SavedMix.filled(): SavedMix {
        val ui = player.ui.value
        return copy(mix = ui.asMix, levels = ui.sounds.associateWith(ui::level), output = ui.output?.key)
    }
}
