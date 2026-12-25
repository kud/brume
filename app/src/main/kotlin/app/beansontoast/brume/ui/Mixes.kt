package app.beansontoast.brume.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.SavedMix
import app.beansontoast.brume.playback.House
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.Icon
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Notice
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.PrimaryButton
import app.beansontoast.brume.ui.kit.Sheet
import app.beansontoast.brume.ui.kit.TextBox
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.bigText
import app.beansontoast.brume.ui.kit.focusRing
import app.beansontoast.brume.ui.kit.pressed
import kotlinx.coroutines.flow.first

/** What can be done to a mix. [on]: something is on, so it can take a mix's place. */
class MixActions(
    val start: (SavedMix) -> Unit = {}, val startHouse: (House) -> Unit = {}, val pause: () -> Unit = {},
    val rename: (SavedMix, String) -> Unit = { _, _ -> }, val replace: (SavedMix) -> Unit = {}, val replaceHouse: (House) -> Unit = {},
    val delete: (SavedMix) -> Unit = {}, val undo: () -> Unit = {}, val on: Boolean = false,
)

/**
 * Sleep and Settle, always first, then what was kept, oldest first. [playing] is the one being heard.
 * A removal is immediate; [removed] is the one that can still come back.
 */
@Composable
fun MixesPage(houses: List<Pair<House, Mix>>, saved: List<SavedMix>, playing: String?, actions: MixActions, onBack: () -> Unit, removed: SavedMix? = null, open: String? = null) {
    var opened by rememberSaveable { mutableStateOf(open) }
    Page(stringResource(R.string.mixes_title), onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            houses.forEach { (house, mix) ->
                MixRow(stringResource(house.title), mix, playing == house.name, { if (playing == house.name) actions.pause() else actions.startHouse(house) }) { opened = house.name }
            }
            saved.forEach { m -> MixRow(m.name, m.mix, playing == m.id, { if (playing == m.id) actions.pause() else actions.start(m) }) { opened = m.id } }
        }
        Text(stringResource(if (saved.isEmpty()) R.string.mixes_none else R.string.mixes_note), style = Type.label, color = LocalTokens.current.muted)
    }
    if (removed != null) Notice(stringResource(R.string.mix_deleted, removed.name), stringResource(R.string.mix_undo), actions.undo)
    val house = houses.firstOrNull { it.first.name == opened }
    val mix = saved.firstOrNull { it.id == opened }
    if (house != null) Sheet(stringResource(house.first.title), { opened = null }, lead = { Swatch(house.second.sounds) }) {
        Text(stringResource(if (actions.on) R.string.mix_house_note else R.string.mix_house_silent), color = LocalTokens.current.muted)
        if (actions.on) EntryRow(stringResource(R.string.mix_replace), null, { actions.replaceHouse(house.first); opened = null }, end = {})
    }
    if (mix != null) MixSheet(mix, actions) { opened = null }
}

/** A saved mix's name, what it holds, and its end. */
@Composable
fun MixSheet(mix: SavedMix, actions: MixActions, onClose: () -> Unit) {
    var name by rememberSaveable(mix.id) { mutableStateOf(mix.name) }
    val save = { actions.rename(mix, name); onClose() }
    Sheet(mix.name, onClose, lead = { Swatch(mix.mix.sounds, Modifier.size(72.dp, 52.dp)) }, action = { m -> PrimaryButton(stringResource(R.string.journal_save), save, m) }) {
        TextBox(name, { name = it.take(60) }, stringResource(R.string.mix_name), onDone = save)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (actions.on) EntryRow(stringResource(R.string.mix_replace), null, { actions.replace(mix); onClose() }, end = {})
            EntryRow(stringResource(R.string.finder_delete), stringResource(R.string.mix_delete_note), { actions.delete(mix); onClose() }, end = {})
        }
    }
}

/** A mix: its motifs, its name, what it holds. Touching it starts it; the three dots change it. */
@Composable
private fun MixRow(name: String, mix: Mix, playing: Boolean, onPlay: () -> Unit, onMore: () -> Unit) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val dots = remember { MutableInteractionSource() }
    val names = soundNames(mix.sounds)
    val stops = mix.until?.let { stringResource(R.string.timer_stops_at, clock(it)).lowercase() } ?: mix.timer?.let { duration(it) } ?: stringResource(R.string.home_no_timer)
    val act = stringResource(if (playing) R.string.action_pause else R.string.home_start)
    val more = stringResource(R.string.mix_more, name)
    val shape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(t.card), verticalAlignment = Alignment.CenterVertically) {
        val play: @Composable () -> Unit = {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(t.solid), Alignment.Center) { Icon(if (playing) Glyph.PAUSE else Glyph.PLAY, color = t.onSolid) }
        }
        val words: @Composable (Modifier) -> Unit = { m ->
            Column(m) {
                Text(name, style = Type.mix)
                Text(names, style = Type.label, color = t.muted)
                Text(stops, style = Type.label, color = t.muted)
            }
        }
        val whole = Modifier.weight(1f).heightIn(min = 84.dp).pressed(source).focusRing(source, 18.dp).clickable(source, indication = null, role = Role.Button, onClick = onPlay)
            .semantics(mergeDescendants = true) { contentDescription = "$name. $names, $stops. $act" }.padding(start = 14.dp, top = 12.dp, bottom = 12.dp)
        // At large text the words take the width, and the pattern and the button go above them.
        if (bigText()) Column(whole, Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Swatch(mix.sounds, Modifier.size(64.dp, 56.dp)); play() }
            words(Modifier)
        } else Row(whole, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Swatch(mix.sounds, Modifier.size(64.dp, 56.dp)); words(Modifier.weight(1f)); play() }
        Box(Modifier.size(48.dp).pressed(dots).focusRing(dots, 16.dp).clickable(dots, indication = null, role = Role.Button, onClick = onMore)
            .semantics { contentDescription = more }, Alignment.Center) { Icon(Glyph.MORE) }
    }
}
