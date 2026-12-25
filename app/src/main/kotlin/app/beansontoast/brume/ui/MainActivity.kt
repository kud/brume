package app.beansontoast.brume.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.ease
import app.beansontoast.brume.ui.kit.Pace
import kotlinx.coroutines.delay
import app.beansontoast.design.LocalReducedMotion
import androidx.compose.animation.core.Animatable
import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beansontoast.brume.AppGraph
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.BuildConfig
import app.beansontoast.brume.R
import app.beansontoast.brume.core.breath.Cue
import app.beansontoast.brume.core.breath.Technique
import app.beansontoast.brume.core.breath.Variants
import app.beansontoast.brume.core.calm.guided
import app.beansontoast.brume.core.export.Csv
import app.beansontoast.brume.core.guide.Line
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.journal.EndedBy
import app.beansontoast.brume.core.learn.Learn
import app.beansontoast.brume.core.region.Country
import app.beansontoast.brume.core.sound.Bell
import app.beansontoast.brume.core.sound.LevelRules
import app.beansontoast.brume.core.sound.SavedMix
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import app.beansontoast.brume.playback.Bells
import app.beansontoast.brume.playback.House
import app.beansontoast.brume.playback.ProbePlayer
import app.beansontoast.brume.playback.asMix
import app.beansontoast.brume.playback.openOutputSwitcher
import app.beansontoast.brume.reminder.JournalReminder
import app.beansontoast.brume.sync.ImportResult
import app.beansontoast.brume.sync.SyncProblem
import app.beansontoast.brume.ui.kit.BackDrag
import app.beansontoast.brume.ui.kit.MotifsTheme
import app.beansontoast.brume.ui.kit.Pages
import app.beansontoast.brume.ui.kit.Shell
import app.beansontoast.brume.ui.kit.Tab
import app.beansontoast.brume.ui.kit.ring
import app.beansontoast.brume.voice.Voice
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** What Brume was opened for, by the journal's reminder or a shortcut of the home screen: done once. */
    private var asked by mutableStateOf<Asked?>(null)

    private fun read(intent: Intent?) { Asked.of(intent)?.let { asked = it } }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); read(intent) }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The splash leaves with the first frame: no added wait, and nothing over the page that could take a touch.
        splash.setOnExitAnimationListener { it.remove() }
        val graph = (application as BrumeApp).graph
        // Sync pulls the other phone's changes on the way in and pushes this one's on the way out.
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) { graph.player.onReturn(); graph.sync.request() }
            if (event == Lifecycle.Event.ON_STOP) graph.sync.flush()
        })
        // Turned, or brought back by the system, Brume was not asked again.
        if (savedInstanceState == null) read(intent)
        Shortcuts.offer(this)
        setContent { BrumeRoot(graph, arriving = savedInstanceState == null, asked) { asked = null } }
    }
}

@Composable
private fun BrumeRoot(graph: AppGraph, arriving: Boolean, asked: Asked?, onAsked: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val nightHours by graph.settings.nightHours.collectAsStateWithLifecycle()
    // The day on the wall, not the day Brume was opened: derived, so only a new day redraws the root.
    val now = rememberNow()
    val today by remember { derivedStateOf { now.value.toLocalDate() } }
    val nightNow by rememberNightHours()
    val night = nightHours && nightNow
    // Four tabs, each with its own pages open, as a "/"-joined stack: leaving a tab keeps its place.
    var tab by rememberSaveable { mutableStateOf(Tab.SOUNDS) }
    val stacks = rememberSaveable(saver = listSaver<SnapshotStateList<String>, String>(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        Tab.entries.map { "" }.toMutableStateList()
    }
    val stack = stacks[tab.ordinal].split('/').filter { it.isNotEmpty() }
    fun push(page: String) { stacks[tab.ordinal] = (stack + page).joinToString("/") }
    fun pop() { stacks[tab.ordinal] = stack.dropLast(1).joinToString("/") }
    /** Straight to a page, wherever it lives. */
    fun open(where: Tab, page: String) { stacks[where.ordinal] = page; tab = where }
    val modules by graph.settings.modules.collectAsStateWithLifecycle()
    val chosenCountry by graph.settings.country.collectAsStateWithLifecycle()
    val guessedCountry = remember { guessCountry(context) }
    val chosen = chosenCountry?.let { name -> Country.entries.firstOrNull { it.name == name } }
    val country = chosen ?: guessedCountry
    var breath by remember {
        mutableStateOf(BreathSetup(
            // The ids are the old pattern names. 5-5 left the set (2026-11-01): a stored 5-5 becomes
            // Souffle long, and is saved so. A length from the older set finds the nearest offered.
            technique = Technique.fromStored(graph.settings.breathPattern).also { graph.settings.breathPattern = it.name },
            variants = Variants.decode(graph.settings.breathVariants),
            minutes = graph.settings.breathMinutes, rounds = graph.settings.breathRounds,
            haptics = graph.settings.breathHaptics, sound = graph.settings.breathSound, voice = graph.settings.breathVoice,
        ))
    }
    var meditation by remember {
        mutableStateOf(MeditationSetup(
            meditation = Meditation.fromStored(graph.settings.meditationChoice).also { graph.settings.meditationChoice = it.name },
            minutes = graph.settings.meditationMinutes, haptics = graph.settings.meditationHaptics, sound = graph.settings.meditationSound,
            voice = graph.settings.meditationVoice,
        ))
    }
    // A running session: when it started (wall clock), so it survives rotation. Null when none.
    var breathStartedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var meditationStartedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var breathStartedSound by rememberSaveable { mutableStateOf(false) }
    // « Too loud » was touched during this session: its voice and its bells stay quiet to the end.
    var hushed by rememberSaveable { mutableStateOf(false) }
    val bells = remember { Bells() }
    // The guide's voice: the phone's offline text-to-speech, woken only when Breathe or a session is near.
    val voice = remember { Voice(context) }
    DisposableEffect(voice) { onDispose { voice.shutdown() } }
    val voiceState by voice.state.collectAsStateWithLifecycle()
    val player by graph.player.ui.collectAsStateWithLifecycle()
    val listening = graph.listening
    val saved by listening.saved.collectAsStateWithLifecycle(emptyList())
    val current by listening.current.collectAsStateWithLifecycle()
    // A mix just deleted, until something else is done.
    var removed by remember { mutableStateOf<SavedMix?>(null) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    val mixActions = MixActions(
        start = { removed = null; listening.start(it) }, startHouse = { removed = null; listening.start(it) }, pause = { graph.player.pause(EndedBy.USER) },
        rename = { mix, name -> removed = null; scope.launch { listening.rename(mix, name) } },
        replace = { removed = null; scope.launch { listening.replace(it) } }, replaceHouse = { removed = null; listening.replace(it) },
        delete = { removed = it; scope.launch { listening.delete(it) } }, undo = { removed?.let { m -> scope.launch { listening.restore(m) } }; removed = null },
        on = player.held && player.sounds.isNotEmpty(),
    )
    fun setTimer(minutes: Int?, until: Int?) { if (until != null) graph.settings.morning = until; listening.setTimer(minutes, until) }
    // The mix of the hour: Sleep from 22:00 to 06:00, Settle the rest of the day, read as Brume comes to the screen.
    val house = if (nightNow) House.SLEEP else House.SETTLE
    LaunchedEffect(asked) {
        // Before the first opening is over nothing sounds: how to listen safely hasn't been read.
        if (asked != Asked.JOURNAL && !graph.settings.introSeen) return@LaunchedEffect onAsked()
        when (asked) {
            Asked.JOURNAL -> open(Tab.JOURNAL, "")
            Asked.SLEEP -> { listening.start(House.SLEEP); open(Tab.SOUNDS, "play") }
            Asked.SETTLE -> { listening.start(House.SETTLE); open(Tab.SOUNDS, "play") }
            null -> return@LaunchedEffect
        }
        onAsked()
    }
    // Tones is a practice, not a background: leaving its page pauses it. The sounds play on everywhere.
    val onTones = tab == Tab.SOUNDS && "tones" in stack
    LaunchedEffect(onTones, player.playing, player.mode) {
        if (player.playing && player.mode == SoundEngine.Mode.TONES && !onTones) graph.player.pause(EndedBy.USER)
    }
    val checkIns by graph.journal.checkIns.collectAsStateWithLifecycle(emptyList())
    val weekSeconds by remember(today) { graph.journal.weekSeconds(today) }.collectAsStateWithLifecycle(0L)
    var journalMessage by remember { mutableStateOf<String?>(null) }

    // Writing a file where the person says: the same for both, but for what is in it.
    suspend fun write(uri: Uri, text: suspend () -> String) {
        val ok = runCatching {
            val all = text()
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(all.toByteArray()) } }
        }.isSuccess
        journalMessage = resources.getString(if (ok) R.string.journal_exported else R.string.journal_export_failed)
    }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { write(uri) { graph.journal.exportJson(BuildConfig.VERSION_NAME) } }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            write(uri) {
                val headers = listOf(R.string.csv_day, R.string.scale_loud, R.string.scale_room, R.string.csv_tags, R.string.csv_note).map(resources::getString)
                val comma = java.text.DecimalFormatSymbols.getInstance(resources.configuration.locales[0]).decimalSeparator == ','
                Csv.journal(graph.journal.checkIns.first(), headers, if (comma) ';' else ',') { resources.getString(it.word()) }
            }
        }
    }
    var reminder by remember { mutableStateOf(graph.settings.reminder) }
    var reminderAt by remember { mutableStateOf(graph.settings.reminderAt) }
    var notifies by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) { notifies = context.getSystemService(NotificationManager::class.java).areNotificationsEnabled(); onPauseOrDispose { } }
    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifies = it }
    fun setReminder(on: Boolean, at: Int = reminderAt) {
        // The permission is asked for here, when the reminder is, and at no other time.
        if (on && !reminder && Build.VERSION.SDK_INT >= 33 && !notifies) askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        reminder = on; reminderAt = at
        graph.settings.reminder = on; graph.settings.reminderAt = at
        JournalReminder.schedule(context)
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
                is ImportResult.Done -> if (result.nothing) resources.getString(R.string.import_nothing) else importWords(resources, result)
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

    // The introduction shows once, on first launch, and again from About. Finishing or skipping marks it seen.
    var showIntro by rememberSaveable { mutableStateOf(!graph.settings.introSeen) }

    val actions = ListenActions(
        add = listening::touch,
        remove = listening::remove,
        level = graph.player::setLevel,
        tone = listening::setTone,
        timer = { listening.setTimer(it) },
        toggle = graph.player::toggle,
        tooLoud = listening::tooLoud,
        mode = graph.player::selectMode,
        balance = graph.player::setBalance,
        output = { openOutputSwitcher(context) },
        tones = ToneActions(
            pitch = graph.player::setPitch,
            level = graph.player::setToneLevel,
            trim = graph.player::setTrim,
            match = graph.player::setMatch,
        ),
    )


    // The sound underneath goes through the player as ever: its fade-in, its levels, Too loud.
    // Already playing, it plays on and is left playing after. Breathing and meditation share this.
    fun startBreath() {
        if (breath.voice) voice.prepare()
        hushed = false
        breathStartedSound = breath.sound && listening.startUnderneath(house)
        meditationStartedAt = null; breathStartedAt = System.currentTimeMillis()
        push("breathing")
    }
    fun startMeditation() {
        if (meditation.voice && meditation.meditation.guided != null) voice.prepare()
        hushed = false
        breathStartedSound = meditation.sound && listening.startUnderneath(house)
        breathStartedAt = null; meditationStartedAt = System.currentTimeMillis()
        push("meditating")
    }
    /** Over, or ended before its time: no question asked. */
    fun endSession() {
        if (breathStartedSound) graph.player.pause(EndedBy.USER)
        breathStartedSound = false
        bells.stop()
        voice.hush()
        breathStartedAt = null
        meditationStartedAt = null
        stacks[Tab.BREATH.ordinal] = stacks[Tab.BREATH.ordinal].substringBeforeLast("/", "")
    }
    val journalActions = JournalActions(
        tab = { stacks[Tab.JOURNAL.ordinal] = it.page }, month = { push("month") },
        day = { if (it == today) stacks[Tab.JOURNAL.ordinal] = "" else push("day:$it") }, card = { push("card:$it") },
        save = { day, loudness, room, note -> scope.launch { graph.journal.save(CheckIn.of(day, loudness, room, note)); JournalReminder.clear(context) } },
        exportJson = { exportJson.launch("brume-export-${LocalDate.now()}.json") }, exportCsv = { exportCsv.launch("brume-journal-${LocalDate.now()}.csv") },
    )
    val inSession = breathStartedAt != null || meditationStartedAt != null
    // Leaving the tab leaves its voice and its bells behind; the session itself goes on.
    LaunchedEffect(tab) { if (tab != Tab.BREATH) { voice.hush(); bells.stop() } }

    // Bells and voice follow the session's level: the sound under it, or the listening level when none
    // plays, so neither is ever louder than the session.
    val sessionLevel = player.levels.values.maxOrNull() ?: LevelRules.DEFAULT_LEVEL
    // The voice wakes when Respirer (and its setup sheet) is in view, so its row can say if it is missing.
    val voiceNear = tab == Tab.BREATH
    LaunchedEffect(voiceNear) { if (voiceNear) voice.prepare() }

    // A meditation rings its bells; an exercise only speaks if it is asked to.
    val speaks = meditationStartedAt != null || (breathStartedAt != null && breath.voice && voiceState != Voice.State.MISSING)
    // The search's own sound, on its own track, for as long as its page is there.
    var probe by remember { mutableStateOf<ProbePlayer?>(null) }
    var probing by remember { mutableStateOf(false) }
    var silenced by remember { mutableIntStateOf(0) }
    fun tooLoud() {
        if (probing) { probe?.tooLoud(); probing = false; silenced++ }
        if (inSession) { hushed = true; voice.hush(); bells.stop() }
        if (player.playing) listening.tooLoud()
    }

    fun keepBreath(it: BreathSetup) {
        breath = it
        graph.settings.breathPattern = it.technique.name; graph.settings.breathMinutes = it.minutes
        graph.settings.breathRounds = it.rounds; graph.settings.breathVariants = it.variants.encode()
        graph.settings.breathHaptics = it.haptics; graph.settings.breathSound = it.sound; graph.settings.breathVoice = it.voice
    }
    fun keepMeditation(it: MeditationSetup) {
        meditation = it
        graph.settings.meditationChoice = it.meditation.name; graph.settings.meditationMinutes = it.minutes
        graph.settings.meditationHaptics = it.haptics; graph.settings.meditationSound = it.sound
        graph.settings.meditationVoice = it.voice
    }
    val countryChoice = CountryChoice(chosen, guessedCountry) { graph.settings.setCountry(it?.name) }
    val language = if (Build.VERSION.SDK_INT >= 33) remember { LanguageChoice(currentLanguage(context)) { applyLanguage(context, it) } } else null
    val profiles by graph.journal.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val tinnitusActions = FinderActions(
        probe = { p ->
            // The search starts from silence, so the mix pauses first.
            if (p != null && p.level > 0f) graph.player.pause(EndedBy.USER)
            probe?.set(p); probing = p != null && p.level > 0f
        },
        save = { scope.launch { graph.journal.saveProfile(it) } },
        delete = { scope.launch { graph.journal.deleteProfile(it) } },
        // The comfort sound joins the mix as one more layer, at the level it is given there.
        comfort = { band ->
            val sound = Sound.Band(band.centre, band.widthTenths)
            if (!player.held || sound !in player.sounds) listening.touch(sound)
            open(Tab.SOUNDS, "sounds")
        },
    )
    /** The journal's three first pages stand side by side: going from one to another leaves nothing behind. */
    val beside: (JournalTab) -> Unit = { stacks[Tab.JOURNAL.ordinal] = it.page }
    val tinnitusNav = TinnitusNav(tab = beside, search = { push(if (it == null) "search" else "search:$it") }, profile = { push("profile:$it") }, others = { push("profiles") })
    /** Read one after another, cards take each other's place, so ‹ goes back to the list. */
    fun card(id: String) { if (stack.lastOrNull()?.startsWith("card:") == true) stacks[tab.ordinal] = (stack.dropLast(1) + "card:$id").joinToString("/") else push("card:$id") }
    val learnNav = LearnNav(tab = beside, advice = { push("advice") }, doctor = { push("doctor") }, decibels = { push("decibels") },
        topic = { push("topic:$it") }, card = ::card, country = { open(Tab.SETTINGS, "language") })


    MotifsTheme(night = isSystemInDarkTheme() || night) {
        CompositionLocalProvider(LocalCountry provides country) {
            // Home comes up from the splash's ground, already taking touches.
            val arrived = remember { Animatable(if (arriving) 0f else 1f) }
            val reduced = LocalReducedMotion.current
            LaunchedEffect(Unit) { if (arrived.value < 1f) { delay(Pace.LAUNCH_DELAY.toLong()); arrived.ease(1f, Pace.LAUNCH, reduced) } }
            Box(Modifier.fillMaxSize().background(LocalTokens.current.ground).graphicsLayer { alpha = arrived.value }) {
                val here = Place(tab, stack.joinToString("/"))
                Pages(showIntro, from = { _, _ -> 0 }, modifier = Modifier.fillMaxSize()) { intro ->
                if (intro) {
                    Onboarding(onFinish = { setPitch ->
                        graph.settings.setIntroSeen()
                        showIntro = false
                        // Setting the pitch from the intro turns Tones back on if it was off.
                        if (setPitch) { if (!modules.tones) graph.settings.setModules(modules.copy(tones = true)); open(Tab.SOUNDS, "tones") }
                    })
                } else {
                    // Back closes a page, then comes to Sounds, then leaves. The page follows the finger.
                    val drag = remember { BackDrag() }
                    PredictiveBackHandler(enabled = stack.isNotEmpty() || tab != Tab.SOUNDS) { events ->
                        try {
                            events.collect { drag.at = it.progress }
                            if (tab == Tab.BREATH && inSession) endSession() else if (stack.isNotEmpty()) pop() else tab = Tab.SOUNDS
                        } catch (e: CancellationException) {
                            drag.at = 0f
                            throw e
                        }
                    }
                    // A search holds the whole page: its steps, its two buttons, and no tab to leave it by mistake.
                    val searching = tab == Tab.JOURNAL && stack.lastOrNull()?.startsWith("search") == true
                    Shell(
                        tab.takeUnless { searching }, onTab = { if (it != tab) tab = it else { if (it == Tab.BREATH && inSession) endSession(); stacks[it.ordinal] = "" } },
                        sounding = player.playing || probing || (tab == Tab.BREATH && speaks && !hushed), onPause = { graph.player.pause(EndedBy.USER) }, onTooLoud = ::tooLoud,
                        keepsBar = tab == Tab.SOUNDS && here.pages in KEEPS_BAR, marked = if (updateWaiting()) Tab.SETTINGS else null,
                    ) {
                    Pages(here, from = Place::side, modifier = Modifier.fillMaxSize(), back = drag, grows = { a, b -> a == Place(Tab.SOUNDS, "") && b == Place(Tab.SOUNDS, "play") }) { place ->
                        val at = place.pages.substringAfterLast('/')
                        val back: (() -> Unit)? = if (place.pages.isEmpty()) null else ::pop
                        when (place.tab) {
                            Tab.SOUNDS -> when (at) {
                                "" -> SoundsHome(player, house, listening.mixOf(house), SoundsNav(
                                    resume = {
                                        if (!player.held) listening.start(house) else if (!player.playing) graph.player.play()
                                        push("play")
                                    },
                                    touch = listening::touch, all = { push("sounds") }, mixes = { push("mixes") }, tones = if (modules.tones) { { push("tones") } } else null,
                                ))
                                "sounds" -> AllSounds(player, ::pop, listening::touch)
                                "play" -> {
                                    // Kept as it stands: under its name. Changed since, it can be kept again.
                                    val kept = saved.firstOrNull { it.id == current && it.mix == player.asMix }
                                    val names = soundNames(player.sounds)
                                    Playing(player, actions, PlayingNav(timer = { push("timer") }, output = { push("output") }, add = { push("sounds") }, setTimer = ::setTimer,
                                        keep = { scope.launch { listening.keepAs(names) } }, rename = { renaming = true }), keptAs = kept?.name)
                                    if (renaming && kept != null) MixSheet(kept, mixActions) { renaming = false }
                                }
                                "timer" -> TimerPage(player, ::pop, ::setTimer, morning = graph.settings.morning, onFade = graph.player::setFade)
                                "output" -> OutputPage(player, actions, ::pop)
                                "mixes" -> {
                                    MixesPage(House.entries.map { it to listening.mixOf(it) }, saved, current.takeIf { player.playing }, mixActions, ::pop, removed)
                                    DisposableEffect(Unit) { onDispose { removed = null } }
                                }
                                else -> {
                                    val (view, mine) = forMode(player, actions, SoundEngine.Mode.TONES)
                                    when (at) {
                                        "tones-how" -> TonesHowPage(::pop)
                                        "tones-trims" -> ToneTrimsPage(view, mine, ::pop)
                                        else -> TonesPage(view, mine, TonesNav(how = { push("tones-how") }, trims = { push("tones-trims") }, timer = { push("timer") }, find = { open(Tab.JOURNAL, "ear") }), ::pop)
                                    }
                                }
                            }
                            Tab.BREATH -> {
                                val under = soundNames(listening.underneath(house))
                                val gain = Bell.gain(sessionLevel, 1f)
                                // What is still heard once a session is over: only what it did not start itself.
                                val after = if (player.playing && !breathStartedSound) player.timerRemainingMinutes?.let { stringResource(R.string.breath_sound_goes_on_for, duration(it)) } ?: stringResource(R.string.breath_sound_goes_on) else null
                                when {
                                    at == "breathing" && breathStartedAt != null -> BreathSession(breath, breathStartedAt!!, ::endSession, after = after,
                                        speak = { cue: Cue -> voice.say(resources.getString(cue.spoken()), gain, flush = true) }.takeIf { breath.voice && !hushed })
                                    at == "meditating" && meditationStartedAt != null -> MeditationSession(meditation, meditationStartedAt!!, ::endSession, after = after,
                                        onBell = { if (!hushed) bells.ring(Bell.gain(sessionLevel, it.strength)) },
                                        speak = { line: Line -> voice.say(resources.getString(line.text()), gain, flush = false) }.takeIf { meditation.voice && !hushed })
                                    at.startsWith("set:") -> BreathSettings(breath, under, voiceState, ::keepBreath, ::startBreath, ::pop)
                                    at.startsWith("med:") -> MeditationSettings(meditation, under, voiceState, ::keepMeditation, ::startMeditation, ::pop)
                                    else -> BreathHome(breath, modules.breath, modules.meditation,
                                        onTechnique = { keepBreath(breath.copy(technique = it)); push("set:${it.name}") },
                                        onMeditation = { keepMeditation(meditation.copy(meditation = it)); push("med:${it.name}") },
                                        onTurnOn = { graph.settings.setModules(modules.copy(breath = true, meditation = true)) })
                                }
                            }
                            Tab.JOURNAL -> when {
                                at == "" -> DayPage(today, today, checkIns, journalActions)
                                at == "month" -> MonthPage(today, checkIns, weekSeconds, journalMessage, journalActions, ::pop)
                                at.startsWith("day:") -> DayPage(LocalDate.parse(at.removePrefix("day:")), today, checkIns, journalActions, ::pop)
                                at == "ear" -> TinnitusPage(profiles, tinnitusActions, tinnitusNav)
                                at == "profiles" -> ProfilesPage(profiles, tinnitusNav, ::pop)
                                at.startsWith("profile:") -> {
                                    val p = profiles.firstOrNull { it.id == at.removePrefix("profile:") }
                                    if (p != null) ProfilePage(p, tinnitusActions, tinnitusNav, ::pop)
                                }
                                at == "search" || at.startsWith("search:") -> {
                                    DisposableEffect(Unit) { val own = ProbePlayer(); probe = own; onDispose { own.close(); probe = null; probing = false } }
                                    FinderSearch(profiles.firstOrNull { it.id == at.removePrefix("search:") }, profiles.size, tinnitusActions, silenced = silenced, onLeave = ::pop, onDone = { stacks[Tab.JOURNAL.ordinal] = "ear" })
                                }
                                at == "learn" -> LearnPage(learnNav)
                                at == "advice" -> AdvicePage(learnNav, ::pop)
                                at == "doctor" -> DoctorPage(learnNav, ::pop)
                                at == "decibels" -> DecibelsPage(learnNav, ::pop)
                                at.startsWith("topic:") -> TopicPage(at.removePrefix("topic:").toInt(), learnNav, ::pop)
                                // "card:c3_1", from the library or a tag of the journal.
                                else -> Learn.card(at.removePrefix("card:"))?.let { CardPage(it, learnNav, ::pop) } ?: LaunchedEffect(at) { pop() }
                            }
                            Tab.SETTINGS -> when (at) {
                                "" -> SettingsPage(SettingsState(nightHours, modules,
                                    output = player.output?.let { "${outputText(it).capital()}, ${balanceText(player.balance).lowercase()}" },
                                    reminder = if (!reminder) null else if (notifies) clock(reminderAt) else stringResource(R.string.reminder_blocked),
                                    sync = syncState, language = language, country = countryChoice), graph.settings::setNightHours, ::push)
                                "update" -> UpdatePage(::pop)
                                "activities" -> ActivitiesPage(modules, graph.settings::setModules, ::pop)
                                "output" -> OutputPage(player, actions, ::pop)
                                "reminder" -> ReminderPage(reminder, reminderAt, reminder && !notifies, { setReminder(it) }, { setReminder(reminder, it) },
                                    onPermission = { context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)) }, ::pop)
                                "sync" -> {
                                    SyncPage(syncState, syncMessage ?: journalMessage, syncActions, journalActions, ::pop)
                                    DisposableEffect(Unit) { onDispose { syncMessage = null; journalMessage = null } }
                                }
                                "language" -> LanguagePage(language, countryChoice, ::pop)
                                "doctor" -> DoctorPage(learnNav, ::pop)
                                "about" -> AboutPage(BuildConfig.VERSION_NAME, ::push, onIntro = { showIntro = true }, ::pop)
                                "help" -> HelpPage({ open(Tab.SETTINGS, "language") }, ::pop)
                                "privacy" -> PrivacyPage(::pop)
                                "sources" -> SourcesPage(::pop)
                                "credits" -> CreditsPage(::pop)
                                else -> LaunchedEffect(at) { pop() }
                            }
                        }
                    }
                    }
                }
                }
                UpdatesOnOpen()
            }
        }
    }
}

private fun card(pages: String): Int? = pages.substringAfterLast('/').takeIf { it.startsWith("card:") }?.let { id -> Learn.cards.indexOfFirst { it.id == id.removePrefix("card:") } }

private fun beside(pages: String): JournalTab? = JournalTab.entries.firstOrNull { it.page == pages }

/** What an import brought, only what there is of it. */
private fun importWords(resources: android.content.res.Resources, r: ImportResult.Done): String = resources.getString(R.string.import_brought, listOfNotNull(
    r.days.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.import_days, it, it) }, r.sessions.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.import_sessions, it, it) },
    r.profiles.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.import_profiles, it, it) }, r.mixes.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.import_mixes, it, it) },
    resources.getString(R.string.import_settings).takeIf { r.settings },
).joinToString(", "))

/** Where navigation stands: a tab, and the pages open in it. */
private data class Place(val tab: Tab, val pages: String) {
    /** The side [next] comes in from: its tab's side of the bar; a page opened from the right, one closed from the left. */
    fun side(next: Place): Int = when {
        tab != next.tab -> if (next.tab > tab) 1 else -1
        // Cards read one after another go the way they are read.
        card(pages) != null && card(next.pages) != null -> if (card(next.pages)!! >= card(pages)!!) 1 else -1
        // The three first pages of the journal lie side by side, in the order of their names.
        tab == Tab.JOURNAL && beside(pages) != null && beside(next.pages) != null -> if (beside(next.pages)!! > beside(pages)!!) 1 else -1
        else -> if (next.pages.count { it == '/' } + (if (next.pages.isEmpty()) 0 else 1) >= pages.count { it == '/' } + (if (pages.isEmpty()) 0 else 1)) 1 else -1
    }
}

/** The pages of tiles: the first one and « All 15 sounds ». */
private val KEEPS_BAR = setOf("", "sounds")
