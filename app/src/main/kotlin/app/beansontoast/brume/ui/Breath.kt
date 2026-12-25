package app.beansontoast.brume.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Fitted
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.Icon
import app.beansontoast.brume.ui.kit.Link
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.SecondaryButton
import app.beansontoast.brume.ui.kit.SwitchRow
import app.beansontoast.brume.ui.kit.TITLE_CAP
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.bigText
import app.beansontoast.brume.ui.kit.capped
import app.beansontoast.brume.voice.Voice
import app.beansontoast.design.LocalReducedMotion
import app.beansontoast.design.tabular
import java.text.NumberFormat
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.map

/** The choices a Souffle session starts from. Kept per phone. */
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
    val voice: Boolean = true,
) {
    val pattern: Pattern get() = technique.pattern(variants[technique])
    val byRounds: Boolean get() = technique.length.unit == LengthUnit.ROUNDS
    /** The length in the technique's own unit, brought to one it offers. */
    val length: Int get() = technique.length.nearest(if (byRounds) rounds else minutes)
    fun plan(): BreathPlan = BreathPlan.of(pattern, length)
    fun withLength(n: Int) = if (byRounds) copy(rounds = n) else copy(minutes = n)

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

/** The word in large letters: short, the same length of time to read each breath. The whole cue is written under it. */
@StringRes internal fun Cue.word() = when (this) {
    Cue.IN_NOSE -> R.string.word_in
    Cue.TOP_NOSE -> R.string.word_top
    Cue.HOLD_FULL -> R.string.word_hold
    Cue.OUT_SLOW, Cue.OUT_MOUTH_LONG, Cue.OUT_MOUTH_BLOW -> R.string.word_out
    Cue.HUM -> R.string.word_hum
    Cue.HOLD_EMPTY -> R.string.word_empty
}

/** « 4 · 2 · 6 »: a pace by its seconds. */
@Composable
internal fun Pattern.numbers(): String {
    val format = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0])
    return steps.joinToString(" · ") { format.format(it.seconds) }
}

@Composable
private fun Technique.line(pattern: Pattern): String = when (this) {
    Technique.LONG_OUT -> stringResource(R.string.breath_seconds, pattern.numbers())
    Technique.SIGH -> stringResource(R.string.breath_sigh_line)
    Technique.HUM -> stringResource(R.string.breath_hum_line)
    Technique.BOX -> stringResource(R.string.breath_box_line)
    Technique.FOUR_SEVEN_EIGHT -> stringResource(R.string.breath_478_line)
}

/** The breath to scale, left to right: up is in, an empty box is a hold, down is out. A picture of what the row says. */
@Composable
private fun Rhythm(pattern: Pattern, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Canvas(modifier.size(96.dp, 36.dp)) {
        val gap = 3.dp.toPx(); val total = pattern.breathSeconds.toFloat()
        val unit = (size.width - gap * (pattern.steps.size - 1)) / total
        var x = 0f
        pattern.steps.forEach { s ->
            val w = s.seconds.toFloat() * unit; val low = size.height * 0.65f
            when (s.phase) {
                Phase.HOLD -> 2.5.dp.toPx().let { b -> drawRect(t.muted, Offset(x + b / 2, b / 2), Size(w - b, size.height - b), style = Stroke(b)) }
                else -> {
                    val out = s.phase == Phase.OUT
                    drawPath(Path().apply {
                        moveTo(x, if (out) 0f else low); lineTo(x + w, if (out) low else 0f); lineTo(x + w, size.height); lineTo(x, size.height); close()
                    }, if (out) t.blue else t.ochre)
                }
            }
            x += w + gap
        }
    }
}

/** The breathing exercises, then the meditations. A tab whose practices are all off says so, and offers them back. */
@Composable
fun BreathHome(setup: BreathSetup, breath: Boolean, meditation: Boolean, onTechnique: (Technique) -> Unit, onMeditation: (Meditation) -> Unit, onTurnOn: () -> Unit) = Page(stringResource(R.string.tab_breath)) {
    if (!breath && !meditation) {
        Text(stringResource(R.string.breath_off))
        SecondaryButton(stringResource(R.string.module_turn_on), onTurnOn, Modifier.fillMaxWidth())
        return@Page
    }
    if (breath) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Technique.entries.forEach { q ->
            val pattern = q.pattern(setup.variants[q])
            EntryRow(stringResource(q.title()), q.line(pattern), { onTechnique(q) }, end = {
                if (!bigText()) Rhythm(pattern)
                Icon(Glyph.OPEN)
            })
        }
    }
    if (meditation) {
        Text(stringResource(R.string.fn_meditate), Modifier.padding(top = 4.dp).semantics { heading() }, style = Type.heading)
        val each = if (bigText()) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Meditation.entries.chunked(each).forEach { line ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    line.forEach { m -> EntryRow(stringResource(m.title()), stringResource(m.line()), { onMeditation(m) }, Modifier.weight(1f).heightIn(min = 76.dp).fillMaxHeight(), end = {}) }
                }
            }
        }
    }
}

/**
 * One exercise, on the settings it had last: its pace, its length, what goes with it, and Start.
 * How to sit, and what to know before holding a breath, are read here, before the button.
 */
@Composable
fun BreathSettings(setup: BreathSetup, sound: String, voice: Voice.State, onChange: (BreathSetup) -> Unit, onStart: () -> Unit, onBack: () -> Unit) {
    val q = setup.technique
    val muted = LocalTokens.current.muted
    Page(stringResource(q.title()), onBack) {
        Text(stringResource(q.hint()))
        if (q == Technique.HUM) { Text(stringResource(R.string.prelude_hum)); Text(stringResource(R.string.prelude_hum_gentle)) }
        if (q == Technique.FOUR_SEVEN_EIGHT) Text(stringResource(R.string.prelude_478))
        if (setup.pattern.holds) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.prelude_safety_title), Modifier.semantics { heading() }, style = Type.heading)
            listOf(R.string.breath_hold_easy, R.string.prelude_safety, R.string.prelude_safety_who).forEach { Text(stringResource(it), style = Type.label) }
        }
        if (q.offered.size > 1) {
            Text(stringResource(R.string.breath_variant), Modifier.semantics { heading() }, style = Type.heading)
            ChoiceRow {
                q.offered.forEach { v ->
                    val p = q.pattern(v)
                    val name = stringResource(v.label())
                    Choice(p.numbers(), setup.pattern.variant == v, { onChange(setup.copy(variants = setup.variants.with(q, v))) }, spoken = "$name. ${p.phasesText()}")
                }
            }
        }
        Text((if (q.offered.size > 1) stringResource(setup.pattern.variant.label()) + "\u00a0: " else "") + setup.pattern.phasesText().let { if (q.offered.size > 1) it.replaceFirstChar(Char::lowercase) else it }, style = Type.label, color = muted)
        if (q.length.options.size > 1) {
            Text(stringResource(if (setup.byRounds) R.string.breath_rounds_title else R.string.breath_length), Modifier.semantics { heading() }, style = Type.heading)
            Lengths(q.length.options, setup.length, if (setup.byRounds) R.string.breath_cycles else R.string.breath_minutes) { onChange(setup.withLength(it)) }
        }
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SwitchRow(stringResource(R.string.breath_haptics), stringResource(R.string.breath_haptics_summary), setup.haptics, { onChange(setup.copy(haptics = it)) })
            VoiceRow(setup.voice, voice, R.string.voice_breath_line) { onChange(setup.copy(voice = it)) }
            SwitchRow(stringResource(R.string.breath_sound), stringResource(R.string.breath_sound_summary, sound), setup.sound, { onChange(setup.copy(sound = it)) })
        }
        Text(stringResource(R.string.breath_dizzy), style = Type.label, color = muted)
    }
    PrimaryAction(stringResource(R.string.scene_start), onStart)
}

/** Lengths in a row: the chosen one says its unit, TalkBack hears it on each. */
@Composable
internal fun Lengths(options: List<Int>, chosen: Int, @StringRes unit: Int, onChoose: (Int) -> Unit) = ChoiceRow {
    options.forEach { n -> Choice(if (n == chosen) stringResource(unit, n) else "$n", n == chosen, { onChoose(n) }, spoken = stringResource(unit, n)) }
}

/** The voice's switch: what it says, or that this phone has none for the language. */
@Composable
internal fun VoiceRow(on: Boolean, state: Voice.State, @StringRes line: Int, onChange: (Boolean) -> Unit) =
    SwitchRow(stringResource(R.string.voice_title), stringResource(if (state == Voice.State.MISSING) R.string.voice_missing else line), on, onChange)

private val RADII = listOf(52, 88, 124, 160)

/**
 * Four arches, one inside the other, that fill as the breath comes in and empty as it goes out;
 * in a hold they rest. [full], 0 to 1, is read only while drawing. With reduced motion each arch
 * is there or not, a quarter of the breath apiece.
 */
@Composable
private fun Arches(full: () -> Float, still: Boolean, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Canvas(modifier.fillMaxWidth().aspectRatio(372f / 178f)) {
        val u = size.width / 372f
        val centre = Offset(186 * u, 176 * u)
        drawArc(t.text, 180f, 180f, true, centre - Offset(24 * u, 24 * u), Size(48 * u, 48 * u))
        val f = full()
        RADII.forEachIndexed { i, r ->
            val corner = centre - Offset(r * u, r * u); val box = Size(2 * r * u, 2 * r * u)
            drawArc(t.line, 180f, 180f, false, corner, box, style = Stroke(2.dp.toPx()))
            val on = if (still) (if ((f * 4).roundToInt() > i) 1f else 0f) else (f * 4 - i).coerceIn(0f, 1f)
            if (on > 0f) drawArc(if (i % 2 == 0) t.ochre else t.blue, 180f, 180f, false, corner, box, style = Stroke(26 * u * on))
        }
        drawLine(t.line, Offset(4 * u, 177 * u), Offset(368 * u, 177 * u), 2.dp.toPx())
    }
}

/** What the words of a session depend on: they change a few times a breath, while the arches move at every frame. */
private data class Now(val cue: Cue, val count: Int, val left: Int, val done: Boolean)

/**
 * An exercise under way. The arches carry the breath, one large word says what to do, a count says
 * for how long. [startedAt] is on the wall clock, so it survives a rotation and another tab;
 * [elapsed] fixes the time for renders. [after] says what goes on once it is over.
 *  - Voice ([speak]): the cue as each step starts, for the first breaths, then one in three.
 *  - Haptics: one light tap at each change, so the eyes can close.
 */
@Composable
fun BreathSession(
    setup: BreathSetup, startedAt: Long, onEnd: () -> Unit, elapsed: Double? = null, still: Boolean? = null,
    speak: ((Cue) -> Unit)? = null, after: String? = null,
) {
    val plan = remember(setup.technique, setup.pattern, setup.length) { setup.plan() }
    val reduced = still ?: LocalReducedMotion.current
    val guide = remember(plan) { BreathGuide(plan) }
    val say by rememberUpdatedState(speak)
    val clock = remember { mutableDoubleStateOf(elapsed ?: ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.0)) }
    val context = LocalContext.current
    val tapper = remember { if (elapsed == null && setup.haptics) Tapper(context) else null }
    LaunchedEffect(startedAt, elapsed) {
        if (elapsed != null) return@LaunchedEffect
        // Cues already said before a rotation are not said again.
        var heard = if (clock.doubleValue < 0.5) -1.0 else clock.doubleValue
        var step = plan.at(clock.doubleValue).let { it.breath to it.step }
        while (true) {
            withFrameNanos { }
            val now = (System.currentTimeMillis() - startedAt) / 1000.0
            clock.doubleValue = now
            guide.between(heard, now).lastOrNull()?.let { say?.invoke(it.what) }
            heard = now
            val at = plan.at(now)
            if (at.done) { tapper?.tap(); break }
            if (at.breath to at.step != step) { step = at.breath to at.step; tapper?.tap() }
        }
    }
    val view = LocalView.current
    if (elapsed == null) DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    val now by remember(plan) { derivedStateOf { plan.at(clock.doubleValue).let { Now(it.cue, it.count, ceil(it.totalLeft).toInt(), it.done) } } }
    val muted = LocalTokens.current.muted
    val centred = Modifier.fillMaxWidth()

    // Over, the title goes: the word and what follows it are all there is.
    Page(if (now.done) "" else stringResource(setup.technique.title())) {
        if (!now.done) Text(setup.pattern.phasesText(), style = Type.label, color = muted)
        Spacer(Modifier.weight(0.4f))
        // On its side or at large text, the arches give way to the words.
        Arches({ plan.at(clock.doubleValue).fullness }, reduced, Modifier.align(Alignment.CenterHorizontally).widthIn(max = if (bigText()) 240.dp else 372.dp))
        if (now.done) {
            Fitted(stringResource(R.string.breath_done), capped(Type.display, TITLE_CAP), centred.semantics { liveRegion = LiveRegionMode.Polite; heading() }, align = TextAlign.Center)
            Text(stringResource(R.string.breath_done_body), centred, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            if (after != null) Text(after, centred, style = Type.label, color = muted, textAlign = TextAlign.Center)
        } else {
            val words = setup.pattern.steps.map { stringResource(it.cue.word()) }
            val cue = stringResource(now.cue.text())
            // TalkBack hears the whole cue, and neither the count nor the time left as they tick.
            Fitted(stringResource(now.cue.word()), capped(Type.display, TITLE_CAP), centred.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = cue }, among = words, align = TextAlign.Center)
            Text("${now.count}", centred.clearAndSetSemantics { }, style = Type.figure.tabular(), textAlign = TextAlign.Center)
            // Its longest form keeps its room, so nothing moves from one step to the next.
            Box(centred.clearAndSetSemantics { }, Alignment.TopCenter) {
                setup.pattern.steps.map { it.cue }.distinct().forEach { c -> Text(stringResource(c.text()), centred.alpha(if (c == now.cue) 1f else 0f), color = muted, textAlign = TextAlign.Center) }
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.breath_left, now.left / 60, now.left % 60), centred, style = Type.body.tabular(), color = muted, textAlign = TextAlign.Center)
            // Stopping is never a failure: where a breath is held, the way out says so.
            if (setup.pattern.holds) Link(stringResource(R.string.breath_stop), onEnd, Modifier.align(Alignment.CenterHorizontally))
        }
    }
    PrimaryAction(stringResource(if (now.done) R.string.breath_back else R.string.breath_end), onEnd)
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
