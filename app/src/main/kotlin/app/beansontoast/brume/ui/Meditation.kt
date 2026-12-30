package app.beansontoast.brume.ui

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.beansontoast.design.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.calm.GUIDED_MINUTES
import app.beansontoast.brume.core.calm.Guided
import app.beansontoast.brume.core.calm.Part
import app.beansontoast.brume.core.calm.Ring
import app.beansontoast.brume.core.calm.SIT_MINUTES
import app.beansontoast.brume.core.calm.Timeline
import app.beansontoast.brume.core.calm.guided
import app.beansontoast.brume.core.calm.sit
import app.beansontoast.brume.core.guide.Line
import app.beansontoast.brume.core.guide.MeditationGuide
import app.beansontoast.brume.voice.Voice
import app.beansontoast.design.Motion
import app.beansontoast.design.SelectChip
import app.beansontoast.design.SwitchRow
import app.beansontoast.design.rememberReducedMotion
import app.beansontoast.design.tabular
import kotlinx.coroutines.delay

/**
 * What a meditation is: one of four guided practices (Respiration, Corps, Sons, Soir & relâchement),
 * with soft singing bells and an offline guide voice, or the unguided silent timer (with optional
 * gentle interval bells).
 */
enum class Meditation(val guided: Guided?) {
    BREATH(Guided.BREATH), BODY(Guided.BODY), SOUNDS(Guided.SOUNDS), EVENING(Guided.EVENING), TIMER(null);

    val lengths: List<Int> get() = if (guided != null) GUIDED_MINUTES else SIT_MINUTES

    companion object {
        /** The stored choice; the body scan was BODY_SCAN until dev.15. */
        fun fromStored(name: String?): Meditation = if (name == "BODY_SCAN") BODY else entries.firstOrNull { it.name == name } ?: BREATH
    }
}

/** The choices a meditation starts from. Kept per phone, like Breathe's. */
data class MeditationSetup(
    val meditation: Meditation = Meditation.BREATH,
    val minutes: Int = 5,
    val haptics: Boolean = true,
    val sound: Boolean = false,
    val voice: Boolean = false,
    val music: Boolean = false,
    /** Optional gentle interval bell (minutes) for unguided sits; null means start & end only. */
    val intervalMinutes: Int? = null,
) {
    /** The chosen minutes: snapped for guided scripts, or any custom 1..90 min for the silent timer. */
    val length: Int get() = if (meditation.guided != null) meditation.lengths.minBy { kotlin.math.abs(it - minutes) } else minutes.coerceIn(1, 90)
    fun timeline(): Timeline = if (meditation.guided != null) guided(length) else sit(length, intervalMinutes)

    /** What is said, and when; none for the unguided timer. */
    fun guide(): MeditationGuide? = meditation.guided?.let { MeditationGuide(it, length) }
}

/** The words of each meditation line, FR and EN in `med_say_*`. */
@StringRes internal fun Line.text() = when (this) {
    Line.ARRIVE_POSTURE -> R.string.med_say_arrive_posture
    Line.ARRIVE_EYES -> R.string.med_say_arrive_eyes
    Line.ARRIVE_BREATHS -> R.string.med_say_arrive_breaths
    Line.BREATH_ANCHOR -> R.string.med_say_breath_anchor
    Line.BREATH_NOTICE -> R.string.med_say_breath_notice
    Line.BREATH_WANDER_1 -> R.string.med_say_breath_wander_1
    Line.BREATH_WANDER_2 -> R.string.med_say_breath_wander_2
    Line.BREATH_WANDER_3 -> R.string.med_say_breath_wander_3
    Line.BREATH_WANDER_4 -> R.string.med_say_breath_wander_4
    Line.BREATH_WANDER_5 -> R.string.med_say_breath_wander_5
    Line.BREATH_WANDER_6 -> R.string.med_say_breath_w6
    Line.BREATH_WANDER_7 -> R.string.med_say_breath_w7
    Line.BODY_ANCHOR -> R.string.med_say_body_anchor
    Line.BODY_NOTICE -> R.string.med_say_body_notice
    Line.BODY_LOWER -> R.string.med_say_body_lower
    Line.BODY_UPPER -> R.string.med_say_body_upper
    Line.BODY_LEGS -> R.string.med_say_body_legs
    Line.BODY_TORSO -> R.string.med_say_body_torso
    Line.BODY_TOP -> R.string.med_say_body_top
    Line.BODY_BACK -> R.string.med_say_body_back
    Line.BODY_CHEST -> R.string.med_say_body_chest
    Line.BODY_ARMS -> R.string.med_say_body_arms
    Line.BODY_FACE -> R.string.med_say_body_face
    Line.BODY_FEET -> R.string.med_say_body_feet
    Line.BODY_WHOLE -> R.string.med_say_body_whole
    Line.SOUNDS_ANCHOR -> R.string.med_say_sounds_anchor
    Line.SOUNDS_NOTICE -> R.string.med_say_sounds_notice
    Line.SOUNDS_WANDER_1 -> R.string.med_say_sounds_wander_1
    Line.SOUNDS_WANDER_2 -> R.string.med_say_sounds_wander_2
    Line.SOUNDS_WANDER_3 -> R.string.med_say_sounds_wander_3
    Line.SOUNDS_WANDER_4 -> R.string.med_say_sounds_wander_4
    Line.SOUNDS_WANDER_5 -> R.string.med_say_sounds_wander_5
    Line.SOUNDS_WANDER_6 -> R.string.med_say_sounds_w6
    Line.SOUNDS_WANDER_7 -> R.string.med_say_sounds_w7
    Line.EVENING_ANCHOR -> R.string.med_say_evening_anchor
    Line.EVENING_NOTICE -> R.string.med_say_evening_notice
    Line.EVENING_WANDER_1 -> R.string.med_say_evening_w1
    Line.EVENING_WANDER_2 -> R.string.med_say_evening_w2
    Line.EVENING_WANDER_3 -> R.string.med_say_evening_w3
    Line.EVENING_WANDER_4 -> R.string.med_say_evening_w4
    Line.EVENING_WANDER_5 -> R.string.med_say_evening_w5
    Line.EVENING_WANDER_6 -> R.string.med_say_evening_w6
    Line.EVENING_WANDER_7 -> R.string.med_say_evening_w7
    Line.CLOSE_RETURN -> R.string.med_say_close_return
    Line.CLOSE_OPEN -> R.string.med_say_close_open
}

@StringRes internal fun Meditation.title() = when (this) {
    Meditation.BREATH -> R.string.med_breath
    Meditation.BODY -> R.string.med_body
    Meditation.SOUNDS -> R.string.med_sounds
    Meditation.EVENING -> R.string.med_evening
    Meditation.TIMER -> R.string.med_timer
}

@StringRes internal fun Meditation.hint() = when (this) {
    Meditation.BREATH -> R.string.med_breath_hint
    Meditation.BODY -> R.string.med_body_hint
    Meditation.SOUNDS -> R.string.med_sounds_hint
    Meditation.EVENING -> R.string.med_evening_line
    Meditation.TIMER -> R.string.med_timer_hint
}

/** The one word a dimmed session shows, if any: read before the eyes close, never needed after. */
@StringRes private fun Part.word(m: Meditation): Int? = when (this) {
    Part.ARRIVE -> R.string.med_part_arrive
    Part.ANCHOR -> when (m) {
        Meditation.BODY -> R.string.med_part_body
        Meditation.SOUNDS -> R.string.med_part_sounds
        Meditation.EVENING -> R.string.med_evening_word
        else -> R.string.med_part_breath
    }
    Part.WANDER -> R.string.med_part_wander
    Part.CLOSE -> R.string.med_part_close
    Part.SETTLE -> R.string.sit_settle
    Part.SIT -> null
    Part.RETURN -> R.string.sit_return
}

/**
 * The resting orb for Méditer: swells a few percent over sixteen seconds and drifts at half speed,
 * so the eye has somewhere soft to land without being asked to follow. Reduced motion: still.
 */
@Composable
internal fun RestingOrb(seconds: Double, still: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    val t = if (still) 0.0 else seconds
    val swell = if (still) 0.5f else 0.5f + 0.06f * kotlin.math.sin(2 * Math.PI * t / 16.0).toFloat()
    BreathOrb(swell, holding = true, seconds = t * 0.5, modifier = modifier, accent = brumePigments().meditateAccent, content = content)
}

/**
 * Méditer's own screen, one frame, zero scroll:
 *  - Resting celadon-mandala orb cradling the living ZenPebblesAlcove and session length.
 *  - Soft elevated Vélin practice card listing all 5 practices (4 guided + silent timer).
 *  - Reserved 2-line practice description, compact duration chips, options link, and organic pill Start.
 */
@Composable
fun MeditateScreen(
    setup: MeditationSetup,
    soundName: String?,
    voice: Voice.State,
    onChange: (MeditationSetup) -> Unit,
    onStart: () -> Unit,
    previewAt: Double? = null,
    options: Boolean = false,
    voicePicker: VoicePickerState? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val reduced = rememberReducedMotion()
    val still = previewAt != null || reduced
    val clock = rememberSeconds(still)
    var open by rememberSaveable { mutableStateOf(options) }
    var customTimerOpen by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = LocalChromeBottom.current + 12.dp)) {
            RestingOrb(
                previewAt ?: clock,
                still = reduced && previewAt == null,
                modifier = Modifier
                    .brumeSharedElement("meditation_orb", durationMs = 500, zIndex = 2f)
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ZenPebblesAlcove(Modifier.size(width = 72.dp, height = 32.dp), still = still)
                    Text(formatDurationLabel(setup.length), style = MaterialTheme.typography.titleLarge.tabular(), color = scheme.onSurface, textAlign = TextAlign.Center)
                }
            }
            val blockShape = RoundedCornerShape(pigments.cardRadius)
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp).clip(blockShape)
                    .background(scheme.surfaceContainerLowest)
                    .border(pigments.borderWidth, pigments.cardBorder, blockShape)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Text(
                    stringResource(R.string.med_choose),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 4.dp).semantics { heading() },
                )
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Meditation.entries.forEach { m ->
                        RhythmRow(stringResource(m.title()), null, setup.meditation == m, compact = true) {
                            onChange(setup.copy(meditation = m))
                        }
                    }
                }
            }
            Crossfade(
                setup.meditation,
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                animationSpec = Motion.tween(Motion.QUICK),
                label = "hint",
            ) { m ->
                Text(
                    stringResource(m.hint()),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.breath_length),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (setup.meditation == Meditation.TIMER) {
                    val isCustom = setup.length !in setup.meditation.lengths
                    Text(
                        if (isCustom) "${formatDurationLabel(setup.length)} · ${stringResource(R.string.timer_custom_trigger)}"
                        else stringResource(R.string.timer_custom_trigger),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { customTimerOpen = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                setup.meditation.lengths.forEach { m ->
                    DurationChip(
                        label = stringResource(R.string.breath_minutes, m),
                        selected = setup.length == m,
                        onClick = { onChange(setup.copy(minutes = m)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val feedback = app.beansontoast.brume.playback.LocalFeedback.current
                ZenMusicToggleChip(
                    on = setup.music,
                    onToggle = {
                        feedback?.confirm()
                        onChange(setup.copy(music = !setup.music))
                    },
                )
                val optShape = RoundedCornerShape(pigments.ctaRadius)
                Row(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(optShape)
                        .background(scheme.surfaceContainerLowest.copy(alpha = 0.94f))
                        .border(pigments.borderWidth, pigments.cardBorder, optShape)
                        .clickable(role = Role.Button) { feedback?.tap(); open = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.med_options),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(" →", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                }
            }
            val startFeedback = app.beansontoast.brume.playback.LocalFeedback.current
            Button(
                { startFeedback?.confirm(); onStart() },
                Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 54.dp),
                shape = RoundedCornerShape(pigments.ctaRadius),
            ) {
                Icon(painterResource(R.drawable.ic_play), null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.scene_start), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
        }

        QuietSheet(open, { open = false }, stringResource(R.string.med_options)) {
            val guided = setup.meditation.guided != null
            if (!guided) {
                // Silent timer: offer optional gentle interval bell (none / every 5 min).
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.med_interval_title), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip(stringResource(R.string.med_interval_none), setup.intervalMinutes == null, { onChange(setup.copy(intervalMinutes = null)) }, Modifier.weight(1f))
                        SelectChip(stringResource(R.string.med_interval_every, 5), setup.intervalMinutes == 5, { onChange(setup.copy(intervalMinutes = 5)) }, Modifier.weight(1f))
                    }
                }
            }
            SwitchRow(stringResource(R.string.zen_music_title), stringResource(R.string.zen_music_summary), setup.music) { onChange(setup.copy(music = it)) }
            SwitchRow(stringResource(R.string.med_haptics_guided), stringResource(R.string.med_haptics_guided_summary), setup.haptics) { onChange(setup.copy(haptics = it)) }
            if (soundName != null) SwitchRow(stringResource(R.string.breath_sound), stringResource(R.string.breath_sound_summary, soundName), setup.sound) {
                onChange(setup.copy(sound = it))
            } else Column(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 6.dp)) {
                Text(stringResource(R.string.breath_sound), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.breath_sound_none), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            Text(
                stringResource(R.string.med_bells_note) + " " + stringResource(R.string.med_stop_note),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        TimerPickerSheet(
            open = customTimerOpen,
            title = stringResource(R.string.breath_length),
            currentMinutes = setup.length,
            allowOff = false,
            minMinutes = 1,
            maxMinutes = 90,
            presets = listOf(5, 10, 15, 20, 30, 45),
            onSelect = { mins -> if (mins != null) onChange(setup.copy(minutes = mins)) },
            onClose = { customTimerOpen = false },
        )
    }
}

/**
 * A meditation, full screen, eyes closed: soft bells, calm written guidance cues on screen,
 * monotonic elapsed clock (immune to NTP jumps), and [active] guard so an exiting crossfade
 * never rings a bell after End.
 */
@Composable
fun MeditationSession(
    setup: MeditationSetup,
    startedAt: Long,
    night: Boolean,
    onEnd: () -> Unit,
    elapsed: Double? = null,
    still: Boolean? = null,
    onBell: (Ring) -> Unit = {},
    speak: ((Line) -> Unit)? = null,
    active: Boolean = true,
    /** Set while anything can sound: the bells, the music, the sound underneath. */
    onTooLoud: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val reduced = still ?: rememberReducedMotion()
    val timeline = remember(setup) { setup.timeline() }
    val guide = remember(setup) { setup.guide() }
    val say by rememberUpdatedState(speak)
    val bell by rememberUpdatedState(onBell)
    val isActive by rememberUpdatedState(active)
    var clock by remember { mutableDoubleStateOf(((SystemClock.elapsedRealtime() - startedAt) / 1000.0).coerceAtLeast(0.0)) }
    val tapper = remember { if (elapsed == null && setup.haptics) Tapper(context) else null }

    LaunchedEffect(startedAt, elapsed, active) {
        if (elapsed != null || !active) return@LaunchedEffect
        // Bells already rung before a rotation are not rung again.
        var heard = if (clock < 0.5) -1.0 else clock
        while (isActive) {
            clock = ((SystemClock.elapsedRealtime() - startedAt) / 1000.0).coerceAtLeast(0.0)
            timeline.bellsBetween(heard, clock).forEach { if (isActive) { bell(it); tapper?.tap() } }
            guide?.between(heard, clock)?.lastOrNull()?.let { if (isActive) say?.invoke(it.what) }
            heard = clock
            if (clock >= timeline.totalSeconds) break
            delay(250)
        }
    }
    val place = timeline.at(elapsed ?: clock)

    val view = LocalView.current
    if (elapsed == null) DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    val fade = if (night) 0.7f else 1f
    val initialElapsed = remember(startedAt) { ((SystemClock.elapsedRealtime() - startedAt) / 1000.0).coerceAtLeast(0.0) }
    val orbClock = rememberSeconds(reduced || elapsed != null)
    val orbAt = elapsed ?: orbClock
    val smoothElapsed = elapsed ?: if (reduced) clock else (initialElapsed + orbClock)
    val darkSurface = night || scheme.background.red * 0.299f + scheme.background.green * 0.587f + scheme.background.blue * 0.114f < 0.5f
    val veilColor = Color(0xFF0E0D0B)
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().background(scheme.background)
                .drawWithContent {
                    drawContent()
                    val veil = meditationVeilAlpha(smoothElapsed, timeline, darkSurface)
                    if (veil > 0.001f) drawRect(veilColor, alpha = veil)
                }
                .safeDrawingPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val end = stringResource(R.string.breath_end)
                TextButton(onClick = onEnd, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = end }) {
                    Icon(painterResource(R.drawable.ic_close), null, tint = scheme.onSurface, modifier = Modifier.size(20.dp))
                    Text(end, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, modifier = Modifier.padding(start = 6.dp))
                }
                if (!place.done) {
                    val left = kotlin.math.ceil(place.totalLeft).toInt()
                    Text(
                        stringResource(R.string.breath_left, left / 60, left % 60),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = muted,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                }
            }
            if (place.done) {
                RestingOrb(orbAt, still = true, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp).alpha(fade)) {
                    ZenPebblesAlcove(Modifier.size(width = 76.dp, height = 34.dp), still = true)
                }
                Text(
                    stringResource(R.string.breath_done),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                )
                Text(
                    stringResource(R.string.breath_done_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
                OutlinedButton(onEnd, Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp, bottom = 32.dp).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.breath_back))
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    RestingOrb(
                        orbAt,
                        still = reduced,
                        modifier = Modifier
                            .brumeSharedElement("meditation_orb", durationMs = 500, zIndex = 2f)
                            .fillMaxSize()
                            .padding(horizontal = 40.dp, vertical = 24.dp)
                            .alpha(fade),
                    )
                    Crossfade(place.part.word(setup.meditation), Modifier.align(Alignment.Center), animationSpec = tween(if (reduced) 0 else 1500), label = "part") { id ->
                        if (id != null) Text(
                            stringResource(id),
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onSurface.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val isArriving = place.part == Part.ARRIVE || place.part == Part.SETTLE
                    val line = if (isArriving) null else guide?.current(elapsed ?: clock, CAPTION_SECONDS)?.what
                    val messageRes = when {
                        isArriving -> R.string.med_close_eyes_invite
                        line != null -> line.text()
                        else -> R.string.med_resting_hint
                    }
                    Crossfade(
                        messageRes,
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp, start = 16.dp, end = 16.dp),
                        animationSpec = tween(if (reduced) 0 else 1500),
                        label = "line",
                    ) { res ->
                        Text(
                            stringResource(res),
                            style = if (res == R.string.med_resting_hint) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurface.copy(alpha = if (res == R.string.med_resting_hint) 0.68f else 0.86f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                Spacer(Modifier.height(64.dp))
            }
        }
        // Over the dimming, never under it: the screen goes dark, this stays readable.
        if (onTooLoud != null && !place.done) {
            Box(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 16.dp)) {
                TooLoudButton(onTooLoud)
            }
        }
    }
}

/** How long a spoken line stays written on screen, in seconds. */
private const val CAPTION_SECONDS = 14.0

/**
 * Gentle twilight veil opacity for an active meditation: eases smoothly in over 10 seconds at the
 * start (cubic smoothstep, zero abrupt corners) and back out over the last 10 seconds, capped
 * softly so captions, the resting orb, and the End button always stay legible at a glance.
 */
internal fun meditationVeilAlpha(elapsedSeconds: Double, timeline: Timeline, darkSurface: Boolean): Float {
    val place = timeline.at(elapsedSeconds)
    if (place.done) return 0f
    val raw = (1f - place.light(timeline, ramp = 10.0)).coerceIn(0f, 1f)
    val eased = raw * raw * (3f - 2f * raw)
    val maxVeil = if (darkSurface) 0.28f else 0.36f
    return maxVeil * eased
}

/**
 * Compact duration chip for a four-item horizontal row: keeps full labels ("5 min", "15 min")
 * unclipped at 360 dp while marking selection without relying on colour alone (thicker border,
 * heavier type weight, and an underline bar).
 */
@Composable
private fun DurationChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val shape = RoundedCornerShape(pigments.tileRadius)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) scheme.primaryContainer else scheme.surfaceContainerLowest)
            .border(if (selected) 1.5.dp else pigments.borderWidth, if (selected) scheme.primary else pigments.cardBorder, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge.tabular().copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
            )
            Box(
                Modifier
                    .width(18.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (selected) scheme.primary else Color.Transparent),
            )
        }
    }
}

