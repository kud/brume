package app.beansontoast.brume.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.sound.Balance
import app.beansontoast.brume.core.sound.SleepTimer
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.Tone
import app.beansontoast.brume.core.sound.Volume
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Fader
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.Icon
import app.beansontoast.brume.ui.kit.Link
import app.beansontoast.brume.ui.kit.LocalArrival
import app.beansontoast.brume.ui.kit.LocalProportion
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Motif
import app.beansontoast.brume.ui.kit.MotifStrip
import app.beansontoast.brume.ui.kit.NamedSlider
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.SecondaryButton
import app.beansontoast.brume.ui.kit.Sheet
import app.beansontoast.brume.ui.kit.Stepper
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.bigText
import app.beansontoast.brume.ui.kit.dashed
import app.beansontoast.brume.ui.kit.focusRing
import app.beansontoast.brume.ui.kit.pressed
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.map

/** Where the playing page leads, and what it asks for. */
class PlayingNav(
    val timer: () -> Unit = {}, val output: () -> Unit = {}, val add: () -> Unit = {},
    val setTimer: (Int?, Int?) -> Unit = { _, _ -> },
    val keep: () -> Unit = {}, val rename: () -> Unit = {},
)

@StringRes internal fun loudWord(level: Float) = when (Volume.band(level)) {
    0 -> R.string.volume_0; 1 -> R.string.volume_1; 2 -> R.string.volume_2; 3 -> R.string.volume_3; else -> R.string.volume_4
}

private fun percent(level: Float) = (level * 100).roundToInt()

/**
 * The mix as tall tiles that are its faders. Under them when it stops, where it is heard, and a way
 * to keep it. [keptAs] is the name it is kept under, as it stands now; null when it isn't.
 */
@Composable
fun Playing(ui: PlayerUi, actions: ListenActions, nav: PlayingNav, keptAs: String? = null, open: Sound? = null) {
    var opened by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver<Sound?, String>({ it?.key.orEmpty() }, { Sound.parse(it) })) { mutableStateOf(open) }
    val arrival = LocalArrival.current
    // The faders were the resume tile a moment ago: they are there at once, and the rest appears around them.
    val around = Modifier.graphicsLayer { alpha = arrival.value }
    var lies by remember(ui.sounds.size, bigText()) { mutableStateOf(false) }
    val left = ui.timerRemainingMinutes
    Page(stringResource(R.string.ux_now_playing), end = if (left == null) null else {
        { Link(duration(left), nav.timer, around.spokenAs(stringResource(R.string.timer_left_spoken, duration(left))), lead = Glyph.CLOCK) }
    }, onOverflow = { lies = true }) {
        if (ui.sounds.isEmpty()) Text(stringResource(R.string.play_empty), color = LocalTokens.current.muted)
        Faders(ui, actions, lies || bigText(), nav.add, { arrival.value }, around) { opened = it }
        Text(stringResource(if (!ui.playing && ui.status != null) ui.status.words() else R.string.play_hint), around.semantics { liveRegion = LiveRegionMode.Polite },
            style = Type.label, color = LocalTokens.current.muted)
        TimerChoices(ui, nav, around)
        val out: @Composable (Modifier) -> Unit = { m -> EntryRow(stringResource(R.string.play_output), outputLine(ui), nav.output, m) }
        val keep: @Composable (Modifier) -> Unit = { m ->
            if (keptAs != null) EntryRow(stringResource(R.string.play_kept), keptAs, nav.rename, m, end = { Text(stringResource(R.string.mix_rename), style = Type.row) })
            else EntryRow(stringResource(R.string.play_keep), stringResource(R.string.play_this_mix), nav.keep, m, end = { Icon(Glyph.PLUS) })
        }
        // Kept, the row holds a name and a word to touch: it takes the width.
        if (bigText() || keptAs != null) Column(around, verticalArrangement = Arrangement.spacedBy(8.dp)) { out(Modifier); keep(Modifier) }
        else Row(around.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) { out(Modifier.weight(1f).fillMaxHeight()); keep(Modifier.weight(1f).fillMaxHeight()) }
    }
    if (!ui.playing && ui.sounds.isNotEmpty()) PrimaryAction(stringResource(R.string.home_resume), actions.toggle, Glyph.PLAY)
    opened?.takeIf { it in ui.sounds }?.let { s -> SoundSheet(s, ui, actions) { opened = null } }
}

private fun Modifier.spokenAs(words: String) = semantics { contentDescription = words }

/** Side by side while they fit, one under the other when they don't or when the page scrolls. */
@Composable
private fun Faders(ui: PlayerUi, actions: ListenActions, lie: Boolean, onAdd: () -> Unit, arrival: () -> Float, around: Modifier, onOpen: (Sound) -> Unit) {
    val tall = 296.dp * LocalProportion.current
    val from = 124.dp * LocalProportion.current
    val n = ui.sounds.size
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A name is never broken either: its plate needs the word and 28 dp around it.
        val measure = rememberTextMeasurer()
        val longest = with(LocalDensity.current) { ui.sounds.flatMap { stringResource(it.shortLabel()).split(' ') }.maxOfOrNull { measure.measure(it, Type.tile).size.width }?.toDp() ?: 0.dp }
        val fits = !lie && n > 0 && (maxWidth + 12.dp) / maxOf(n, 3) - 12.dp >= maxOf(84.dp, longest + 29.dp)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!fits) ui.sounds.forEach { s -> OneFader(s, ui, actions, true, Modifier.fillMaxWidth().height(if (bigText()) 132.dp else 88.dp)) { onOpen(s) } }
            else {
                val columns = maxOf(n, 3)
                Layout({
                    ui.sounds.forEach { s -> OneFader(s, ui, actions, false, Modifier) { onOpen(s) } }
                    if (n < 3) AddTile(onAdd, around)
                }) { items, c ->
                    val gap = 12.dp.toPx(); val a = arrival()
                    val wide = (c.maxWidth - gap * (columns - 1)) / columns
                    val high = lerp(from.toPx(), tall.toPx(), a).roundToInt()
                    val placed = items.mapIndexed { i, m ->
                        // From its slice of the resume tile to its own column.
                        val w = if (i < n) lerp(c.maxWidth / n.toFloat(), wide, a) else wide
                        m.measure(Constraints.fixed(w.roundToInt(), if (i < n) high else tall.roundToPx()))
                    }
                    layout(c.maxWidth, lerp(from.toPx(), tall.toPx(), 1f).roundToInt()) {
                        placed.forEachIndexed { i, p ->
                            val x = if (i < n) lerp(i * c.maxWidth / n.toFloat(), i * (wide + gap), a) else i * (wide + gap)
                            p.placeRelative(x.roundToInt(), 0)
                        }
                    }
                }
            }
            if (!fits || n > 2) EntryRow(stringResource(R.string.mixer_add), null, onAdd, around, end = { Icon(Glyph.PLUS) })
        }
    }
}

@Composable
private fun OneFader(sound: Sound, ui: PlayerUi, actions: ListenActions, lying: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val level = ui.level(sound)
    val name = stringResource(sound.label())
    val word = stringResource(loudWord(level))
    val remove = stringResource(R.string.ux_remove)
    val tune = stringResource(if (sound is Sound.Noise) R.string.play_tune_tone else R.string.play_tune, name)
    Fader(Motif.of(sound), stringResource(sound.shortLabel()), level, if (ui.playing) word else stringResource(R.string.play_paused), { actions.level(sound, it) }, onOpen, modifier, lying,
        spoken = stringResource(R.string.play_level_of, name), spokenLevel = stringResource(R.string.play_level_words, word, percent(level)), openLabel = tune,
        actions = listOf(CustomAccessibilityAction(tune) { onOpen(); true }, CustomAccessibilityAction(remove) { actions.remove(sound); true }))
}

@Composable
private fun AddTile(onAdd: () -> Unit, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    Column(modifier.pressed(source).focusRing(source, 26.dp).clip(RoundedCornerShape(26.dp)).dashed(LocalTokens.current.line, 2.dp, 26.dp)
        .clickable(source, indication = null, role = Role.Button, onClick = onAdd).padding(8.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Icon(Glyph.PLUS)
        Text(stringResource(R.string.mixer_add), style = Type.tile, textAlign = TextAlign.Center)
    }
}

/** Off, 20, 45, 90, and any other: one that is in use takes the place of « Other ». */
@Composable
private fun TimerChoices(ui: PlayerUi, nav: PlayingNav, modifier: Modifier) {
    val quick = listOf(20, 45, 90)
    val none = ui.timerMinutes == null && ui.timerUntil == null
    val other = ui.timerUntil?.let { clock(it) } ?: ui.timerMinutes?.takeIf { it !in quick }?.let { duration(it) }
    ChoiceRow(modifier) {
        Choice(stringResource(R.string.timer_none), none, { nav.setTimer(null, null) }, spoken = stringResource(R.string.home_no_timer))
        quick.forEach { m ->
            val on = ui.timerMinutes == m
            Choice(if (on) duration(m) else "$m", on, { nav.setTimer(m, null) }, spoken = duration(m))
        }
        Choice(other ?: stringResource(R.string.timer_other), other != null, nav.timer)
    }
}

/** « Headphones, centre ». */
@Composable
private fun outputLine(ui: PlayerUi): String = listOfNotNull(ui.output?.let { outputText(it).capital() }, balanceText(ui.balance).let { if (ui.output == null) it else it.lowercase() }).joinToString(", ")

internal fun String.capital() = replaceFirstChar { it.titlecase() }

/** One sound of the mix: its level, its tone when it is a noise, and a way out of the mix. */
@Composable
private fun SoundSheet(sound: Sound, ui: PlayerUi, actions: ListenActions, onClose: () -> Unit) {
    val name = stringResource(sound.label())
    Sheet(name, onClose, lead = { Swatch(listOf(sound)) }, action = { m -> SecondaryButton(stringResource(R.string.ux_remove), { actions.remove(sound); onClose() }, m) }) {
        val level = ui.level(sound)
        NamedSlider(stringResource(R.string.level_title), stringResource(loudWord(level)), level, { actions.level(sound, it) }, spoken = stringResource(R.string.play_level_of, name))
        if (sound is Sound.Noise) NamedSlider(stringResource(R.string.mixer_tone), toneWords(ui.tone(sound)), (ui.tone(sound) + 1) / 2, { actions.tone(sound, Tone.snap(it * 2 - 1)) },
            from = 0.5f, ends = stringResource(R.string.tone_softer) to stringResource(R.string.tone_brighter), spoken = stringResource(R.string.mixer_tone_label, name))
    }
}

/** A few motifs in a small frame, beside a name. */
@Composable
internal fun Swatch(sounds: List<Sound>, modifier: Modifier = Modifier.size(52.dp)) =
    MotifStrip(sounds.map { Motif.of(it) }, modifier.clip(RoundedCornerShape(14.dp)), small = true)

// --- The timer ----------------------------------------------------------------------------------

/** « 07:00 »: a minute of the day. */
internal fun clock(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)

/**
 * When the sound stops: after a length, at an hour, or not at all. The line under the figure always
 * says the time it comes to. [morning] is the hour « until morning » last used.
 */
@Composable
fun TimerPage(ui: PlayerUi, onBack: () -> Unit, onTimer: (Int?, Int?) -> Unit, morning: Int = SleepTimer.MORNING, now: LocalTime = LocalTime.now(), choosing: Boolean = false, onFade: (Int) -> Unit = {}, fading: Boolean = false) {
    var fade by rememberSaveable { mutableStateOf(fading) }
    var hour by rememberSaveable { mutableStateOf(choosing) }
    val at = ui.timerUntil ?: morning
    Page(stringResource(R.string.listen_timer), onBack) {
        ChoiceRow(perLine = 3) {
            Choice(stringResource(R.string.timer_none), ui.timerMinutes == null && ui.timerUntil == null, { onTimer(null, null) }, Modifier.heightIn(min = 58.dp), spoken = stringResource(R.string.home_no_timer))
            SleepTimer.CHOICES.forEach { m -> Choice(duration(m), ui.timerMinutes == m, { onTimer(m, null) }, Modifier.heightIn(min = 58.dp)) }
        }
        val morningName = stringResource(R.string.timer_morning)
        val morningLine = stringResource(R.string.timer_stops_at, clock(at))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            EntryRow(morningName, morningLine, { onTimer(null, at) }, Modifier.weight(1f), selected = ui.timerUntil != null, end = {})
            Link(stringResource(R.string.output_change), { hour = true }, Modifier.semantics { contentDescription = "$morningName. $morningLine" }.padding(start = 4.dp))
        }
        Text(stringResource(R.string.timer_other_length), Modifier.padding(top = 8.dp).semantics { heading() }, style = Type.heading)
        val length = ui.timerMinutes ?: ui.timerUntil?.let { SleepTimer.minutesTo(it, now) }
        val base = ui.timerMinutes ?: 45
        Stepper(length?.let { duration(it) } ?: stringResource(R.string.timer_none), stringResource(R.string.timer_shorter), stringResource(R.string.timer_longer),
            { up -> onTimer(if (ui.timerMinutes == null) base else SleepTimer.step(base, up), null) },
            canDown = ui.timerMinutes == null || base > SleepTimer.SHORTEST, canUp = ui.timerMinutes == null || base < SleepTimer.LONGEST)
        val left = if (ui.playing) ui.timerRemainingMinutes ?: length else length
        Text(if (left == null) stringResource(R.string.timer_never) else stringResource(R.string.timer_ends, clock(Math.floorMod(now.hour * 60 + now.minute + left, SleepTimer.DAY))),
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center)
        Text(stringResource(R.string.timer_note), style = Type.label, color = LocalTokens.current.muted)
        EntryRow(stringResource(R.string.timer_fade), pluralStringResource(R.plurals.timer_fade_last, ui.fade, ui.fade), { fade = true })
    }
    if (fade) Sheet(stringResource(R.string.timer_fade), { fade = false }) {
        ChoiceRow(perLine = 3) { SleepTimer.FADES.forEach { m -> Choice(duration(m), ui.fade == m, { onFade(m) }) } }
        Text(stringResource(R.string.timer_fade_note), style = Type.label, color = LocalTokens.current.muted)
    }
    if (hour) Sheet(morningName(), { hour = false }) {
        Stepper(clock(at), stringResource(R.string.timer_earlier), stringResource(R.string.timer_later), { up -> onTimer(null, Math.floorMod(at + if (up) 5 else -5, SleepTimer.DAY)) })
        Text(stringResource(R.string.timer_hour_note), style = Type.label, color = LocalTokens.current.muted)
    }
}

@Composable private fun morningName() = stringResource(R.string.timer_morning)

// --- The output ---------------------------------------------------------------------------------

/** Where the sound is heard, how loud the whole mix is, and its balance between the ears. */
@Composable
fun OutputPage(ui: PlayerUi, actions: ListenActions, onBack: () -> Unit) = Page(stringResource(R.string.settings_output), onBack) {
    EntryRow(ui.output?.let { outputText(it).capital() } ?: stringResource(R.string.output_other).capital(), stringResource(R.string.output_here), actions.output,
        end = { Text(stringResource(R.string.output_change), style = Type.row) })
    if (ui.sounds.isNotEmpty()) {
        // Every sound moves together, so the blend keeps its shape and stops where the first one reaches an end.
        val levels = ui.sounds.map(ui::level)
        val loudest = levels.max()
        NamedSlider(stringResource(R.string.output_whole), stringResource(loudWord(loudest)), loudest, { to ->
            Volume.shift(levels, to - loudest).forEachIndexed { i, l -> actions.level(ui.sounds[i], l) }
        }, Modifier.padding(top = 10.dp))
    }
    val words = balanceText(ui.balance)
    NamedSlider(stringResource(R.string.balance_title), words, (Balance.snap(ui.balance) + 1) / 2, { actions.balance(Balance.snap(it * 2 - 1)) }, Modifier.padding(top = 10.dp),
        steps = Balance.STOPS, from = 0.5f, ends = stringResource(R.string.balance_end_left) to stringResource(R.string.balance_end_right))
    SecondaryButton(stringResource(R.string.balance_reset), { actions.balance(Balance.CENTRE) }, Modifier.fillMaxWidth(), enabled = Balance.snap(ui.balance) != Balance.CENTRE,
        spoken = stringResource(R.string.balance_reset_label))
    Text(stringResource(R.string.balance_hint), color = LocalTokens.current.muted)
}
