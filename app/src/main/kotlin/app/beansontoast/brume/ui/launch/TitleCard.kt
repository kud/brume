package app.beansontoast.brume.ui.launch

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.ui.Land
import app.beansontoast.brume.ui.LandMood
import app.beansontoast.brume.ui.Landscape
import app.beansontoast.brume.ui.SleepingCatAlcove

/*
 * « Vélin & Souffle » title card: warm radial glow over the painted topographic horizon, a small
 * brushed-brass moon crest above the Lora serif wordmark, and a generous curled sleeping cat
 * resting along an ink horizon line. Fades into Home by pure opacity on Motion.SLOW.
 */
@Composable
fun TitleCard(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Landscape(Land.HOME, mood = LandMood.DEFAULT)
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(scheme.primary.copy(alpha = 0.14f), scheme.primary.copy(alpha = 0f)),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = size.minDimension * 0.65f,
                ),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.5f, size.height * 0.42f),
            )
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.weight(1.05f))
            // Delicate brass moon crest signing the top of the wordmark.
            Canvas(Modifier.size(30.dp)) {
                val u = size.minDimension / 24f
                val moon = Path().apply {
                    moveTo(14.6f * u, 4.2f * u)
                    cubicTo(9.4f * u, 5.2f * u, 7.6f * u, 11.4f * u, 11.4f * u, 14.8f * u)
                    cubicTo(14.4f * u, 17.4f * u, 18.8f * u, 16.4f * u, 20.2f * u, 13.4f * u)
                    cubicTo(16.0f * u, 14.2f * u, 13.0f * u, 9.8f * u, 14.6f * u, 4.2f * u)
                    close()
                }
                drawPath(moon, scheme.primary.copy(alpha = 0.22f))
                drawPath(moon, scheme.primary, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.app_name).lowercase(),
                style = MaterialTheme.typography.displayLarge,
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            HorizontalDivider(
                modifier = Modifier.padding(top = 16.dp, bottom = 14.dp).size(width = 48.dp, height = 1.dp),
                color = scheme.primary.copy(alpha = 0.65f),
            )
            Text(
                stringResource(R.string.intro_card_words),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(0.75f))
            // Generous living sleeping cat perched calmly above the mist strata.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    color = scheme.onSurface.copy(alpha = 0.24f),
                )
                SleepingCatAlcove(Modifier.size(width = 196.dp, height = 78.dp), showFloor = false)
            }
            Spacer(Modifier.height(64.dp))
        }
    }
}

