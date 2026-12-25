package app.beansontoast.brume.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import app.beansontoast.brume.ui.kit.Dim
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.Pages
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.SwitchRow
import app.beansontoast.brume.ui.kit.TITLE_CAP
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.capped
import app.beansontoast.brume.voice.Voice
import app.beansontoast.design.tabular
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * What a meditation is: one of three guided sessions, with bells and, if chosen, a voice (Respiration, Corps, Sons), or the
 * unguided timer. Sons follows MBCT-T's "Sounds and Thoughts" (practice-research.md).
 */
enum class Meditation(val guided: Guided?) {
    BREATH(Guided.BREATH), BODY(Guided.BODY), SOUNDS(Guided.SOUNDS), TIMER(null);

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
    val haptics: Boolean = false,
    val sound: Boolean = false,
    /** A few spoken lines over a guided session (Erwann, 2026-11-01); the bells stay either way. */
    val voice: Boolean = true,
) {
    /** The chosen minutes if this meditation offers them, else the nearest it does. */
    val length: Int get() = meditation.lengths.minBy { kotlin.math.abs(it - minutes) }
    fun timeline(): Timeline = if (meditation.guided != null) guided(length) else sit(length)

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
    Line.SOUNDS_ANCHOR -> R.string.med_say_sounds_anchor
    Line.SOUNDS_NOTICE -> R.string.med_say_sounds_notice
    Line.SOUNDS_WANDER_1 -> R.string.med_say_sounds_wander_1
    Line.SOUNDS_WANDER_2 -> R.string.med_say_sounds_wander_2
    Line.SOUNDS_WANDER_3 -> R.string.med_say_sounds_wander_3
    Line.SOUNDS_WANDER_4 -> R.string.med_say_sounds_wander_4
    Line.SOUNDS_WANDER_5 -> R.string.med_say_sounds_wander_5
    Line.CLOSE_RETURN -> R.string.med_say_close_return
    Line.CLOSE_OPEN -> R.string.med_say_close_open
}

@StringRes internal fun Meditation.title() = when (this) {
    Meditation.BREATH -> R.string.med_breath
    Meditation.BODY -> R.string.med_body
    Meditation.SOUNDS -> R.string.med_sounds
    Meditation.TIMER -> R.string.med_timer
}

@StringRes private fun Meditation.hint() = when (this) {
    Meditation.BREATH -> R.string.med_breath_hint
    Meditation.BODY -> R.string.med_body_hint
    Meditation.SOUNDS -> R.string.med_sounds_hint
    Meditation.TIMER -> R.string.med_timer_hint
}

/** The one word a dimmed session shows, if any: read before the eyes close, never needed after. */
@StringRes private fun Part.word(m: Meditation): Int? = when (this) {
    Part.ARRIVE -> R.string.med_part_arrive
    Part.ANCHOR -> when (m) { Meditation.BODY -> R.string.med_part_body; Meditation.SOUNDS -> R.string.med_part_sounds; else -> R.string.med_part_breath }
    Part.WANDER -> R.string.med_part_wander
    Part.CLOSE -> R.string.med_part_close
    Part.SETTLE -> R.string.sit_settle
    Part.SIT -> null
    Part.RETURN -> R.string.sit_return
}

/** What it is, in a few words, on its box. */
@StringRes internal fun Meditation.line() = when (this) {
    Meditation.BREATH -> R.string.med_breath_line
    Meditation.BODY -> R.string.med_body_line
    Meditation.SOUNDS -> R.string.med_sounds_line
    Meditation.TIMER -> R.string.med_timer_line
}

/** One meditation, on the settings it had last, and Start. */
@Composable
fun MeditationSettings(setup: MeditationSetup, sound: String, voice: Voice.State, onChange: (MeditationSetup) -> Unit, onStart: () -> Unit, onBack: () -> Unit) {
    val muted = LocalTokens.current.muted
    val guided = setup.meditation.guided != null
    Page(stringResource(setup.meditation.title()), onBack) {
        Text(stringResource(setup.meditation.hint()))
        Text(stringResource(R.string.breath_length), Modifier.semantics { heading() }, style = Type.heading)
        Lengths(setup.meditation.lengths, setup.length, R.string.breath_minutes) { onChange(setup.copy(minutes = it)) }
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (guided) VoiceRow(setup.voice, voice, R.string.voice_med_line) { onChange(setup.copy(voice = it)) }
            SwitchRow(stringResource(R.string.med_haptics_guided), stringResource(R.string.med_haptics_guided_summary), setup.haptics, { onChange(setup.copy(haptics = it)) })
            SwitchRow(stringResource(R.string.breath_sound), stringResource(R.string.breath_sound_summary, sound), setup.sound, { onChange(setup.copy(sound = it)) })
        }
        Text(stringResource(if (guided) R.string.med_bells_note else R.string.med_timer_note), style = Type.label, color = muted)
        Text(stringResource(R.string.med_stop_note), style = Type.label, color = muted)
    }
    PrimaryAction(stringResource(R.string.scene_start), onStart)
}

/** The parts as they are shown: the wanderings and returns are one long part. Each with its length and its first step. */
private fun Timeline.shown(): List<Pair<Int, IntRange>> = steps.indices.groupBy { parts[it] }.values.map { of -> of.sumOf { steps[it] } to of.first()..of.last() }

/**
 * A meditation under way, for closed eyes. A bell at the start, at each step and at the end; a
 * guided one is also spoken, sparsely ([speak]), and each line is written for a while. Bars show
 * its parts to scale. The screen dims a few seconds in; a touch brings it back ([Dim]).
 */
@Composable
fun MeditationSession(
    setup: MeditationSetup, startedAt: Long, onEnd: () -> Unit, elapsed: Double? = null,
    onBell: (Ring) -> Unit = {}, speak: ((Line) -> Unit)? = null, after: String? = null,
) {
    val context = LocalContext.current
    val timeline = remember(setup.meditation, setup.length) { setup.timeline() }
    val guide = remember(setup.meditation, setup.length) { setup.guide() }
    val say by rememberUpdatedState(speak)
    val bell by rememberUpdatedState(onBell)
    var clock by remember { mutableDoubleStateOf(elapsed ?: ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.0)) }
    val tapper = remember { if (elapsed == null && setup.haptics) Tapper(context) else null }
    LaunchedEffect(startedAt, elapsed) {
        if (elapsed != null) return@LaunchedEffect
        // Bells already rung before a rotation are not rung again.
        var heard = if (clock < 0.5) -1.0 else clock
        while (true) {
            clock = (System.currentTimeMillis() - startedAt) / 1000.0
            timeline.bellsBetween(heard, clock).forEach { bell(it); tapper?.tap() }
            guide?.between(heard, clock)?.lastOrNull()?.let { say?.invoke(it.what) }
            heard = clock
            if (clock >= timeline.totalSeconds) break
            delay(250)
        }
    }
    val view = LocalView.current
    if (elapsed == null) DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    val place = timeline.at(clock)
    val t = LocalTokens.current
    if (!place.done) Dim(DIMMED * (1f - place.light(timeline)))
    Page(if (place.done) "" else stringResource(setup.meditation.title())) {
        if (place.done) {
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.breath_done), Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite; heading() }, style = capped(Type.title, TITLE_CAP), textAlign = TextAlign.Center)
            Text(stringResource(R.string.breath_done_body), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            if (after != null) Text(after, Modifier.fillMaxWidth(), style = Type.label, color = t.muted, textAlign = TextAlign.Center)
        } else {
            Row(Modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                timeline.shown().forEach { (seconds, steps) ->
                    val at = timeline.steps.take(steps.first).sum()
                    val part = ((timeline.totalSeconds - place.totalLeft - at) / seconds).coerceIn(0.0, 1.0).toFloat()
                    // At least wide enough to be seen as a part.
                    Canvas(Modifier.weight(seconds.toFloat().coerceAtLeast(timeline.totalSeconds / 8f)).height(12.dp).clip(RoundedCornerShape(6.dp))) {
                        val w = 1.5.dp.toPx()
                        drawRoundRect(t.line, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(6.dp.toPx()), Stroke(w))
                        drawRect(t.text, size = Size(size.width * part, size.height))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                Text(place.part.word(setup.meditation)?.let { stringResource(it) }.orEmpty(), Modifier.weight(1f), style = Type.row)
                val left = ceil(place.totalLeft).toInt()
                Text(stringResource(R.string.breath_left, left / 60, left % 60), style = Type.body.tabular(), color = t.muted)
            }
            Spacer(Modifier.weight(1f))
            // One line leaves before the next comes, so two are never read through each other.
            val line = guide?.current(clock, CAPTION_SECONDS)?.what
            Pages(line?.name.orEmpty(), from = { _, _ -> 0 }) { name ->
                if (name.isNotEmpty()) Text(stringResource(Line.valueOf(name).text()), Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, style = capped(Type.said, TITLE_CAP))
            }
            Spacer(Modifier.weight(1.4f))
            Text(stringResource(R.string.med_dim_note), style = Type.label, color = t.muted)
        }
    }
    PrimaryAction(stringResource(if (place.done) R.string.breath_back else R.string.breath_end), onEnd)
}

/** How dark the screen gets around the two buttons. */
private const val DIMMED = 0.86f
/** How long a spoken line stays written, in seconds. */
private const val CAPTION_SECONDS = 14.0
