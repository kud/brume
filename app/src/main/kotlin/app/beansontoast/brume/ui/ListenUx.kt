package app.beansontoast.brume.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.beansontoast.design.Motion
import kotlinx.coroutines.launch
import app.beansontoast.design.SelectChip
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import app.beansontoast.design.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import androidx.compose.foundation.clickable
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.Tone
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.design.tabular
import kotlin.math.roundToInt

/*
 * Listen and Tones (Iris, 2026-10-31; Erwann chose option B the same day). Listen holds the
 * comfort sounds only; the tone pattern is its own tab, a practice in timed sessions. One plays
 * at a time: starting one stops the other, and Listen says so in a line. Both open on a "now
 * playing" card that names the layers as slots, with a Remove each and, when several play together,
 * a percentage each; pickers are
 * one-of-a-kind choices, marked by a check glyph and weight, never by a colour alone.
 */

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
        tooLoud = actions.tooLoud, mode = actions.mode, open = actions.open, balance = actions.balance, output = actions.output,
        tones = ToneActions(
            pitch = { claim(); actions.tones.pitch(it) },
            trim = { i, v -> claim(); actions.tones.trim(i, v) }, match = { claim(); actions.tones.match(it) },
        ),
    )
}

/**
 * The Tones tab, one direct screen (Iris, 2026-10-31, after Erwann reversed the path): the session
 * card, a quiet « How it works » that opens its page, then the pitch and the trims, and
 * the dock with its session timer. Play is one tap from the tab. No scroll (the no-scroll pass): three
 * pages named by words, as Learn's are, above the dock: the session (its card and the two links),
 * the pitch, and the balance trims.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TonesScreen(
    all: PlayerUi,
    allActions: ListenActions,
    onHow: () -> Unit = {},
    onFinder: () -> Unit = {},
    startPage: Int = 0,
    profiles: List<app.beansontoast.brume.core.finder.TinnitusProfile> = emptyList(),
) {
    val (ui, actions) = forMode(all, allActions, Mode.TONES)
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = startPage) { 3 }
    val pitchedProfiles = profiles.filter { !it.deleted && it.range != null }
    var timerSheetOpen by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).then(gutter)) {
                PagerWords(pager, listOf(stringResource(R.string.tones_page_session), stringResource(R.string.tones_pitch), stringResource(R.string.tones_balance)))
                androidx.compose.foundation.pager.HorizontalPager(pager, userScrollEnabled = false, verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp).then(Modifier.clipToBounds())) { page ->
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (page) {
                            0 -> {
                                ScreenLead(stringResource(R.string.ux_tones_heading) + " · " + stringResource(R.string.ux_tones_session))
                                NowPlaying(ui, actions, Modifier.padding(top = 4.dp))
                                QuietLink(
                                    stringResource(R.string.tones_how),
                                    modifier = Modifier.brumeSharedBounds("page_tones_how", androidx.compose.foundation.shape.RoundedCornerShape(12.dp), zIndex = 1f),
                                    onClick = onHow,
                                )
                                QuietLink(
                                    stringResource(R.string.finder_entry),
                                    modifier = Modifier.brumeSharedBounds("page_finder", androidx.compose.foundation.shape.RoundedCornerShape(12.dp), zIndex = 1f),
                                    onClick = onFinder,
                                )
                            }
                            1 -> {
                                if (pitchedProfiles.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            stringResource(R.string.tones_profiles_label),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        FlowRow(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            pitchedProfiles.forEach { p ->
                                                val hz = p.range?.centre ?: return@forEach
                                                val sideWord = p.side?.let { s ->
                                                    stringResource(
                                                        when (s) {
                                                            app.beansontoast.brume.core.finder.Side.LEFT -> R.string.finder_side_left
                                                            app.beansontoast.brume.core.finder.Side.RIGHT -> R.string.finder_side_right
                                                            app.beansontoast.brume.core.finder.Side.BOTH -> R.string.finder_side_both
                                                            app.beansontoast.brume.core.finder.Side.HEAD -> R.string.finder_side_head
                                                        },
                                                    )
                                                }
                                                val label = listOfNotNull(sideWord ?: p.name.takeIf { it.isNotBlank() }, stringResource(R.string.tones_pitch_value, hz)).joinToString(" · ")
                                                SelectChip(label, ui.tones.pitch == hz, { actions.tones.pitch(hz) })
                                            }
                                        }
                                    }
                                }
                                PitchCard(ui, actions.tones)
                            }
                            else -> TrimsCard(ui, actions.tones, titled = false)
                        }
                    }
                }
            }
            Dock(ui, actions, timerTitle = R.string.ux_session_timer, onTimerClick = { timerSheetOpen = true })
        }
        TimerPickerSheet(
            open = timerSheetOpen,
            title = stringResource(R.string.ux_session_timer),
            currentMinutes = ui.timerMinutes,
            allowOff = true,
            onSelect = actions.timer,
            onClose = { timerSheetOpen = false },
        )
    }
}

/** A quiet way to read more: words and a chevron in the muted ink, 48 dp, never a button's weight. */
@Composable
private fun QuietLink(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.padding(top = 4.dp).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text + "  ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * What is on, or ready: the layers as slots, each with its kind and a Remove.
 * An empty slot says so, so "one noise and one nature" is visible before anything is tapped.
 * Playing or ready is told by the heading's words, never by a colour.
 */
@Composable
internal fun NowPlaying(ui: PlayerUi, actions: ListenActions, modifier: Modifier = Modifier) {
    Card(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(if (ui.playing) R.string.ux_now_playing else R.string.ux_ready),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).semantics { heading() })
            // Back to the playing view while this tab's sound plays: a named button, not a tap on the
            // whole card, which holds sliders and Remove.
            if (ui.playing) {
                val label = stringResource(R.string.ux_open_playing_label)
                TextButton(actions.open, Modifier.heightIn(min = 48.dp).semantics { contentDescription = label }) {
                    Text(stringResource(R.string.ux_open_playing))
                    Icon(painterResource(R.drawable.ic_open), null, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                }
            }
        }
        if (ui.mode == Mode.TONES) {
            Slot(stringResource(R.string.ux_tone_kind), stringResource(R.string.tones_pitch_value, ui.tones.pitch), null, null, null)
        } else {
            ui.sounds.forEach { s ->
                Slot(stringResource(s.kind()), stringResource(s.label()), ui.percentage(s), { actions.level(s, it) }, { actions.remove(s) }, sound = s)
            }
            if (ui.mix.isEmpty()) Empty(R.string.mixer_empty)
        }
        EarsRows(ui.balance, ui.output, actions.balance, actions.output)
    }
}

/**
 * One layer on one line: its bespoke [SoundGlyph] icon (or kind label for Tones), its name and
 * Remove; in a mix, its [percentage] written and the slider under it (null: nothing to balance).
 */
@Composable
private fun Slot(
    kind: String,
    name: String?,
    percentage: Float?,
    onPercentage: ((Float) -> Unit)?,
    onRemove: (() -> Unit)?,
    sound: Sound? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
        if (sound != null) {
            SoundGlyph(
                sound = sound,
                modifier = Modifier.padding(end = 10.dp).size(32.dp),
                tint = scheme.onSurface,
                accent = scheme.primary,
                discFill = scheme.surfaceContainerLow,
            )
        } else {
            Text(kind, style = MaterialTheme.typography.labelLarge, color = muted, maxLines = 1,
                modifier = Modifier.widthIn(min = 76.dp).padding(end = 8.dp))
        }
        Text(name ?: "", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (name != null) {
            if (percentage != null) Text(stringResource(R.string.mix_percentage, (percentage * 100).roundToInt()), style = MaterialTheme.typography.bodyMedium.tabular(), color = muted)
            // Sacha's remove mark, named with the layer for TalkBack ("Remove Pink noise").
            if (onRemove != null) {
                val label = stringResource(R.string.ux_remove) + " " + name
                IconButton(onClick = onRemove, modifier = Modifier.semantics { contentDescription = label }) {
                    Icon(painterResource(R.drawable.ic_remove), null, tint = muted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
    if (name != null && percentage != null && onPercentage != null) {
        val levelText = stringResource(R.string.mix_percentage, (percentage * 100).roundToInt())
        val label = stringResource(R.string.mix_percentage_label, name)
        LineSlider(value = percentage, onValueChange = onPercentage, steps = 19,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics { contentDescription = label; stateDescription = levelText })
    }
}

@Composable
private fun Empty(@StringRes text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp))

@StringRes internal fun Sound.kind() = when (this) {
    is Sound.Noise -> R.string.listen_noise
    is Sound.Recorded -> if (ambience.isMusic) R.string.mixer_music else R.string.mixer_recording
    is Sound.Band -> R.string.sound_band_kind
}

/** The noises, deepest first, then the 12 ambiences (symmetric 4×3 icon grid), then music tracks. */
private val NOISES: List<Sound> = listOf(NoiseColour.BROWN, NoiseColour.PINK, NoiseColour.GREY, NoiseColour.BLUE, NoiseColour.WHITE).map { Sound.Noise(it) }
private val RECORDINGS: List<Sound> = listOf(
    Ambience.RAIN, Ambience.RAIN_TERRACE, Ambience.STORM, Ambience.SEA,
    Ambience.STREAM, Ambience.WIND, Ambience.BIRDS, Ambience.NIGHT,
    Ambience.FIRE, Ambience.CAFE, Ambience.TRAIN, Ambience.OM_HUM,
).map { Sound.Recorded(it) }
private val MUSIC: List<Sound> = app.beansontoast.brume.playback.FlavorSounds.music.map { Sound.Recorded(it) }

/** A tone told in words: « Soft 4 », « Even », « Bright 2 », never a bare number or a colour. */
@Composable
private fun toneWords(tone: Float): String {
    val steps = (tone / Tone.STEP).roundToInt()
    return when {
        steps < 0 -> stringResource(R.string.mixer_tone_soft, -steps)
        steps > 0 -> stringResource(R.string.mixer_tone_bright, steps)
        else -> stringResource(R.string.mixer_tone_even)
    }
}

/**
 * One layer of the mixer: its icon, its name and Remove, its percentage when others play too, and
 * for a noise its tone, from soft to bright. Rows keep their height whatever the values say.
 */
@Composable
private fun MixerLayer(ui: PlayerUi, sound: Sound, actions: ListenActions, modifier: Modifier = Modifier) {
    val name = stringResource(sound.label())
    Column(modifier) {
        // Rows part on a hairline, not on cards: the mix reads as one list (Iris, phase 3).
        Hairline()
        Slot(stringResource(sound.kind()), name, ui.percentage(sound), { actions.level(sound, it) }, { actions.remove(sound) }, sound = sound)
        if (sound is Sound.Noise) {
            val tone = ui.tone(sound)
            val words = toneWords(tone)
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.mixer_tone), style = MaterialTheme.typography.labelLarge, color = muted, modifier = Modifier.weight(1f))
                Text(words, style = MaterialTheme.typography.bodyMedium.tabular(), color = muted)
            }
            val label = stringResource(R.string.mixer_tone_label, name)
            LineSlider(value = tone, onValueChange = { actions.tone(sound, it) }, valueRange = -1f..1f, steps = 19,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics { contentDescription = label; stateDescription = words })
        }
    }
}

@Composable
private fun Rule(@StringRes text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp))

/** One of a kind: a check glyph when chosen, plus weight and a step lighter. Announced as a radio. */
@Composable
private fun ChoiceCard(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier, draw: DrawScope.(Color) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (selected) scheme.onSecondaryContainer else scheme.onSurface
    val quiet = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant
    Column(
        modifier.clip(MaterialTheme.shapes.medium)
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainer)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 80.dp)
            .padding(10.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.Top) {
            Canvas(Modifier.weight(1f).fillMaxSize()) { draw(quiet.copy(alpha = if (selected) 0.95f else 0.6f)) }
            if (selected) Icon(painterResource(app.beansontoast.design.R.drawable.ic_check), null, tint = ink, modifier = Modifier.padding(start = 4.dp).size(16.dp))
        }
        Text(label, style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(top = 8.dp))
    }
}


/**
 * The sounds (« + » on the scene): the mixer as one frame, never a scroll (Iris, 2026-11-01, garden
 * second pass; Erwann: « un truc vraiment carré, un peu snap »). The layers in the mix stand as
 * rows of a fixed height, as many as the frame holds (four at most), and further ones on the next
 * page, reached by a swipe or ‹ ›. Every sound to add lives in a sheet with two pages, noises and
 * recordings; the listening settings kept per headphones (output, balance) in a second sheet.
 * Nothing sits under the floating bar.
 */
@Composable
fun SoundsScreen(
    all: PlayerUi, allActions: ListenActions, onBack: () -> Unit, hint: Boolean = false, onHintSeen: () -> Unit = {},
    sheet: SoundsSheet? = null,
    showMusic: Boolean = true,
) {
    val (ui, actions) = forMode(all, allActions, Mode.SOUNDS)
    var open by rememberSaveable { mutableStateOf(sheet) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().then(gutter).padding(bottom = chromeBottom() + 8.dp)) {
            // The mixer (Erwann, 2026-11-01: « jouer plusieurs sons en même temps avec des volumes
            // différents pour chaque son »): the layers in the mix, each with its level.
            ScreenLead(stringResource(if (hint) R.string.picker_hint else R.string.scene_sounds_hint))
            if (hint) LaunchedEffect(Unit) { onHintSeen() }
            MixPages(ui, actions, Modifier.weight(1f))
            Hairline()
            val scheme = MaterialTheme.colorScheme
            val pigments = brumePigments()
            val feedback = app.beansontoast.brume.playback.LocalFeedback.current
            val btnShape = androidx.compose.foundation.shape.RoundedCornerShape(pigments.ctaRadius)
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Secondary setting on the left: real flat outlined button (« Balance · Centre »).
                Row(
                    Modifier
                        .weight(1f, fill = false)
                        .padding(end = 10.dp)
                        .heightIn(min = 48.dp)
                        .clip(btnShape)
                        .background(scheme.surfaceContainerLowest.copy(alpha = 0.94f))
                        .border(pigments.borderWidth, pigments.cardBorder, btnShape)
                        .clickable(role = Role.Button) { feedback?.tap(); open = SoundsSheet.EARS }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.balance_title) + " · " + balanceText(ui.balance),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                // Primary thumb CTA on the right: real filled primary button (« + Ajouter un son »).
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(btnShape)
                        .background(scheme.primary)
                        .clickable(role = Role.Button) { feedback?.confirm(); open = SoundsSheet.ADD }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_plus), null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.mixer_add),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onPrimary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        QuietSheet(open == SoundsSheet.ADD, { open = null }, stringResource(R.string.mixer_add)) {
            AddSoundsPager(ui, actions, showMusic = showMusic)
        }
        QuietSheet(open == SoundsSheet.EARS, { open = null }, stringResource(R.string.balance_title)) {
            EarsRows(ui.balance, ui.output, actions.balance, actions.output)
        }
    }
}

/** Which sheet is over the mixer: the sounds to add, or the ears. */
enum class SoundsSheet { ADD, EARS }

/** A recording's row: its line (48 dp and a little air). */
private val LAYER_LINE = 56.dp
/** The percentage's slider, in a mix. */
private val LAYER_PERCENTAGE = 44.dp
/** A noise adds its tone line and slider. */
private val LAYER_TONE = 76.dp

/** Null when the sound is alone: at full, with nothing to balance it against. */
private fun PlayerUi.percentage(sound: Sound): Float? = if (balanced) level(sound) else null

private fun PlayerUi.rowHeight(sound: Sound) =
    LAYER_LINE + (if (balanced) LAYER_PERCENTAGE else 0.dp) + (if (sound is Sound.Noise) LAYER_TONE else 0.dp)

/**
 * The layers in pages that fit the frame left between the title and the buttons: a heading with
 * ‹ n / m ›, then a pager whose pages hold whole rows only. Pages settle on CALM, never a spring.
 */
@Composable
private fun MixPages(ui: PlayerUi, actions: ListenActions, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val headRow = 56.dp
        val sounds = ui.sounds
        val pages = pagesOf(sounds.map { ui.rowHeight(it).value.roundToInt() }, (maxHeight - headRow).value.toInt())
        val pager = rememberPagerState { pages.size.coerceAtLeast(1) }
        SettleTick(pager)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(headRow), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.mixer_in_mix), style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).semantics { heading() })
                PageStepper(pager.targetPage.coerceAtMost(pages.size - 1).coerceAtLeast(0), pages.size, { p ->
                    scope.launch { pager.animateScrollToPage(p, animationSpec = Motion.tween(Motion.CALM)) }
                })
            }
            if (sounds.isEmpty()) Empty(R.string.mixer_empty)
            else HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.Top, pageSpacing = 24.dp,
                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = Motion.tween(Motion.CALM))) { page ->
                Column(Modifier.fillMaxSize()) {
                    pages.getOrNull(page)?.forEach { i ->
                        val s = sounds[i]
                        MixerLayer(ui, s, actions, Modifier.height(ui.rowHeight(s)))
                    }
                }
            }
        }
    }
}

private enum class SoundGroup { NOISES, RECORDINGS, MUSIC }

/**
 * Every sound to add, organized into icon-first visual grids (noises, ambiences, optional music):
 * the bespoke [SoundGlyph] leads every tile so each sound is recognised at a glance, with a corner
 * check and accent frame when active in the mix.
 */
@Composable
private fun AddSoundsPager(ui: PlayerUi, actions: ListenActions, showMusic: Boolean = true) {
    val groups = buildList {
        add(Triple(SoundGroup.NOISES, R.string.mixer_noises, NOISES))
        add(Triple(SoundGroup.RECORDINGS, R.string.mixer_recordings, RECORDINGS))
        if (showMusic && MUSIC.isNotEmpty()) add(Triple(SoundGroup.MUSIC, R.string.mixer_music, MUSIC))
    }
    val pager = rememberPagerState { groups.size }
    PagerWords(pager, groups.map { stringResource(it.second) })
    HorizontalPager(
        pager,
        Modifier.fillMaxWidth().height(264.dp).padding(top = 8.dp),
        verticalAlignment = Alignment.Top,
        pageSpacing = 24.dp,
        flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = Motion.tween(Motion.CALM)),
    ) { page ->
        val (kind, _, items) = groups[page]
        when (kind) {
            SoundGroup.NOISES -> SoundTileGrid(
                items = items,
                columns = 3,
                tileHeight = 96.dp,
                glyphSize = 36.dp,
                spacing = 8.dp,
                ui = ui,
                actions = actions,
            )
            SoundGroup.RECORDINGS -> SoundTileGrid(
                items = items,
                columns = 4,
                tileHeight = 82.dp,
                glyphSize = 32.dp,
                spacing = 6.dp,
                ui = ui,
                actions = actions,
            )
            SoundGroup.MUSIC -> MusicTileRow(items = items, ui = ui, actions = actions)
        }
    }
    Text(
        stringResource(R.string.listen_guide),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun SoundTileGrid(
    items: List<Sound>,
    columns: Int,
    tileHeight: androidx.compose.ui.unit.Dp,
    glyphSize: androidx.compose.ui.unit.Dp,
    spacing: androidx.compose.ui.unit.Dp,
    ui: PlayerUi,
    actions: ListenActions,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row.forEach { sound ->
                    val on = sound in ui.sounds
                    SoundTile(
                        sound = sound,
                        selected = on,
                        glyphSize = glyphSize,
                        modifier = Modifier.weight(1f).height(tileHeight),
                        onClick = { if (on) actions.remove(sound) else actions.add(sound) },
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Icon-first sound tile: the bespoke glyph is the hero, with a concise label anchored underneath. */
@Composable
private fun SoundTile(
    sound: Sound,
    selected: Boolean,
    glyphSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = app.beansontoast.brume.playback.LocalFeedback.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(pigments.tileRadius)
    val label = stringResource(sound.label())
    val ink = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    Box(
        modifier
            .clip(shape)
            .background(if (selected) scheme.primaryContainer.copy(alpha = 0.85f) else scheme.surfaceContainerLowest.copy(alpha = 0.92f))
            .border(
                width = if (selected) 1.5.dp else pigments.borderWidth,
                color = if (selected) scheme.primary else pigments.cardBorder,
                shape = shape,
            )
            .clickable(role = Role.Checkbox) {
                feedback?.tap()
                onClick()
            }
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        if (selected) {
            Icon(
                painterResource(app.beansontoast.design.R.drawable.ic_check),
                null,
                tint = scheme.primary,
                modifier = Modifier.align(Alignment.TopEnd).size(13.dp),
            )
        }
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SoundGlyph(
                sound = sound,
                modifier = Modifier.size(glyphSize),
                tint = ink,
                accent = scheme.primary,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = ink,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Spacious visual music cards inside the mixer picker for layering music under ambiences. */
@Composable
private fun MusicTileRow(items: List<Sound>, ui: PlayerUi, actions: ListenActions) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = app.beansontoast.brume.playback.LocalFeedback.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(pigments.cardRadius)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { sound ->
            val on = sound in ui.sounds
            val ambience = (sound as? Sound.Recorded)?.ambience
            val ink = if (on) scheme.onPrimaryContainer else scheme.onSurface
            val subInk = if (on) scheme.onPrimaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant
            Box(
                Modifier
                    .weight(1f)
                    .height(152.dp)
                    .clip(shape)
                    .background(if (on) scheme.primaryContainer.copy(alpha = 0.85f) else scheme.surfaceContainerLowest.copy(alpha = 0.94f))
                    .border(if (on) 1.5.dp else pigments.borderWidth, if (on) scheme.primary else pigments.cardBorder, shape)
                    .clickable(role = Role.Checkbox) {
                        feedback?.tap()
                        if (on) actions.remove(sound) else actions.add(sound)
                    }
                    .padding(12.dp),
            ) {
                if (on) {
                    Icon(
                        painterResource(app.beansontoast.design.R.drawable.ic_check),
                        null,
                        tint = scheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd).size(15.dp),
                    )
                }
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    SoundGlyph(
                        sound = sound,
                        modifier = Modifier.size(48.dp),
                        tint = ink,
                        accent = scheme.primary,
                        discFill = if (on) scheme.surfaceContainerLowest else scheme.surfaceContainerLow,
                    )
                    Text(
                        stringResource(sound.label()),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        color = ink,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    if (ambience != null) {
                        Text(
                            stringResource(ambience.musicMood()),
                            style = MaterialTheme.typography.bodySmall,
                            color = subInk,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
