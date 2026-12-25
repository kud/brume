package app.beansontoast.brume.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.finder.Character
import app.beansontoast.brume.core.finder.ComfortBand
import app.beansontoast.brume.core.finder.Ear
import app.beansontoast.brume.core.finder.OctaveCheck
import app.beansontoast.brume.core.finder.PitchLadder
import app.beansontoast.brume.core.finder.PitchMatch
import app.beansontoast.brume.core.finder.Probe
import app.beansontoast.brume.core.finder.Rhythm
import app.beansontoast.brume.core.finder.Side
import app.beansontoast.brume.core.finder.Signpost
import app.beansontoast.brume.core.finder.TinnitusProfile
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Fitted
import app.beansontoast.brume.ui.kit.Flag
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.Icon
import app.beansontoast.brume.ui.kit.Link
import app.beansontoast.brume.ui.kit.LocalProportion
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Motif
import app.beansontoast.brume.ui.kit.NamedSlider
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.Pages
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.PrimaryButton
import app.beansontoast.brume.ui.kit.Sheet
import app.beansontoast.brume.ui.kit.Slider
import app.beansontoast.brume.ui.kit.StepMarks
import app.beansontoast.brume.ui.kit.Stepper
import app.beansontoast.brume.ui.kit.TITLE_CAP
import app.beansontoast.brume.ui.kit.TextBox
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.capped
import app.beansontoast.brume.ui.kit.motif
import app.beansontoast.design.tabular
import java.time.LocalDate
import java.util.UUID

/** What « Mon acouphène » can ask of the app. */
class FinderActions(
    val probe: (Probe?) -> Unit = {},
    val save: (TinnitusProfile) -> Unit = {},
    val delete: (String) -> Unit = {},
    val comfort: (ComfortBand) -> Unit = {},
)

/**
 * The journey's steps, each one idea on a fixed screen.
 * A first search walks all of them; a repeat on a saved profile walks only the search.
 */
enum class FinderStep(val sound: Boolean = false) {
    WELCOME, CONDITIONS, EAR, LEVEL(true), SOUND(true), COARSE(true), FINE(true), OCTAVE(true), DESCRIBE, RATE, SAFETY, NAME;

    companion object {
        val first = entries.toList()
        val repeat = listOf(CONDITIONS, EAR, LEVEL, SOUND, COARSE, FINE, OCTAVE)
    }
}

/** Everything the journey has gathered so far: one draft, saved only at the end. */
data class FinderDraft(
    val ear: Ear = Ear.BOTH,
    val level: Float = 0f,
    val sound: Character = Character.TONE,
    val coarse: Int = 4000,
    val hz: Int = 4000,
    val searched: Boolean = false,
    val octave: OctaveCheck.Choice? = null,
    /** The candidate being heard during the octave check. */
    val listening: Int? = null,
    val side: Side? = null,
    val rhythm: Rhythm? = null,
    val loudness: Int? = null,
    val bother: Int? = null,
    val name: String = "",
)

/** What the tinnitus pages lead to. */
class TinnitusNav(
    val tab: (JournalTab) -> Unit = {}, val search: (String?) -> Unit = {}, val profile: (String) -> Unit = {}, val others: () -> Unit = {},
)

/** The sound heard: what was found of it, and what can be done with it. Nothing yet, it says what the search is. */
@Composable
fun TinnitusPage(profiles: List<TinnitusProfile>, actions: FinderActions, nav: TinnitusNav) {
    val muted = LocalTokens.current.muted
    Page(stringResource(R.string.journal_tab_ear)) {
        JournalTabs(JournalTab.EAR, nav.tab)
        val p = profiles.firstOrNull()
        if (p == null) {
            Fitted(stringResource(R.string.finder_welcome_title), capped(Type.question, TITLE_CAP), Modifier.padding(top = 6.dp).semantics { heading() })
            Text(stringResource(R.string.finder_welcome_1)); Text(stringResource(R.string.finder_welcome_2)); Text(stringResource(R.string.finder_welcome_3), color = muted)
        } else {
            ProfileTile(p)
            ProfileRows(p, actions, nav.search) {
                EntryRow(stringResource(R.string.ear_profile), stringResource(R.string.ear_profile_line), { nav.profile(p.id) })
                EntryRow(stringResource(R.string.ear_others), if (profiles.size == 1) stringResource(R.string.ear_others_none) else pluralStringResource(R.plurals.ear_profiles, profiles.size, profiles.size), nav.others)
            }
            Text(stringResource(R.string.finder_profile_vary), style = Type.label, color = muted)
        }
    }
    if (profiles.isEmpty()) PrimaryAction(stringResource(R.string.scene_start), { nav.search(null) })
}

/** The comfort motif, with the sound's name and where it lies: a range, never one figure. */
@Composable
private fun ProfileTile(p: TinnitusProfile) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).motif(Motif.BAND, t.night, small = false)) {
        Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp, top = 72.dp * LocalProportion.current).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(t.ground).padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(p.name.ifBlank { stringResource(R.string.finder_unnamed) }, Modifier.semantics { heading() }, style = Type.resume)
            Text(rangeText(p), style = Type.body.tabular())
            p.matches.maxByOrNull { it.day }?.let { last ->
                Text(stringResource(R.string.ear_last, LocalDate.parse(last.day).said("d MMMM")), style = Type.label, color = t.muted)
            }
        }
    }
}

@Composable
private fun ProfileRows(p: TinnitusProfile, actions: FinderActions, onSearch: (String?) -> Unit, more: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val band = p.comfort
    if (band != null) EntryRow(stringResource(R.string.ear_comfort), stringResource(R.string.ear_comfort_line), { actions.comfort(band) }, end = { Icon(Glyph.PLUS) })
    EntryRow(stringResource(R.string.ear_again), stringResource(R.string.ear_again_line), { onSearch(p.id) })
    more()
}

/** One profile whole: every search, the person's own words, and its end, which is asked twice: a search can't be redone in one touch. */
@Composable
fun ProfilePage(p: TinnitusProfile, actions: FinderActions, nav: TinnitusNav, onBack: () -> Unit, confirming: Boolean = false) {
    var confirm by rememberSaveable { mutableStateOf(confirming) }
    Page(p.name.ifBlank { stringResource(R.string.finder_unnamed) }, onBack) {
        Text(rangeText(p), style = Type.row.tabular())
        describeText(p)?.let { Text(it) }
        ProfileRows(p, actions, nav.search) { EntryRow(stringResource(R.string.ear_delete), null, { confirm = true }, end = {}) }
        if (p.matches.isNotEmpty()) {
            Text(stringResource(R.string.ear_all), Modifier.padding(top = 4.dp).semantics { heading() }, style = Type.heading)
            p.matches.sortedByDescending { it.day }.forEach { m ->
                Text(stringResource(R.string.finder_match_row, LocalDate.parse(m.day).said("d MMMM y"), m.hz, stringResource(if (m.sound == Character.TONE) R.string.finder_sound_tone else R.string.finder_sound_hiss)), style = Type.body.tabular())
            }
        }
        Text(stringResource(R.string.finder_profile_vary), style = Type.label, color = LocalTokens.current.muted)
    }
    if (confirm) Sheet(stringResource(R.string.finder_delete_confirm), { confirm = false }, action = { m -> PrimaryButton(stringResource(R.string.finder_delete), { confirm = false; actions.delete(p.id); onBack() }, m) }) {
        Text(stringResource(R.string.ear_delete_note))
    }
}

/** Every sound described, however many, and a way to describe another. */
@Composable
fun ProfilesPage(profiles: List<TinnitusProfile>, nav: TinnitusNav, onBack: () -> Unit) {
    Page(stringResource(R.string.ear_others), onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            profiles.forEach { p -> EntryRow(p.name.ifBlank { stringResource(R.string.finder_unnamed) }, rangeText(p), { nav.profile(p.id) }) }
        }
        Text(stringResource(R.string.finder_welcome_2), style = Type.label, color = LocalTokens.current.muted)
    }
    PrimaryAction(stringResource(R.string.finder_start_another), { nav.search(null) })
}

/**
 * The search: one question a page, each can be passed. A first one walks every step and ends with a
 * profile; a repeat on a saved one ([profile]) walks only the sound. [onDone] gets the profile's id. [silenced]
 * counts the times « Too loud » was touched.
 */
@Composable
fun FinderSearch(profile: TinnitusProfile?, count: Int, actions: FinderActions, onLeave: () -> Unit, onDone: (String) -> Unit, silenced: Int = 0, start: FinderStep? = null, from: FinderDraft? = null) {
    val steps = if (profile != null) FinderStep.repeat else FinderStep.first
    var step by remember { mutableStateOf(start ?: steps.first()) }
    var d by remember {
        mutableStateOf(from ?: if (profile == null) FinderDraft() else PitchLadder.nearestCoarse(profile.range?.centre ?: 4000).let { FinderDraft(sound = profile.character ?: Character.TONE, coarse = it, hz = it) })
    }
    val index = steps.indexOf(step)
    // The search plays only on its own steps; leaving one goes quiet.
    LaunchedEffect(step, d) { actions.probe(if (step.sound) Probe(d.listening ?: d.hz, d.sound, d.ear, d.level) else null) }
    // « Too loud » cut it: the volume goes back to nothing, and is raised again by hand.
    val cut = remember { silenced }
    LaunchedEffect(silenced) { if (silenced != cut) d = d.copy(level = 0f) }
    fun finish(draft: FinderDraft) {
        val match = if (draft.searched) PitchMatch(UUID.randomUUID().toString(), LocalDate.now().toString(), draft.hz, draft.sound, draft.octave != null) else null
        val saved = profile?.copy(matches = profile.matches + listOfNotNull(match)) ?: TinnitusProfile(
            id = UUID.randomUUID().toString(), name = draft.name.trim(), character = draft.sound.takeIf { draft.searched },
            side = draft.side, rhythm = draft.rhythm, loudness = draft.loudness, bother = draft.bother, matches = listOfNotNull(match),
        )
        actions.save(saved)
        onDone(saved.id)
    }
    fun next(draft: FinderDraft = d) {
        // Leaving the pitches or the octave check settles the one chosen.
        val settled = when (step) {
            FinderStep.COARSE -> draft.copy(hz = draft.coarse, searched = draft === d || draft.searched, listening = null)
            FinderStep.OCTAVE -> draft.copy(hz = draft.octave?.let { OctaveCheck.resolve(draft.hz, it) } ?: draft.hz, listening = null)
            else -> draft.copy(listening = null)
        }
        if (index == steps.lastIndex) finish(settled) else { d = settled; step = steps[index + 1] }
    }
    fun back() { if (index == 0) onLeave() else { d = d.copy(listening = null); step = steps[index - 1] } }
    BackHandler { back() }
    Pages(step, from = { a, b -> if (b > a) 1 else -1 }, modifier = Modifier.fillMaxSize()) { s ->
        Page("", ::back, end = { Link(stringResource(R.string.finder_skip), { next(skipped(s, d)) }) }, head = {
            StepMarks(steps.indexOf(s) + 1, steps.size, stringResource(R.string.intro_step, steps.indexOf(s) + 1, steps.size))
        }) {
            Fitted(stringResource(s.title()), capped(Type.question, TITLE_CAP), Modifier.semantics { heading() })
            StepBody(s, d, count) { d = it }
        }
    }
    PrimaryAction(stringResource(if (index == steps.lastIndex) R.string.finder_save else R.string.intro_next), { next() })
}

/** Passer leaves the step's choice unset: the search keeps no pitch from a skipped step, the octave check stays undone. */
private fun skipped(step: FinderStep, d: FinderDraft) = when (step) {
    FinderStep.COARSE -> d.copy(searched = false)
    FinderStep.OCTAVE -> d.copy(octave = null)
    FinderStep.DESCRIBE -> d.copy(side = null, rhythm = null)
    FinderStep.RATE -> d.copy(loudness = null, bother = null)
    FinderStep.NAME -> d.copy(name = "")
    else -> d
}

@StringRes private fun FinderStep.title() = when (this) {
    FinderStep.WELCOME -> R.string.finder_welcome_title
    FinderStep.CONDITIONS -> R.string.finder_conditions_title
    FinderStep.EAR -> R.string.finder_ear_title
    FinderStep.LEVEL -> R.string.finder_level_title
    FinderStep.SOUND -> R.string.finder_sound_title
    FinderStep.COARSE -> R.string.finder_coarse_title
    FinderStep.FINE -> R.string.finder_fine_title
    FinderStep.OCTAVE -> R.string.finder_octave_title
    FinderStep.DESCRIBE -> R.string.finder_describe_title
    FinderStep.RATE -> R.string.finder_rate_title
    FinderStep.SAFETY -> R.string.finder_safety_title
    FinderStep.NAME -> R.string.finder_name_title
}

@Composable
private fun StepBody(step: FinderStep, d: FinderDraft, count: Int, go: (FinderDraft) -> Unit) {
    when (step) {
        FinderStep.WELCOME -> {
            Text(stringResource(R.string.finder_welcome_1)); Text(stringResource(R.string.finder_welcome_2)); Muted(R.string.finder_welcome_3)
        }
        FinderStep.CONDITIONS -> {
            listOf(R.string.finder_cond_room, R.string.finder_cond_headphones, R.string.finder_cond_ear, R.string.finder_cond_silence, R.string.finder_cond_loud).forEach { Flag(stringResource(it), filled = false) }
            Muted(R.string.finder_cond_bluetooth)
        }
        FinderStep.EAR -> {
            Text(stringResource(R.string.finder_ear_body))
            Options(listOf(Ear.LEFT to R.string.finder_ear_left, Ear.RIGHT to R.string.finder_ear_right, Ear.BOTH to R.string.finder_ear_both), d.ear) { go(d.copy(ear = it)) }
        }
        FinderStep.LEVEL -> { Text(stringResource(R.string.finder_level_body)); Volume(d, go); Muted(R.string.finder_level_help) }
        FinderStep.SOUND -> {
            Text(stringResource(R.string.finder_sound_body))
            Options(listOf(Character.TONE to R.string.finder_sound_tone, Character.HISS to R.string.finder_sound_hiss), d.sound) { go(d.copy(sound = it)) }
            Muted(R.string.finder_sound_help)
            Volume(d, go)
        }
        FinderStep.COARSE -> {
            Text(stringResource(R.string.finder_coarse_body))
            ChoiceRow(perLine = 3) {
                PitchLadder.coarse.forEachIndexed { i, hz ->
                    // More bars, a higher sound: read without hearing it, and without colour.
                    Choice(stringResource(R.string.finder_hz, hz), hz == d.coarse, { go(d.copy(coarse = hz, hz = hz)) }, Modifier.heightIn(min = 74.dp), bars = i + 2)
                }
            }
            Muted(R.string.finder_coarse_help)
            Volume(d, go)
        }
        FinderStep.FINE -> {
            Text(stringResource(R.string.finder_fine_body))
            val range = PitchLadder.fineRange(d.coarse)
            val text = stringResource(R.string.finder_hz, d.hz)
            Stepper(text, stringResource(R.string.tones_pitch_down), stringResource(R.string.tones_pitch_up), { up -> go(d.copy(hz = PitchLadder.fine(d.hz, if (up) 1 else -1).coerceIn(range))) },
                canDown = d.hz > range.first, canUp = d.hz < range.last)
            Column {
                Slider(PitchLadder.position(d.hz, range.first, range.last), { go(d.copy(hz = PitchLadder.at(it, range.first, range.last))) }, stringResource(R.string.finder_fine_label), text, steps = 100)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Muted(R.string.finder_lower); Muted(R.string.finder_higher) }
            }
            Muted(R.string.finder_fine_help)
            Volume(d, go)
        }
        FinderStep.OCTAVE -> {
            Text(stringResource(R.string.finder_octave_body))
            ChoiceRow(perLine = 1) {
                OctaveCheck.choices(d.hz).forEach { (choice, hz) ->
                    val word = when (choice) {
                        OctaveCheck.Choice.LOWER -> R.string.finder_octave_lower
                        OctaveCheck.Choice.SAME -> R.string.finder_octave_same
                        OctaveCheck.Choice.HIGHER -> R.string.finder_octave_higher
                    }
                    Choice(stringResource(word, hz), d.octave == choice, { go(d.copy(octave = choice, listening = hz)) })
                }
            }
            Muted(R.string.finder_octave_help)
            Volume(d, go)
        }
        FinderStep.DESCRIBE -> {
            Text(stringResource(R.string.finder_describe_where), Modifier.semantics { heading() }, style = Type.heading)
            Options(listOf(Side.LEFT to R.string.finder_side_left, Side.RIGHT to R.string.finder_side_right, Side.BOTH to R.string.finder_side_both, Side.HEAD to R.string.finder_side_head), d.side, 2) { go(d.copy(side = it)) }
            Text(stringResource(R.string.finder_describe_rhythm), Modifier.semantics { heading() }, style = Type.heading)
            Options(listOf(Rhythm.STEADY to R.string.finder_rhythm_steady, Rhythm.PULSING to R.string.finder_rhythm_pulsing, Rhythm.HEARTBEAT to R.string.finder_rhythm_heartbeat), d.rhythm, 1) { go(d.copy(rhythm = it)) }
        }
        FinderStep.RATE -> {
            Text(stringResource(R.string.finder_rate_body))
            Scale(stringResource(R.string.finder_rate_loudness), d.loudness, { go(d.copy(loudness = it)) }, ochre = true, stringResource(R.string.journal_q_loud_low) to stringResource(R.string.journal_q_loud_high))
            Scale(stringResource(R.string.finder_rate_bother), d.bother, { go(d.copy(bother = it)) }, ochre = false, stringResource(R.string.finder_rating_0) to stringResource(R.string.finder_rating_4))
        }
        FinderStep.SAFETY -> {
            Text(stringResource(R.string.finder_safety_body))
            listOf(R.string.finder_safety_heartbeat, R.string.finder_safety_one_ear, R.string.finder_safety_sudden).forEach { Flag(stringResource(it), filled = false) }
            Text(stringResource(R.string.finder_safety_same_day), style = Type.row)
            if (Signpost.stressed(d.side, d.rhythm)) Text(stringResource(R.string.finder_safety_yours))
        }
        FinderStep.NAME -> {
            Text(stringResource(R.string.finder_name_body))
            val suggestion = stringResource(R.string.finder_name_default, count + 1)
            LaunchedEffect(Unit) { if (d.name.isEmpty()) go(d.copy(name = suggestion)) }
            TextBox(d.name, { go(d.copy(name = it.take(40))) }, stringResource(R.string.finder_name_label))
            Muted(R.string.finder_name_help)
        }
    }
}

/** The search's own volume, from silence. It is on every step that sounds, so it is never far to turn down. */
@Composable
private fun Volume(d: FinderDraft, go: (FinderDraft) -> Unit) =
    NamedSlider(stringResource(R.string.finder_level_label), stringResource(if (d.level <= 0f) R.string.finder_level_silence else loudWord(d.level)), d.level, { go(d.copy(level = it)) })

@Composable
private fun <T> Options(options: List<Pair<T, Int>>, chosen: T?, perLine: Int = 3, onPick: (T) -> Unit) =
    ChoiceRow(perLine = perLine) { options.forEach { (value, label) -> Choice(stringResource(label), value == chosen, { onPick(value) }) } }

@Composable
private fun Muted(@StringRes text: Int) = Text(stringResource(text), style = Type.label, color = LocalTokens.current.muted)

@Composable
private fun rangeText(p: TinnitusProfile): String {
    val r = p.range ?: return stringResource(R.string.finder_range_none)
    return if (r.single) stringResource(R.string.finder_range_one, r.low, r.count)
    else stringResource(R.string.finder_range, r.low, r.high, r.count)
}

@Composable
private fun describeText(p: TinnitusProfile): String? {
    val parts = listOfNotNull(
        p.character?.let { stringResource(if (it == Character.TONE) R.string.finder_sound_tone else R.string.finder_sound_hiss) },
        p.side?.let { stringResource(when (it) { Side.LEFT -> R.string.finder_side_left; Side.RIGHT -> R.string.finder_side_right
            Side.BOTH -> R.string.finder_side_both; Side.HEAD -> R.string.finder_side_head }) },
        p.rhythm?.let { stringResource(when (it) { Rhythm.STEADY -> R.string.finder_rhythm_steady; Rhythm.PULSING -> R.string.finder_rhythm_pulsing
            Rhythm.HEARTBEAT -> R.string.finder_rhythm_heartbeat }) },
        p.loudness?.let { stringResource(R.string.finder_rate_loudness) + " : " + stringResource(ratingWord(it)) },
        p.bother?.let { stringResource(R.string.finder_rate_bother) + " : " + stringResource(ratingWord(it)) },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@StringRes private fun ratingWord(v: Int) = when {
    v <= 0 -> R.string.finder_rating_0
    v <= 3 -> R.string.finder_rating_1
    v <= 6 -> R.string.finder_rating_2
    v <= 9 -> R.string.finder_rating_3
    else -> R.string.finder_rating_4
}
