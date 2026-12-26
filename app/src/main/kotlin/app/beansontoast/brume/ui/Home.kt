package app.beansontoast.brume.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.beansontoast.brume.Modules
import app.beansontoast.brume.R

/*
 * « Vélin, Souffle & Pigments Nihonga » Home:
 *  - Editorial serif header over a full-width Japanese ink horizon line with the breathing sleeping
 *    cat tucked along the right end.
 *  - Two painted atmospheric Hero Sanctuary cards: Dormir (deep midnight ink + brass moon & mist)
 *    and Se poser (sunlit matcha-sage + flowing ribbons).
 *  - Pratiques as a 3-tile glazed ceramic triptych (terracotta Souffle, celadon Méditer, mist-slate
 *    Tons), breaking away from generic list chrome.
 *  - Suivi & Savoir as a quiet elevated washi shelf with pigment-tinted medallions.
 *  - Fits 360×780 dp strictly without scrolling, including with the MiniPlayer visible.
 */

/** Every function Brume offers, in the order home shows them. Settings is the top-right icon. */
enum class Fn(@StringRes val title: Int, @StringRes val line: Int) {
    SLEEP(R.string.scene_sleep, R.string.fn_sleep_line),
    SETTLE(R.string.scene_settle, R.string.fn_settle_line),
    BREATHE(R.string.tab_breath, R.string.fn_breathe_line),
    MEDITATE(R.string.fn_meditate, R.string.fn_meditate_line),
    TONES(R.string.scene_tones, R.string.fn_tones_line),
    EAR(R.string.finder_title, R.string.fn_ear_line),
    JOURNAL(R.string.tab_journal, R.string.fn_journal_line),
    LEARN(R.string.tab_learn, R.string.fn_learn_line),
    SETTINGS(R.string.settings_title, R.string.settings_title),
}

/** The rows home shows: every function the modules (Settings › Activities) leave on. */
fun Modules.fns(): List<Fn> = Fn.entries.filter {
    when (it) { Fn.BREATHE -> breath; Fn.MEDITATE -> meditation; Fn.TONES -> tones; Fn.SETTINGS -> false; else -> true }
}

/** Whether [fn] can be open at all with these modules: Settings always can. */
fun Modules.allows(fn: Fn) = fn == Fn.SETTINGS || fn in fns()

@Composable
fun HomeScreen(fns: List<Fn>, onOpen: (Fn) -> Unit, mini: (@Composable () -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = app.beansontoast.brume.playback.LocalFeedback.current
    val openWithFeedback: (Fn) -> Unit = { fn -> feedback?.tap(); onOpen(fn) }
    val heroes = fns.filter { it == Fn.SLEEP || it == Fn.SETTLE }
    val practices = fns.filter { it == Fn.BREATHE || it == Fn.MEDITATE || it == Fn.TONES }
    val track = fns.filter { it == Fn.EAR || it == Fn.JOURNAL || it == Fn.LEARN }
    val compact = mini != null

    Box(Modifier.fillMaxSize().background(scheme.background)) {
        Landscape(Land.HOME)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            // 1. Editorial header + cat resting along a delicate Japanese horizon rule.
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        stringResource(R.string.app_name).lowercase(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = scheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.home_moment),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val settings = stringResource(R.string.settings_title)
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = settings) { openWithFeedback(Fn.SETTINGS) }
                        .semantics { contentDescription = settings },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(scheme.surfaceContainerLowest.copy(alpha = 0.92f))
                            .border(0.75.dp, pigments.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_tune), null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Full-width horizon ink rule with the living sleeping cat perched on the right.
            Box(
                Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 4.dp, bottom = if (compact) 10.dp else 14.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 5.5.dp),
                    color = scheme.onSurface.copy(alpha = 0.22f),
                )
                SleepingCatAlcove(Modifier.padding(end = 6.dp).size(width = 96.dp, height = 36.dp), compact = true, showFloor = false)
            }

            // 2. Painted Sanctuary Hero Duo: Dormir (midnight ink) & Se poser (matcha sage).
            if (heroes.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    heroes.forEach { fn ->
                        SanctuaryHeroCard(fn, compact = compact, modifier = Modifier.weight(1f)) { openWithFeedback(fn) }
                    }
                }
            }

            // 3. Pratiques: 3-tile glazed ceramic triptych (terracotta, celadon, mist-slate).
            if (practices.isNotEmpty()) {
                GroupEyebrow(stringResource(R.string.home_group_practices), Modifier.padding(top = if (compact) 12.dp else 18.dp, bottom = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    practices.forEach { fn ->
                        PracticeTile(fn, compact = compact, modifier = Modifier.weight(1f)) { openWithFeedback(fn) }
                    }
                }
            }

            // 4. Suivi & Savoir: quiet elevated washi shelf with natural pigment medallions.
            if (track.isNotEmpty()) {
                GroupEyebrow(stringResource(R.string.home_group_track), Modifier.padding(top = if (compact) 12.dp else 18.dp, bottom = 8.dp))
                EditorialShelf(track, compact = compact, onOpen = openWithFeedback)
            }

            Spacer(Modifier.weight(1f))
            if (mini != null) Box(Modifier.padding(top = 8.dp)) { mini() }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun GroupEyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun SanctuaryHeroCard(fn: Fn, compact: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pigments = brumePigments()
    val isSleep = fn == Fn.SLEEP
    val topColor = if (isSleep) pigments.sleepTop else pigments.settleTop
    val bottomColor = if (isSleep) pigments.sleepBottom else pigments.settleBottom
    val ink = if (isSleep) pigments.sleepInk else pigments.settleInk
    val sub = if (isSleep) pigments.sleepSub else pigments.settleSub
    val accent = if (isSleep) pigments.sleepAccent else pigments.settleAccent
    val borderColor = if (isSleep) pigments.sleepBorder else pigments.settleBorder
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(0.75.dp, borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        // Painted atmospheric backdrop unique to each sanctuary (moonlight & stars vs morning mist).
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (isSleep) 0.24f else 0.18f), Color.Transparent),
                    center = Offset(w * 0.86f, h * 0.18f),
                    radius = w * 0.72f,
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.86f, h * 0.18f),
            )
            if (isSleep) {
                // Subtle nocturnal starlight motes & hushed mist wave.
                drawCircle(accent.copy(alpha = 0.55f), 1.4.dp.toPx(), Offset(w * 0.76f, h * 0.22f))
                drawCircle(accent.copy(alpha = 0.35f), 1.0.dp.toPx(), Offset(w * 0.88f, h * 0.34f))
                drawCircle(accent.copy(alpha = 0.30f), 0.9.dp.toPx(), Offset(w * 0.66f, h * 0.14f))
            }
            val wave = Path().apply {
                moveTo(0f, h * 0.84f)
                cubicTo(w * 0.32f, h * 0.74f, w * 0.68f, h * 0.94f, w, h * 0.80f)
            }
            drawPath(wave, accent.copy(alpha = if (isSleep) 0.22f else 0.20f), style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = if (compact) 12.dp else 15.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                EngravedMedallion(
                    fn = fn,
                    modifier = Modifier.size(if (compact) 36.dp else 40.dp),
                    tint = ink,
                    accent = accent,
                    discFill = accent.copy(alpha = if (isSleep) 0.16f else 0.18f),
                    ringColor = accent.copy(alpha = if (isSleep) 0.32f else 0.28f),
                )
                Text("→", style = MaterialTheme.typography.titleSmall, color = accent)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(fn.title),
                    style = MaterialTheme.typography.titleLarge,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(fn.line),
                    style = MaterialTheme.typography.bodySmall,
                    color = sub,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PracticeTile(fn: Fn, compact: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val (bg, chip, accent) = when (fn) {
        Fn.BREATHE -> Triple(pigments.breathCard, pigments.breathChip, pigments.breathAccent)
        Fn.MEDITATE -> Triple(pigments.meditateCard, pigments.meditateChip, pigments.meditateAccent)
        else -> Triple(pigments.tonesCard, pigments.tonesChip, pigments.tonesAccent)
    }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .clip(shape)
            .background(bg)
            .border(0.75.dp, accent.copy(alpha = 0.22f), shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.28f),
                    radius = size.width * 0.65f,
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.5f, size.height * 0.28f),
            )
        }
        Column(
            Modifier.fillMaxWidth().heightIn(min = if (compact) 92.dp else 104.dp)
                .padding(horizontal = 8.dp, vertical = if (compact) 11.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            EngravedMedallion(
                fn = fn,
                modifier = Modifier.size(38.dp),
                tint = scheme.onSurface,
                accent = accent,
                discFill = chip,
                ringColor = accent.copy(alpha = 0.26f),
            )
            Text(
                stringResource(fn.title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun EditorialShelf(items: List<Fn>, compact: Boolean, onOpen: (Fn) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(scheme.surfaceContainerLowest.copy(alpha = 0.96f))
            .border(0.75.dp, pigments.cardBorder, shape),
    ) {
        items.forEachIndexed { index, fn ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 66.dp, end = 16.dp), color = scheme.outlineVariant.copy(alpha = 0.7f))
            val accent = when (fn) {
                Fn.EAR -> pigments.breathAccent
                Fn.JOURNAL -> scheme.primary
                else -> pigments.meditateAccent
            }
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = if (compact) 52.dp else 58.dp)
                    .clickable(role = Role.Button) { onOpen(fn) }
                    .padding(horizontal = 14.dp, vertical = if (compact) 7.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EngravedMedallion(fn = fn, modifier = Modifier.size(38.dp), accent = accent)
                Column(Modifier.weight(1f).padding(start = 13.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        stringResource(fn.title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(fn.line),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text("→", style = MaterialTheme.typography.labelLarge, color = scheme.primary.copy(alpha = 0.85f))
            }
        }
    }
}

/** Each function's engraved monoline acoustic medallion, 100% colourblind-safe. */
@Composable
fun FnSymbol(fn: Fn, modifier: Modifier = Modifier) {
    EngravedMedallion(fn = fn, modifier = modifier)
}

