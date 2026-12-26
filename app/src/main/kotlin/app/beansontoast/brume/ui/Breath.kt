package app.beansontoast.brume.ui

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.breath.BreathPlan
import app.beansontoast.brume.core.breath.Cue
import app.beansontoast.brume.core.breath.LengthUnit
import app.beansontoast.brume.core.breath.Pattern
import app.beansontoast.brume.core.breath.Phase
import app.beansontoast.brume.core.breath.Technique
import app.beansontoast.brume.core.breath.Variant
import app.beansontoast.brume.core.breath.Variants
import app.beansontoast.brume.core.guide.BreathGuide
import app.beansontoast.brume.voice.Voice
import app.beansontoast.design.SelectChip
import app.beansontoast.design.SettingsGroup
import app.beansontoast.design.SwitchRow
import app.beansontoast.design.calmAlpha
import app.beansontoast.design.rememberReducedMotion
import app.beansontoast.design.tabular
import kotlinx.coroutines.delay
import java.text.NumberFormat
import kotlin.math.ceil
import kotlin.math.floor
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import app.beansontoast.design.Motion
import app.beansontoast.design.WeightSwap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The choices a Souffle session starts from. Kept per phone (ADR 0003). */
data class BreathSetup(
    val technique: Technique = Technique.DEFAULT,
    /** The pace chosen per technique; beginner by default wherever there are holds. */
    val variants: Variants = Variants(),
    /** For the techniques that run by time; each takes the nearest length it offers. */
    val minutes: Int = 5,
    /** For the techniques that run by rounds (Bourdonnement; 4-7-8 is always four). */
    val rounds: Int = 7,
    val haptics: Boolean = true,
    val sound: Boolean = false,
    val voice: Boolean = false,
    val music: Boolean = false,
) {
    val pattern: Pattern get() = technique.pattern(variants[technique])
    val byRounds: Boolean get() = technique.length.unit == LengthUnit.ROUNDS
    /** The length in the technique's own unit, brought to one it offers. */
    val length: Int get() = technique.length.nearest(if (byRounds) rounds else minutes)
    fun plan(): BreathPlan = BreathPlan.of(pattern, length)
    fun withLength(n: Int) = if (byRounds) copy(rounds = n) else copy(minutes = n)

    /** Whether to read something before the start: how to sit, and the hold note the first time. */
    fun prelude(holdNoteSeen: Boolean): Boolean = technique.prepare || (pattern.holds && !holdNoteSeen)
}

@StringRes internal fun Technique.title() = when (this) {
    Technique.LONG_OUT -> R.string.breath_long
    Technique.SIGH -> R.string.breath_sigh
    Technique.HUM -> R.string.breath_hum
    Technique.BOX -> R.string.breath_box
    Technique.FOUR_SEVEN_EIGHT -> R.string.breath_478
}

/** What it is and how to sit for it: « assis » for every technique not suited to lying down. */
@StringRes internal fun Technique.hint() = when (this) {
    Technique.LONG_OUT -> R.string.breath_long_hint
    Technique.SIGH -> R.string.breath_sigh_hint
    Technique.HUM -> R.string.breath_hum_hint
    Technique.BOX -> R.string.breath_box_hint
    Technique.FOUR_SEVEN_EIGHT -> R.string.breath_478_hint
}

@StringRes internal fun Variant.label() = when (this) {
    Variant.BEGINNER -> R.string.variant_beginner
    Variant.STANDARD -> R.string.variant_standard
    Variant.HOLD -> R.string.variant_hold
}

/** The cue as written on screen. */
@StringRes internal fun Cue.text() = when (this) {
    Cue.IN_NOSE -> R.string.cue_in_nose
    Cue.TOP_NOSE -> R.string.cue_top_nose
    Cue.HOLD_FULL -> R.string.cue_hold_full
    Cue.OUT_SLOW -> R.string.cue_out_slow
    Cue.OUT_MOUTH_LONG -> R.string.cue_out_mouth_long
    Cue.OUT_MOUTH_BLOW -> R.string.cue_out_mouth_blow
    Cue.HUM -> R.string.cue_hum
    Cue.HOLD_EMPTY -> R.string.cue_hold_empty
}

/** The cue as spoken: the sigh's top-up lasts one second, so it is said short. */
@StringRes internal fun Cue.spoken() = if (this == Cue.TOP_NOSE) R.string.cue_top_say else text()

/** Every phase written out with its seconds, from the steps themselves: « Inspirez 2 · retenez 3,5 · expirez 4 ». */
@Composable
internal fun Pattern.phasesText(): String {
    val format = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0])
    val parts = steps.map { step ->
        val n = if (step.seconds % 1.0 == 0.0) step.seconds.toInt().toString() else format.format(step.seconds)
        stringResource(when {
            step.cue == Cue.HUM -> R.string.phase_hum
            step.phase == Phase.IN -> R.string.phase_in
            step.phase == Phase.TOP -> R.string.phase_top
            step.phase == Phase.HOLD -> R.string.phase_hold
            else -> R.string.phase_out
        }, n)
    }
    return parts.joinToString(" · ").replaceFirstChar { it.uppercase() }
}

/** The voice row: what it does, or, once, that this phone has no voice for the language. */
@Composable
internal fun VoiceRow(on: Boolean, state: Voice.State, @StringRes summary: Int, onChange: (Boolean) -> Unit) {
    SwitchRow(stringResource(R.string.voice_title), stringResource(if (state == Voice.State.MISSING) R.string.voice_missing else summary), on, onChange)
}

/**
 * Pace, length and voice, the sheet under Respirer (it was a scrolled page of its own until the
 * no-scroll pass): the chosen rhythm's line (what it is, how to sit) in a reserved three-line place,
 * its paces and every phase written out, the hold line (kept in place, faded, when there is no hold),
 * the length (minutes or rounds), then what happens while you breathe. The rhythms themselves and
 * Start stay on the screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.BreathOptions(
    setup: BreathSetup,
    soundName: String?,
    voice: Voice.State,
    onChange: (BreathSetup) -> Unit,
    startPage: Int = 0,
    voicePicker: VoicePickerState? = null,
    onOpenVoice: (() -> Unit)? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var page by rememberSaveable { mutableStateOf(startPage.coerceIn(0, 1)) }
    Row(Modifier.padding(bottom = 8.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectChip(stringResource(R.string.breath_page_rhythm), page == 0, { page = 0 })
        SelectChip(stringResource(R.string.breath_page_session), page == 1, { page = 1 })
    }
    if (page == 1) { BreathSessionOptions(setup, soundName, voice, onChange, voicePicker, onOpenVoice); return }
    Text(stringResource(R.string.breath_intro) + " " + stringResource(setup.technique.hint()), style = MaterialTheme.typography.bodySmall, color = muted,
        minLines = 3)
    FlowRow(Modifier.padding(top = 8.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.breath_variant), style = MaterialTheme.typography.labelLarge, color = muted, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 4.dp))
        setup.technique.offered.forEach { v ->
            SelectChip(stringResource(v.label()), setup.pattern.variant == v, { onChange(setup.copy(variants = setup.variants.with(setup.technique, v))) })
        }
    }
    Text(setup.pattern.phasesText(), style = MaterialTheme.typography.bodyMedium.tabular(), modifier = Modifier.padding(top = 4.dp))
    Text(stringResource(R.string.breath_hold_easy), style = MaterialTheme.typography.bodySmall, color = muted, minLines = 2,
        modifier = Modifier.alpha(calmAlpha(setup.pattern.holds)).then(if (setup.pattern.holds) Modifier else Modifier.clearAndSetSemantics { }))
    Text(stringResource(if (setup.byRounds) R.string.breath_rounds_title else R.string.breath_length), style = MaterialTheme.typography.labelLarge,
        color = muted, modifier = Modifier.padding(top = 8.dp))
    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        setup.technique.length.options.forEach { n ->
            val label = stringResource(if (setup.byRounds) R.string.breath_cycles else R.string.breath_minutes, n)
            SelectChip(label, setup.length == n, { onChange(setup.withLength(n)) })
        }
    }
}

/** The sheet's second page: what happens while you breathe. */
@Composable
private fun BreathSessionOptions(
    setup: BreathSetup,
    soundName: String?,
    voice: Voice.State,
    onChange: (BreathSetup) -> Unit,
    voicePicker: VoicePickerState? = null,
    onOpenVoice: (() -> Unit)? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SwitchRow(stringResource(R.string.zen_music_title), stringResource(R.string.zen_music_summary), setup.music) { onChange(setup.copy(music = it)) }
    SwitchRow(stringResource(R.string.breath_haptics), stringResource(R.string.breath_haptics_summary), setup.haptics) { onChange(setup.copy(haptics = it)) }
    if (soundName != null) SwitchRow(stringResource(R.string.breath_sound), stringResource(R.string.breath_sound_summary, soundName), setup.sound) {
        onChange(setup.copy(sound = it))
    } else Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp)) {
        Text(stringResource(R.string.breath_sound), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.breath_sound_none), style = MaterialTheme.typography.bodyMedium, color = muted)
    }
}

/**
 * What to read before a session starts, on a calm page of its own: how to sit for Bourdonnement and
 * 4-7-8, the hold line for any technique with holds, and, the first time a hold comes up, the
 * safety note. Nothing is spoken here; it is read with the eyes open. Start begins the session.
 */
@Composable
fun BreathPrelude(setup: BreathSetup, safety: Boolean, onStart: () -> Unit, onBack: () -> Unit, startStep: Int = 0) {
    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    // The session stands on the quiet landscape, sky and haze, the orb at its centre (Iris, 2026-11-01).
    Box(Modifier.fillMaxSize().background(scheme.background)) {
    Landscape(Land.QUIET)
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val back = stringResource(R.string.breath_back)
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = back }) {
                Icon(painterResource(R.drawable.ic_close), null, tint = muted, modifier = Modifier.size(20.dp))
                Text(back, style = MaterialTheme.typography.labelLarge, color = muted, modifier = Modifier.padding(start = 6.dp))
            }
        }
        // Fits one frame for every technique (FitTest), so nothing scrolls. With both the how-to-sit lines
        // and the safety note, they take two steps: the note comes second, the last thing read, and
        // Start is only on it, so it can never be skipped; at font scale 1.3 it keeps every word
        // (Iris, 2026-11-01). The hold line opens the note rather than repeating it above.
        val lines = buildList {
            if (setup.technique == Technique.HUM) { add(R.string.prelude_hum); add(R.string.prelude_hum_gentle) }
            if (setup.technique == Technique.FOUR_SEVEN_EIGHT) add(R.string.prelude_478)
            if (setup.pattern.holds && !safety) add(R.string.breath_hold_easy)
        }
        val steps = if (safety && lines.isNotEmpty()) 2 else 1
        var step by rememberSaveable { mutableStateOf(startStep.coerceIn(0, steps - 1)) }
        val showLines = lines.isNotEmpty() && (steps == 1 || step == 0)
        val showSafety = safety && (steps == 1 || step == 1)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(stringResource(setup.technique.title()), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
            Text(setup.pattern.phasesText(), style = MaterialTheme.typography.bodyLarge.tabular(), color = muted, modifier = Modifier.padding(top = 4.dp))
            if (showLines) {
                SectionTitle(stringResource(R.string.prelude_title), Modifier.padding(top = 20.dp))
                lines.forEach { Text(stringResource(it), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp)) }
            }
            if (showSafety) {
                SectionTitle(stringResource(R.string.prelude_safety_title), Modifier.padding(top = 20.dp))
                listOf(R.string.breath_hold_easy, R.string.prelude_safety, R.string.prelude_safety_who).forEach {
                    Text(stringResource(it), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        val last = step >= steps - 1
        FilledTonalButton({ if (last) onStart() else step++ }, Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp).heightIn(min = 56.dp)) {
            Text(stringResource(if (last) R.string.prelude_start else R.string.intro_next), style = MaterialTheme.typography.titleMedium)
        }
    }
    }
}

/**
 * A session, full screen (Iris, 2026-10-31; Breathly's approach, Brume's look). Night mist: a band
 * of thin horizon lines that rises as the breath fills and settles as it empties. No filled shape,
 * nothing bright: at 3 a.m. it must not light the room. The cue says what to do and how (« Inspirez
 * par le nez »), a written count carries the rhythm, and a hold also shows its seconds as marks
 * that fill (a shape and a number, never a colour). « Respirer normalement » is always at the top:
 * stopping is never a failure, the session simply fades away.
 *  - Voice ([speak], if on): the cue at the start of each step for the first breaths, then one
 *    breath in three (`BreathGuide`). Never anything inside a hold but the cue that starts it.
 *  - Reduced motion: the band rests still at mid height; the words and the count carry everything.
 *  - Haptics: one light tap at each change, so the eyes can close; nothing if the phone can't.
 *  - The screen stays on for the session.
 * [elapsed] fixes the time for renders; otherwise it runs from [startedAt] (wall clock, ms).
 */
@Composable
fun BreathSession(
    plan: BreathPlan,
    startedAt: Long,
    night: Boolean,
    haptics: Boolean,
    onEnd: () -> Unit,
    elapsed: Double? = null,
    still: Boolean? = null,
    speak: ((Cue) -> Unit)? = null,
    active: Boolean = true,
    drawBackdrop: Boolean = true,
) {
    val context = LocalContext.current
    val reduced = still ?: rememberReducedMotion()
    val guide = remember(plan) { BreathGuide(plan) }
    val say by rememberUpdatedState(speak)
    val isActive by rememberUpdatedState(active)
    var clock by remember { mutableDoubleStateOf(((SystemClock.elapsedRealtime() - startedAt) / 1000.0).coerceAtLeast(0.0)) }
    LaunchedEffect(startedAt, elapsed, active) {
        if (elapsed != null || !active) return@LaunchedEffect
        // Cues already said before a rotation are not said again.
        var heard = if (clock < 0.5) -1.0 else clock
        while (isActive) {
            clock = ((SystemClock.elapsedRealtime() - startedAt) / 1000.0).coerceAtLeast(0.0)
            guide.between(heard, clock).lastOrNull()?.let { if (isActive) say?.invoke(it.what) }
            heard = clock
            if (clock >= plan.totalSeconds) break
            delay(if (reduced) 100 else 33)
        }
    }
    val moment = plan.at(elapsed ?: clock)

    val view = LocalView.current
    if (elapsed == null) DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    val tapper = remember { if (elapsed == null && haptics) Tapper(context) else null }
    var lastHapticKey by remember { mutableStateOf(Triple(moment.breath, moment.step, moment.done)) }
    LaunchedEffect(moment.breath, moment.step, moment.done, active) {
        val key = Triple(moment.breath, moment.step, moment.done)
        if (active && key != lastHapticKey) {
            lastHapticKey = key
            tapper?.tap()
        }
    }

    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    val fade = if (night) 0.55f else 1f
    // The session stands on the quiet landscape, sky and haze, the orb at its centre (Iris, 2026-11-01).
    Box(Modifier.fillMaxSize().then(if (drawBackdrop) Modifier.background(scheme.background) else Modifier)) {
    if (drawBackdrop) Landscape(Land.QUIET)
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val stop = stringResource(R.string.breath_stop)
            TextButton(onClick = onEnd, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = stop }) {
                Icon(painterResource(R.drawable.ic_close), null, tint = muted, modifier = Modifier.size(20.dp))
                Text(stop, style = MaterialTheme.typography.labelLarge, color = muted, modifier = Modifier.padding(start = 6.dp))
            }
            if (!moment.done) {
                val left = ceil(moment.totalLeft).toInt()
                Text(stringResource(R.string.breath_left, left / 60, left % 60), style = MaterialTheme.typography.bodyMedium.tabular(), color = muted,
                    textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(end = 8.dp))
            }
        }
        val fullness = if (reduced) 0.5f else moment.fullness
        val holding = !moment.done && moment.phase == Phase.HOLD
        // The orb carries the breath: it swells with the in-breath, rests still in a hold, settles with the out-breath.
        // The cue and its count sit inside, at the orb's centre, so nothing moves as it breathes.
        BreathOrb(
            fullness,
            holding,
            if (reduced) 0.0 else elapsed ?: clock,
            Modifier.brumeSharedElement("breath_orb", durationMs = 500, zIndex = 2f).weight(1f).fillMaxWidth(),
        ) {
            if (!moment.done) Column(Modifier.padding(horizontal = 72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // Two lines kept for the cue, so a short one and a long one sit at the same height.
                Text(stringResource(moment.cue.text()), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, minLines = 2,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
                // The count is written, not drawn: it carries the rhythm when the orb is still. TalkBack hears only the cue.
                Text(moment.count.toString(), style = MaterialTheme.typography.titleLarge.tabular(), color = muted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).semantics { contentDescription = "" })
            }
        }
        if (moment.done) {
            Text(stringResource(R.string.breath_done), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
            Text(stringResource(R.string.breath_done_body), style = MaterialTheme.typography.bodyLarge, color = muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            OutlinedButton(onEnd, Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp, bottom = 32.dp).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.breath_back))
            }
        } else {
            // A hold's seconds as marks: filled for each second held, outlined for those to come. Room kept when not holding.
            val marks = ceil(plan.pattern.steps[moment.step].seconds - 1e-9).toInt()
            val held = floor(moment.stepElapsed + 1e-9).toInt().coerceAtMost(marks)
            val marksLabel = stringResource(R.string.breath_hold_marks, held, marks)
            Canvas(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 40.dp).height(12.dp)
                .then(if (holding) Modifier.semantics { contentDescription = marksLabel } else Modifier.clearAndSetSemantics { })) {
                if (holding) holdMarks(marks, held, muted.copy(alpha = 0.8f * fade + 0.2f))
            }
        }
    }
    }
}

/**
 * The breathing orb (Iris, 2026-11-01; glass after Sacha's boards, phase 9): a soft organic round
 * of luminous glass. A halo of light around it, a translucent body the sky shows through, mist
 * pooled in its lower half, a highlight arcing over its upper left and a pale rim; a paler round
 * behind for depth. [fullness] 0..1 sets its size; its edge drifts slowly with [seconds], and
 * drifts less in a hold. Lightness and size carry it, never hue. [content] sits at its centre and never moves.
 */
@Composable
fun BreathOrb(
    fullness: Float,
    holding: Boolean,
    seconds: Double,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val style = LocalAppStyle.current
    val ink = scheme.onSurface
    val surface = scheme.surfaceContainerLowest
    val border = pigments.cardBorder
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val baseR = size.minDimension / 2f * 0.82f
            val r = baseR * (0.64f + 0.34f * fullness)
            val t = seconds.toFloat()
            val px = density

            when (style) {
                AppStyle.CALQUE -> {
                    // Dotted & dashed architectural astrolabe — 100% flat line art.
                    val dotted = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2f * px, 5f * px), t * 3f)
                    val dashed = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7f * px, 4.5f * px), -t * 2f)
                    drawCircle(accent.copy(alpha = 0.45f), baseR * 1.06f, center, style = Stroke(1.1f * px, pathEffect = dotted))
                    drawCircle(accent.copy(alpha = 0.72f), r * 1.14f, center, style = Stroke(1.2f * px, pathEffect = dashed))
                    drawCircle(surface, r * 0.94f, center)
                    drawCircle(ink.copy(alpha = 0.62f), r * 0.94f, center, style = Stroke(1.25f * px))
                    drawCircle(accent.copy(alpha = 0.36f), r * 0.78f, center, style = Stroke(1.0f * px, pathEffect = dotted))
                    for (i in 0 until 12) {
                        val a = (i * 30f) * (PI.toFloat() / 180f)
                        val r1 = baseR * 0.96f
                        val r2 = baseR * 1.04f
                        drawLine(
                            accent.copy(alpha = 0.65f),
                            Offset(center.x + r1 * cos(a), center.y + r1 * sin(a)),
                            Offset(center.x + r2 * cos(a), center.y + r2 * sin(a)),
                            1.15f * px,
                            StrokeCap.Round,
                        )
                    }
                }
                AppStyle.RISO -> {
                    // Three 100% flat matte mineral discs with crisp ink contours — zero 3D gloss.
                    drawCircle(pigments.breathCard, baseR * 1.05f, center)
                    drawCircle(border, baseR * 1.05f, center, style = Stroke(1.0f * px))
                    drawCircle(pigments.meditateCard, r * 1.10f, center)
                    drawCircle(ink.copy(alpha = 0.35f), r * 1.10f, center, style = Stroke(1.15f * px))
                    drawCircle(surface, r * 0.84f, center)
                    drawCircle(ink.copy(alpha = 0.78f), r * 0.84f, center, style = Stroke(1.35f * px))
                }
                AppStyle.MIDORI -> {
                    // Precision technical reticle: crosshairs, calibration circle, signal dot.
                    val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.5f * px, 3.5f * px), 0f)
                    val span = baseR * 1.12f
                    drawLine(border, Offset(center.x - span, center.y), Offset(center.x + span, center.y), 1f * px, pathEffect = dash)
                    drawLine(border, Offset(center.x, center.y - span), Offset(center.x, center.y + span), 1f * px, pathEffect = dash)
                    drawCircle(border, baseR * 1.02f, center, style = Stroke(1.0f * px))
                    drawCircle(surface, r * 0.92f, center)
                    drawCircle(ink, r * 0.92f, center, style = Stroke(1.5f * px))
                    // Vermilion signal dot riding along the breathing ring.
                    val dotAngle = (-PI.toFloat() / 2f) + (if (holding) 0f else t * 0.25f)
                    drawCircle(accent, 4f * px, Offset(center.x + r * 0.92f * cos(dotAngle), center.y + r * 0.92f * sin(dotAngle)))
                }
                AppStyle.ESTAMPE -> {
                    // Framed woodblock flat geometry: crisp outer square + breathing circle.
                    val side = baseR * 1.92f
                    val topLeft = Offset(center.x - side / 2f, center.y - side / 2f)
                    val corner = androidx.compose.ui.geometry.CornerRadius(6f * px, 6f * px)
                    drawRoundRect(pigments.meditateCard, topLeft, Size(side, side), corner)
                    drawRoundRect(border, topLeft, Size(side, side), corner, style = Stroke(1.35f * px))
                    drawCircle(surface, r * 0.90f, center)
                    drawCircle(border, r * 0.90f, center, style = Stroke(1.5f * px))
                    val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px), 0f)
                    drawCircle(accent, r * 0.74f, center, style = Stroke(1.2f * px, pathEffect = dash))
                }
            }
        }
        content()
    }
}

/** A flat architectural card block over the horizon: matte surface, crisp border, per-style radius. */
@Composable
internal fun Modifier.frosted(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val shape = RoundedCornerShape(pigments.cardRadius)
    return clip(shape)
        .background(scheme.surfaceContainerLowest)
        .border(pigments.borderWidth, pigments.cardBorder, shape)
}

/** A closed round whose radius wanders a few percent, three slow harmonics, never a spike. */
private fun blob(c: Offset, r: Float, t: Float, wob: Float): Path = Path().apply {
    val n = 96
    for (i in 0..n) {
        val a = (i.toFloat() / n) * 2f * PI.toFloat()
        val k = 1f + wob * (0.03f * sin(3 * a + t * 0.5f) + 0.022f * sin(5 * a - t * 0.37f) + 0.014f * sin(2 * a + t * 0.23f))
        val x = c.x + r * k * cos(a); val y = c.y + r * k * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Seconds since this first composed, frame by frame; 0 and no frames while [still]. */
@Composable
internal fun rememberSeconds(still: Boolean): Double {
    var seconds by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(still) {
        seconds = 0.0
        if (still) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds = (it - start) / 1e9 }
    }
    return seconds
}

/**
 * Respirer's own screen: the mandala orb breathing the rhythm chosen, its length at the centre,
 * the five rhythms inside a quiet elevated washi card, then a link to pace and length, and Start.
 */
@Composable
fun BreatheScreen(
    setup: BreathSetup,
    onChange: (BreathSetup) -> Unit,
    onStart: () -> Unit,
    soundName: String? = null,
    voice: Voice.State = Voice.State.IDLE,
    previewAt: Double? = null,
    options: Boolean = false,
    optionsPage: Int = 0,
    voicePicker: VoicePickerState? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val still = previewAt != null || rememberReducedMotion()
    val clock = rememberSeconds(still)
    val plan = remember(setup) { setup.plan() }
    val cycle = setup.pattern.steps.sumOf { it.seconds }
    val t = previewAt ?: clock
    val moment = plan.at(t % cycle)
    var open by rememberSaveable { mutableStateOf(options) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = LocalChromeBottom.current + 12.dp)) {
            BreathOrb(
                if (still && previewAt == null) 0.5f else moment.fullness,
                moment.phase == Phase.HOLD,
                if (still && previewAt == null) 0.0 else t,
                Modifier.brumeSharedElement("breath_orb", durationMs = 500, zIndex = 2f).weight(1f).fillMaxWidth(),
                accent = pigments.breathAccent,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BloomingLotusAlcove(Modifier.size(width = 56.dp, height = 34.dp), still = still)
                    val length = if (setup.byRounds) stringResource(R.string.breath_cycles, setup.length) else stringResource(R.string.scene_minutes, setup.length)
                    Text(length, style = MaterialTheme.typography.titleLarge.tabular(), color = scheme.onSurface, textAlign = TextAlign.Center)
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).frosted().padding(horizontal = 6.dp, vertical = 6.dp)) {
                Text(
                    stringResource(R.string.breathe_rhythm),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 4.dp).semantics { heading() },
                )
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Technique.entries.forEach { tech ->
                        RhythmRow(stringResource(tech.title()), setup.copy(technique = tech).pattern.phasesText(), tech == setup.technique) {
                            onChange(setup.copy(technique = tech))
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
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
                val moreShape = RoundedCornerShape(pigments.ctaRadius)
                Row(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(moreShape)
                        .background(scheme.surfaceContainerLowest.copy(alpha = 0.94f))
                        .border(pigments.borderWidth, pigments.cardBorder, moreShape)
                        .clickable(role = Role.Button) { feedback?.tap(); open = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.breathe_more),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(" →", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                }
            }
            val startFeedback = app.beansontoast.brume.playback.LocalFeedback.current
            Button({ startFeedback?.confirm(); onStart() }, Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 54.dp), shape = RoundedCornerShape(pigments.ctaRadius)) {
                Icon(painterResource(R.drawable.ic_play), null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.scene_start), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
        }
        QuietSheet(open, { open = false }, stringResource(R.string.breathe_more)) {
            BreathOptions(
                setup = setup,
                soundName = soundName,
                voice = voice,
                onChange = onChange,
                startPage = optionsPage,
            )
        }
    }
}

/** Compact 1-tap toggle chip for offline generative Zen music mode on Breathe & Meditate. */
@Composable
internal fun ZenMusicToggleChip(on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val shape = RoundedCornerShape(pigments.tileRadius)
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (on) scheme.primaryContainer else scheme.surfaceContainerLowest)
            .border(if (on) 1.25.dp else pigments.borderWidth, if (on) scheme.primary else pigments.cardBorder, shape)
            .clickable(role = Role.Switch, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (on) {
            Icon(
                painterResource(app.beansontoast.design.R.drawable.ic_check),
                null,
                tint = scheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            stringResource(if (on) R.string.zen_music_on else R.string.zen_music_off),
            style = MaterialTheme.typography.labelMedium,
            color = if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** One rhythm: its name and phases; chosen, it gains a flat tinted ground, a crisp border and a check. Both weights laid out at once. */
@Composable
internal fun RhythmRow(name: String, phases: String?, on: Boolean, compact: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = app.beansontoast.brume.playback.LocalFeedback.current
    val shape = RoundedCornerShape(pigments.tileRadius)
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (compact) 46.dp else 52.dp).clip(shape)
            .background(if (on) scheme.primaryContainer.copy(alpha = 0.72f) else Color.Transparent)
            .border(if (on) 1.25.dp else 0.dp, if (on) scheme.primary else Color.Transparent, shape)
            .selectable(on, role = Role.RadioButton) { feedback?.tap(); onClick() }
            .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            WeightSwap(name, on, onStyle = MaterialTheme.typography.titleMedium, onColor = scheme.onSurface, offColor = scheme.onSurface)
            if (phases != null) Text(phases, style = MaterialTheme.typography.bodySmall.tabular(), color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            painterResource(app.beansontoast.design.R.drawable.ic_check),
            null,
            tint = scheme.primary,
            modifier = Modifier.size(20.dp).alpha(calmAlpha(on, Motion.QUICK)),
        )
    }
}

/** [count] small circles in a row, centred: the first [filled] full, the rest outlined. */
internal fun DrawScope.holdMarks(count: Int, filled: Int, ink: Color) {
    val r = 4.dp.toPx(); val gap = 10.dp.toPx()
    val width = count * 2 * r + (count - 1) * gap
    var x = (size.width - width) / 2 + r
    repeat(count) { i ->
        val c = Offset(x, size.height / 2)
        if (i < filled) drawCircle(ink, r, c) else drawCircle(ink, r - 0.5f.dp.toPx(), c, style = Stroke(1.dp.toPx()))
        x += 2 * r + gap
    }
}

/** One soft tap, or nothing when the phone has no vibrator. */
internal class Tapper(context: Context) {
    private val vibrator: Vibrator? = (
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
        )?.takeIf { it.hasVibrator() }

    fun tap() {
        val v = vibrator ?: return
        runCatching { v.vibrate(VibrationEffect.createOneShot(25, if (v.hasAmplitudeControl()) 60 else VibrationEffect.DEFAULT_AMPLITUDE)) }
    }
}
