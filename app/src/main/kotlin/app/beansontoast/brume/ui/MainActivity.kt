package app.beansontoast.brume.ui

import androidx.compose.foundation.layout.statusBarsPadding
import app.beansontoast.design.Motion
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import app.beansontoast.brume.playback.Bells
import app.beansontoast.brume.core.calm.Ring
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.SideLevels
import app.beansontoast.brume.playback.openOutputSwitcher
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import app.beansontoast.brume.ui.launch.LaunchIntro
import app.beansontoast.brume.ui.launch.LaunchIntroStage
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.playback.ProbePlayer
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beansontoast.brume.AppGraph
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.BuildConfig
import app.beansontoast.brume.R
import app.beansontoast.brume.core.region.Country
import app.beansontoast.brume.core.learn.Learn
import androidx.compose.ui.res.stringResource
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.journal.EndedBy
import app.beansontoast.brume.core.breath.Cue
import app.beansontoast.brume.core.breath.Technique
import app.beansontoast.brume.core.guide.Line
import app.beansontoast.brume.core.breath.Variants
import app.beansontoast.brume.voice.Voice
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.sync.ImportResult
import app.beansontoast.brume.sync.SyncProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        if (isTelevision(this)) {
            // Finished before it is ever shown, so nothing of the phone's screen appears. Both
            // activities are singleTask on one affinity: a TvActivity already open comes back as it was.
            super.onCreate(savedInstanceState)
            startActivity(openBrumeIntent(this).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
            finish()
            return
        }
        // The volume keys are Brume's one volume: they set the media volume here, playing or not.
        volumeControlStream = AudioManager.STREAM_MUSIC
        val splash = installSplashScreen()
        val graph = (application as BrumeApp).graph
        val initialMode = ThemeMode.fromStored(graph.settings.themeMode.value)
        val initialStyle = AppStyle.fromStored(graph.settings.appStyle.value)
        val initialNight = graph.settings.isNightNow()
        val initialDark = resolvedDark(initialMode, isConfigurationDark(resources.configuration), initialNight)
        applyBrumeWindow(dark = initialDark, style = initialStyle)
        syncBrumeSplashTheme(initialMode, initialStyle, nightActive = initialNight)
        super.onCreate(savedInstanceState)
        // The system splash is only a still bridge: the intro takes over at the same place and plays
        // on the app's own frame clock, over the screen already drawn underneath (ui/launch).
        val intro = LaunchIntro(LaunchIntro.kindFor(restored = savedInstanceState != null))
        splash.setOnExitAnimationListener(intro::takeOver)
        // Sync pulls the other phone's changes on the way in and pushes this one's on the way out.
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) graph.sync.request()
            if (event == Lifecycle.Event.ON_STOP) {
                graph.sync.flush()
                val mode = ThemeMode.fromStored(graph.settings.themeMode.value)
                val style = AppStyle.fromStored(graph.settings.appStyle.value)
                val nightNow = graph.settings.isNightNow()
                graph.settings.syncSystemNightMode(mode.name, nightActive = nightNow)
                syncBrumeSplashTheme(mode, style, nightActive = nightNow)
            }
        })
        setContent { BrumeRoot(graph, intro) }
    }
}

@Composable
private fun BrumeRoot(graph: AppGraph, intro: LaunchIntro) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val nightHours by graph.settings.nightHours.collectAsStateWithLifecycle()
    // The day on the wall, not the day Brume was opened: derived, so only a new day redraws the root.
    val now = rememberNow()
    val nightNow by rememberNightHours()
    val night = nightHours && nightNow
    // Brume opens on home, the choice of every function; each opens its own screen and ✕ or Back comes home.
    var place by rememberSaveable { mutableStateOf<String?>(null) }
    val fn = place?.let { name -> Fn.entries.firstOrNull { it.name == name } }
    val modules by graph.settings.modules.collectAsStateWithLifecycle()
    val uiFeedback by graph.settings.uiFeedback.collectAsStateWithLifecycle()
    val mediaControls by graph.settings.mediaControls.collectAsStateWithLifecycle()
    val developerMode by graph.settings.developerMode.collectAsStateWithLifecycle()
    val themeModeName by graph.settings.themeMode.collectAsStateWithLifecycle()
    val appStyleName by graph.settings.appStyle.collectAsStateWithLifecycle()
    val themeMode = ThemeMode.fromStored(themeModeName)
    val appStyle = AppStyle.fromStored(appStyleName)
    val chosenCountry by graph.settings.country.collectAsStateWithLifecycle()
    val guessedCountry = remember { guessCountry(context) }
    val chosen = chosenCountry?.let { name -> Country.entries.firstOrNull { it.name == name } }
    val country = chosen ?: guessedCountry
    var scene by rememberSaveable { mutableStateOf(Scene.entries.firstOrNull { it.name == graph.settings.scene } ?: Scene.SETTLE) }
    LaunchedEffect(modules) { if (scene !in modules.scenes()) scene = Scene.SETTLE }
    LaunchedEffect(modules, fn) { if (fn != null && !modules.allows(fn)) place = null }
    var breath by remember {
        mutableStateOf(BreathSetup(
            technique = Technique.fromStored(graph.settings.breathPattern).also { graph.settings.breathPattern = it.name },
            variants = Variants.decode(graph.settings.breathVariants),
            minutes = graph.settings.breathMinutes, rounds = graph.settings.breathRounds,
            haptics = graph.settings.breathHaptics, sound = graph.settings.breathSound,
            voice = false, music = graph.settings.breathMusic,
        ))
    }
    var meditation by remember {
        mutableStateOf(MeditationSetup(
            meditation = Meditation.fromStored(graph.settings.meditationChoice).also { graph.settings.meditationChoice = it.name },
            minutes = graph.settings.meditationMinutes, haptics = graph.settings.meditationHaptics, sound = graph.settings.meditationSound,
            voice = false, music = graph.settings.meditationMusic, intervalMinutes = graph.settings.meditationInterval,
        ))
    }
    // Monotonic elapsedRealtime start timestamps: immune to NTP clock changes and preserved across rotation.
    var breathStartedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var meditationStartedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var breathStartedSound by rememberSaveable { mutableStateOf(false) }
    // "Too loud" in a session: the sound, the bells and the music stay silent until the next one.
    var hushed by rememberSaveable { mutableStateOf(false) }
    var breathPrelude by rememberSaveable { mutableStateOf(false) }
    val bells = graph.bells
    val pickerHint = remember { !graph.settings.pickerHintSeen }
    val player by graph.player.ui.collectAsStateWithLifecycle()
    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && graph.player.ui.value.playing) {
            runCatching {
                context.startService(
                    android.content.Intent(context, app.beansontoast.brume.playback.PlaybackService::class.java)
                        .setAction(app.beansontoast.brume.playback.PlaybackService.ACTION_REFRESH),
                )
            }
        }
    }
    fun ensureNotificationPermission(explicit: Boolean) {
        if (Build.VERSION.SDK_INT < 33) return
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) return
        if (explicit || !graph.settings.notificationsAsked) {
            graph.settings.notificationsAsked = true
            requestNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(player.playing, mediaControls) {
        if (player.playing && mediaControls) ensureNotificationPermission(explicit = false)
    }
    LaunchedEffect(fn, player.playing, player.mode) {
        if (player.playing && player.mode == SoundEngine.Mode.TONES && fn != Fn.TONES) graph.player.pause(EndedBy.USER)
    }
    val checkIns by graph.journal.checkIns.collectAsStateWithLifecycle(emptyList())
    // The day on the wall, not the day Brume was opened: derived, so only a new day redraws the root.
    val today by remember { derivedStateOf { now.value.toLocalDate() } }
    val weekSeconds by remember(today) { graph.journal.weekSeconds(today) }.collectAsStateWithLifecycle(0L)
    var journalMessage by remember { mutableStateOf<String?>(null) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching {
                val json = graph.journal.exportJson(BuildConfig.VERSION_NAME)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
                }
            }.isSuccess
            journalMessage = resources.getString(if (ok) R.string.journal_exported else R.string.journal_export_failed)
        }
    }

    val syncState by graph.sync.state.collectAsStateWithLifecycle()
    var syncMessage by remember { mutableStateOf<String?>(null) }
    val chooseFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) scope.launch {
            syncMessage = resources.getString(if (graph.sync.chooseFolder(tree)) R.string.sync_done else R.string.sync_folder_failed)
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            syncMessage = when (val result = graph.sync.import(uri)) {
                is ImportResult.Done ->
                    if (result.days == 0 && result.sessions == 0) resources.getString(R.string.import_nothing)
                    else resources.getString(R.string.import_done, result.days, result.sessions)
                is ImportResult.Failed ->
                    resources.getString(if (result.problem == SyncProblem.NEWER) R.string.import_newer else R.string.import_failed)
            }
        }
    }
    val syncActions = SyncActions(
        chooseFolder = { chooseFolder.launch(null) },
        auto = graph.sync::setAuto,
        syncNow = { scope.launch { syncMessage = resources.getString(if (graph.sync.syncNow()) R.string.sync_done else R.string.sync_failed) } },
        import = { importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
    )

    // Pages opened inside a tab, as a "/"-joined stack: "topic:3", "card:c3_1", "settings", "about", "tones-how". Cleared on a tab change.
    var pages by rememberSaveable { mutableStateOf("") }
    var learnTab by rememberSaveable { mutableIntStateOf(0) }
    val profiles by graph.journal.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val stack = pages.split('/').filter { it.isNotEmpty() }
    fun push(page: String) { pages = (stack + page).joinToString("/") }
    fun pop() { pages = stack.dropLast(1).joinToString("/") }
    // The introduction shows once, on first launch, and again from About Brume. Finishing or skipping marks it seen.
    var showIntro by rememberSaveable { mutableStateOf(!graph.settings.introSeen) }
    // The update sheet (github build only; the fdroid build's stand-ins draw nothing).
    var showUpdate by rememberSaveable { mutableStateOf(false) }

    // A sound scene keeps its own mix: any change to its sounds or timer is saved to it at once.
    fun keepMix() { if (scene.sounds) graph.settings.setSceneMix(scene.name, Mix.of(graph.player.ui.value).encode()) }
    // Opening a sound scene brings its mix back, with the percentages he set. Never on the first visit: the scene
    // then starts from the mix already chosen, so nothing is lost when scenes arrive.
    fun goScene(next: Scene) {
        scene = next
        graph.settings.scene = next.name
        if (!next.sounds) return
        val mix = Mix.decode(graph.settings.sceneMix(next.name)) ?: return keepMix()
        val now = graph.player.ui.value
        graph.player.setMix(mix.layers)
        // The tone pattern playing keeps its own timer until a sound scene is played.
        if (mix.timer != now.timerMinutes && !(now.playing && now.mode == SoundEngine.Mode.TONES)) graph.player.setTimer(mix.timer)
    }
    // Home and back: every function opens from home with an empty page stack.
    fun home() { pages = ""; place = null }
    fun open(next: Fn) {
        when (next) {
            Fn.SLEEP -> goScene(Scene.SLEEP)
            Fn.SETTLE -> goScene(Scene.SETTLE)
            Fn.MUSIC -> graph.player.selectMode(SoundEngine.Mode.SOUNDS)
            Fn.TONES -> goScene(Scene.TONES)
            Fn.LEARN -> learnTab = 0
            else -> Unit
        }
        place = next.name
        // First time entering Tones without any matched tinnitus frequency: guide straight into the pitch finder onboarding.
        val needsPitchOnboarding = next == Fn.TONES && profiles.none { !it.deleted && it.range != null } && !graph.settings.tonesFinderPrompted
        if (needsPitchOnboarding) {
            graph.settings.tonesFinderPrompted = true
            pages = "finder"
        } else {
            pages = ""
        }
    }
    fun selectMusicTrack(track: Ambience) {
        graph.player.selectMode(SoundEngine.Mode.SOUNDS)
        val now = graph.player.ui.value
        val target = Sound.Recorded(track)
        now.sounds
            .filter { it is Sound.Recorded && it.ambience.isMusic && it.ambience != track }
            .forEach { graph.player.remove(it) }
        if (target !in now.sounds) graph.player.add(target)
        keepMix()
        if (!graph.player.ui.value.playing) graph.player.play()
    }
    fun toggleMusicTrack(track: Ambience) {
        val now = graph.player.ui.value
        val target = Sound.Recorded(track)
        if (now.playing && !now.pausing && now.mode == SoundEngine.Mode.SOUNDS && target in now.sounds) {
            graph.player.pause(EndedBy.USER)
        } else {
            selectMusicTrack(track)
        }
    }
    val actions = ListenActions(
        add = { graph.player.add(it); keepMix() },
        remove = { graph.player.remove(it); keepMix() },
        level = graph.player::setLevel,
        tone = { s, t -> graph.player.setTone(s, t); keepMix() },
        timer = { graph.player.setTimer(it); keepMix() },
        toggle = graph.player::toggle,
        tooLoud = graph.player::tooLoud,
        mode = graph.player::selectMode,
        open = { pages = "" },
        balance = graph.player::setBalance,
        output = { openOutputSwitcher(context) },
        tones = ToneActions(
            pitch = graph.player::setPitch,
            trim = graph.player::setTrim,
            match = graph.player::setMatch,
        ),
    )


    DisposableEffect(Unit) { onDispose { graph.zenMusic.stop() } }

    // The sound underneath goes through the player as ever: its fade-in, its percentages, Too loud.
    // Already playing, it plays on and is left playing after. Breathe and Meditation share this.
    fun startUnderneath(wanted: Boolean) {
        hushed = false
        breathStartedSound = wanted && player.hasSound && !player.playing
        if (breathStartedSound) graph.player.play()
    }
    fun beginBreath() {
        if (breath.pattern.holds) graph.settings.holdNoteSeen = true
        breathPrelude = false
        startUnderneath(breath.sound)
        if (breath.music) graph.zenMusic.start(SideLevels.MUSIC)
        app.beansontoast.brume.diagnostic.BrumeLog.record("breath", "start ${breath.technique.name} music=${breath.music}")
        breathStartedAt = SystemClock.elapsedRealtime()
    }
    fun startBreath() {
        if (breath.prelude(graph.settings.holdNoteSeen)) breathPrelude = true else beginBreath()
    }
    fun startMeditation() {
        startUnderneath(meditation.sound)
        if (meditation.music) graph.zenMusic.start(SideLevels.MUSIC)
        app.beansontoast.brume.diagnostic.BrumeLog.record("meditation", "start ${meditation.meditation.name} music=${meditation.music}")
        meditationStartedAt = SystemClock.elapsedRealtime()
    }
    fun hush() {
        hushed = true
        graph.player.tooLoud()
        bells.stop()
        graph.zenMusic.stop()
    }
    fun endBreath() {
        if (breathStartedSound) graph.player.pause(EndedBy.USER)
        breathStartedSound = false
        bells.stop()
        graph.zenMusic.stop()
        breathPrelude = false
        breathStartedAt = null
        meditationStartedAt = null
    }

    fun keepBreath(it: BreathSetup) {
        breath = it
        graph.settings.breathPattern = it.technique.name; graph.settings.breathMinutes = it.minutes
        graph.settings.breathRounds = it.rounds; graph.settings.breathVariants = it.variants.encode()
        graph.settings.breathHaptics = it.haptics; graph.settings.breathSound = it.sound
        graph.settings.breathVoice = false; graph.settings.breathMusic = it.music
    }
    fun keepMeditation(it: MeditationSetup) {
        meditation = it
        graph.settings.meditationChoice = it.meditation.name; graph.settings.meditationMinutes = it.minutes
        graph.settings.meditationHaptics = it.haptics; graph.settings.meditationSound = it.sound
        graph.settings.meditationVoice = false; graph.settings.meditationMusic = it.music
        graph.settings.meditationInterval = it.intervalMinutes
    }
    val settingsPage: @Composable (() -> Unit) -> Unit = { onBack ->
        val diagnosticSummary = "v${BuildConfig.VERSION_NAME} (${BuildConfig.FLAVOR}) · ${graph.sampleRate} Hz · ${player.mode.name}"
        val matchedProfiles = profiles.filter { !it.deleted && it.range != null }
        val tinnitusSummary = when (matchedProfiles.size) {
            0 -> stringResource(R.string.settings_tinnitus_none)
            1 -> {
                val p = matchedProfiles.first()
                val hz = stringResource(R.string.finder_hz, p.range!!.centre)
                val side = p.side?.let {
                    stringResource(
                        when (it) {
                            app.beansontoast.brume.core.finder.Side.LEFT -> R.string.finder_side_left
                            app.beansontoast.brume.core.finder.Side.RIGHT -> R.string.finder_side_right
                            app.beansontoast.brume.core.finder.Side.BOTH -> R.string.finder_side_both
                            app.beansontoast.brume.core.finder.Side.HEAD -> R.string.finder_side_head
                        },
                    )
                }
                if (side != null) "$side · $hz" else hz
            }
            else -> stringResource(R.string.settings_tinnitus_count, matchedProfiles.size)
        }
        SettingsScreen(
            nightHours = nightHours, onNightHours = graph.settings::setNightHours, onBack = onBack,
            sync = syncState, syncMessage = syncMessage, syncActions = syncActions,
            modules = modules,
            onModules = { next ->
                graph.settings.setModules(next)
                if (!next.music) {
                    graph.player.ui.value.sounds
                        .filter { it is Sound.Recorded && it.ambience.isMusic }
                        .forEach { graph.player.remove(it) }
                }
            },
            onOutput = { openOutputSwitcher(context) },
            country = CountryChoice(chosen, guessedCountry) { graph.settings.setCountry(it?.name) },
            language = if (Build.VERSION.SDK_INT >= 33) remember { LanguageChoice(currentLanguage(context)) { applyLanguage(context, it) } } else null,
            uiFeedback = uiFeedback, onUiFeedback = graph.settings::setUiFeedback,
            mediaControls = mediaControls,
            onMediaControls = { on ->
                graph.settings.setMediaControls(on)
                if (on) ensureNotificationPermission(explicit = true)
            },
            developerMode = developerMode, onDeveloperMode = graph.settings::setDeveloperMode,
            themeMode = themeMode, onThemeMode = { graph.settings.setThemeMode(it.name) },
            appStyle = appStyle, onAppStyle = { graph.settings.setAppStyle(it.name) },
            updates = { UpdatesRow(onOpen = { showUpdate = true }) },
            onAbout = { push("about") },
            tinnitusSummary = tinnitusSummary,
            onTinnitus = { push("finder") },
            onCopyDiagnostic = {
                val report = app.beansontoast.brume.diagnostic.BrumeDiagnostic.buildReport(
                    player = player,
                    modules = modules,
                    nightHours = nightHours,
                    uiFeedback = uiFeedback,
                    developerMode = developerMode,
                    sampleRate = graph.sampleRate,
                    sync = syncState,
                )
                app.beansontoast.brume.diagnostic.BrumeDiagnostic.copyToClipboard(context, report)
            },
            diagnosticSummary = diagnosticSummary,
            recentEvents = app.beansontoast.brume.diagnostic.BrumeLog.snapshot(10),
        )
    }
    val finderPage: @Composable (() -> Unit) -> Unit = { onBack ->
        val probe = remember { ProbePlayer() }
        DisposableEffect(Unit) { onDispose { probe.close() } }
        FinderScreen(profiles, onBack = onBack, actions = FinderActions(
            probe = { p -> if (p != null && p.level > 0f) graph.player.pause(EndedBy.USER); probe.set(p) },
            tooLoud = probe::tooLoud,
            save = {
                it.range?.centre?.let(graph.player::setPitch)
                scope.launch { graph.journal.saveProfile(it) }
            },
            delete = { scope.launch { graph.journal.deleteProfile(it) } },
            comfort = { band ->
                open(Fn.SLEEP)
                graph.player.add(Sound.Band(band.centre, band.widthTenths)); keepMix()
            },
        ))
    }

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val renderedDark = resolvedDark(themeMode, systemDark, night)
    val activity = context as? ComponentActivity
    LaunchedEffect(themeMode, appStyle, night) {
        graph.settings.syncSystemNightMode(themeMode.name, nightActive = night)
        activity?.syncBrumeSplashTheme(themeMode, appStyle, nightActive = night)
    }
    LaunchedEffect(renderedDark, appStyle) {
        activity?.applyBrumeWindow(dark = renderedDark, style = appStyle)
    }
    @OptIn(ExperimentalSharedTransitionApi::class)
    BrumeTheme(dark = effectiveDark, night = night, style = appStyle) {
        CompositionLocalProvider(
            LocalCountry provides country,
            app.beansontoast.brume.playback.LocalFeedback provides graph.feedback,
        ) {
            val reducedNav = app.beansontoast.design.rememberReducedMotion()
            val stage: AppStage = when {
                intro.active -> AppStage.Launch
                showIntro -> AppStage.Intro
                breathStartedAt != null -> AppStage.Breath(breathStartedAt!!)
                breathPrelude -> AppStage.Prelude
                meditationStartedAt != null -> AppStage.Meditation(meditationStartedAt!!)
                else -> AppStage.Place(fn, stack.lastOrNull(), stack.size)
            }
            val activeLand = when (stage) {
                AppStage.Launch -> Land.HOME
                AppStage.Intro -> Land.SKY
                AppStage.Prelude, is AppStage.Breath, is AppStage.Meditation -> Land.QUIET
                is AppStage.Place -> when (stage.fn) {
                    null -> Land.HOME
                    Fn.BREATHE, Fn.MEDITATE, Fn.SLEEP, Fn.SETTLE, Fn.MUSIC, Fn.TONES -> Land.QUIET
                    else -> Land.SKY
                }
            }
            val activeMood = when (stage) {
                is AppStage.Breath, AppStage.Prelude -> LandMood.BREATHE
                is AppStage.Meditation -> LandMood.MEDITATE
                is AppStage.Place -> when (stage.fn) {
                    Fn.SLEEP -> LandMood.SLEEP
                    Fn.SETTLE, Fn.MUSIC -> LandMood.SETTLE
                    Fn.BREATHE -> LandMood.BREATHE
                    Fn.MEDITATE -> LandMood.MEDITATE
                    Fn.TONES -> LandMood.TONES
                    else -> LandMood.DEFAULT
                }
                else -> LandMood.DEFAULT
            }

            Box(Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.background)) {
                // One continuous living landscape behind the entire app: hills & mist shift smoothly
                // in depth and density across every screen without ever cutting or resetting.
                Landscape(activeLand, mood = activeMood)
                SharedTransitionLayout(Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = stage,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val from = initialState
                            val to = targetState
                            when {
                                to is AppStage.Launch ->
                                    androidx.compose.animation.EnterTransition.None togetherWith
                                        androidx.compose.animation.ExitTransition.None
                                from is AppStage.Launch && to is AppStage.Place && to.fn == null ->
                                    Motion.story(reducedNav, 540, opening = true)
                                from is AppStage.Place && to is AppStage.Place && from.depth != to.depth ->
                                    Motion.story(reducedNav, STORY_MS, opening = to.depth > from.depth)
                                (from is AppStage.Place && from.fn == Fn.BREATHE && to is AppStage.Breath) ||
                                    (from is AppStage.Breath && to is AppStage.Place && to.fn == Fn.BREATHE) ||
                                    (from is AppStage.Place && from.fn == Fn.MEDITATE && to is AppStage.Meditation) ||
                                    (from is AppStage.Meditation && to is AppStage.Place && to.fn == Fn.MEDITATE) ->
                                    Motion.story(reducedNav, 460, opening = to !is AppStage.Place)
                                from is AppStage.Place && to is AppStage.Place ->
                                    Motion.push(reducedNav, forward = to.depth >= from.depth)
                                else ->
                                    Motion.immerse(reducedNav, entering = to !is AppStage.Place)
                            }
                        },
                        label = "stage",
                    ) { current ->
                        CompositionLocalProvider(LocalSharedNav provides SharedNav(this@SharedTransitionLayout, this@AnimatedContent, reducedNav)) {
                            when (current) {
                                AppStage.Launch -> LaunchIntroStage(intro, drawBackdrop = false)
                                AppStage.Intro -> Onboarding(onFinish = { setPitch ->
                                    graph.settings.setIntroSeen()
                                    showIntro = false
                                    if (setPitch) {
                                        if (!modules.tones || !modules.tinnitus) {
                                            graph.settings.setModules(modules.copy(tones = true, tinnitus = true))
                                        }
                                        open(Fn.TONES)
                                        if (pages.isEmpty()) pages = "tones"
                                    }
                                })
                                AppStage.Prelude -> {
                                    BackHandler { endBreath() }
                                    BreathPrelude(breath, safety = breath.pattern.holds && !graph.settings.holdNoteSeen, onStart = ::beginBreath, onBack = ::endBreath)
                                }
                                is AppStage.Breath -> {
                                    BackHandler { endBreath() }
                                    BreathSession(
                                        breath.plan(), current.at, night, breath.haptics, onEnd = ::endBreath,
                                        speak = null,
                                        active = stage is AppStage.Breath && stage.at == current.at,
                                        drawBackdrop = false,
                                        onTooLoud = ::hush.takeIf { player.playing || (breath.music && !hushed) },
                                    )
                                }
                                is AppStage.Meditation -> {
                                    BackHandler { endBreath() }
                                    MeditationSession(
                                        meditation, current.at, night, onEnd = ::endBreath,
                                        onBell = { ring ->
                                            if (!hushed) {
                                                val gain = SideLevels.BELL * ring.strength
                                                if (ring == Ring.END) {
                                                    graph.zenMusic.stop()
                                                    bells.ringGentleClose(gain)
                                                } else {
                                                    bells.ring(gain)
                                                }
                                            }
                                        },
                                        speak = null,
                                        active = stage is AppStage.Meditation && stage.at == current.at,
                                        onTooLoud = ::hush.takeIf { player.playing || !hushed },
                                    )
                                }
                                is AppStage.Place -> {
                                    val shownFn = current.fn
                                    val page = current.page
                                    if (shownFn == null) {
                                        HomeScreen(
                                            modules.fns(),
                                            onOpen = ::open,
                                            mini = if (player.playing && player.mode == SoundEngine.Mode.SOUNDS) {
                                                {
                                                    val hasMusicLayer = player.sounds.any { it is Sound.Recorded && it.ambience.isMusic } && modules.allows(Fn.MUSIC)
                                                    MiniPlayer(
                                                        chosenSound(context, player),
                                                        onPause = { graph.player.pause(EndedBy.USER) },
                                                        onTooLoud = graph.player::tooLoud,
                                                        onOpen = {
                                                            open(
                                                                if (hasMusicLayer) Fn.MUSIC
                                                                else if (scene.sounds) Fn.entries.first { it.name == scene.name }
                                                                else Fn.SETTLE,
                                                            )
                                                        },
                                                        pausing = player.pausing,
                                                    )
                                                }
                                            } else null,
                                            drawBackdrop = false,
                                        )
                                    } else {
                                        BackHandler { if (page != null) pop() else home() }
                                        val title = when {
                                            page == null -> stringResource(shownFn.title)
                                            page.startsWith("topic:") -> topicName(context, page.removePrefix("topic:").toInt())
                                            page.startsWith("card:") -> Learn.card(page.removePrefix("card:"))?.let { topicName(context, it.topic) }
                                            page == "about" -> stringResource(R.string.about_brume)
                                            page == "tones-how" -> stringResource(R.string.tones_how)
                                            page == "sounds" -> stringResource(R.string.scene_sounds)
                                            page == "tones" -> stringResource(R.string.tab_tones)
                                            page == "settings" -> stringResource(R.string.settings_title)
                                            page == "finder" -> stringResource(R.string.finder_title)
                                            else -> stringResource(shownFn.title)
                                        }
                                        val mood = when (shownFn) {
                                            Fn.SLEEP -> LandMood.SLEEP
                                            Fn.SETTLE, Fn.MUSIC -> LandMood.SETTLE
                                            Fn.BREATHE -> LandMood.BREATHE
                                            Fn.MEDITATE -> LandMood.MEDITATE
                                            Fn.TONES -> LandMood.TONES
                                            else -> LandMood.DEFAULT
                                        }
                                        val pageSharedKey = when {
                                            page == null -> "fn_card:${shownFn.name}"
                                            page.startsWith("topic:") -> "topic_card:${page.removePrefix("topic:")}"
                                            page.startsWith("card:") -> "learn_card:${page.removePrefix("card:")}"
                                            page == "sounds" -> "page_sounds"
                                            page == "tones" -> "page_tones"
                                            page == "tones-how" -> "page_tones_how"
                                            page == "about" -> "page_about"
                                            page == "finder" -> "page_finder"
                                            else -> null
                                        }
                                        FnFrame(
                                            onClose = if (page == null) ::home else null,
                                            onBack = if (page != null) ::pop else null,
                                            title = title,
                                            land = if (shownFn == Fn.BREATHE || shownFn == Fn.MEDITATE || shownFn == Fn.SLEEP || shownFn == Fn.SETTLE || shownFn == Fn.MUSIC || shownFn == Fn.TONES) Land.QUIET else Land.SKY,
                                            mood = mood,
                                            sharedFn = if (page == null) shownFn else null,
                                            sharedKey = pageSharedKey,
                                            drawBackdrop = true,
                                        ) {
                                            when {
                                                page?.startsWith("topic:") == true -> LearnTopicScreen(page.removePrefix("topic:").toInt(), onBack = ::pop, onCard = { push("card:$it") })
                                                page == "about" -> AboutScreen(version = BuildConfig.VERSION_NAME, onIntro = { showIntro = true }, onBack = ::pop,
                                                    updates = { UpdatesAbout(onOpen = { showUpdate = true }) })
                                                page == "tones-how" -> TonesHowScreen(onBack = ::pop)
                                                page == "sounds" -> SoundsScreen(player, actions, onBack = ::pop, hint = pickerHint, onHintSeen = graph.settings::setPickerHintSeen, showMusic = modules.music)
                                                page == "tones" -> TonesScreen(player, actions, onHow = { push("tones-how") }, onFinder = { push("finder") }, profiles = profiles)
                                                page == "settings" -> settingsPage(::pop)
                                                page == "finder" -> finderPage(::pop)
                                                page?.startsWith("card:") == true -> {
                                                    val card = Learn.card(page.removePrefix("card:"))
                                                    if (card == null) LaunchedEffect(page) { pop() }
                                                    else LearnCardScreen(card, backLabel = stringResource(R.string.learn_back), onBack = ::pop,
                                                        onNext = { pages = (stack.dropLast(1) + "card:$it").joinToString("/") })
                                                }
                                                else -> when (shownFn) {
                                                    Fn.SLEEP, Fn.SETTLE, Fn.TONES -> SoloScene(
                                                        scene = Scene.valueOf(shownFn.name), ui = player, actions = actions,
                                                        onSounds = { push("sounds") }, onTonesSetup = { push("tones") },
                                                        onSuggest = { mix ->
                                                            graph.player.setMix(mix.layers); graph.player.setTimer(mix.timer)
                                                            keepMix(); graph.player.play()
                                                        },
                                                    )
                                                    Fn.MUSIC -> MusicScreen(
                                                        all = player,
                                                        allActions = actions,
                                                        onSelectTrack = ::selectMusicTrack,
                                                        onToggleTrack = ::toggleMusicTrack,
                                                        onOpenMixer = { push("sounds") },
                                                    )
                                                    Fn.BREATHE -> BreatheScreen(
                                                        breath, onChange = ::keepBreath, onStart = ::startBreath,
                                                        soundName = chosenSound(context, player).ifEmpty { null },
                                                    )
                                                    Fn.MEDITATE -> MeditateScreen(
                                                        meditation, chosenSound(context, player).ifEmpty { null }, Voice.State.IDLE,
                                                        onChange = ::keepMeditation, onStart = ::startMeditation,
                                                    )
                                                    Fn.EAR -> finderPage(::home)
                                                    Fn.JOURNAL -> JournalScreen(
                                                        checkIns = checkIns,
                                                        weekSeconds = weekSeconds,
                                                        today = today,
                                                        message = journalMessage,
                                                        onSave = { loudness, bother, note ->
                                                            scope.launch {
                                                                graph.journal.save(CheckIn.of(today, loudness, bother, note))
                                                                journalMessage = resources.getString(R.string.journal_saved)
                                                            }
                                                        },
                                                        onExport = { export.launch("brume-export-$today.json") },
                                                        onCard = { push("card:$it") },
                                                    )
                                                    Fn.LEARN -> LearnScreen(
                                                        onFinder = { open(Fn.EAR) },
                                                        onTopic = { push("topic:$it") },
                                                        onSettings = { open(Fn.SETTINGS) },
                                                        onAbout = { push("about") },
                                                        onCard = { push("card:$it") },
                                                        startPage = learnTab,
                                                        onPageChange = { learnTab = it },
                                                    )
                                                    Fn.SETTINGS -> settingsPage(::home)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // A newer build found on opening offers itself once, never over the launch card, introduction or a session.
                UpdatesOnOpen(canAnnounce = { !intro.active && !showIntro && !breathPrelude && breathStartedAt == null && meditationStartedAt == null }, onFound = { showUpdate = true })
                // Always composed, so it fades and rises like every quiet sheet rather than popping.
                UpdateSheet(open = showUpdate, onDismiss = { showUpdate = false })
            }
        }
    }
}

/** Unified app navigation stage so Launch, Home, Sanctuaries, and Sessions share one SharedTransitionLayout. */
private sealed interface AppStage {
    data object Launch : AppStage
    data object Intro : AppStage
    data object Prelude : AppStage
    data class Breath(val at: Long) : AppStage
    data class Meditation(val at: Long) : AppStage
    data class Place(val fn: Fn?, val page: String?, val pages: Int) : AppStage {
        val depth get() = if (fn == null) 0 else 1 + pages
    }
}
