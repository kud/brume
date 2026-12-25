package app.beansontoast.brume.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.telephony.TelephonyManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.region.Country
import app.beansontoast.brume.core.region.Need
import app.beansontoast.brume.core.region.Phone
import app.beansontoast.brume.core.region.Regions
import app.beansontoast.brume.core.region.Resource
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.Icon
import app.beansontoast.brume.ui.kit.Link
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.focusRing
import app.beansontoast.brume.ui.kit.pressed
import kotlinx.coroutines.flow.first

/** The country whose numbers Brume shows: the one chosen in Settings, else the guess. Set once, at the top. */
val LocalCountry = staticCompositionLocalOf { Country.OTHER }

/** The guess: the SIM's country (no permission needed), then the system's region, never the app's language. */
internal fun guessCountry(context: Context): Country = Regions.guess(
    context.getSystemService(TelephonyManager::class.java)?.simCountryIso,
    Resources.getSystem().configuration.locales[0]?.country,
)

/** The chosen country (null: follow [guess]) and how to change it. */
class CountryChoice(val chosen: Country?, val guess: Country, val onPick: (Country?) -> Unit)

@Composable
internal fun countryName(country: Country): String = stringResource(
    when (country) {
        Country.FR -> R.string.country_fr
        Country.UK -> R.string.country_uk
        Country.OTHER -> R.string.country_other
    },
)

/** The guess first, then each country Brume has numbers for, then « Another country ». */
@Composable
internal fun CountryChoices(choice: CountryChoice) = ChoiceRow(perLine = 1) {
    Choice(stringResource(R.string.country_auto, countryName(choice.guess)), choice.chosen == null, { if (choice.chosen != null) choice.onPick(null) })
    (Regions.supported + Country.OTHER).forEach { c -> Choice(countryName(c), choice.chosen == c, { if (choice.chosen != c) choice.onPick(c) }) }
}

@SuppressLint("DiscouragedApi") // Lines are keyed by `:core`'s table, like Learn's cards; RegionStringsTest pins both.
private fun template(context: Context, r: Resource): String {
    val id = context.resources.getIdentifier("region_${r.key}", "string", context.packageName)
    return if (id == 0) "" else context.getString(id)
}

private val slot = Regex("%(\\d+)[$]s")

/** A line's words with each number in place, underlined and tappable: the underline, not a hue, says it's a link. */
@Composable
internal fun regionText(r: Resource): AnnotatedString {
    val context = LocalContext.current
    val text = template(context, r)
    val link = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold))
    return buildAnnotatedString {
        var at = 0
        slot.findAll(text).forEach { m ->
            append(text.substring(at, m.range.first))
            val phone = r.phones.getOrNull(m.groupValues[1].toInt() - 1)
            if (phone == null) append(m.value)
            else withLink(LinkAnnotation.Clickable("tel:${phone.dial}", link) { reach(context, phone) }) { append(phone.shown) }
            at = m.range.last + 1
        }
        append(text.substring(at))
    }
}

/** Opens the dialler, or a new message for a text line, with the number filled in. Nothing is placed or sent. */
internal fun reach(context: Context, phone: Phone) {
    val intent = if (phone.text) Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${phone.dial}"))
    else Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.dial}"))
    try { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) {}
}

/**
 * The country's lines for [needs], one row each: its words, its numbers to touch, and the first of
 * them under the phone. For associations, those that speak the app's language follow, when it
 * belongs to another country (never an urgent number).
 */
@Composable
internal fun RegionRows(needs: List<Need>) {
    val country = LocalCountry.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val also = if (Need.ASSOCIATION in needs) Regions.alsoInYourLanguage(country, language) else emptyList()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Regions.lines(country, needs).forEach { RegionRow(it) }
        if (also.isNotEmpty()) {
            Text(stringResource(R.string.region_also), Modifier.padding(top = 6.dp).semantics { heading() }, style = Type.heading)
            also.forEach { RegionRow(it) }
        }
    }
}

@Composable
private fun RegionRow(r: Resource) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(LocalTokens.current.card).padding(start = 16.dp, top = 9.dp, end = 4.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(regionText(r), Modifier.weight(1f).padding(end = 12.dp))
        r.phones.firstOrNull()?.let { phone ->
            val source = remember { MutableInteractionSource() }
            val call = stringResource(if (phone.text) R.string.region_text else R.string.region_call, phone.shown)
            Box(Modifier.size(48.dp).pressed(source).focusRing(source, 16.dp).clickable(source, indication = null, role = Role.Button) { reach(context, phone) }.semantics { contentDescription = call }, Alignment.Center) { Icon(Glyph.PHONE) }
        }
    }
}

/** Which country the numbers above are for, and where to change it. */
@Composable
internal fun RegionFor(onChange: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Text(stringResource(R.string.region_for, countryName(LocalCountry.current)), Modifier.weight(1f), style = Type.label, color = LocalTokens.current.muted)
    Link(stringResource(R.string.region_change), onChange)
}
