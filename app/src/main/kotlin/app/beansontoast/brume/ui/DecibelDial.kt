package app.beansontoast.brume.ui

import app.beansontoast.brume.ui.kit.unseen
import app.beansontoast.brume.ui.kit.Fitted
import androidx.compose.ui.BiasAlignment
import android.annotation.SuppressLint
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.learn.Decibels
import app.beansontoast.brume.core.learn.Learn
import app.beansontoast.brume.core.learn.Measure
import app.beansontoast.brume.core.learn.SafeTime
import app.beansontoast.brume.core.learn.Strain
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.StepButton
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.design.tabular
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.flow.first

/*
 * The decibel dial: a level, a sound of every day, and how long an ear lasts there without
 * protection. Every number comes from `:core` Decibels. From 85 dB the marks are longer as well as
 * ochre, and the strain, the time and the comparison are always written.
 */

internal fun Strain.word() = when (this) {
    Strain.REST -> R.string.db_strain_rest
    Strain.EASY -> R.string.db_strain_easy
    Strain.TIRING -> R.string.db_strain_tiring
    Strain.FAST -> R.string.db_strain_fast
    Strain.OVERWHELMED -> R.string.db_strain_overwhelmed
    Strain.TOO_LOUD -> R.string.db_strain_too_loud
}

@Composable
internal fun safeTimeText(db: Int): String = when (val t = Decibels.safeTime(db)) {
    SafeTime.NoLimit -> stringResource(R.string.db_time_none)
    SafeTime.MoreThanEightHours -> stringResource(R.string.db_time_more8)
    SafeTime.Never -> stringResource(R.string.db_time_never)
    is SafeTime.Daily -> {
        val r = Decibels.rounded(t.seconds)
        when {
            r.underASecond -> stringResource(R.string.db_time_instant)
            r.seconds > 0 -> stringResource(R.string.db_time_s, r.seconds)
            r.hours > 0 && r.minutes > 0 -> stringResource(R.string.db_time_hm, r.hours, r.minutes)
            r.hours > 0 -> stringResource(R.string.db_time_h, r.hours)
            else -> stringResource(R.string.db_time_m, r.minutes)
        }
    }
}

/** Two significant figures, whole numbers: 8, 45, 180. */
private fun factor(x: Double): String {
    if (x < 10) return x.roundToInt().toString()
    val p = 10.0.pow(log10(x).toInt() - 1)
    return ((x / p).roundToInt() * p).roundToInt().toString()
}

@Composable
private fun loudnessText(db: Int): String {
    val x = Decibels.loudness(db)
    return when {
        x >= 1.5 -> stringResource(R.string.db_louder, factor(x))
        x <= 1 / 1.5 -> stringResource(R.string.db_quieter, factor(1 / x))
        else -> stringResource(R.string.db_same)
    }
}

@SuppressLint("DiscouragedApi")
@Composable
private fun everydayLabel(id: String): String {
    val context = LocalContext.current
    val res = context.resources.getIdentifier("db_$id", "string", context.packageName)
    return if (res == 0) id else stringResource(res)
}

@Composable
fun DecibelsPage(nav: LearnNav, onBack: () -> Unit, initial: Int = 60) {
    var db by rememberSaveable { mutableIntStateOf(Decibels.snap(initial.toFloat())) }
    val muted = LocalTokens.current.muted
    val sound = Decibels.nearest(db)
    val strain = stringResource(Decibels.strain(db).word())
    Page(stringResource(R.string.learn_page_loudness), onBack) {
        Dial(db, { db = it }, listOfNotNull(stringResource(R.string.db_spoken, db), sound?.let { everydayLabel(it.id) }, safeTimeText(db)).joinToString(". "), Modifier.align(Alignment.CenterHorizontally))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            StepButton(Glyph.MINUS, stringResource(R.string.db_decrease), { db = (db - Decibels.STEP).coerceAtLeast(Decibels.MIN) }, enabled = db > Decibels.MIN)
            // Two lines kept, so the page doesn't move from one sound to the next.
            Box(Modifier.weight(1f), Alignment.Center) {
                Text("\n", Modifier.unseen(), style = Type.mix)
                Fitted(sound?.let { everydayLabel(it.id) } ?: stringResource(R.string.db_silence), Type.mix, align = TextAlign.Center)
            }
            StepButton(Glyph.PLUS, stringResource(R.string.db_increase), { db = (db + Decibels.STEP).coerceAtMost(Decibels.MAX) }, enabled = db < Decibels.MAX)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(LocalTokens.current.card).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(safeTimeText(db).capital(), style = Type.resume)
        }
        Text("$strain. ${loudnessText(db)}.")
        Learn.card("c5_1")?.let { card -> EntryRow(cardTitle(card), null, { nav.card(card.id) }) }
        Spacer(Modifier.weight(1f))
        Text(stringResource(if (sound?.measure == Measure.UNWEIGHTED) R.string.db_unweighted_note else R.string.db_rule), style = Type.small, color = muted)
    }
}

private const val FROM = -210f
private const val SWEEP = 240f

/** Turned by a drag along it, in steps of 5 dB, each with a light tick; a tap goes straight there. */
@Composable
private fun Dial(db: Int, onChange: (Int) -> Unit, spoken: String, modifier: Modifier) {
    val t = LocalTokens.current
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(db)
    val change by rememberUpdatedState(onChange)
    val name = stringResource(R.string.db_dial)
    fun set(next: Int) { if (next != current) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); change(next) } }
    fun at(p: Offset, w: Float, jump: Boolean) {
        val deg = (atan2(p.y - w / 2, p.x - w / 2) * 180 / PI).toFloat()
        var a = ((deg - FROM) % 360 + 360) % 360
        if (a > SWEEP) a = if (a > SWEEP + (360 - SWEEP) / 2) 0f else SWEEP
        val next = Decibels.snap(a / SWEEP * Decibels.MAX)
        // A drag across the gap at the bottom would leap from 0 to 140.
        if (jump || kotlin.math.abs(next - current) <= 30) set(next)
    }
    Box(modifier.widthIn(max = 270.dp).fillMaxWidth().aspectRatio(300f / 240f)
        .pointerInput(Unit) { detectTapGestures { at(it, size.width.toFloat(), true) } }
        .pointerInput(Unit) { detectDragGestures(onDragStart = { at(it, size.width.toFloat(), true) }) { c, _ -> c.consume(); at(c.position, size.width.toFloat(), false) } }
        .clearAndSetSemantics {
            contentDescription = name; stateDescription = spoken
            progressBarRangeInfo = ProgressBarRangeInfo(db.toFloat(), Decibels.MIN.toFloat()..Decibels.MAX.toFloat(), Decibels.MAX / Decibels.STEP - 1)
            setProgress { set(Decibels.snap(it)); true }
        }) {
        Canvas(Modifier.matchParentSize()) {
            val u = size.width / 300f; val c = Offset(150 * u, 150 * u)
            for (v in Decibels.MIN..Decibels.MAX step Decibels.STEP) {
                val a = (FROM + SWEEP * v / Decibels.MAX) * PI.toFloat() / 180
                val loud = v >= Decibels.REL; val on = v <= db
                val way = Offset(cos(a), sin(a))
                drawLine(if (!on) t.line else if (loud) t.ochre else t.blue, c + way * ((if (loud) 106 else 120) * u), c + way * (140 * u), (if (on) 9 else 3) * u, StrokeCap.Round)
            }
        }
        // Part of the drawing: it is sized to the ring, and the words under it follow the text size.
        val fixed = with(LocalDensity.current) { 54.dp.toSp() to 18.dp.toSp() }
        Column(Modifier.align(BiasAlignment(0f, 0.18f)), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$db", style = Type.value.copy(fontSize = fixed.first, lineHeight = fixed.first).tabular())
            Text("dB", style = Type.row.copy(fontSize = fixed.second, lineHeight = fixed.second), color = t.muted)
        }
    }
}
