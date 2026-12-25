package app.beansontoast.brume.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.learn.Evidence
import app.beansontoast.brume.core.sound.TonePattern
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.Link
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.NamedSlider
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.Slider
import app.beansontoast.brume.ui.kit.Stepper
import app.beansontoast.brume.ui.kit.Type
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.map

class TonesNav(val how: () -> Unit = {}, val trims: () -> Unit = {}, val timer: () -> Unit = {}, val find: () -> Unit = {})

/**
 * The tone pattern: one pitch, one level. It never plays with the sounds: starting it ends them, and
 * leaving its pages pauses it. [ui] and [actions] are its own view of the player (`forMode`).
 */
@Composable
fun TonesPage(ui: PlayerUi, actions: ListenActions, nav: TonesNav, onBack: () -> Unit) {
    val tones = ui.tones
    val pitch = stringResource(R.string.tones_pitch_value, tones.pitch)
    Page(stringResource(R.string.tab_tones), onBack, end = { Link(stringResource(R.string.tones_how), nav.how, end = Glyph.OPEN) }) {
        ChoiceRow {
            Choice(stringResource(R.string.ux_tones_heading), !tones.match, { actions.tones.match(false) })
            Choice(stringResource(R.string.tones_match), tones.match, { actions.tones.match(true) })
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val name = stringResource(R.string.tones_pitch)
            Text(name, Modifier.semantics { heading() }, style = Type.heading)
            // 1 %, about a sixth of a semitone: fine enough to settle what the slider overshoots.
            Stepper(pitch, stringResource(R.string.tones_pitch_down), stringResource(R.string.tones_pitch_up), { up -> actions.tones.pitch((tones.pitch * if (up) 1.01 else 0.99).roundToInt()) },
                canDown = tones.pitch > TonePattern.PITCH_MIN, canUp = tones.pitch < TonePattern.PITCH_MAX)
            Slider(positionOf(tones.pitch), { actions.tones.pitch(pitchAt(it)) }, name, pitch, steps = 200)
        }
        NamedSlider(stringResource(R.string.level_title), stringResource(loudWord(ui.toneLevel)), ui.toneLevel, actions.tones.level, spoken = stringResource(R.string.tones_level_label))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val percents = tones.trims.map { (it * 100).roundToInt() }
            EntryRow(stringResource(R.string.tones_trims), if (percents.distinct().size == 1) stringResource(R.string.tones_trims_all, percents[0]) else percents.joinToString(" · ") { "$it" }, nav.trims)
            EntryRow(stringResource(R.string.listen_timer), ui.timerUntil?.let { stringResource(R.string.timer_stops_at, clock(it)) } ?: ui.timerMinutes?.let { duration(it) } ?: stringResource(R.string.home_no_timer).capital(), nav.timer)
            EntryRow(stringResource(R.string.finder_entry), null, nav.find)
        }
        Text(stringResource(R.string.tones_evidence_note), style = Type.label, color = LocalTokens.current.muted)
    }
    if (!ui.playing) PrimaryAction(stringResource(R.string.home_start), actions.toggle, Glyph.PLAY)
}

/** The four tones made even, so that none stands out. */
@Composable
fun ToneTrimsPage(ui: PlayerUi, actions: ListenActions, onBack: () -> Unit) {
    Page(stringResource(R.string.tones_trims), onBack) {
        Text(stringResource(R.string.tones_balance_help), color = LocalTokens.current.muted)
        val hz = TonePattern.frequencies(ui.tones.pitch)
        ui.tones.trims.forEachIndexed { i, trim ->
            NamedSlider(stringResource(R.string.tones_one, i + 1, hz[i]), stringResource(R.string.percent, (trim * 100).roundToInt()), trim, { actions.tones.trim(i, it) }, spoken = stringResource(R.string.tones_trim_label, i + 1))
        }
    }
    if (!ui.playing) PrimaryAction(stringResource(R.string.home_start), actions.toggle, Glyph.PLAY)
}

@Composable
fun TonesHowPage(onBack: () -> Unit) = Page(stringResource(R.string.tones_how), onBack) {
    EvidenceMark(Evidence.LITTLE, Modifier.padding(top = 4.dp))
    Text(stringResource(R.string.tones_note))
    Text(stringResource(R.string.ux_tones_session))
    Text(stringResource(R.string.tones_evidence_note), color = LocalTokens.current.muted)
}

/** A slider position 0..1 on a log scale, so each octave takes the same width. Rounded to 10 Hz. */
internal fun pitchAt(position: Float): Int =
    TonePattern.clampPitch((exp(logMin + (logMax - logMin) * position.coerceIn(0f, 1f)) / 10).roundToInt() * 10)

internal fun positionOf(pitch: Int): Float = ((ln(pitch.toDouble()) - logMin) / (logMax - logMin)).toFloat()

private val logMin = ln(TonePattern.PITCH_MIN.toDouble())
private val logMax = ln(TonePattern.PITCH_MAX.toDouble())
