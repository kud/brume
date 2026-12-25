package app.beansontoast.brume.ui

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.learn.AdviceItem
import app.beansontoast.brume.core.learn.Advice
import app.beansontoast.brume.core.learn.Card as LearnCard
import app.beansontoast.brume.core.learn.Evidence
import app.beansontoast.brume.core.learn.Learn
import app.beansontoast.brume.core.region.Regions
import app.beansontoast.brume.ui.kit.Aside
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Fitted
import app.beansontoast.brume.ui.kit.Flag
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.Pages
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.SecondaryAction
import app.beansontoast.brume.ui.kit.Sheet
import app.beansontoast.brume.ui.kit.TITLE_CAP
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.bigText
import app.beansontoast.brume.ui.kit.capped
import app.beansontoast.design.tabular

/*
 * Learn: short cards, each with its evidence as a shape and a word. The words live in string
 * resources, keyed by card id.
 */

/** A card's words by id. getIdentifier, so `:core` can hold the catalogue; LearnStringsTest pins every key. */
@SuppressLint("DiscouragedApi")
internal fun learnText(context: Context, card: LearnCard, part: String): String? {
    val id = context.resources.getIdentifier("learn_${card.id}_$part", "string", context.packageName)
    return if (id == 0) null else context.getString(id)
}

@SuppressLint("DiscouragedApi")
internal fun topicName(context: Context, topic: Int): String =
    context.getString(context.resources.getIdentifier("learn_topic_$topic", "string", context.packageName))

@Composable internal fun cardTitle(card: LearnCard) = learnText(LocalContext.current, card, "title").orEmpty()

internal fun Evidence.word() = when (this) {
    Evidence.STRONG -> R.string.evidence_strong
    Evidence.MIXED -> R.string.evidence_mixed
    Evidence.LITTLE -> R.string.evidence_little
    Evidence.MYTH -> R.string.evidence_myth
}

/** Filled, half, hollow, struck through: the level reads in grey and in words, never by hue. */
@Composable
fun EvidenceMark(evidence: Evidence, modifier: Modifier = Modifier) {
    val ink = LocalTokens.current.text
    Row(modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        EvidenceShape(evidence)
        Text(stringResource(R.string.learn_evidence, stringResource(evidence.word()).lowercase()), style = Type.tile, color = ink)
    }
}

@Composable
private fun EvidenceShape(evidence: Evidence) {
    val ink = LocalTokens.current.text
    Canvas(Modifier.size(18.dp)) {
        val w = 2.dp.toPx(); val r = size.minDimension / 2 - w / 2; val c = center
        when (evidence) {
            Evidence.STRONG -> drawCircle(ink, r + w / 2, c)
            Evidence.MIXED -> { drawCircle(ink, r, c, style = Stroke(w)); drawArc(ink, 90f, 180f, true, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r)) }
            Evidence.LITTLE -> drawCircle(ink, r, c, style = Stroke(w))
            Evidence.MYTH -> { drawCircle(ink, r, c, style = Stroke(w)); drawLine(ink, Offset(c.x - r * 0.7f, c.y + r * 0.7f), Offset(c.x + r * 0.7f, c.y - r * 0.7f), w) }
        }
    }
}

class LearnNav(
    val tab: (JournalTab) -> Unit = {}, val advice: () -> Unit = {}, val doctor: () -> Unit = {}, val decibels: () -> Unit = {},
    val topic: (Int) -> Unit = {}, val card: (String) -> Unit = {}, val country: () -> Unit = {},
)

/** The library: one card at a time, when to see a doctor, the decibels, then the topics. */
@Composable
fun LearnPage(nav: LearnNav) = Page(stringResource(R.string.tab_learn)) {
    JournalTabs(JournalTab.LEARN, nav.tab)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EntryRow(stringResource(R.string.advice_one), stringResource(R.string.advice_one_line), nav.advice)
        EntryRow(stringResource(R.string.doctor_short), stringResource(R.string.doctor_line), nav.doctor)
        EntryRow(stringResource(R.string.db_short), stringResource(R.string.db_line), nav.decibels)
    }
    Text(stringResource(R.string.learn_intro), style = Type.label, color = LocalTokens.current.muted)
    val context = LocalContext.current
    val each = if (bigText()) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        (1..Learn.TOPICS).chunked(each).forEach { line ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                line.forEach { n ->
                    val size = Learn.topic(n).size
                    EntryRow(topicName(context, n), pluralStringResource(R.plurals.learn_cards, size, size), { nav.topic(n) }, Modifier.weight(1f).heightIn(min = 80.dp).fillMaxHeight(), end = {})
                }
                repeat(each - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One topic's cards, each with how well studied it is. */
@Composable
fun TopicPage(topic: Int, nav: LearnNav, onBack: () -> Unit) = Page(topicName(LocalContext.current, topic), onBack) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Learn.topic(topic).forEach { c ->
            EntryRow(cardTitle(c), c.evidence?.let { stringResource(R.string.learn_evidence, stringResource(it.word()).lowercase()) }, { nav.card(c.id) }, lead = c.evidence?.let { e -> { EvidenceShape(e) } })
        }
    }
}

/** One card whole. Previous and Next walk the reading order, from one topic to the next. */
@Composable
fun CardPage(card: LearnCard, nav: LearnNav, onBack: () -> Unit, sources: Boolean = false) {
    val context = LocalContext.current
    val topic = Learn.topic(card.topic)
    val at = Learn.cards.indexOf(card)
    var open by rememberSaveable(card.id) { mutableStateOf(sources) }
    Page(topicName(context, card.topic), onBack, end = { Text(stringResource(R.string.intro_step, topic.indexOf(card) + 1, topic.size), style = Type.label.tabular(), color = LocalTokens.current.muted) }) {
        Fitted(cardTitle(card), capped(Type.question, TITLE_CAP), Modifier.semantics { heading() })
        card.evidence?.let { EvidenceMark(it) }
        Text(learnText(context, card, "body").orEmpty())
        learnText(context, card, "try")?.let { Aside(stringResource(R.string.learn_try), it) }
        val needs = Regions.forCard(card.id)
        if (needs.isNotEmpty()) {
            Text(stringResource(R.string.learn_where), Modifier.semantics { heading() }, style = Type.heading)
            RegionRows(needs)
            RegionFor(nav.country)
        }
        Spacer(Modifier.weight(1f))
        EntryRow(stringResource(R.string.about_sources_title), null, { open = true })
        SecondaryAction(stringResource(R.string.learn_previous), { Learn.cards.getOrNull(at - 1)?.let { nav.card(it.id) } }, enabled = at > 0)
    }
    PrimaryAction(stringResource(R.string.learn_following), { Learn.cards.getOrNull(at + 1)?.let { nav.card(it.id) } }, enabled = at < Learn.cards.lastIndex)
    if (open) Sheet(stringResource(R.string.about_sources_title), { open = false }) { Text(card.sources) }
}

@SuppressLint("DiscouragedApi")
@Composable
private fun adviceText(item: AdviceItem, part: String): String {
    val context = LocalContext.current
    val id = context.resources.getIdentifier("advice_${item.id}_$part", "string", context.packageName)
    return if (id == 0) "" else stringResource(id)
}

/** Advice, one card at a time: said plainly, nothing to guess and no score. */
@Composable
fun AdvicePage(nav: LearnNav, onBack: () -> Unit, start: Int = 0) {
    var at by rememberSaveable { mutableIntStateOf(start) }
    val cards = Advice.cards
    Page(stringResource(R.string.advice_one), onBack, end = { Text(stringResource(R.string.intro_step, at + 1, cards.size), style = Type.label.tabular(), color = LocalTokens.current.muted) }) {
        Pages(at, from = { a, b -> if (b > a) 1 else -1 }) { n ->
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Fitted(adviceText(cards[n], "title"), capped(Type.question, TITLE_CAP), Modifier.semantics { heading() })
                Text(adviceText(cards[n], "body"))
                EntryRow(stringResource(R.string.advice_read), null, { nav.card(cards[n].card) })
            }
        }
        Spacer(Modifier.weight(1f))
        SecondaryAction(stringResource(R.string.learn_previous), { at-- }, enabled = at > 0)
    }
    PrimaryAction(stringResource(R.string.learn_following), { at++ }, enabled = at < cards.lastIndex)
}

/** When to see a doctor: what is for today, what is within two weeks, then who to call. */
@Composable
fun DoctorPage(nav: LearnNav, onBack: () -> Unit, numbers: Boolean = false) {
    var open by rememberSaveable { mutableStateOf(numbers) }
    Page(stringResource(R.string.doctor_short), onBack) {
        Text(stringResource(R.string.doctor_intro))
        RedFlags()
    }
    PrimaryAction(stringResource(R.string.doctor_numbers), { open = true }, Glyph.PHONE)
    if (open) Sheet(stringResource(R.string.doctor_page_numbers), { open = false }) { RegionRows(Regions.redFlags); RegionFor(nav.country) }
}

/** The signs in their two groups, each named: the first can't wait. */
@Composable
internal fun RedFlags() {
    Text(stringResource(R.string.doctor_today), Modifier.semantics { heading() }, style = Type.heading)
    listOf(R.string.doctor_1, R.string.doctor_2, R.string.doctor_3, R.string.doctor_6).forEach { Flag(stringResource(it), filled = true) }
    Text(stringResource(R.string.doctor_two_weeks), Modifier.semantics { heading() }, style = Type.heading)
    listOf(R.string.doctor_4, R.string.doctor_5).forEach { Flag(stringResource(it), filled = false) }
}
