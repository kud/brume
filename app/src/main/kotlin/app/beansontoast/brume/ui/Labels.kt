package app.beansontoast.brume.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.beansontoast.brume.R
import app.beansontoast.brume.core.learn.Tag
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Balance
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import app.beansontoast.brume.playback.Output
import app.beansontoast.brume.playback.OutputKind
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.core.sound.Tone
import kotlin.math.roundToInt

/* What the player can be asked, and the words for what it plays. */

class ListenActions(
    /** The mixer: add a sound as a new layer, take one out, set one's level or (a noise's) tone. */
    val add: (Sound) -> Unit = {},
    val remove: (Sound) -> Unit = {},
    val level: (Sound, Float) -> Unit = { _, _ -> },
    val tone: (Sound, Float) -> Unit = { _, _ -> },
    val timer: (Int?) -> Unit = {},
    val toggle: () -> Unit = {},
    val tooLoud: () -> Unit = {},
    val mode: (Mode) -> Unit = {},
    val tones: ToneActions = ToneActions(),
    val balance: (Float) -> Unit = {},
    /** Opens the system's output switcher. */
    val output: () -> Unit = {},
)

/** What the tone panel can ask of the player. */
class ToneActions(
    val pitch: (Int) -> Unit = {},
    val level: (Float) -> Unit = {},
    val trim: (tone: Int, trim: Float) -> Unit = { _, _ -> },
    val match: (Boolean) -> Unit = {},
)

/**
 * The view of [ui] and the actions as one tab sees them: playing only when its own mode plays,
 * and any start or choice there switches the engine to that mode first, which stops the other.
 */
internal fun forMode(ui: PlayerUi, actions: ListenActions, mode: Mode): Pair<PlayerUi, ListenActions> {
    val mine = ui.mode == mode
    fun claim() { if (!mine) actions.mode(mode) }
    val view = ui.copy(mode = mode, playing = ui.playing && mine, timerRemainingMinutes = if (mine) ui.timerRemainingMinutes else null)
    return view to ListenActions(
        add = { claim(); actions.add(it) },
        remove = { claim(); actions.remove(it) },
        level = actions.level, tone = actions.tone, timer = actions.timer,
        toggle = { if (mine) actions.toggle() else { actions.mode(mode); if (!ui.playing) actions.toggle() } },
        tooLoud = actions.tooLoud, mode = actions.mode, balance = actions.balance, output = actions.output,
        tones = ToneActions(
            pitch = { claim(); actions.tones.pitch(it) }, level = actions.tones.level,
            trim = { i, v -> claim(); actions.tones.trim(i, v) }, match = { claim(); actions.tones.match(it) },
        ),
    )
}

@StringRes fun NoiseColour.label() = when (this) {
    NoiseColour.WHITE -> R.string.noise_white
    NoiseColour.PINK -> R.string.noise_pink
    NoiseColour.BROWN -> R.string.noise_brown
    NoiseColour.GREY -> R.string.noise_grey
}

@StringRes fun Ambience.label() = when (this) {
    Ambience.RAIN -> R.string.nature_rain
    Ambience.RAIN_TERRACE -> R.string.nature_rain_terrace
    Ambience.STORM -> R.string.nature_storm
    Ambience.WIND -> R.string.nature_wind
    Ambience.SEA -> R.string.nature_sea
    Ambience.STREAM -> R.string.nature_stream
    Ambience.BIRDS -> R.string.nature_birds
    Ambience.NIGHT -> R.string.nature_night
    Ambience.FIRE -> R.string.nature_fire
    Ambience.CAFE -> R.string.nature_cafe
    Ambience.TRAIN -> R.string.nature_train
}

@StringRes fun Sound.label() = when (this) {
    is Sound.Noise -> colour.label()
    is Sound.Recorded -> ambience.label()
    is Sound.Band -> R.string.sound_band
}

/** The name on a tile's plate, where the full one would not fit; TalkBack still says the full one. */
@StringRes fun Sound.shortLabel() = if (this is Sound.Band) R.string.sound_band_kind else when ((this as? Sound.Recorded)?.ambience) {
    Ambience.RAIN_TERRACE -> R.string.short_patio
    Ambience.STORM -> R.string.short_storm
    Ambience.FIRE -> R.string.short_fire
    Ambience.TRAIN -> R.string.short_train
    else -> label()
}

/** What plays, for the notification; the app's name with nothing in the mix. */
fun soundLabel(context: Context, ui: PlayerUi): String = if (ui.mode == Mode.TONES) context.getString(R.string.mode_tones) else ui.sounds.joinToString(" + ") { context.getString(it.label()) }.ifEmpty { context.getString(R.string.app_name) }

/** A tone told in words: « Soft 4 », « Even », « Bright 2 », never a bare number or a colour. */
@Composable
internal fun toneWords(tone: Float): String {
    val steps = (tone / Tone.STEP).roundToInt()
    return when {
        steps < 0 -> stringResource(R.string.mixer_tone_soft, -steps)
        steps > 0 -> stringResource(R.string.mixer_tone_bright, steps)
        else -> stringResource(R.string.mixer_tone_even)
    }
}

@StringRes internal fun Tag.word() = when (this) {
    Tag.CAFFEINE -> R.string.tag_caffeine
    Tag.ALCOHOL -> R.string.tag_alcohol
    Tag.STRESS -> R.string.tag_stress
    Tag.POOR_SLEEP -> R.string.tag_poor_sleep
}

/** "Centre", "Left 30%", "Right 100%": the words the row shows and TalkBack reads. */
@Composable
internal fun balanceText(balance: Float): String {
    val b = Balance.snap(balance)
    return when {
        b < 0f -> stringResource(R.string.balance_left, Balance.percent(b))
        b > 0f -> stringResource(R.string.balance_right, Balance.percent(b))
        else -> stringResource(R.string.balance_centre)
    }
}

@Composable
internal fun outputText(output: Output): String = output.name ?: stringResource(
    when (output.kind) {
        OutputKind.SPEAKER -> R.string.output_speaker
        OutputKind.WIRED -> R.string.output_wired
        OutputKind.BLUETOOTH -> R.string.output_bluetooth
        OutputKind.HEARING_AID -> R.string.output_hearing_aid
        OutputKind.USB -> R.string.output_usb
        OutputKind.OTHER -> R.string.output_other
    },
)
