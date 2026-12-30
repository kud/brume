package app.beansontoast.brume.ui.tv

import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beansontoast.brume.AppGraph
import app.beansontoast.brume.R
import app.beansontoast.brume.core.breath.Technique
import app.beansontoast.brume.core.breath.Variants
import app.beansontoast.brume.core.journal.EndedBy
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SideLevels
import app.beansontoast.brume.playback.LocalFeedback
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.ui.AppStyle
import app.beansontoast.brume.ui.BreathSession
import app.beansontoast.brume.ui.BreathSetup
import app.beansontoast.brume.ui.BrumeMark
import app.beansontoast.brume.ui.BrumeTheme
import app.beansontoast.brume.ui.EngravedMedallion
import app.beansontoast.brume.ui.Fn
import app.beansontoast.brume.ui.Land
import app.beansontoast.brume.ui.LandMood
import app.beansontoast.brume.ui.Landscape
import app.beansontoast.brume.ui.Meditation
import app.beansontoast.brume.ui.MeditationSession
import app.beansontoast.brume.ui.MeditationSetup
import app.beansontoast.brume.ui.LocalSharedNav
import app.beansontoast.brume.ui.SharedNav
import app.beansontoast.brume.ui.SleepingCatAlcove
import app.beansontoast.brume.ui.SoundscapeDiorama
import app.beansontoast.brume.ui.ThemeMode
import app.beansontoast.brume.ui.applyBrumeWindow
import app.beansontoast.brume.ui.brumePigments
import app.beansontoast.brume.ui.syncBrumeSplashTheme
import app.beansontoast.brume.ui.brumeSharedBounds
import app.beansontoast.brume.ui.brumeSharedElement
import app.beansontoast.brume.ui.brumeSharedText
import app.beansontoast.brume.ui.brumeSkipLookahead
import app.beansontoast.brume.ui.brumeStaggerEnter
import app.beansontoast.brume.ui.chosenSound
import app.beansontoast.brume.ui.hint
import app.beansontoast.brume.ui.label
import app.beansontoast.brume.ui.launch.LaunchIntro
import app.beansontoast.brume.ui.launch.LaunchIntroOverlay
import app.beansontoast.brume.ui.rememberNightHours
import app.beansontoast.brume.ui.rememberNow
import app.beansontoast.brume.ui.title
import app.beansontoast.design.Motion
import app.beansontoast.design.rememberReducedMotion
import app.beansontoast.design.tabular
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter

/*
 * Brume for Google TV / Android TV.
 *  - 16:9 poster composition inside 48×28 dp TV overscan safe margins, zero scrolling.
 *  - 100% D-pad native (tactile focus elevation, crisp borders, remote Play/Pause/Stop keys).
 *  - Dedicated pure-black OLED night sanctuary with 60-second anti-burn-in drift.
 *  - Reuses Brume's exact PCM sound engine, BreathSession, MeditationSession, and 4 flat styles.
 */

internal enum class TvDestination {
    HOME,
    SLEEP,
    SETTLE,
    BREATHE_SETUP,
    MEDITATE_SETUP,
    OLED_SANCTUARY,
    BREATH_SESSION,
    MEDITATION_SESSION,
}

internal data class TvPreset(
    @StringRes val titleRes: Int,
    val layers: List<Sound>,
    val sleepTimer: Int? = null,
)

internal val TV_SLEEP_PRESETS = listOf(
    TvPreset(R.string.tv_preset_night_rain, listOf(Sound.Recorded(Ambience.RAIN), Sound.Noise(NoiseColour.BROWN)), 45),
    TvPreset(R.string.tv_preset_warm_brown, listOf(Sound.Noise(NoiseColour.BROWN)), 60),
    TvPreset(R.string.tv_preset_ocean, listOf(Sound.Recorded(Ambience.SEA)), 45),
    TvPreset(R.string.tv_preset_forest_wind, listOf(Sound.Recorded(Ambience.WIND), Sound.Recorded(Ambience.NIGHT)), 45),
    TvPreset(R.string.tv_preset_hearth, listOf(Sound.Recorded(Ambience.FIRE), Sound.Noise(NoiseColour.PINK)), 60),
    TvPreset(R.string.tv_preset_terrace, listOf(Sound.Recorded(Ambience.RAIN_TERRACE)), 45),
)

private val TV_SETTLE_PRESETS: List<TvPreset> = buildList {
    if (app.beansontoast.brume.playback.FlavorSounds.isAvailable(Ambience.KISSATEN)) {
        add(TvPreset(R.string.nature_kissaten, listOf(Sound.Recorded(Ambience.KISSATEN), Sound.Recorded(Ambience.CAFE)), null))
    }
    if (app.beansontoast.brume.playback.FlavorSounds.isAvailable(Ambience.INTROSPECTION)) {
        add(TvPreset(R.string.nature_introspection, listOf(Sound.Recorded(Ambience.INTROSPECTION)), null))
    }
    add(TvPreset(R.string.tv_preset_terrace, listOf(Sound.Recorded(Ambience.RAIN_TERRACE)), null))
    add(TvPreset(R.string.tv_preset_ocean, listOf(Sound.Recorded(Ambience.SEA)), null))
    add(TvPreset(R.string.tv_preset_forest_wind, listOf(Sound.Recorded(Ambience.WIND), Sound.Recorded(Ambience.BIRDS)), null))
    add(TvPreset(R.string.tv_preset_hearth, listOf(Sound.Recorded(Ambience.FIRE)), null))
    add(TvPreset(R.string.tv_preset_warm_brown, listOf(Sound.Noise(NoiseColour.PINK)), null))
    add(TvPreset(R.string.tv_preset_night_rain, listOf(Sound.Recorded(Ambience.STREAM), Sound.Recorded(Ambience.RAIN)), null))
}

private val TV_MIX_SOUNDS: List<Sound> = buildList {
    add(Sound.Recorded(Ambience.RAIN))
    add(Sound.Recorded(Ambience.RAIN_TERRACE))
    add(Sound.Recorded(Ambience.SEA))
    add(Sound.Recorded(Ambience.WIND))
    add(Sound.Recorded(Ambience.STREAM))
    add(Sound.Recorded(Ambience.NIGHT))
    add(Sound.Recorded(Ambience.FIRE))
    add(Sound.Recorded(Ambience.OM_HUM))
    add(Sound.Noise(NoiseColour.BROWN))
    app.beansontoast.brume.playback.FlavorSounds.music.forEach { add(Sound.Recorded(it)) }
}

private val TV_TIMERS = listOf<Int?>(null, 15, 30, 45, 60, 90)
private val CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun BrumeTvRoot(graph: AppGraph, intro: LaunchIntro) {
    val context = LocalContext.current
    val player by graph.player.ui.collectAsStateWithLifecycle()
    val nightHours by graph.settings.nightHours.collectAsStateWithLifecycle()
    val themeModeName by graph.settings.themeMode.collectAsStateWithLifecycle()
    val appStyleName by graph.settings.appStyle.collectAsStateWithLifecycle()
    val themeMode = ThemeMode.fromStored(themeModeName)
    val appStyle = AppStyle.fromStored(appStyleName)
    val now = rememberNow()
    val clockText by remember { derivedStateOf { now.value.format(CLOCK_FMT) } }
    val nightNow by rememberNightHours()
    val night = nightHours && nightNow

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val renderedDark = app.beansontoast.brume.ui.resolvedDark(themeMode, systemDark, night)
    val tvActivity = context as? androidx.activity.ComponentActivity
    LaunchedEffect(themeMode, appStyle, night) {
        graph.settings.syncSystemNightMode(themeMode.name, nightActive = night)
        tvActivity?.syncBrumeSplashTheme(themeMode, appStyle, nightActive = night)
    }
    LaunchedEffect(renderedDark, appStyle) {
        tvActivity?.applyBrumeWindow(dark = renderedDark, style = appStyle)
    }

    var dest by rememberSaveable { mutableStateOf(TvDestination.HOME) }
    var breath by remember {
        mutableStateOf(
            BreathSetup(
                technique = Technique.fromStored(graph.settings.breathPattern),
                variants = Variants.decode(graph.settings.breathVariants),
                minutes = graph.settings.breathMinutes,
                rounds = graph.settings.breathRounds,
                haptics = false,
                sound = graph.settings.breathSound,
                voice = false,
                music = graph.settings.breathMusic,
            ),
        )
    }
    var meditation by remember {
        mutableStateOf(
            MeditationSetup(
                meditation = Meditation.fromStored(graph.settings.meditationChoice),
                minutes = graph.settings.meditationMinutes,
                haptics = false,
                sound = graph.settings.meditationSound,
                voice = false,
                music = graph.settings.meditationMusic,
                intervalMinutes = graph.settings.meditationInterval,
            ),
        )
    }
    var sessionStartedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var sessionStartedSound by rememberSaveable { mutableStateOf(false) }
    var hushed by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { graph.zenMusic.stop() } }

    // Keep the TV screen awake while playing audio or running a visual sanctuary/session.
    val view = LocalView.current
    val keepAwake = player.playing || dest == TvDestination.OLED_SANCTUARY ||
        dest == TvDestination.BREATH_SESSION || dest == TvDestination.MEDITATION_SESSION
    DisposableEffect(view, keepAwake) {
        view.keepScreenOn = keepAwake
        onDispose { view.keepScreenOn = false }
    }

    fun startUnderneath(wanted: Boolean) {
        hushed = false
        sessionStartedSound = wanted && player.hasSound && !player.playing
        if (sessionStartedSound) graph.player.play()
    }

    fun startBreathSession() {
        startUnderneath(breath.sound)
        if (breath.music) graph.zenMusic.start(SideLevels.MUSIC)
        sessionStartedAt = SystemClock.elapsedRealtime()
        dest = TvDestination.BREATH_SESSION
    }

    fun startMeditationSession() {
        startUnderneath(meditation.sound)
        if (meditation.music) graph.zenMusic.start(SideLevels.MUSIC)
        sessionStartedAt = SystemClock.elapsedRealtime()
        dest = TvDestination.MEDITATION_SESSION
    }

    fun hush() {
        hushed = true
        graph.player.tooLoud()
        graph.bells.stop()
        graph.zenMusic.stop()
    }

    fun endSession() {
        if (sessionStartedSound) graph.player.pause(EndedBy.USER)
        sessionStartedSound = false
        graph.bells.stop()
        graph.zenMusic.stop()
        sessionStartedAt = null
        dest = TvDestination.HOME
    }

    fun cycleStyle() {
        val styles = AppStyle.entries
        val next = styles[(styles.indexOf(appStyle) + 1) % styles.size]
        graph.settings.setAppStyle(next.name)
    }

    fun cycleTheme() {
        val modes = ThemeMode.entries
        val next = modes[(modes.indexOf(themeMode) + 1) % modes.size]
        graph.settings.setThemeMode(next.name)
    }

    fun applyPreset(preset: TvPreset) {
        graph.player.setMix(preset.layers.map { MixLayer(it) })
        if (preset.sleepTimer != null) graph.player.setTimer(preset.sleepTimer)
        if (!player.playing) graph.player.play()
    }

    fun toggleSound(sound: Sound) {
        if (sound in player.sounds) {
            if (player.sounds.size > 1) graph.player.remove(sound)
        } else {
            graph.player.add(sound)
            if (!player.playing) graph.player.play()
        }
    }

    val reduced = rememberReducedMotion()
    val activeSoundLabel = chosenSound(context, player).ifBlank { stringResource(R.string.tv_nothing_playing) }

    @OptIn(ExperimentalSharedTransitionApi::class)
    BrumeTheme(dark = effectiveDark, night = night, style = appStyle) {
        CompositionLocalProvider(LocalFeedback provides graph.feedback) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.nativeKeyEvent.keyCode) {
                                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                    graph.player.toggle()
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                    if (!player.playing) graph.player.play()
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP -> {
                                    if (player.playing) graph.player.pause(EndedBy.USER)
                                    true
                                }
                                else -> false
                            }
                        } else {
                            false
                        }
                    },
            ) {
                SharedTransitionLayout(Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = dest,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val from = initialState
                            val to = targetState
                            val story = (from == TvDestination.HOME && to != TvDestination.HOME) ||
                                (to == TvDestination.HOME && from != TvDestination.HOME)
                            if (story) {
                                Motion.story(reduced, 480)
                            } else {
                                Motion.immerse(reduced, entering = to != TvDestination.HOME)
                            }
                        },
                        label = "tv_dest",
                    ) { screen ->
                        CompositionLocalProvider(LocalSharedNav provides SharedNav(this@SharedTransitionLayout, this@AnimatedContent, reduced)) {
                            when (screen) {
                                TvDestination.HOME -> TvHomeScreen(
                                    player = player,
                                    activeSound = activeSoundLabel,
                                    clockText = clockText,
                                    themeMode = themeMode,
                                    appStyle = appStyle,
                                    onTogglePlay = { graph.player.toggle() },
                                    onOpen = { dest = it },
                                    onCycleStyle = ::cycleStyle,
                                    onCycleTheme = ::cycleTheme,
                                )

                                TvDestination.SLEEP, TvDestination.SETTLE -> {
                                    BackHandler { dest = TvDestination.HOME }
                                    val isSleep = screen == TvDestination.SLEEP
                                    TvSoundScreen(
                                        isSleep = isSleep,
                                        player = player,
                                        activeSound = activeSoundLabel,
                                        presets = if (isSleep) TV_SLEEP_PRESETS else TV_SETTLE_PRESETS,
                                        onApplyPreset = ::applyPreset,
                                        onToggleSound = ::toggleSound,
                                        onTimer = { graph.player.setTimer(it) },
                                        onTogglePlay = { graph.player.toggle() },
                                        onOled = { dest = TvDestination.OLED_SANCTUARY },
                                        onBack = { dest = TvDestination.HOME },
                                    )
                                }

                                TvDestination.BREATHE_SETUP -> {
                                    BackHandler { dest = TvDestination.HOME }
                                    TvBreathSetupScreen(
                                        setup = breath,
                                        onChange = {
                                            breath = it
                                            graph.settings.breathPattern = it.technique.name
                                            graph.settings.breathMinutes = it.minutes
                                            graph.settings.breathRounds = it.rounds
                                            graph.settings.breathSound = it.sound
                                            graph.settings.breathMusic = it.music
                                        },
                                        onStart = ::startBreathSession,
                                        onBack = { dest = TvDestination.HOME },
                                    )
                                }

                                TvDestination.MEDITATE_SETUP -> {
                                    BackHandler { dest = TvDestination.HOME }
                                    TvMeditateSetupScreen(
                                        setup = meditation,
                                        onChange = {
                                            meditation = it
                                            graph.settings.meditationChoice = it.meditation.name
                                            graph.settings.meditationMinutes = it.minutes
                                            graph.settings.meditationSound = it.sound
                                            graph.settings.meditationMusic = it.music
                                        },
                                        onStart = ::startMeditationSession,
                                        onBack = { dest = TvDestination.HOME },
                                    )
                                }

                                TvDestination.OLED_SANCTUARY -> {
                                    BackHandler { dest = TvDestination.HOME }
                                    TvOledSanctuary(
                                        playing = player.playing,
                                        activeSound = activeSoundLabel,
                                        timerRemaining = player.timerRemainingMinutes,
                                        clockText = clockText,
                                        onTogglePlay = { graph.player.toggle() },
                                        mix = player.mix,
                                        levels = player.levels,
                                    )
                                }

                                TvDestination.BREATH_SESSION -> {
                                    BackHandler { endSession() }
                                    BreathSession(
                                        plan = breath.plan(),
                                        startedAt = sessionStartedAt ?: SystemClock.elapsedRealtime(),
                                        night = night,
                                        haptics = false,
                                        onEnd = ::endSession,
                                        speak = null,
                                        active = dest == TvDestination.BREATH_SESSION,
                                        onTooLoud = ::hush.takeIf { player.playing || (breath.music && !hushed) },
                                    )
                                }

                                TvDestination.MEDITATION_SESSION -> {
                                    BackHandler { endSession() }
                                    MeditationSession(
                                        setup = meditation,
                                        startedAt = sessionStartedAt ?: SystemClock.elapsedRealtime(),
                                        night = night,
                                        onEnd = ::endSession,
                                        onBell = { ring ->
                                            if (!hushed) {
                                                val gain = SideLevels.BELL * ring.strength
                                                if (ring == app.beansontoast.brume.core.calm.Ring.END) {
                                                    graph.zenMusic.stop()
                                                    graph.bells.ringGentleClose(gain)
                                                } else {
                                                    graph.bells.ring(gain)
                                                }
                                            }
                                        },
                                        speak = null,
                                        active = dest == TvDestination.MEDITATION_SESSION,
                                        onTooLoud = ::hush.takeIf { player.playing || !hushed },
                                    )
                                }
                            }
                        }
                    }
                }
                LaunchIntroOverlay(intro)
            }
        }
    }
}

@Composable
internal fun TvHomeScreen(
    player: PlayerUi,
    activeSound: String,
    clockText: String,
    themeMode: ThemeMode,
    appStyle: AppStyle,
    onTogglePlay: () -> Unit,
    onOpen: (TvDestination) -> Unit,
    onCycleStyle: () -> Unit,
    onCycleTheme: () -> Unit,
    still: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val firstFocus = remember { FocusRequester() }
    TvFirstFocus(firstFocus)

    Box(Modifier.fillMaxSize().background(scheme.background)) {
        Landscape(Land.HOME)
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 1. Top editorial bar: emblem, wordmark, live clock, style/theme/OLED pills.
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BrumeMark(Modifier.size(34.dp))
                    Text(
                        stringResource(R.string.app_name).lowercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = scheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        "·",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                    Text(
                        clockText,
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.brumeSharedText("tv_clock", Alignment.CenterStart, durationMs = 520, zIndex = 3f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvFocusChip(
                        label = stringResource(styleLabelRes(appStyle)),
                        selected = false,
                        onClick = onCycleStyle,
                    )
                    TvFocusChip(
                        label = stringResource(themeModeLabelRes(themeMode)),
                        selected = false,
                        onClick = onCycleTheme,
                    )
                    TvFocusChip(
                        label = stringResource(R.string.tv_oled_short),
                        selected = false,
                        accent = true,
                        onClick = { onOpen(TvDestination.OLED_SANCTUARY) },
                    )
                }
            }

            // 2. Main 16:9 split stage: Left living cat sanctuary + Right 2x2 action grid.
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Left hero sanctuary panel (living sleeping cat + active playback control).
                Box(
                    Modifier
                        .weight(0.43f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(pigments.cardRadius))
                        .background(scheme.surfaceContainerLowest.copy(alpha = 0.92f))
                        .border(pigments.borderWidth, pigments.cardBorder, RoundedCornerShape(pigments.cardRadius))
                        .padding(24.dp),
                ) {
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                if (player.playing) stringResource(R.string.home_playing).uppercase()
                                else stringResource(R.string.home_moment).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                activeSound,
                                style = MaterialTheme.typography.headlineSmall,
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val rem = player.timerRemainingMinutes
                            val timerLabel = if (rem != null) stringResource(R.string.tv_timer_min, rem)
                            else stringResource(R.string.tv_timer_off)
                            Text(
                                "${stringResource(R.string.tv_timer_label)} · $timerLabel",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }

                        // Living soundscape diorama perched on an engraved ink horizon rule.
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            SoundscapeDiorama(
                                layers = player.mix,
                                levels = player.levels,
                                playing = player.playing,
                                showCat = true,
                                showFloor = false,
                                still = still,
                                modifier = Modifier
                                    .brumeSharedElement("tv_cat", durationMs = 520, zIndex = 3f)
                                    .size(width = 236.dp, height = 74.dp),
                            )
                            HorizontalDivider(
                                color = scheme.onSurface.copy(alpha = 0.24f),
                                thickness = 1.dp,
                            )
                        }

                        // Primary Play/Pause + OLED Sanctuary buttons.
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TvFocusChip(
                                label = stringResource(if (player.playing) R.string.tv_pause else R.string.tv_play),
                                selected = player.playing,
                                accent = true,
                                modifier = Modifier.weight(1f).focusRequester(firstFocus),
                                onClick = onTogglePlay,
                            )
                            TvFocusChip(
                                label = stringResource(R.string.tv_oled_short),
                                selected = false,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpen(TvDestination.OLED_SANCTUARY) },
                            )
                        }
                    }
                }

                // Right 2×2 sanctuary grid: Dormir, Se poser, Respirer, Méditer.
                Column(
                    Modifier
                        .weight(0.57f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        TvSanctuaryTile(
                            fn = Fn.SLEEP,
                            title = stringResource(R.string.scene_sleep),
                            subtitle = stringResource(R.string.fn_sleep_line),
                            surface = pigments.sleepSurface,
                            ink = pigments.sleepInk,
                            subInk = pigments.sleepSub,
                            accent = pigments.sleepAccent,
                            border = pigments.sleepBorder,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onOpen(TvDestination.SLEEP) },
                        )
                        TvSanctuaryTile(
                            fn = Fn.SETTLE,
                            title = stringResource(R.string.scene_settle),
                            subtitle = stringResource(R.string.fn_settle_line),
                            surface = pigments.settleSurface,
                            ink = pigments.settleInk,
                            subInk = pigments.settleSub,
                            accent = pigments.settleAccent,
                            border = pigments.settleBorder,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onOpen(TvDestination.SETTLE) },
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        TvSanctuaryTile(
                            fn = Fn.BREATHE,
                            title = stringResource(R.string.tab_breath),
                            subtitle = stringResource(R.string.fn_breathe_line),
                            surface = pigments.breathCard,
                            ink = scheme.onSurface,
                            subInk = scheme.onSurfaceVariant,
                            accent = pigments.breathAccent,
                            border = pigments.cardBorder,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onOpen(TvDestination.BREATHE_SETUP) },
                        )
                        TvSanctuaryTile(
                            fn = Fn.MEDITATE,
                            title = stringResource(R.string.fn_meditate),
                            subtitle = stringResource(R.string.fn_meditate_line),
                            surface = pigments.meditateCard,
                            ink = scheme.onSurface,
                            subInk = scheme.onSurfaceVariant,
                            accent = pigments.meditateAccent,
                            border = pigments.cardBorder,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onOpen(TvDestination.MEDITATE_SETUP) },
                        )
                    }
                }
            }

            // 3. Whisper footer: remote control legend.
            Text(
                stringResource(R.string.tv_remote_hint),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun TvSoundScreen(
    isSleep: Boolean,
    player: PlayerUi,
    activeSound: String,
    presets: List<TvPreset>,
    onApplyPreset: (TvPreset) -> Unit,
    onToggleSound: (Sound) -> Unit,
    onTimer: (Int?) -> Unit,
    onTogglePlay: () -> Unit,
    onOled: () -> Unit,
    onBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val fn = if (isSleep) Fn.SLEEP else Fn.SETTLE
    val accent = if (isSleep) pigments.sleepAccent else pigments.settleAccent
    val firstFocus = remember { FocusRequester() }
    TvFirstFocus(firstFocus)

    Box(Modifier.fillMaxSize().brumeSharedBounds("tv_card:${fn.name}").background(scheme.background)) {
        Landscape(Land.QUIET, mood = if (isSleep) LandMood.SLEEP else LandMood.SETTLE)
        Column(
            Modifier
                .fillMaxSize()
                .brumeSkipLookahead()
                .padding(horizontal = 48.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Header
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvFocusChip(label = stringResource(R.string.tv_back), selected = false, onClick = onBack)
                    EngravedMedallion(
                        fn = fn,
                        modifier = Modifier.brumeSharedElement("tv_icon:${fn.name}", zIndex = 2f).size(38.dp),
                        tint = scheme.onBackground,
                        accent = accent,
                        discFill = accent.copy(alpha = 0.14f),
                        ringColor = accent.copy(alpha = 0.35f),
                    )
                    Column {
                        Text(
                            stringResource(if (isSleep) R.string.scene_sleep else R.string.scene_settle),
                            style = MaterialTheme.typography.headlineSmall,
                            color = scheme.onBackground,
                            modifier = Modifier.brumeSharedText("tv_title:${fn.name}", Alignment.CenterStart, zIndex = 2.5f),
                        )
                        Text(
                            activeSound,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvFocusChip(
                        label = stringResource(if (player.playing) R.string.tv_pause else R.string.tv_play),
                        selected = player.playing,
                        accent = true,
                        onClick = onTogglePlay,
                    )
                    TvFocusChip(
                        label = stringResource(R.string.tv_oled_mode),
                        selected = false,
                        onClick = onOled,
                    )
                }
            }

            // Middle: Curated scenes (left) + Mix layers (right)
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 18.dp)
                    .brumeStaggerEnter(delayMs = 80, offsetY = 18),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(Modifier.weight(0.52f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.tv_presets_title).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    presets.chunked(2).forEachIndexed { rowIdx, pair ->
                        Row(
                            Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEachIndexed { colIdx, preset ->
                                val isCurrent = preset.layers.toSet() == player.sounds.toSet()
                                val reqMod = if (rowIdx == 0 && colIdx == 0) Modifier.focusRequester(firstFocus) else Modifier
                                TvOptionCard(
                                    title = stringResource(preset.titleRes),
                                    subtitle = preset.layers.joinToString(" · ") { s ->
                                        "" // resolved inside composable below
                                    }.ifEmpty { null },
                                    layersText = preset.layers,
                                    selected = isCurrent,
                                    modifier = reqMod.weight(1f).fillMaxHeight(),
                                    onClick = { onApplyPreset(preset) },
                                )
                            }
                        }
                    }
                }

                Column(Modifier.weight(0.48f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.tv_mix_title).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TV_MIX_SOUNDS.chunked(2).forEach { pair ->
                        Row(
                            Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { sound ->
                                val on = sound in player.sounds
                                TvFocusChip(
                                    label = stringResource(sound.label()),
                                    selected = on,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    onClick = { onToggleSound(sound) },
                                )
                            }
                        }
                    }
                }
            }

            // Bottom sleep timer row
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.tv_timer_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 6.dp),
                )
                TV_TIMERS.forEach { mins ->
                    val label = if (mins == null) stringResource(R.string.tv_timer_off)
                    else stringResource(R.string.tv_timer_min, mins)
                    TvFocusChip(
                        label = label,
                        selected = player.timerMinutes == mins,
                        onClick = { onTimer(mins) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvBreathSetupScreen(
    setup: BreathSetup,
    onChange: (BreathSetup) -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val startFocus = remember { FocusRequester() }
    TvFirstFocus(startFocus)

    Box(Modifier.fillMaxSize().brumeSharedBounds("tv_card:${Fn.BREATHE.name}").background(scheme.background)) {
        Landscape(Land.QUIET, mood = LandMood.BREATHE)
        Column(
            Modifier
                .fillMaxSize()
                .brumeSkipLookahead()
                .padding(horizontal = 48.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvFocusChip(label = stringResource(R.string.tv_back), selected = false, onClick = onBack)
                    EngravedMedallion(
                        fn = Fn.BREATHE,
                        modifier = Modifier.brumeSharedElement("tv_icon:${Fn.BREATHE.name}", zIndex = 2f).size(38.dp),
                        tint = scheme.onBackground,
                        accent = pigments.breathAccent,
                        discFill = pigments.breathAccent.copy(alpha = 0.14f),
                        ringColor = pigments.breathAccent.copy(alpha = 0.35f),
                    )
                    Text(
                        stringResource(R.string.tab_breath),
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onBackground,
                        modifier = Modifier.brumeSharedText("tv_title:${Fn.BREATHE.name}", Alignment.CenterStart, zIndex = 2.5f),
                    )
                }
                TvFocusChip(
                    label = stringResource(R.string.tv_breath_start),
                    selected = true,
                    accent = true,
                    modifier = Modifier.focusRequester(startFocus),
                    onClick = onStart,
                )
            }

            // Techniques row
            Column(Modifier.fillMaxWidth().weight(1f).padding(vertical = 20.dp).brumeStaggerEnter(delayMs = 80, offsetY = 18), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    stringResource(R.string.breathe_rhythm).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Technique.entries.forEach { t ->
                        TvOptionCard(
                            title = stringResource(t.title()),
                            subtitle = stringResource(t.hint()),
                            selected = setup.technique == t,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onChange(setup.copy(technique = t)) },
                        )
                    }
                }
                // Length + options row
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val options = setup.technique.length.options
                    options.forEach { v ->
                        val active = setup.length == v
                        val text = if (setup.byRounds) "$v×" else stringResource(R.string.tv_timer_min, v)
                        TvFocusChip(
                            label = text,
                            selected = active,
                            onClick = {
                                onChange(if (setup.byRounds) setup.copy(rounds = v) else setup.copy(minutes = v))
                            },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TvFocusChip(
                        label = stringResource(if (setup.music) R.string.zen_music_on else R.string.zen_music_off),
                        selected = setup.music,
                        onClick = { onChange(setup.copy(music = !setup.music)) },
                    )
                    TvFocusChip(
                        label = stringResource(if (setup.sound) R.string.tv_ambient_sound_on else R.string.tv_ambient_sound_off),
                        selected = setup.sound,
                        onClick = { onChange(setup.copy(sound = !setup.sound)) },
                    )
                }
            }

            Text(
                stringResource(R.string.tv_remote_hint),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun TvMeditateSetupScreen(
    setup: MeditationSetup,
    onChange: (MeditationSetup) -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val startFocus = remember { FocusRequester() }
    TvFirstFocus(startFocus)

    Box(Modifier.fillMaxSize().brumeSharedBounds("tv_card:${Fn.MEDITATE.name}").background(scheme.background)) {
        Landscape(Land.QUIET, mood = LandMood.MEDITATE)
        Column(
            Modifier
                .fillMaxSize()
                .brumeSkipLookahead()
                .padding(horizontal = 48.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvFocusChip(label = stringResource(R.string.tv_back), selected = false, onClick = onBack)
                    EngravedMedallion(
                        fn = Fn.MEDITATE,
                        modifier = Modifier.brumeSharedElement("tv_icon:${Fn.MEDITATE.name}", zIndex = 2f).size(38.dp),
                        tint = scheme.onBackground,
                        accent = pigments.meditateAccent,
                        discFill = pigments.meditateAccent.copy(alpha = 0.14f),
                        ringColor = pigments.meditateAccent.copy(alpha = 0.35f),
                    )
                    Text(
                        stringResource(R.string.fn_meditate),
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onBackground,
                        modifier = Modifier.brumeSharedText("tv_title:${Fn.MEDITATE.name}", Alignment.CenterStart, zIndex = 2.5f),
                    )
                }
                TvFocusChip(
                    label = stringResource(R.string.tv_meditate_start),
                    selected = true,
                    accent = true,
                    modifier = Modifier.focusRequester(startFocus),
                    onClick = onStart,
                )
            }

            Column(Modifier.fillMaxWidth().weight(1f).padding(vertical = 20.dp).brumeStaggerEnter(delayMs = 80, offsetY = 18), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Meditation.entries.forEach { m ->
                        TvOptionCard(
                            title = stringResource(m.title()),
                            subtitle = stringResource(m.hint()),
                            selected = setup.meditation == m,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onChange(setup.copy(meditation = m)) },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    setup.meditation.lengths.forEach { mins ->
                        TvFocusChip(
                            label = stringResource(R.string.tv_timer_min, mins),
                            selected = setup.length == mins,
                            onClick = { onChange(setup.copy(minutes = mins)) },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TvFocusChip(
                        label = stringResource(if (setup.music) R.string.zen_music_on else R.string.zen_music_off),
                        selected = setup.music,
                        onClick = { onChange(setup.copy(music = !setup.music)) },
                    )
                    TvFocusChip(
                        label = stringResource(if (setup.sound) R.string.tv_ambient_sound_on else R.string.tv_ambient_sound_off),
                        selected = setup.sound,
                        onClick = { onChange(setup.copy(sound = !setup.sound)) },
                    )
                }
            }

            Text(
                stringResource(R.string.tv_remote_hint),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
            )
        }
    }
}

/**
 * Pure-black (#000000) OLED night screen: zero background illumination for dark bedrooms and
 * gentle 60-second pixel drift across safe positions to protect OLED panels from static burn-in.
 */
@Composable
internal fun TvOledSanctuary(
    playing: Boolean,
    activeSound: String,
    timerRemaining: Int?,
    clockText: String,
    onTogglePlay: () -> Unit,
    still: Boolean = false,
    mix: List<MixLayer> = emptyList(),
    levels: Map<Sound, Float> = emptyMap(),
) {
    val reduced = rememberReducedMotion() || still
    val focusRequester = remember { FocusRequester() }
    TvFirstFocus(focusRequester)

    // 6 gentle anti-burn-in drift offsets (in dp) cycled every 60 seconds.
    val driftPositions = remember {
        listOf(
            0.dp to 0.dp,
            26.dp to (-14).dp,
            (-24).dp to (-10).dp,
            18.dp to 18.dp,
            (-20).dp to 14.dp,
            8.dp to (-20).dp,
        )
    }
    var driftIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        while (true) {
            delay(60_000L)
            driftIndex = (driftIndex + 1) % driftPositions.size
        }
    }
    val targetOffset = driftPositions[driftIndex]
    val driftX by animateDpAsState(targetOffset.first, tween(if (reduced) 0 else 4000), label = "oledX")
    val driftY by animateDpAsState(targetOffset.second, tween(if (reduced) 0 else 4000), label = "oledY")

    val dimSand = Color(0xFFA89A86)
    val dimMuted = Color(0xFF6B6255)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            // One focus target, OK and Enter included; no focus tint, so the ground stays pure black.
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onTogglePlay),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .offset(x = driftX, y = driftY)
                .alpha(0.62f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                clockText,
                style = MaterialTheme.typography.displayMedium.tabular(),
                color = dimSand,
                modifier = Modifier.brumeSharedText("tv_clock", Alignment.Center, durationMs = 520, zIndex = 3f),
            )
            SoundscapeDiorama(
                layers = mix,
                levels = levels,
                playing = playing,
                showCat = true,
                showFloor = true,
                still = still,
                modifier = Modifier
                    .brumeSharedElement("tv_cat", durationMs = 520, zIndex = 3f)
                    .size(width = 224.dp, height = 70.dp),
            )
            Text(
                buildString {
                    append(activeSound)
                    if (!playing) append(" · ").append(stringResource(R.string.tv_pause))
                    if (timerRemaining != null) append(" · ").append(stringResource(R.string.tv_timer_min, timerRemaining))
                },
                style = MaterialTheme.typography.bodyLarge.tabular(),
                color = dimSand,
            )
            Text(
                stringResource(R.string.tv_oled_hint),
                style = MaterialTheme.typography.labelSmall,
                color = dimMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/**
 * Puts the focus on a screen's first control. `clickable` takes focus only outside touch mode, and a
 * window can start in it before the first key is pressed, so key mode is asked for first.
 */
@Composable
private fun TvFirstFocus(requester: FocusRequester) {
    val input = LocalInputModeManager.current
    LaunchedEffect(Unit) {
        input.requestInputMode(InputMode.Keyboard)
        try { requester.requestFocus() } catch (_: Exception) { }
    }
}

@Composable
internal fun TvSanctuaryTile(
    fn: Fn,
    title: String,
    subtitle: String,
    surface: Color,
    ink: Color,
    subInk: Color,
    accent: Color,
    border: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val pigments = brumePigments()
    val feedback = LocalFeedback.current
    val reduced = rememberReducedMotion()
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused && !reduced) 1.03f else 1f,
        animationSpec = Motion.tween(Motion.QUICK),
        label = "tvTileScale",
    )
    val shape = RoundedCornerShape(pigments.cardRadius)
    val borderColor = if (focused) accent else border
    val borderWidth: Dp = if (focused) 2.2.dp else pigments.borderWidth

    Box(
        modifier
            .brumeSharedBounds("tv_card:${fn.name}", shape)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(surface)
            .border(borderWidth, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button) {
                feedback?.tap()
                onClick()
            }
            .padding(20.dp),
    ) {
        Column(
            Modifier.fillMaxSize().brumeSkipLookahead(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                EngravedMedallion(
                    fn = fn,
                    modifier = Modifier.brumeSharedElement("tv_icon:${fn.name}", zIndex = 2f).size(44.dp),
                    tint = ink,
                    accent = accent,
                    discFill = accent.copy(alpha = 0.14f),
                    ringColor = accent.copy(alpha = 0.35f),
                )
                if (focused) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                }
            }
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.brumeSharedText("tv_title:${fn.name}", Alignment.CenterStart, zIndex = 2.5f),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun TvOptionCard(
    title: String,
    subtitle: String? = null,
    layersText: List<Sound>? = null,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = LocalFeedback.current
    val reduced = rememberReducedMotion()
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused && !reduced) 1.03f else 1f,
        animationSpec = Motion.tween(Motion.QUICK),
        label = "tvCardScale",
    )
    val shape = RoundedCornerShape(pigments.tileRadius)
    val bg = when {
        selected -> scheme.primaryContainer
        focused -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerLowest.copy(alpha = 0.92f)
    }
    val borderColor = when {
        focused -> scheme.primary
        selected -> scheme.primary.copy(alpha = 0.7f)
        else -> pigments.cardBorder
    }
    val borderWidth = if (focused) 2.2.dp else pigments.borderWidth

    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .border(borderWidth, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button) {
                feedback?.tap()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val resolvedSub = layersText?.let { list ->
                list.map { stringResource(it.label()) }.joinToString(" · ")
            } ?: subtitle
            if (resolvedSub != null) {
                Text(
                    resolvedSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun TvFocusChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = LocalFeedback.current
    val reduced = rememberReducedMotion()
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused && !reduced) 1.04f else 1f,
        animationSpec = Motion.tween(Motion.QUICK),
        label = "tvChipScale",
    )
    val shape = RoundedCornerShape(pigments.ctaRadius)
    val bg = when {
        accent && (selected || focused) -> scheme.primary
        selected -> scheme.primaryContainer
        focused -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerLowest.copy(alpha = 0.90f)
    }
    val fg = when {
        accent && (selected || focused) -> scheme.onPrimary
        selected -> scheme.onPrimaryContainer
        else -> scheme.onSurface
    }
    val borderColor = when {
        focused -> if (accent) scheme.onBackground else scheme.primary
        selected -> scheme.primary.copy(alpha = 0.65f)
        else -> pigments.cardBorder
    }

    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .border(if (focused) 2.dp else pigments.borderWidth, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button) {
                feedback?.tap()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@StringRes
private fun styleLabelRes(style: AppStyle): Int = when (style) {
    AppStyle.CALQUE -> R.string.style_calque
    AppStyle.RISO -> R.string.style_riso
    AppStyle.MIDORI -> R.string.style_midori
    AppStyle.ESTAMPE -> R.string.style_estampe
}

@StringRes
private fun themeModeLabelRes(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.string.theme_mode_system
    ThemeMode.LIGHT -> R.string.theme_mode_light
    ThemeMode.DARK -> R.string.theme_mode_dark
}
