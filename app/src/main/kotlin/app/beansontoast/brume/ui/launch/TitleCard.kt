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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.ui.BrumeMark
import app.beansontoast.brume.ui.Land
import app.beansontoast.brume.ui.LandMood
import app.beansontoast.brume.ui.Landscape
import app.beansontoast.brume.ui.SleepingCatAlcove
import app.beansontoast.brume.ui.brumeSharedElement
import app.beansontoast.brume.ui.brumeSharedText

/**
 * Normalised choreography state for [TitleCard], driven by [LaunchIntroOverlay] or [LaunchIntroStage]:
 * 1) Brume emblem + wordmark + tagline, 2) ink horizon + sleeping cat, 3) shared-element flight into Home.
 * [Settled] draws the complete composed frame (used by static design renders and reduced motion).
 */
data class TitleStage(
    val groundAlpha: Float = 1f,
    val landscapeAlpha: Float = 1f,
    val emblemAlpha: Float = 1f,
    val emblemScale: Float = 1f,
    val emblemOffsetDp: Float = 0f,
    val brandAlpha: Float = 1f,
    val brandOffsetDp: Float = 0f,
    val ruleProgress: Float = 1f,
    val horizonProgress: Float = 1f,
    val catAlpha: Float = 1f,
    val catScale: Float = 1f,
    val catOffsetDp: Float = 0f,
) {
    companion object {
        val Settled = TitleStage()
    }
}

/*
 * « Calque & Souffle » title card: Brume's flat circular emblem above the Lora serif wordmark,
 * an ink hairline, and the living curled sleeping cat resting along a horizon rule. Follows the
 * active flat style and Light/Dark theme seamlessly from the system SplashScreen into Home.
 */
@Composable
fun TitleCard(
    modifier: Modifier = Modifier,
    stage: TitleStage = TitleStage.Settled,
    drawBackdrop: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { alpha = stage.groundAlpha }
            .then(if (drawBackdrop) Modifier.background(scheme.background) else Modifier),
    ) {
        if (drawBackdrop) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = stage.landscapeAlpha }) {
                Landscape(Land.HOME, mood = LandMood.DEFAULT)
            }
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.weight(1.05f))
            BrumeMark(
                Modifier
                    .brumeSharedElement("launch_mark", durationMs = 540, zIndex = 3f)
                    .size(58.dp)
                    .graphicsLayer {
                        alpha = stage.emblemAlpha
                        scaleX = stage.emblemScale
                        scaleY = stage.emblemScale
                        translationY = stage.emblemOffsetDp.dp.toPx()
                    },
            )
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.app_name).lowercase(),
                style = MaterialTheme.typography.displayLarge,
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .brumeSharedText("launch_wordmark", Alignment.Center, durationMs = 540, zIndex = 3f)
                    .graphicsLayer {
                        alpha = stage.brandAlpha
                        translationY = stage.brandOffsetDp.dp.toPx()
                    }
                    .semantics { heading() },
            )
            HorizontalDivider(
                modifier = Modifier
                    .padding(top = 16.dp, bottom = 14.dp)
                    .size(width = 48.dp, height = 1.dp)
                    .graphicsLayer {
                        alpha = stage.brandAlpha
                        scaleX = stage.ruleProgress
                    },
                color = scheme.primary.copy(alpha = 0.65f),
            )
            Text(
                stringResource(R.string.intro_card_words),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = stage.brandAlpha
                    translationY = (stage.brandOffsetDp * 0.7f).dp.toPx()
                },
            )
            Spacer(Modifier.weight(0.75f))
            // Living sleeping cat perched calmly above the mist strata, arriving in Act 2 and flying to Home in Act 3.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .graphicsLayer {
                            alpha = stage.horizonProgress
                            scaleX = stage.horizonProgress
                        },
                    color = scheme.onSurface.copy(alpha = 0.24f),
                )
                Box(
                    Modifier
                        .brumeSharedElement("launch_cat", durationMs = 540, zIndex = 3f)
                        .graphicsLayer {
                            alpha = stage.catAlpha
                            scaleX = stage.catScale
                            scaleY = stage.catScale
                            translationY = stage.catOffsetDp.dp.toPx()
                        },
                ) {
                    SleepingCatAlcove(Modifier.size(width = 196.dp, height = 78.dp), showFloor = false)
                }
            }
            Spacer(Modifier.height(64.dp))
        }
    }
}


