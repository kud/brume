package app.beansontoast.brume.ui.launch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.ui.Land
import app.beansontoast.brume.ui.Landscape
import app.beansontoast.brume.ui.SleepingCatAlcove

/*
 * « Vélin & Souffle » title card: the serif wordmark centred over the living topographic horizon,
 * with the curled sleeping cat nestled calmly above the lower mist line. Fades into Home by pure
 * opacity on Motion.SLOW, never flashing bright at night.
 */
@Composable
fun TitleCard(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Landscape(Land.HOME)
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.weight(1.1f))
            Text(
                stringResource(R.string.app_name).lowercase(),
                style = MaterialTheme.typography.displayLarge,
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            HorizontalDivider(
                modifier = Modifier.padding(top = 14.dp, bottom = 12.dp).size(width = 36.dp, height = 1.dp),
                color = scheme.primary.copy(alpha = 0.7f),
            )
            Text(
                stringResource(R.string.intro_card_words),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(0.9f))
            SleepingCatAlcove(Modifier.size(width = 120.dp, height = 48.dp))
            Spacer(Modifier.height(72.dp))
        }
    }
}
