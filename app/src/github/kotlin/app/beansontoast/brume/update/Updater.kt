package app.beansontoast.brume.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.beansontoast.brume.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Why a step failed, each said in words on the update page (never colour alone). GONE: the version asked for again is no longer on GitHub. */
enum class UpdateProblem {
    NETWORK, RATE_LIMITED, GITHUB_ERROR, FEED, DOWNLOAD, DIGEST, PACKAGE, INSTALL, GONE
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val update: Update) : UpdateState
    /** [percent] is null while GitHub has not said how big the file is. */
    data class Downloading(val update: Update, val percent: Int?) : UpdateState
    /** Downloaded and verified; Android must first let Brume install packages. */
    data class NeedsPermission(val update: Update) : UpdateState
    /** Downloaded and verified, waiting for Install: Android's question was turned down, or never answered. */
    data class Ready(val update: Update) : UpdateState
    data class Installing(val update: Update) : UpdateState
    /** [retryAtMs] is when GitHub said to come back ([UpdateProblem.RATE_LIMITED]), if it said. */
    data class Failed(val problem: UpdateProblem, val update: Update?, val detail: String? = null, val retryAtMs: Long? = null) : UpdateState
}

/**
 * The github build's updater (docs/updates.md; pastille's docs/adr/0001-in-app-updates.md). Asks GitHub's releases API on a
 * tap, and when the app opens at most every 15 minutes (dev build) or daily (final release);
 * downloads only on a tap, only from GitHub's hosts; installs only a file whose SHA-256 matches GitHub's digest
 * and that is a newer build of this very app, through PackageInstaller, which asks for
 * confirmation. It sends nothing but the request itself: no snippet, no clipboard, no identifier.
 */
internal open class Updater(
    private val context: Context,
    /** Where the state moves and the work is held; tests pass their own. */
    main: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val busy = Mutex()
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val current: AppVersion = AppVersion.parse(BuildConfig.VERSION_NAME) ?: AppVersion(0, 0, 0, 0)

    /**
     * Brume's drift from pastille: every github build updates, each following its own variant
     * ([brumeSource]): a `.debug` install takes the next `-debug.apk`, the release install the
     * release asset. Dev releases ship the debug build until the release key exists.
     */
    val isAvailable: Boolean get() = true

    private val source = brumeSource(debug = BuildConfig.DEBUG)

    /** The releases page, for the browser when a check fails (2026-11-15); the app never fetches it. */
    val releasesPage: String get() = source.releasesPage

    /** Dev pre-releases: offered to a dev install, never to a final one (no switch yet; developer mode will carry it). */
    private val _channel = MutableStateFlow(readChannel())
    val channel: StateFlow<Channel> = _channel.asStateFlow()

    private val _found = MutableStateFlow(readVersion(KEY_FOUND))
    private val _setAside = MutableStateFlow(readVersion(KEY_SET_ASIDE))
    private val _cue = MutableStateFlow(UpdateCue.of(current, _found.value, _setAside.value))
    val cue: StateFlow<UpdateCue> = _cue.asStateFlow()
    val found: StateFlow<AppVersion?> = _found.asStateFlow()

    private val _lastCheck = MutableStateFlow(prefs.getLong(KEY_LAST_CHECK, -1L).takeIf { it >= 0 })
    val lastCheck: StateFlow<Long?> = _lastCheck.asStateFlow()

    fun setChannel(channel: Channel) {
        prefs.edit().putString(KEY_CHANNEL, channel.name).apply()
        _channel.value = channel
    }

    /** "Later": Brume stops marking this build as new; Settings still offers it. A newer build is marked again. */
    fun setAside(version: AppVersion) {
        prefs.edit().putString(KEY_SET_ASIDE, version.toString()).apply()
        _setAside.value = version
        refreshCue()
    }

    /**
     * The automatic check, when Brume comes up: at most every 15 minutes on a dev build, daily
     * otherwise ([CheckSchedule.intervalFor]). Returns a newer build only the first time it is found
     * ([UpdateCue.announces]), and nothing opens by itself: Settings and its tab carry the news.
     */
    suspend fun checkIfDue(): Update? {
        if (!isAvailable) return null
        if (!CheckSchedule.isDue(_lastCheck.value, System.currentTimeMillis(), CheckSchedule.intervalFor(current))) return null
        val before = _found.value
        val update = check() ?: return null
        return update.takeIf { UpdateCue.announces(it.version, before) }
    }

    /** Counts what was started, on the main thread: a piece of work whose number is no longer this one was cancelled, and says nothing. */
    @Volatile private var run = 0
    /** Where a cancelled check returns to. */
    private var before: UpdateState = UpdateState.Idle
    @Volatile private var live: HttpURLConnection? = null

    /** Something is on its way that a second request would only double. */
    private val underWay get() = when (_state.value) {
        UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Installing -> true
        else -> false
    }

    /** Ends a check or a download at once: the page is free again whatever the network is doing. */
    fun cancel() {
        val now = _state.value
        if (now !is UpdateState.Checking && now !is UpdateState.Downloading) return
        run++
        live?.let { connection -> scope.launch(Dispatchers.IO) { runCatching { connection.disconnect() } } }
        _state.value = if (now is UpdateState.Downloading) offered(now.update) else before
    }

    /** [update] as it stands with nothing of it on the phone: offered, or, when it is the version installed, nothing newer. */
    private fun offered(update: Update): UpdateState = if (update.version == current) UpdateState.UpToDate else UpdateState.Available(update)

    /** "Later": the page goes back to what it knows, and Brume stops marking this build as new. */
    fun later() {
        val now = _state.value
        val update = when (now) {
            is UpdateState.Available -> now.update
            is UpdateState.Ready -> now.update
            is UpdateState.NeedsPermission -> now.update
            is UpdateState.Failed -> now.update
            else -> null
        }
        if (now is UpdateState.NeedsPermission) _state.value = UpdateState.Ready(now.update)
        if (now is UpdateState.Failed) _state.value = update?.let(::offered) ?: UpdateState.Idle
        if (update != null && update.version > current) setAside(update.version)
    }

    /**
     * "Download again": what is on the phone goes, and the same version is fetched anew. With nothing
     * newer that is the version installed, over itself: the one case where a build that isn't newer
     * is accepted, and only this exact version.
     */
    fun redownload() {
        scope.launch { redownloadNow() }
    }

    internal suspend fun redownloadNow() {
        if (underWay) return
        val known = when (val now = _state.value) {
            is UpdateState.Ready -> now.update
            is UpdateState.NeedsPermission -> now.update
            is UpdateState.Available -> now.update
            is UpdateState.Failed -> now.update
            else -> null
        }
        withContext(Dispatchers.IO) { apkFile().delete() }
        (known ?: checkNow(again = true))?.let { downloadAndInstall(it) }
    }

    /** "Try again", after any failure: the check when it was the check, the download when it was the download. */
    fun retry() {
        scope.launch {
            val failed = _state.value as? UpdateState.Failed ?: return@launch
            when {
                failed.update == null && failed.problem != UpdateProblem.GONE -> checkNow()
                failed.update == null || failed.update.version == current -> redownloadNow()
                else -> installNow()
            }
        }
    }

    /** Outlives any screen, so leaving the update page never abandons a check or a download halfway. */
    private val scope = CoroutineScope(SupervisorJob() + main)

    /** The install session waiting for an answer; an answer about any other one is old news. */
    @Volatile private var session: Int? = null
    /** Android has been asked to show its confirmation, and has not answered yet. */
    private var confirming = false

    /**
     * One tap means install (Download, or Install): downloads
     * the known build, asking GitHub first if this run doesn't hold one, then installs; Android
     * still asks to confirm. A file already downloaded and still good is used again; after a
     * download that failed GitHub is asked anew, since the release may have been replaced.
     */
    fun startInstall() {
        scope.launch { installNow() }
    }

    internal suspend fun installNow() {
        val update = when (val now = _state.value) {
            is UpdateState.Available -> now.update
            is UpdateState.NeedsPermission -> now.update
            is UpdateState.Ready -> now.update
            is UpdateState.Failed -> now.update?.takeIf { now.problem == UpdateProblem.INSTALL } ?: check()
            UpdateState.Idle, UpdateState.UpToDate -> check()
            UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Installing -> null
        }
        update?.let { downloadAndInstall(it) }
    }

    /**
     * Asks GitHub now. Leaves a download or install in progress alone. The work is the updater's own:
     * a screen that closes stops waiting for the answer, but the check still ends in a state that
     * says something, never on "Checking".
     */
    suspend fun check(): Update? = scope.async { checkNow() }.await()

    /** [again] looks for the version installed instead of a newer one, to fetch it once more; a newer one is still said first. */
    private suspend fun checkNow(again: Boolean = false): Update? {
        if (!isAvailable || underWay) return null
        val mine = ++run
        before = _state.value
        _state.value = UpdateState.Checking
        // A cancelled piece of work may still hold the place for a moment; this one waits its turn.
        return busy.withLock {
            if (mine != run) return@withLock null
            val outcome = withContext(Dispatchers.IO) { runCatching { fetchText(source.feedUrl) } }
            if (mine != run) return@withLock null
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
            _lastCheck.value = now
            val body = outcome.getOrElse { error ->
                _state.value = when (val refusal = (error as? RefusedException)?.refusal) {
                    is ApiRefusal.Wait -> UpdateState.Failed(UpdateProblem.RATE_LIMITED, null, retryAtMs = refusal.untilMs)
                    is ApiRefusal.Error -> UpdateState.Failed(UpdateProblem.GITHUB_ERROR, null, detail = refusal.code.toString())
                    null -> UpdateState.Failed(UpdateProblem.NETWORK, null)
                }
                return@withLock null
            }
            val releases = ReleaseFeed.parse(body) ?: run {
                _state.value = UpdateState.Failed(UpdateProblem.FEED, null)
                return@withLock null
            }
            val update = ReleaseFeed.pickUpdate(current, releases, source, _channel.value)
            rememberFound(update?.version)
            if (again && update == null) {
                val installed = ReleaseFeed.pickUpdate(BEFORE_ALL, releases.filter { AppVersion.parse(it.tag) == current }, source, Channel.DEV)
                _state.value = if (installed == null) UpdateState.Failed(UpdateProblem.GONE, null) else UpdateState.UpToDate
                return@withLock installed
            }
            // A file already here and still good is this build, downloaded: only the install is left.
            val here = update != null && withContext(Dispatchers.IO) { isGood(apkFile(), update) }
            if (mine != run) return@withLock null
            _state.value = if (update == null) UpdateState.UpToDate else if (here) UpdateState.Ready(update) else UpdateState.Available(update)
            if (update == null) withContext(Dispatchers.IO) { apkFile().delete() }
            update.takeUnless { again }
        }
    }

    /** Downloads [update], verifies it, then installs it (or asks for the install permission first). */
    suspend fun downloadAndInstall(update: Update) {
        if (underWay) return
        val mine = ++run
        // Said before the first byte, so the tap is answered at once.
        if (!withContext(Dispatchers.IO) { apkFile().isFile }) _state.value = UpdateState.Downloading(update, null)
        busy.withLock {
            if (mine != run) return
            val file = apkFile()
            val good = withContext(Dispatchers.IO) { isGood(file, update) }
            if (mine != run) return
            if (!good) _state.value = UpdateState.Downloading(update, null)
            val problem = if (good) null else withContext(Dispatchers.IO) { download(update, file) }
            if (mine != run) { withContext(Dispatchers.IO) { file.delete() }; return }
            if (problem != null) {
                file.delete()
                _state.value = UpdateState.Failed(problem, update)
                return
            }
        }
        install(update)
    }

    /** Installs the verified file, or says Android's permission is needed first. */
    private suspend fun install(update: Update) {
        if (_state.value is UpdateState.Installing) return
        if (!canInstall()) {
            _state.value = UpdateState.NeedsPermission(update)
            return
        }
        confirming = false
        session = null
        _state.value = UpdateState.Installing(update)
        // Off the main thread: it copies the whole APK.
        runCatching { withContext(Dispatchers.IO) { commit(apkFile()) { session = it } } }.onFailure {
            _state.value = UpdateState.Failed(UpdateProblem.INSTALL, update, it.message)
        }
        // Android may never answer: after a while the build is offered again rather than waited for.
        val waiting = session
        scope.launch {
            delay(patienceMs)
            if (_state.value == UpdateState.Installing(update) && session == waiting) _state.value = UpdateState.Ready(update)
        }
    }

    protected open val patienceMs: Long get() = 60_000L

    /** Back on Android's permission page's answer: carries on if installs are now allowed. */
    fun resumeAfterPermission() {
        if (_state.value is UpdateState.NeedsPermission && canInstall()) startInstall()
    }

    /** Android's confirmation for session [id] is about to show. */
    fun onConfirming(id: Int) {
        if (id == session) confirming = true
    }

    /**
     * Brume is on screen again. If Android's confirmation was asked for, it has been answered or
     * walked away from; a yes replaces the app, so being here means it wasn't one. Android doesn't
     * always say so, and "Installing" would then never end: offer the build again.
     */
    fun onReturned() {
        val now = _state.value
        if (confirming && now is UpdateState.Installing) _state.value = UpdateState.Ready(now.update)
        confirming = false
    }

    /** Android's "Install unknown apps" page for Brume. */
    fun permissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    internal fun onInstallFinished(id: Int, status: Int, message: String?) {
        // A session given up for a newer one still reports its end; that says nothing about this one.
        if (id != session) return
        val now = _state.value
        val update = (now as? UpdateState.Installing)?.update ?: (now as? UpdateState.Ready)?.update ?: return
        session = null
        confirming = false
        _state.value = when (status) {
            PackageInstaller.STATUS_SUCCESS -> UpdateState.UpToDate
            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateState.Ready(update)
            else -> {
                // Android turned this file down: trying again fetches a fresh one.
                apkFile().delete()
                UpdateState.Failed(UpdateProblem.INSTALL, update, message)
            }
        }
    }

    private fun rememberFound(found: AppVersion?) {
        prefs.edit().apply { if (found == null) remove(KEY_FOUND) else putString(KEY_FOUND, found.toString()) }.apply()
        _found.value = found
        refreshCue()
    }

    private fun refreshCue() {
        _cue.value = UpdateCue.of(current, _found.value, _setAside.value)
    }

    private fun readVersion(key: String): AppVersion? = prefs.getString(key, null)?.let { AppVersion.parse(it) }

    private fun readChannel(): Channel =
        prefs.getString(KEY_CHANNEL, null)?.let { runCatching { Channel.valueOf(it) }.getOrNull() }
            ?: if (current.isDev) Channel.DEV else Channel.STABLE

    protected open fun fetchText(url: String): String = open(url, api = true).let { connection ->
        try {
            connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            connection.disconnect()
        }
    }

    /** The file on the phone is [update]'s, whole and acceptable: nothing to download again. */
    private fun isGood(file: File, update: Update): Boolean = file.isFile && runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        Sha256.matches(update.sha256, digest.digest()) && isThisAppAt(file, update.version)
    }.getOrDefault(false)

    protected open fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    protected open fun download(update: Update, file: File): UpdateProblem? {
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            val mine = run
            val connection = open(update.asset.url, api = false)
            live = connection
            try {
                val total = connection.contentLengthLong.takeIf { it > 0 } ?: update.asset.size.takeIf { it > 0 }
                if (total != null && total > MAX_APK_BYTES) return UpdateProblem.PACKAGE
                file.parentFile?.mkdirs()
                var read = 0L
                var shown = -1
                if (mine != run) return UpdateProblem.DOWNLOAD
                _state.value = UpdateState.Downloading(update, total?.let { 0 })
                connection.inputStream.use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (mine != run) return UpdateProblem.DOWNLOAD
                            read += n
                            if (read > MAX_APK_BYTES) return UpdateProblem.PACKAGE
                            digest.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                            val percent = total?.let { ((read * 100) / it).toInt().coerceIn(0, 100) }
                            if (percent != null && percent != shown) {
                                shown = percent
                                _state.value = UpdateState.Downloading(update, percent)
                            }
                        }
                    }
                }
            } finally {
                live = null
                connection.disconnect()
            }
        } catch (_: Exception) {
            // Whatever stopped it, the page says so and can try again: never a crash, never a stuck bar.
            return UpdateProblem.DOWNLOAD
        }
        if (!Sha256.matches(update.sha256, digest.digest())) return UpdateProblem.DIGEST
        return if (isThisAppAt(file, update.version)) null else UpdateProblem.PACKAGE
    }

    protected open fun isThisAppAt(file: File, expected: AppVersion): Boolean {
        val pm = context.packageManager
        val archive: PackageInfo = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(file.path, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(file.path, 0)
        }) ?: return false
        return ArchiveCheck.accepts(
            installedPackage = context.packageName,
            installedCode = BuildConfig.VERSION_CODE.toLong(),
            // The version installed, asked for again, is accepted over itself; [expected] still names it exactly.
            installedVersion = if (expected == current) BEFORE_ALL else current,
            archivePackage = archive.packageName,
            archiveCode = archive.longVersionCode,
            archiveVersionName = archive.versionName,
            expected = expected,
        )
    }

    /** GET [url] over HTTPS with the system trust store, following redirects by hand, each to an allowed host. */
    private fun open(url: String, api: Boolean): HttpURLConnection {
        var target = url
        repeat(Hosts.MAX_REDIRECTS + 1) {
            if (!Hosts.isAllowed(target)) throw IOException("host not allowed")
            val connection = URL(target).openConnection() as HttpsURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", "brume/${BuildConfig.VERSION_NAME}")
            if (api) {
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val next = Hosts.nextHop(target, connection.getHeaderField("Location"))
                connection.disconnect()
                target = next ?: throw IOException("redirect not allowed")
                return@repeat
            }
            if (code !in 200..299) {
                // Only the status and the three rate-limit headers are read, and none is logged.
                val refusal = ApiRefusal.of(
                    code,
                    remaining = connection.getHeaderField("x-ratelimit-remaining"),
                    resetEpochSeconds = connection.getHeaderField("x-ratelimit-reset"),
                    retryAfterSeconds = connection.getHeaderField("retry-after"),
                    nowMs = System.currentTimeMillis(),
                )
                connection.disconnect()
                throw RefusedException(refusal)
            }
            return connection
        }
        throw IOException("too many redirects")
    }

    protected open fun commit(file: File, onSession: (Int) -> Unit) {
        val installer = context.packageManager.packageInstaller
        // One at a time: a confirmation left unanswered would otherwise linger beside the new one.
        installer.mySessions.forEach { old -> runCatching { installer.abandonSession(old.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        onSession(id)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("brume.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    // The installer fills in the status extras, so the intent must stay mutable; it is explicit.
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val callback = PendingIntent.getBroadcast(
                    context,
                    id,
                    Intent(context, UpdateInstallReceiver::class.java).setPackage(context.packageName),
                    flags,
                )
                session.commit(callback.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    internal fun apkFile(): File = File(File(context.cacheDir, "updates"), "brume-update.apk")

    companion object {
        /** Older than every release. */
        private val BEFORE_ALL = AppVersion(-1, 0, 0, 0)
        private const val PREFS = "updates"
        private const val KEY_LAST_CHECK = "last_check_ms"
        private const val KEY_FOUND = "found_version"
        private const val KEY_SET_ASIDE = "set_aside_version"
        private const val KEY_CHANNEL = "channel"
        private const val MAX_APK_BYTES = 100L * 1024 * 1024

        @Volatile private var instance: Updater? = null

        fun forContext(context: Context): Updater =
            instance ?: synchronized(this) { instance ?: Updater(context.applicationContext).also { instance = it } }
    }

    /** GitHub answered outside 2xx. Still an [IOException], so a download reads it as before. */
    private class RefusedException(val refusal: ApiRefusal) : IOException("GitHub refused: $refusal")
}
