package app.beansontoast.brume.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import app.beansontoast.brume.R
import app.beansontoast.design.tabular
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** What a tile wears: nothing, a ring and a tick while its sound plays, a ring and a pause mark while it waits. */
enum class TileState { IDLE, PLAYING, PAUSED }

private val TILE = 26.dp

/** A sound: its motif, its name on a plate. A touch puts it in the mix or takes it out. With no [height] it takes its row's. */
@Composable
fun MotifTile(motif: Motif, name: String, state: TileState, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 120.dp, spoken: String = name) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val on = state != TileState.IDLE
    val shown by eased(if (on) 1f else 0f, Pace.SELECT)
    val says = stringResource(if (on) R.string.tile_on else R.string.tile_off)
    Box((if (height.isSpecified) modifier.height(height * LocalProportion.current) else modifier.fillMaxHeight()).heightIn(min = 72.dp).pressed(source)
        .drawBehind { ring(t.solid, 2.dp, 3.dp, TILE, shown) }.focusRing(source, TILE)
        .clip(RoundedCornerShape(TILE)).motif(motif, t.night, small = false)
        .toggleable(on, source, indication = null, role = Role.Button) { onClick() }
        .semantics { stateDescription = says; contentDescription = spoken }) {
        Plate(name, Modifier.align(Alignment.BottomStart).padding(if (LocalProportion.current < 0.95f) 6.dp else 8.dp), shown, mark = when (state) {
            TileState.IDLE -> null; TileState.PLAYING -> Glyph.CHECK; TileState.PAUSED -> Glyph.PAUSE
        })
    }
}

/**
 * A name over a motif, on its own ground so it always reads. [selected] 0 to 1 turns it to the solid.
 * The mark stands before the name, or above it when the two don't fit side by side: a word is never broken.
 */
@Composable
fun Plate(name: String, modifier: Modifier = Modifier, selected: Float = 0f, mark: Glyph? = null) {
    val t = LocalTokens.current
    val ink = lerp(t.text, t.onSolid, selected)
    val style = if (LocalProportion.current < 0.95f) capped(Type.tile, 1.8f) else Type.tile
    Layout({
        Text(name, style = style, color = ink)
        if (mark != null) Icon(mark, color = ink, size = 14.dp)
    }, modifier.clip(RoundedCornerShape(16.dp)).background(lerp(t.ground, t.solid, selected)).padding(vertical = 5.dp)) { items, c ->
        val icon = items.getOrNull(1)?.measure(Constraints())
        val word = items[0].minIntrinsicWidth(Constraints.Infinity) // the longest one
        fun side(gap: Dp) = if (icon == null) 0 else icon.width + gap.roundToPx()
        // Roomy first, then tight, then the mark above.
        val pad = (if (side(6.dp) + word + 24.dp.roundToPx() <= c.maxWidth) 12.dp else 6.dp).roundToPx()
        val lead = side(if (pad > 6.dp.roundToPx()) 6.dp else 4.dp)
        val beside = lead + word + 2 * pad <= c.maxWidth
        val left = pad + if (beside) lead else 0
        val words = items[0].measure(Constraints(maxWidth = (c.maxWidth - left - pad).coerceAtLeast(0)))
        val above = if (icon != null && !beside) icon.height + 2.dp.roundToPx() else 0
        val height = maxOf(words.height + above, icon?.height ?: 0, 22.dp.roundToPx())
        layout(left + words.width + pad, height) {
            icon?.placeRelative(pad, if (beside) (height - icon.height) / 2 else 0)
            words.placeRelative(left, above + (height - above - words.height) / 2)
        }
    }
}

// --- Buttons ------------------------------------------------------------------------------------

private val BUTTON = 24.dp

/** The one thing to do here: at most one per screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, glyph: Glyph? = null, enabled: Boolean = true) =
    Pill(text, onClick, modifier, glyph, enabled, primary = true)

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, glyph: Glyph? = null, enabled: Boolean = true, spoken: String? = null) =
    Pill(text, onClick, modifier, glyph, enabled, primary = false, spoken = spoken)

/** Cuts the sound at once. One look everywhere: the text colour on the ground, never tinted, faded or over a motif. */
@Composable
fun TooLoud(onClick: () -> Unit, modifier: Modifier = Modifier) =
    SecondaryButton(stringResource(R.string.action_too_loud), onClick, modifier, Glyph.LOUD, spoken = stringResource(R.string.too_loud_spoken))

@Composable
private fun Pill(text: String, onClick: () -> Unit, modifier: Modifier, glyph: Glyph?, enabled: Boolean, primary: Boolean, spoken: String? = null) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val ink = when { !enabled -> t.muted; primary -> t.onSolid; else -> t.text }
    Row(modifier.heightIn(min = 64.dp).pressed(source).focusRing(source, BUTTON).clip(RoundedCornerShape(BUTTON))
        .background(if (enabled && primary) t.solid else t.ground)
        .then(if (enabled) Modifier.border(2.dp, if (primary) t.solid else t.text, RoundedCornerShape(BUTTON)) else Modifier.dashed(t.line, 2.dp, BUTTON))
        .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
        .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
        .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        if (glyph != null) Icon(glyph, color = ink)
        Text(text, Modifier.weight(1f, fill = false), style = Type.button, color = ink, textAlign = TextAlign.Center)
    }
}

/** A border that says « not now » without colour: dashes. */
fun Modifier.dashed(color: Color, width: Dp, radius: Dp): Modifier = drawBehind {
    val w = width.toPx()
    drawRoundRect(color, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(radius.toPx() - w / 2),
        Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
}

/** Two buttons share the width; from font scale 1.3 they stack, the second (« Too loud ») lower. */
@Composable
fun Buttons(modifier: Modifier = Modifier, first: (@Composable (Modifier) -> Unit)?, second: (@Composable (Modifier) -> Unit)?) {
    if (bigText()) Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        first?.invoke(Modifier.fillMaxWidth()); second?.invoke(Modifier.fillMaxWidth())
    } else Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        first?.invoke(Modifier.weight(1f).fillMaxHeight()); second?.invoke(Modifier.weight(1f).fillMaxHeight())
    }
}

/** A word that acts, 48 dp to touch: « All 15 sounds › », « Close ». */
@Composable
fun Link(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, lead: Glyph? = null, end: Glyph? = null) {
    val source = remember { MutableInteractionSource() }
    Row(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).pressed(source).focusRing(source, 12.dp)
        .clickable(source, indication = null, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (lead != null) Icon(lead)
        Text(text, style = Type.row.tabular())
        if (end != null) Icon(end)
    }
}

// --- Choices ------------------------------------------------------------------------------------

private val CHOICE = 16.dp

/** One of a few, or, with [many], one of several that can be on together. Chosen, it is solid, ticked and heavier. [bars] draws that many above the word. */
@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, spoken: String? = null, many: Boolean = false, bars: Int = 0) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val on by eased(if (selected) 1f else 0f, Pace.SELECT)
    val ink = if (enabled) lerp(t.text, t.onSolid, on) else t.muted
    Column(modifier.heightIn(min = 52.dp).pressed(source).focusRing(source, CHOICE).clip(RoundedCornerShape(CHOICE)).background(lerp(t.ground, t.solid, on))
        .then(if (enabled) Modifier.border(1.5.dp, lerp(t.line, t.solid, on), RoundedCornerShape(CHOICE)) else Modifier.dashed(t.line, 1.5.dp, CHOICE))
        .then(if (many) Modifier.toggleable(selected, source, indication = null, enabled = enabled, role = Role.Checkbox) { onClick() }
            else Modifier.selectable(selected, source, indication = null, enabled = enabled, role = Role.RadioButton, onClick = onClick))
        .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
        .padding(horizontal = 8.dp, vertical = 6.dp),
        Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        if (bars > 0) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { repeat(bars) { Box(Modifier.size(3.dp, 16.dp).background(ink, RoundedCornerShape(2.dp))) } }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (selected) Icon(Glyph.CHECK, color = ink)
        Text(text, style = (if (selected) Type.choiceOn else Type.choice).tabular(), color = ink, textAlign = TextAlign.Center)
        }
    }
}

/**
 * A row of [Choice]s. Never narrower than their words: what doesn't fit goes on another line, each
 * line filling the width, and from font scale 1.7 there is one per line. [perLine] makes it a grid.
 */
@Composable
fun ChoiceRow(modifier: Modifier = Modifier, gap: Dp = 8.dp, perLine: Int = Int.MAX_VALUE, choices: @Composable () -> Unit) {
    val most = if (hugeText()) 1 else if (bigText()) minOf(perLine, maxOf(2, perLine - 1)) else perLine
    Layout(choices, modifier.fillMaxWidth().selectableGroup()) { items, c ->
        val g = gap.roundToPx(); val width = c.maxWidth
        val wants = items.map { it.maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(width) }
        val lines = mutableListOf<MutableList<Int>>()
        items.indices.forEach { i ->
            val line = lines.lastOrNull()
            if (line == null || line.size == most || line.sumOf { wants[it] + g } + wants[i] > width) lines += mutableListOf(i) else line += i
        }
        val placed = arrayOfNulls<androidx.compose.ui.layout.Placeable>(items.size)
        val at = arrayOfNulls<Pair<Int, Int>>(items.size)
        var y = 0
        lines.forEach { line ->
            var spare = width - line.sumOf { wants[it] } - g * (line.size - 1)
            // Even widths while the longest word allows it; otherwise what is left is shared out.
            val even = (width - g * (line.size - 1)) / line.size
            val widths = if (line.all { wants[it] <= even }) line.map { even } else line.mapIndexed { n, i -> val s = spare / (line.size - n); spare -= s; wants[i] + s }
            val high = line.mapIndexed { n, i -> items[i].minIntrinsicHeight(widths[n]) }.max()
            var x = 0
            line.forEachIndexed { n, i ->
                placed[i] = items[i].measure(Constraints.fixed(widths[n], high)); at[i] = x to y
                x += widths[n] + g
            }
            y += high + g
        }
        layout(width, (y - g).coerceAtLeast(0)) { placed.forEachIndexed { i, p -> p!!.placeRelative(at[i]!!.first, at[i]!!.second) } }
    }
}

// --- Rows ---------------------------------------------------------------------------------------

private val ROW = 18.dp

/** A thing with its live state in one line: touch opens it. [selected], when the row is itself a choice. */
@Composable
fun EntryRow(name: String, state: String?, onClick: () -> Unit, modifier: Modifier = Modifier, lead: (@Composable () -> Unit)? = null, selected: Boolean = false, end: @Composable () -> Unit = { Icon(Glyph.OPEN) }) {
    val source = remember { MutableInteractionSource() }
    RowShape(modifier.pressed(source).focusRing(source, ROW).clip(RoundedCornerShape(ROW)).background(LocalTokens.current.run { if (selected) solid else card })
        .clickable(source, indication = null, role = Role.Button, onClick = onClick).then(if (selected) Modifier.semantics { this.selected = true } else Modifier),
        name, state, if (selected) ({ Icon(Glyph.CHECK, color = LocalTokens.current.onSolid) }) else lead, selected, end = end)
}

/** The same, with a switch: the whole row turns it. */
@Composable
fun SwitchRow(name: String, state: String?, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    RowShape(modifier.pressed(source).focusRing(source, ROW).clip(RoundedCornerShape(ROW)).background(LocalTokens.current.card)
        .toggleable(on, source, indication = null, role = Role.Switch, onValueChange = onChange), name, state, null, false, fits = true) { Switch(on) }
}

@Composable
private fun RowShape(modifier: Modifier, name: String, state: String?, lead: (@Composable () -> Unit)?, selected: Boolean, fits: Boolean = false, end: @Composable () -> Unit) {
    val t = LocalTokens.current
    Row(modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        lead?.invoke()
        Column(Modifier.weight(1f)) {
            // The switch takes room from the name: a long word then shrinks rather than break.
            if (fits) Fitted(name, Type.row) else Text(name, style = Type.row, color = if (selected) t.onSolid else t.text)
            if (state != null) Text(state, style = Type.label.tabular(), color = if (selected) t.onSolid else t.muted)
        }
        end()
    }
}

/** On, the thumb is on the right and larger, on the solid; off, small on the left, in an outline. */
@Composable
private fun Switch(on: Boolean) {
    val t = LocalTokens.current
    val at by travelled(if (on) 1f else 0f, Pace.SELECT)
    Box(Modifier.size(58.dp, 34.dp).drawBehind {
        val w = 2.dp.toPx(); val r = CornerRadius(size.height / 2)
        drawRoundRect(lerp(t.card, t.solid, at), cornerRadius = r)
        drawRoundRect(lerp(t.line, t.solid, at), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), r, Stroke(w))
        val radius = (10.dp + 2.dp * at).toPx()
        val left = 17.dp.toPx(); val right = size.width - 18.dp.toPx()
        drawCircle(lerp(t.line, t.onSolid, at), radius, Offset(left + (right - left) * at, size.height / 2))
    })
}

/** One line to type in, under its [label]. */
@Composable
fun TextBox(value: String, onValue: (String) -> Unit, label: String, modifier: Modifier = Modifier, lines: Int = 1, onDone: (() -> Unit)? = null) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Text(label, style = Type.label, color = t.muted)
        BasicTextField(value, onValue, Modifier.fillMaxWidth().heightIn(min = 60.dp).focusRing(source, ROW).clip(RoundedCornerShape(ROW))
            .border(2.dp, t.text, RoundedCornerShape(ROW)).padding(horizontal = 16.dp, vertical = 16.dp).semantics { contentDescription = label },
            textStyle = Type.field.copy(color = t.text), cursorBrush = SolidColor(t.text), interactionSource = source, singleLine = lines == 1, minLines = lines,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (lines == 1) ImeAction.Done else ImeAction.Default),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }))
    }
}

/** Where a journey stands: a mark per step, the present one long, those done filled, those to come hollow. */
@Composable
fun StepMarks(at: Int, of: Int, words: String) {
    val t = LocalTokens.current
    val small = of > 6
    Row(Modifier.clearAndSetSemantics { contentDescription = words }, Arrangement.spacedBy(if (small) 4.dp else 6.dp), Alignment.CenterVertically) {
        // At large text the words say it alone.
        if (!bigText()) repeat(of) { i ->
            val shape = RoundedCornerShape(4.dp)
            Box(Modifier.size(if (i == at - 1) 22.dp else if (small) 6.dp else 8.dp, 8.dp).then(if (i < at) Modifier.background(t.text, shape) else Modifier.border(1.5.dp, t.line, shape)))
        }
        Text(words, Modifier.padding(start = 6.dp), style = Type.label.tabular(), color = t.muted, softWrap = false)
    }
}

/** One of a list: a filled square for what can't wait, a ring for what can, and the group's own heading says which. */
@Composable
fun Flag(text: String, filled: Boolean) {
    val t = LocalTokens.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(top = 6.dp).size(11.dp).then(if (filled) Modifier.background(t.text) else Modifier.border(2.5.dp, t.text, CircleShape)))
        Text(text, Modifier.weight(1f))
    }
}

/** Something to try, set apart by a bar on its left and by its heading. */
@Composable
fun Aside(title: String, text: String) {
    val bar = LocalTokens.current.ochre
    Column(Modifier.fillMaxWidth().drawBehind { drawRect(bar, size = Size(6.dp.toPx(), size.height)) }.padding(start = 22.dp, top = 4.dp, bottom = 4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = Type.row)
        Text(text)
    }
}

// --- Tabs ---------------------------------------------------------------------------------------

/** The four places, always here and always in this order. */
enum class Tab(val label: Int, val glyph: Glyph) {
    SOUNDS(R.string.tab_sounds, Glyph.SOUNDS),
    BREATH(R.string.tab_breath, Glyph.BREATH),
    JOURNAL(R.string.tab_journal, Glyph.JOURNAL),
    SETTINGS(R.string.settings_title, Glyph.SETTINGS),
}

@Composable
fun TabBar(selected: Tab, onTab: (Tab) -> Unit, modifier: Modifier = Modifier, marked: Tab? = null) {
    val t = LocalTokens.current
    val at by travelled(selected.ordinal.toFloat(), Pace.TAB)
    // Four words share one line: a narrow window lets them grow less.
    val cap = maxOf(1f, TAB_CAP * minOf(1f, LocalProportion.current))
    Row(modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp).widthIn(max = Space.column).fillMaxWidth().height(72.dp)
        .clip(RoundedCornerShape(28.dp)).background(t.card).padding(6.dp)
        .drawBehind {
            val w = size.width / Tab.entries.size
            drawRoundRect(t.solid, Offset(w * at, 0f), Size(w, size.height), CornerRadius(22.dp.toPx()))
        }.selectableGroup()) {
        Tab.entries.forEach { tab ->
            val source = remember { MutableInteractionSource() }
            val on = tab == selected
            // The word takes the indicator's ink as the indicator reaches it, so it reads all the way.
            val ink = lerp(t.muted, t.onSolid, (1f - kotlin.math.abs(at - tab.ordinal)).coerceIn(0f, 1f))
            Column(Modifier.weight(1f).fillMaxHeight().focusRing(source, 22.dp).clip(RoundedCornerShape(22.dp))
                .selectable(on, source, indication = null, role = Role.Tab) { onTab(tab) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                val word = stringResource(tab.label)
                // Something waits behind [marked]: a dot, and TalkBack says what.
                val says = if (tab == marked) stringResource(R.string.tab_marked, word) else word
                Box {
                    Icon(tab.glyph, color = ink)
                    if (tab == marked) Box(Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-3).dp).size(9.dp).background(ink, CircleShape))
                }
                Text(word, Modifier.semantics { contentDescription = says }, style = capped(if (on) Type.tabOn else Type.tab, cap), color = ink, softWrap = false)
            }
        }
    }
}
