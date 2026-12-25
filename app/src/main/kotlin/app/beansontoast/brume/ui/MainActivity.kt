package app.beansontoast.brume.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.beansontoast.brume.core.export.Csv
import app.beansontoast.brume.reminder.JournalReminder
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.activity.compose.PredictiveBackHandler
import app.beansontoast.brume.ui.kit.BackDrag
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import app.beansontoast.brume.playback.House
import app.beansontoast.brume.playback.asMix
import app.beansontoast.brume.core.sound.SavedMix
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.MotifsTheme
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.Pages
import app.beansontoast.brume.ui.kit.Shell
import app.beansontoast.brume.ui.kit.Tab
import app.beansontoast.brume.playback.Bells
import app.beansontoast.brume.core.sound.LevelRules
import app.beansontoast.brume.core.sound.Bell
import app.beansontoast.brume.playback.openOutputSwitcher
import android.os.Build
import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.beansontoast.brume.ui.launch.LaunchIntro
import app.beansontoast.brume.ui.launch.LaunchIntroOverlay
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.playback.ProbePlayer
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    /** Opened by the journal's reminder: the root goes to the journal, once. */
    private var toJournal by mutableStateOf(false)

    private fun fromReminder(intent: Intent?) { if (intent?.action == JournalReminder.OPEN) toJournal = true }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); fromReminder(intent) }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The system splash is only a still bridge: the intro takes over at the same place and plays
        // on the app's own frame clock, over the screen already drawn underneath (ui/launch).
        val intro = LaunchIntro(LaunchIntro.kindFor(restored = savedInstanceState != null))
        splash.setOnExitAnimationListener(intro::takeOver)
        val graph = (application as BrumeApp).graph
        // Sync pulls the other phone's changes on the way in and pushes this one's on the way out.
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) { graph.player.onReturn(); graph.sync.request() }
            if (event == Lifecycle.Event.ON_STOP) graph.sync.flush()
        })
        fromReminder(intent)
        setContent { BrumeRoot(graph, intro, toJournal) { toJournal = false } }
    }
}

@Composable
private fun BrumeRoot(graph: AppGraph, intro: LaunchIntro, toJournal: Boolean, onJournal: () -> Unit) {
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
    val pickerHint = remember { !graph.settings.pickerHintSeen }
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
    LaunchedEffect(toJournal) { if (toJournal) { open(Tab.JOURNAL, ""); onJournal() } }
    // The mix of the hour: Sleep from 22:00 to 06:00, Settle the rest of the day, read as Brume comes to the screen.
    val house = if (nightNow) House.SLEEP else House.SETTLE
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

    // The introduction shows once, on first launch, and again from About Brume. Finishing or skipping marks it seen.
    var showIntro by rememberSaveable { mutableStateOf(!graph.settings.introSeen) }
    // The update sheet (github build only; the fdroid build's stand-ins draw nothing).
    var showUpdate by rememberSaveable { mutableStateOf(false) }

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
    fun tooLoud() {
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
    // Settings and the search for the sound heard, one body each.
    val settingsPage: @Composable (() -> Unit) -> Unit = { onBack ->
        SettingsScreen(nightHours = nightHours, onNightHours = graph.settings::setNightHours, onBack = onBack,
            sync = syncState, syncMessage = syncMessage, syncActions = syncActions,
            modules = modules, onModules = graph.settings::setModules, onOutput = { openOutputSwitcher(context) },
            country = CountryChoice(chosen, guessedCountry) { graph.settings.setCountry(it?.name) },
            language = if (Build.VERSION.SDK_INT >= 33) remember { LanguageChoice(currentLanguage(context)) { applyLanguage(context, it) } } else null)
    }
    val finderPage: @Composable (() -> Unit) -> Unit = { onBack ->
        // The search plays on its own track; the mixer goes quiet first (start from silence).
        val probe = remember { ProbePlayer() }
        DisposableEffect(Unit) { onDispose { probe.close() } }
        val profiles by graph.journal.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
        FinderScreen(profiles, onBack = onBack, actions = FinderActions(
            probe = { p -> if (p != null && p.level > 0f) graph.player.pause(EndedBy.USER); probe.set(p) },
            tooLoud = probe::tooLoud,
            save = { scope.launch { graph.journal.saveProfile(it) } },
            delete = { scope.launch { graph.journal.deleteProfile(it) } },
            // The comfort sound joins the mix as one more layer, at the level in words he sets.
            comfort = { band ->
                val sound = Sound.Band(band.centre, band.widthTenths)
                if (!player.held || sound !in player.sounds) listening.touch(sound)
                open(Tab.SOUNDS, "sounds")
            },
        ))
    }

    MotifsTheme(night = isSystemInDarkTheme() || night) {
        CompositionLocalProvider(LocalCountry provides country) {
            Box(Modifier.fillMaxSize()) {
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
                    Shell(
                        tab, onTab = { if (it != tab) tab = it else { if (it == Tab.BREATH && inSession) endSession(); stacks[it.ordinal] = "" } },
                        sounding = player.playing || (tab == Tab.BREATH && speaks && !hushed), onPause = { graph.player.pause(EndedBy.USER) }, onTooLoud = ::tooLoud,
                        keepsBar = tab == Tab.SOUNDS && here.pages in KEEPS_BAR,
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
                                at == "ear" -> Hosted(stringResource(R.string.finder_title), null) { Column { Box(Modifier.padding(horizontal = 20.dp)) { JournalTabs(JournalTab.EAR, journalActions.tab) }; finderPage {} } }
                                at == "learn" -> Hosted(stringResource(R.string.tab_learn), null) {
                                    Column {
                                        Box(Modifier.padding(horizontal = 20.dp)) { JournalTabs(JournalTab.LEARN, journalActions.tab) }
                                        LearnScreen(onFinder = { open(Tab.JOURNAL, "ear") }, onTopic = { push("topic:$it") }, onSettings = { open(Tab.SETTINGS, "") }, onAbout = { push("about") }, onCard = { push("card:$it") })
                                    }
                                }
                                at == "about" -> Hosted(stringResource(R.string.about_brume), back) {
                                    AboutScreen(version = BuildConfig.VERSION_NAME, onIntro = { showIntro = true }, onBack = ::pop, updates = { UpdatesAbout(onOpen = { showUpdate = true }) })
                                }
                                at.startsWith("topic:") -> at.removePrefix("topic:").toInt().let { n ->
                                    Hosted(topicName(context, n), back) { LearnTopicScreen(n, onBack = ::pop, onCard = { push("card:$it") }) }
                                }
                                else -> {
                                    // "card:c3_1" from the library or a Journal tag; Next walks the reading order in place.
                                    val card = Learn.card(at.removePrefix("card:"))
                                    if (card == null) LaunchedEffect(at) { pop() }
                                    else Hosted(topicName(context, card.topic), back) {
                                        LearnCardScreen(card, backLabel = stringResource(R.string.learn_back), onBack = ::pop,
                                            onNext = { stacks[Tab.JOURNAL.ordinal] = (stack.dropLast(1) + "card:$it").joinToString("/") })
                                    }
                                }
                            }
                            Tab.SETTINGS -> if (at == "reminder") ReminderPage(reminder, reminderAt, reminder && !notifies, { setReminder(it) }, { setReminder(reminder, it) },
                                onPermission = { context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)) }, ::pop)
                            else Hosted(stringResource(R.string.settings_title), null) {
                                Column {
                                    Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { EntryRow(stringResource(R.string.reminder_title), if (reminder) clock(reminderAt) else stringResource(R.string.reminder_off), { push("reminder") }) }
                                    settingsPage {}
                                }
                            }
                        }
                    }
                    }
                }
                }
                LaunchIntroOverlay(intro)
                // A newer build found on opening offers itself once, never over the introduction or a session.
                UpdatesOnOpen(canAnnounce = { !showIntro && !inSession }, onFound = { showUpdate = true })
                // Always composed, so it fades and rises like every quiet sheet rather than popping.
                UpdateSheet(open = showUpdate, onDismiss = { showUpdate = false })
            }
        }
    }
}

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
        // The three first pages of the journal lie side by side, in the order of their names.
        tab == Tab.JOURNAL && beside(pages) != null && beside(next.pages) != null -> if (beside(next.pages)!! > beside(pages)!!) 1 else -1
        else -> if (next.pages.count { it == '/' } + (if (next.pages.isEmpty()) 0 else 1) >= pages.count { it == '/' } + (if (pages.isEmpty()) 0 else 1)) 1 else -1
    }
}

/** A screen still to be redrawn, under the new title: its own ‹ goes in the title's place. */
@Composable
private fun Hosted(title: String, onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    val inner = remember { mutableStateOf<InnerClaim?>(null) }
    CompositionLocalProvider(LocalInnerBack provides inner) {
        Page(title, inner.value?.onBack ?: onBack, scrolls = false) { Box(Modifier.fillMaxSize()) { content() } }
    }
}

/** The pages of tiles: the first one and « All 15 sounds ». */
private val KEEPS_BAR = setOf("", "sounds")
