package app.beansontoast.brume.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.region.Regions
import app.beansontoast.brume.ui.kit.Fitted
import app.beansontoast.brume.ui.kit.Link
import app.beansontoast.brume.ui.kit.LocalProportion
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Motif
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.Pages
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.SecondaryAction
import app.beansontoast.brume.ui.kit.StepMarks
import app.beansontoast.brume.ui.kit.TITLE_CAP
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.bigText
import app.beansontoast.brume.ui.kit.capped
import app.beansontoast.brume.ui.kit.motif

/*
 * The first opening. Six pages: what Brume is, that everything stays on the phone, how to listen
 * safely, when to see a doctor, the numbers where you are and, if wanted, the pitch for the tones.
 * Nothing sounds: the pitch is set on its own page, where « Too loud » is.
 *
 * It can be passed from every page but the last, which has its own two ways out, and ‹ goes back a
 * page. The disclaimer, the privacy text and the signs are the app's own strings, so no two places
 * can say different things.
 */
const val INTRO_PAGES = 6

@Composable
fun Onboarding(onFinish: (setPitch: Boolean) -> Unit, startPage: Int = 0) {
    var page by rememberSaveable { mutableIntStateOf(startPage) }
    fun back() { if (page > 0) page-- }
    BackHandler(page > 0) { back() }
    val last = page == INTRO_PAGES - 1
    Pages(page, from = { a, b -> if (b > a) 1 else -1 }, modifier = Modifier.fillMaxSize()) { p ->
        Page("", head = { StepMarks(p + 1, INTRO_PAGES, stringResource(R.string.intro_step, p + 1, INTRO_PAGES)) },
            end = if (p == INTRO_PAGES - 1) null else { { Link(stringResource(R.string.intro_skip), { onFinish(false) }) } }) {
            Fitted(stringResource(TITLES[p]), capped(if (p == 0) Type.display else Type.question, TITLE_CAP), Modifier.semantics { heading() })
            when (p) {
                0 -> Welcome()
                1 -> Text(stringResource(R.string.about_privacy))
                2 -> Safely()
                3 -> { Text(stringResource(R.string.intro_doctor_intro)); RedFlags() }
                4 -> {
                    RegionRows(Regions.redFlags)
                    Muted(stringResource(R.string.region_onboarding, countryName(LocalCountry.current)))
                    Text(stringResource(R.string.intro_hearing_title), Modifier.semantics { heading() }, style = Type.heading)
                    Text(stringResource(R.string.intro_hearing))
                }
                else -> { Text(stringResource(R.string.intro_pitch_body)); Muted(R.string.intro_pitch_optional) }
            }
        }
    }
    if (last) {
        SecondaryAction(stringResource(R.string.intro_pitch_later), { onFinish(false) })
        PrimaryAction(stringResource(R.string.intro_pitch_now), { onFinish(true) })
    } else {
        if (page > 0) SecondaryAction(stringResource(R.string.intro_back), ::back)
        PrimaryAction(stringResource(R.string.intro_next), { page++ })
    }
}

private val TITLES = listOf(R.string.app_name, R.string.about_privacy_title, R.string.intro_safe_title, R.string.doctor_title, R.string.about_help_title, R.string.intro_pitch_title)

@Composable private fun Muted(text: String) = Text(text, style = Type.label, color = LocalTokens.current.muted)
@Composable private fun Muted(@StringRes text: Int) = Muted(stringResource(text))

/** Four motifs, only to be looked at: they are not controls here. */
@Composable
private fun Welcome() {
    val night = LocalTokens.current.night
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(listOf(Motif.BROWN, Motif.RAIN), listOf(Motif.SEA, Motif.SUMMER_NIGHT)).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                line.forEach { Box(Modifier.weight(1f).height(if (bigText()) 80.dp else 140.dp * LocalProportion.current).clip(RoundedCornerShape(30.dp)).motif(it, night, small = false)) }
            }
        }
    }
    Text(stringResource(R.string.about_what), style = Type.resume)
    Muted(R.string.about_disclaimer)
}

@Composable
private fun Safely() {
    Text(stringResource(R.string.intro_safe_level), style = Type.resume)
    listOf(R.string.intro_safe_fade, R.string.intro_safe_too_loud, R.string.intro_safe_volume).forEach { Text(stringResource(it)) }
}
