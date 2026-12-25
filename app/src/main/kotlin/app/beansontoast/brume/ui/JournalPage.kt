package app.beansontoast.brume.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.journal.NoteTags
import app.beansontoast.brume.core.learn.Learn
import app.beansontoast.brume.core.learn.Tag
import app.beansontoast.brume.ui.kit.Between
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.Link
import app.beansontoast.brume.ui.kit.LocalProportion
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Motif
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.PrimaryButton
import app.beansontoast.brume.ui.kit.Sheet
import app.beansontoast.brume.ui.kit.Stepper
import app.beansontoast.brume.ui.kit.SwitchRow
import app.beansontoast.brume.ui.kit.TextBox
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.bigText
import app.beansontoast.brume.ui.kit.capped
import app.beansontoast.brume.ui.kit.focusRing
import app.beansontoast.brume.ui.kit.motif
import app.beansontoast.brume.ui.kit.pressed
import app.beansontoast.brume.ui.kit.ring
import app.beansontoast.design.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The three first pages of the Journal tab, one touch from each other. */
enum class JournalTab(val page: String, @StringRes val label: Int) { DAY("", R.string.tab_journal), EAR("ear", R.string.journal_tab_ear), LEARN("learn", R.string.tab_learn) }

@Composable
fun JournalTabs(at: JournalTab, onTab: (JournalTab) -> Unit) = ChoiceRow {
    JournalTab.entries.forEach { t -> Choice(stringResource(t.label), t == at, { onTab(t) }) }
}

/** A date in the app's language, which can differ from the phone's. */
@Composable
internal fun LocalDate.said(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern, LocalConfiguration.current.locales[0]))

/** What the journal's pages can ask for. */
class JournalActions(
    val tab: (JournalTab) -> Unit = {}, val month: () -> Unit = {}, val day: (LocalDate) -> Unit = {}, val card: (String) -> Unit = {},
    val save: (LocalDate, Int, Int, String) -> Unit = { _, _, _, _ -> }, val exportJson: () -> Unit = {}, val exportCsv: () -> Unit = {},
)

/**
 * One day: how much room the sound took, how loud it was, a few tags, a note. Nothing is chosen
 * until the person chooses it. Today's page has the week on top; another day's, a way back.
 */
@Composable
fun DayPage(day: LocalDate, today: LocalDate, checkIns: List<CheckIn>, actions: JournalActions, onBack: (() -> Unit)? = null, writing: Boolean = false) {
    val stored = checkIns.firstOrNull { it.day == day.toString() }
    val parts = remember(stored) { NoteTags.parse(stored?.note.orEmpty()) }
    // What is being chosen outlives another tab; a day saved, here or by a sync, starts again from what is stored.
    var room by rememberSaveable(day.toString(), stored) { mutableStateOf(stored?.bother) }
    var loud by rememberSaveable(day.toString(), stored) { mutableStateOf(stored?.loudness) }
    var tags by rememberSaveable(day.toString(), stored) { mutableStateOf(parts.tags.joinToString(",") { it.name }) }
    var note by rememberSaveable(day.toString(), stored) { mutableStateOf(parts.text) }
    var open by rememberSaveable { mutableStateOf(writing) }
    val chosen = tags.split(',').mapNotNull { n -> Tag.entries.firstOrNull { it.name == n } }.toSet()
    val same = stored != null && room == stored.bother && loud == stored.loudness && chosen == parts.tags && note.trim() == parts.text

    Page(if (day == today) stringResource(R.string.journal_today) else day.said("d MMMM"), onBack,
        end = if (onBack != null) null else { { Link(stringResource(R.string.month_title), actions.month, end = Glyph.OPEN) } }) {
        if (onBack == null) {
            JournalTabs(JournalTab.DAY, actions.tab)
            Week(today, checkIns, actions.day)
        }
        Scale(stringResource(R.string.scale_room), room, { room = it }, ochre = false, stringResource(R.string.journal_q_place_low) to stringResource(R.string.journal_q_place_high))
        Scale(stringResource(R.string.scale_loud), loud, { loud = it }, ochre = true, stringResource(R.string.journal_q_loud_low) to stringResource(R.string.journal_q_loud_high))
        ChoiceRow(gap = 6.dp) {
            listOf(Tag.POOR_SLEEP, Tag.CAFFEINE, Tag.STRESS, Tag.ALCOHOL).forEach { t ->
                val on = t in chosen
                Choice(stringResource(t.word()), on, { tags = (if (on) chosen - t else chosen + t).joinToString(",") { it.name } }, many = true)
            }
        }
        // Once saved, a tag leads to the card that speaks of it.
        val tag = if (same) parts.tags.firstOrNull() else null
        tag?.let { Learn.card(it.card) }?.let { card ->
            EntryRow(cardTitle(card), stringResource(R.string.journal_invite_title, stringResource(tag.word())), { actions.card(card.id) })
        }
        EntryRow(stringResource(if (note.isBlank()) R.string.note_write else R.string.note_yours), note.trim().ifEmpty { null }, { open = true })
        if (room == null || loud == null) Text(stringResource(R.string.journal_both), style = Type.label, color = LocalTokens.current.muted)
    }
    PrimaryAction(stringResource(if (same) R.string.journal_saved else R.string.journal_save), { actions.save(day, loud!!, room!!, NoteTags.compose(note, chosen)) },
        enabled = room != null && loud != null && !same)
    if (open) Sheet(stringResource(R.string.note_title), { open = false }, action = { m -> PrimaryButton(stringResource(R.string.note_done), { open = false }, m) }) {
        TextBox(note, { note = it.take(CheckIn.NOTE_MAX - 60) }, stringResource(R.string.journal_note), lines = 4)
        Text(stringResource(R.string.journal_q_note_hint), style = Type.label, color = LocalTokens.current.muted)
    }
}

/** How a day reads aloud: « 24 December, room 4 out of 10, volume 3 out of 10 », or that nothing is noted. */
@Composable
private fun spokenDay(day: LocalDate, c: CheckIn?): String =
    day.said("d MMMM") + ", " + if (c == null) stringResource(R.string.day_nothing) else stringResource(R.string.day_spoken, c.bother, c.loudness)

/** The last seven days as bars of rain, each its figure written; a day with nothing is « – », never a zero. Touching one opens it. */
@Composable
private fun Week(today: LocalDate, checkIns: List<CheckIn>, onDay: (LocalDate) -> Unit) {
    val t = LocalTokens.current
    val byDay = remember(checkIns) { checkIns.associateBy { it.day } }
    val style = capped(Type.tab, 1.3f).tabular()
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
        for (back in 6 downTo 0) {
            val d = today.minusDays(back.toLong())
            val c = byDay[d.toString()]
            val source = remember { MutableInteractionSource() }
            val spoken = spokenDay(d, c)
            Column(Modifier.weight(1f).height(100.dp).pressed(source).focusRing(source, 10.dp).clickable(source, indication = null, role = Role.Button) { onDay(d) }
                .semantics(mergeDescendants = true) { contentDescription = spoken }, Arrangement.Bottom, Alignment.CenterHorizontally) {
                Text(c?.let { "${it.bother}" } ?: "–", style = style)
                val shape = RoundedCornerShape(8.dp)
                Box(Modifier.padding(vertical = 5.dp).fillMaxWidth().height(if (c == null) 4.dp else (c.bother * 5 + 4).dp)
                    .drawBehind { if (back == 0) ring(t.solid, 2.dp, 3.dp, 8.dp) }.clip(shape).then(if (c == null) Modifier.background(t.line) else Modifier.motif(Motif.RAIN, t.night, small = true)))
                Text(d.said("EEEEE").uppercase(), style = style, color = if (back == 0) t.text else t.muted)
            }
        }
    }
}

/**
 * 0 to 10. One control: a touch or a drag along it sets it, and nothing is set until then. At large
 * text it is a value between − and +.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Scale(name: String, value: Int?, onValue: (Int) -> Unit, ochre: Boolean, ends: Pair<String, String>) {
    val t = LocalTokens.current
    val unset = stringResource(R.string.scale_unset)
    val word = if (value == null) unset else stringResource(R.string.scale_of_ten, value)
    Column {
        if (bigText()) {
            Text(name, Modifier.semantics { heading() }, style = Type.row)
            Stepper(value?.toString() ?: "–", stringResource(R.string.scale_less, name), stringResource(R.string.scale_more, name), { up -> onValue(if (value == null) 0 else (value + if (up) 1 else -1).coerceIn(CheckIn.SCALE)) },
                canDown = value != 0, canUp = value != 10)
        } else {
            Between(name, if (value == null) "" else word, Type.row)
            val source = remember { MutableInteractionSource() }
            val set by rememberUpdatedState(onValue)
            Row(Modifier.padding(top = 6.dp).fillMaxWidth().focusRing(source, 9.dp)
                .pointerInput(Unit) {
                    fun at(x: Float) = (x / size.width * 11).toInt().coerceIn(0, 10)
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var last = at(down.position.x)
                        // A touch waits to see whether the page scrolls: only a tap or a sideways drag sets it.
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (drag == null) { if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) set(last) }
                        else { set(at(drag.position.x).also { last = it }); horizontalDrag(drag.id) { c -> at(c.position.x).let { if (it != last) { last = it; set(it) } }; c.consume() } }
                    }
                }
                .semantics {
                    contentDescription = name; stateDescription = word
                    progressBarRangeInfo = ProgressBarRangeInfo(value?.toFloat() ?: 0f, 0f..10f, 9)
                    setProgress { set(kotlin.math.round(it).toInt().coerceIn(0, 10)); true }
                }.focusable(interactionSource = source), Arrangement.spacedBy(3.dp)) {
                for (i in 0..10) {
                    val filled = value != null && i <= value
                    val shape = RoundedCornerShape(9.dp)
                    Box(Modifier.weight(1f).height(48.dp).drawBehind { if (i == value) ring(t.solid, 1.dp, 3.dp, 9.dp) }.clip(shape)
                        .then(if (filled) Modifier.background(if (ochre) t.ochre else t.blue) else Modifier.border(1.5.dp, t.line, shape)), Alignment.Center) {
                        Text("$i", style = if (i == value) Type.cellOn else Type.cell, color = if (filled) t.onSolid else t.text)
                    }
                }
            }
        }
        // At the largest text the two may not share a line: the second then goes under the first.
        FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceBetween) {
            Text(ends.first, style = Type.small, color = t.muted); Text(ends.second, style = Type.small, color = t.muted, textAlign = TextAlign.End)
        }
    }
}

/** Which of the two scales the thirty days show. */
private enum class Shown(@StringRes val label: Int) { ROOM(R.string.month_room), LOUD(R.string.month_loud) }

/** Thirty days, the last one today. The figure is written in each and the fill repeats it. A day opens, to read or to fill in. */
@Composable
fun MonthPage(today: LocalDate, checkIns: List<CheckIn>, weekSeconds: Long, message: String?, actions: JournalActions, onBack: () -> Unit, exporting: Boolean = false) {
    val t = LocalTokens.current
    var shown by rememberSaveable { mutableStateOf(Shown.ROOM) }
    var export by rememberSaveable { mutableStateOf(exporting) }
    val byDay = remember(checkIns) { checkIns.associateBy { it.day } }
    val columns = if (bigText()) 4 else 6
    Page(stringResource(R.string.month_title), onBack) {
        ChoiceRow { Shown.entries.forEach { s -> Choice(stringResource(s.label), shown == s, { shown = s }) } }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (29 downTo 0).map { today.minusDays(it.toLong()) }.chunked(columns).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { d ->
                        val c = byDay[d.toString()]
                        val value = c?.let { if (shown == Shown.ROOM) it.bother else it.loudness }
                        val source = remember { MutableInteractionSource() }
                        val spoken = spokenDay(d, c)
                        val shape = RoundedCornerShape(14.dp)
                        Box(Modifier.weight(1f).height((if (columns == 4) 96.dp else 76.dp) * LocalProportion.current).pressed(source).drawBehind { if (d == today) ring(t.solid, 1.dp, 3.dp, 14.dp) }
                            .focusRing(source, 14.dp).clip(shape).border(1.5.dp, t.line, shape).clickable(source, indication = null, role = Role.Button) { actions.day(d) }
                            .semantics(mergeDescendants = true) { contentDescription = spoken }) {
                            // The fill stays under the figures, so neither is ever read over the pattern.
                            if (value != null && value > 0) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height((value * 4.4f).dp * LocalProportion.current).motif(if (shown == Shown.ROOM) Motif.RAIN else Motif.BROWN, t.night, small = true))
                            Text(value?.toString() ?: "–", Modifier.padding(start = 8.dp, top = 3.dp), style = capped(Type.day, 1.5f).tabular())
                            Text("${d.dayOfMonth}", Modifier.align(Alignment.TopEnd).padding(end = 7.dp, top = 6.dp), style = capped(Type.tab, 1.3f).tabular(), color = t.muted)
                        }
                    }
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Text(stringResource(R.string.month_note), style = Type.label, color = t.muted)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.month_listened), Modifier.weight(1f), color = t.muted)
            Text(listened(weekSeconds), style = Type.row.tabular())
        }
        EntryRow(stringResource(R.string.month_export), message ?: stringResource(R.string.month_export_line), { export = true })
    }
    if (export) Sheet(stringResource(R.string.month_export), { export = false }) { ExportRows(actions) { export = false } }
}

/** The two files: one Brume can read back, one for a spreadsheet. */
@Composable
internal fun ExportRows(actions: JournalActions, onChosen: () -> Unit = {}) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    EntryRow(stringResource(R.string.export_all), stringResource(R.string.export_all_line), { actions.exportJson(); onChosen() })
    EntryRow(stringResource(R.string.export_csv), stringResource(R.string.export_csv_line), { actions.exportCsv(); onChosen() })
}

@Composable
private fun listened(seconds: Long): String {
    val minutes = (seconds / 60).toInt()
    return if (minutes < 60) stringResource(R.string.timer_minutes, minutes) else stringResource(R.string.timer_hours_minutes, minutes / 60, minutes % 60)
}

/** The daily reminder: on or off, and when. */
@Composable
fun ReminderPage(on: Boolean, at: Int, refused: Boolean, onOn: (Boolean) -> Unit, onAt: (Int) -> Unit, onPermission: () -> Unit, onBack: () -> Unit) = Page(stringResource(R.string.reminder_title), onBack) {
    SwitchRow(stringResource(R.string.reminder_on), stringResource(R.string.reminder_on_line), on, onOn)
    if (refused) EntryRow(stringResource(R.string.reminder_blocked), stringResource(R.string.reminder_blocked_line), onPermission)
    Text(stringResource(R.string.reminder_when), Modifier.semantics { heading() }, style = Type.heading)
    Stepper(clock(at), stringResource(R.string.timer_earlier), stringResource(R.string.timer_later), { up -> onAt(Math.floorMod(at + if (up) 5 else -5, 24 * 60)) })
    Text(stringResource(R.string.reminder_quote, stringResource(R.string.reminder_words)))
    Text(stringResource(R.string.reminder_note), style = Type.label, color = LocalTokens.current.muted)
}
