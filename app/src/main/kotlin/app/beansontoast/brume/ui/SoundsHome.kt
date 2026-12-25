package app.beansontoast.brume.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import app.beansontoast.brume.R
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.playback.House
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.playback.Status
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.Icon
import app.beansontoast.brume.ui.kit.Link
import app.beansontoast.brume.ui.kit.LocalProportion
import app.beansontoast.brume.ui.kit.LocalRoom
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Motif
import app.beansontoast.brume.ui.kit.MotifStrip
import app.beansontoast.brume.ui.kit.MotifTile
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.TileState
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.bigText
import app.beansontoast.brume.ui.kit.focusRing
import app.beansontoast.brume.ui.kit.pressed
import app.beansontoast.brume.ui.kit.unseen
import app.beansontoast.design.tabular
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The nine sounds on the first page, always in this order: a place learnt with the thumb stays true. */
private val NINE: List<Sound> = listOf(
    Sound.Noise(NoiseColour.BROWN), Sound.Recorded(Ambience.RAIN), Sound.Recorded(Ambience.SEA),
    Sound.Recorded(Ambience.WIND), Sound.Recorded(Ambience.FIRE), Sound.Recorded(Ambience.BIRDS),
    Sound.Noise(NoiseColour.PINK), Sound.Recorded(Ambience.TRAIN), Sound.Recorded(Ambience.NIGHT),
)

/** All fifteen, the noises first. */
internal val FIFTEEN: List<Sound> = listOf(NoiseColour.BROWN, NoiseColour.PINK, NoiseColour.GREY, NoiseColour.WHITE).map { Sound.Noise(it) } + listOf(
    Ambience.RAIN, Ambience.RAIN_TERRACE, Ambience.STORM, Ambience.SEA, Ambience.STREAM, Ambience.WIND, Ambience.FIRE, Ambience.BIRDS,
    Ambience.NIGHT, Ambience.CAFE, Ambience.TRAIN,
).map { Sound.Recorded(it) }

@get:StringRes val House.title get() = when (this) { House.SLEEP -> R.string.scene_sleep; House.SETTLE -> R.string.scene_settle }

/** Where the first page leads. */
class SoundsNav(val resume: () -> Unit = {}, val touch: (Sound) -> Unit = {}, val all: () -> Unit = {}, val mixes: (() -> Unit)? = null, val tones: (() -> Unit)? = null)

/**
 * Brume's first page. On top, what to go back to: the mix of the hour while nothing is on, or what is
 * playing. Under it, the sounds: a touch starts one and stays here, the next touch adds another.
 *
 * Nothing here moves when a sound starts or stops: the next tile is under the finger already. The
 * bar's room, the line over the tiles and the top tile's two lines are kept whatever they hold.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundsHome(ui: PlayerUi, house: House, houseMix: Mix, nav: SoundsNav) = Page(stringResource(R.string.tab_sounds)) { Filled({
    if (ui.held) ResumeTile(
        sounds = ui.sounds,
        name = stringResource(if (ui.playing) R.string.ux_now_playing else R.string.home_paused),
        lines = when {
            ui.playing && ui.timerRemainingMinutes != null -> listOf(soundNames(ui.sounds), chosen(ui.sounds.size)).map { stringResource(R.string.home_mix_left, it, duration(ui.timerRemainingMinutes)) }
            else -> listOf(soundNames(ui.sounds), chosen(ui.sounds.size))
        },
        glyph = if (ui.playing) Glyph.OPEN else Glyph.PLAY, act = stringResource(if (ui.playing) R.string.ux_open_playing else R.string.home_resume), onClick = nav.resume,
    ) else ResumeTile(
        houseMix.sounds, stringResource(house.title), listOf(mixLine(houseMix)), Glyph.PLAY, stringResource(R.string.home_start), nav.resume,
    )
    // Why it stopped is said here, and the timer's end.
    Box {
        (listOf(R.string.home_touch) + Status.entries.map { it.words() }).forEach { Text(stringResource(it), Modifier.unseen(), style = Type.label) }
        val line = if (ui.playing) null else ui.status?.takeIf { ui.held || it == Status.TIMER }?.words() ?: R.string.home_touch.takeIf { !ui.held }
        if (line != null) Text(stringResource(line), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Type.label, color = LocalTokens.current.muted)
    }
}, NINE.size, { TileGrid(NINE, ui, Dp.Unspecified, nav.touch) }) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Link(stringResource(R.string.home_all), nav.all, end = Glyph.OPEN)
        nav.mixes?.let { Link(stringResource(R.string.home_mixes), it, end = Glyph.OPEN) }
        nav.tones?.let { Link(stringResource(R.string.scene_tones), it, end = Glyph.OPEN) }
    }
} }

/** [top], then tiles as tall as the screen lets them be within reason, then [foot] at the bottom. */
@Composable
private fun Filled(top: @Composable () -> Unit, tiles: Int, grid: @Composable () -> Unit, foot: @Composable () -> Unit) {
    val room = LocalRoom.current
    val rows = (tiles + columns() - 1) / columns()
    val least = 120.dp * LocalProportion.current; val most = 160.dp * LocalProportion.current
    Layout({ Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { top() }; grid(); foot() }) { (head, tilesOf, links), c ->
        val loose = Constraints(maxWidth = c.maxWidth)
        val a = head.measure(loose); val z = links.measure(loose)
        val gap = 14.dp.roundToPx(); val between = GAP.roundToPx() * (rows - 1)
        val left = room.roundToPx() - a.height - z.height - 2 * gap - between
        val g = tilesOf.measure(Constraints.fixed(c.maxWidth, (left / rows).coerceIn(least.roundToPx(), most.roundToPx()) * rows + between))
        val height = maxOf(room.roundToPx(), a.height + g.height + z.height + 2 * gap)
        layout(c.maxWidth, height) { a.placeRelative(0, 0); g.placeRelative(0, a.height + gap); z.placeRelative(0, height - z.height) }
    }
}

/** Every sound at once, the comfort sound last if one is in the mix. */
@Composable
fun AllSounds(ui: PlayerUi, onBack: () -> Unit, onTouch: (Sound) -> Unit) {
    val n = if (ui.held) ui.sounds.size else 0
    Page(stringResource(R.string.home_all), onBack, end = { Text(if (n == 0) "" else chosen(n), style = Type.label, color = LocalTokens.current.muted) }) { TileGrid(FIFTEEN + ui.sounds.filterIsInstance<Sound.Band>(), ui, 107.dp, onTouch) }
}

private val GAP = 12.dp

/** Three tiles a row, two from font scale 1.3. */
@Composable private fun columns() = if (bigText()) 2 else 3

/** « 3 chosen ». */
@Composable private fun chosen(n: Int) = pluralStringResource(R.plurals.sounds_chosen, n, n)

/** With no [height], the rows share the height given. */
@Composable
private fun TileGrid(sounds: List<Sound>, ui: PlayerUi, height: Dp, onTouch: (Sound) -> Unit) {
    val columns = columns()
    val shared = !height.isSpecified
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        sounds.chunked(columns).forEach { line ->
            Row(if (shared) Modifier.weight(1f) else Modifier, Arrangement.spacedBy(GAP)) {
                line.forEach { s ->
                    val state = if (!ui.held || s !in ui.sounds) TileState.IDLE else if (ui.playing) TileState.PLAYING else TileState.PAUSED
                    MotifTile(Motif.of(s), stringResource(s.shortLabel()), state, { onTouch(s) }, Modifier.weight(1f), height, spoken = stringResource(s.label()))
                }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * A mix under its own motifs, side by side, with its name, what is in it and one thing to do. Of
 * [lines], the first that fits in two is written, and the room of two is always kept.
 */
@Composable
private fun ResumeTile(sounds: List<Sound>, name: String, lines: List<String>, glyph: Glyph, act: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxWidth().pressed(source).focusRing(source, 30.dp).clip(RoundedCornerShape(30.dp))
        .clickable(source, indication = null, role = Role.Button, onClick = onClick)
        .semantics(mergeDescendants = true) { contentDescription = "$name. ${lines.first()}. $act" }) {
        MotifStrip(sounds.map { Motif.of(it) }, Modifier.matchParentSize())
        Row(Modifier.heightIn(min = 124.dp * LocalProportion.current).padding(10.dp).padding(top = 36.dp * LocalProportion.current).align(Alignment.BottomStart).fillMaxWidth()
            .clip(RoundedCornerShape(22.dp)).background(t.ground).heightIn(min = 68.dp).padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f), Alignment.CenterStart) {
                val style = Type.label.tabular()
                val measurer = rememberTextMeasurer()
                val line = lines.firstOrNull { measurer.measure(it, style, constraints = Constraints(maxWidth = constraints.maxWidth)).lineCount <= 2 } ?: lines.last()
                Column(Modifier.unseen()) { Text(name, style = Type.resume); Text("\n", style = style) }
                Column {
                    Text(name, style = Type.resume)
                    Text(line, style = style, color = t.muted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(t.solid), contentAlignment = Alignment.Center) { Icon(glyph, color = t.onSolid) }
        }
    }
}

@Composable
internal fun soundNames(sounds: List<Sound>): String = sounds.map { stringResource(it.shortLabel()) }.joinToString(" + ")

/** « Brown + Rain, 45 min ». */
@Composable
internal fun mixLine(mix: Mix): String = stringResource(R.string.home_mix_line, soundNames(mix.sounds),
    mix.timer?.let { duration(it) } ?: stringResource(R.string.home_no_timer))

/** « 45 min », « 90 min », « 1 h 15 », « 2 h ». */
@Composable
internal fun duration(minutes: Int): String = when {
    minutes <= 60 || minutes == 90 -> stringResource(R.string.timer_minutes, minutes)
    minutes % 60 == 0 -> stringResource(R.string.timer_hours, minutes / 60)
    else -> stringResource(R.string.timer_hours_minutes, minutes / 60, minutes % 60)
}

@StringRes internal fun Status.words() = when (this) {
    Status.TOO_LOUD -> R.string.status_too_loud
    Status.ROUTE -> R.string.status_route
    Status.FOCUS -> R.string.status_focus
    Status.TIMER -> R.string.status_timer
}
