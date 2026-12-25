package app.beansontoast.brume.update

import android.content.Context
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Every way an update can stop part-way, and the way back from it: whatever happened, the next tap
 * must do something. GitHub and Android's installer are stood in for; the releases are invented.
 */
@RunWith(RobolectricTestRunner::class)
class UpdaterRetryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val apk = "an invented apk".toByteArray()

    private fun feed(version: String) = """[{"tag_name":"v$version","prerelease":true,"assets":[{"name":"brume-$version-debug.apk",
        "browser_download_url":"https://github.com/kud/brume/releases/download/v$version/brume-$version-debug.apk",
        "digest":"sha256:${MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }}","size":${apk.size}}]}]"""

    private inner class Fake : Updater(context, Dispatchers.Unconfined) {
        var github: () -> String = { feed("9.0.0-dev.1") }
        var problem: UpdateProblem? = null
        var allowed = true
        var refuses = false
        var during: () -> Unit = {}
        var patience = 60_000L
        override val patienceMs get() = patience
        val downloads = mutableListOf<String>()
        val sessions = mutableListOf<Int>()

        override fun fetchText(url: String) = github()
        override fun download(update: Update, file: File): UpdateProblem? {
            downloads += update.version.toString()
            during()
            file.parentFile!!.mkdirs(); file.writeBytes(apk)
            return problem
        }
        override fun canInstall() = allowed
        override fun isThisAppAt(file: File, expected: AppVersion) = true
        override fun commit(file: File, onSession: (Int) -> Unit) {
            check(file.isFile) { "nothing to install" }
            val id = sessions.size + 1
            sessions += id; onSession(id)
            if (refuses) throw IOException("no room")
        }
        suspend fun settle(what: String, done: (UpdateState) -> Boolean) = withTimeout(5_000) { state.first(done) }.also { assertTrue(what, done(it)) }
        suspend fun toInstalling() { check(); installNow(); settle("installing") { it is UpdateState.Installing } }
    }

    private val updater by lazy { Fake() }

    @Before fun clean() {
        File(context.cacheDir, "updates").deleteRecursively()
        context.getSharedPreferences("updates", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun `leaving the page while GitHub is asked still ends the check`() = runBlocking {
        val asked = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        updater.github = { asked.complete(Unit); runBlocking { answer.await() }; feed("9.0.0-dev.1") }
        val sheet = launch(Dispatchers.Default) { updater.check() }
        asked.await()
        sheet.cancel() // the page closes, or Brume leaves the screen, before GitHub answers
        answer.complete(Unit)
        sheet.join()
        updater.settle("the build found") { it is UpdateState.Available }
        Unit
    }

    @Test fun `a confirmation walked away from offers the build again, without a new download`() = runBlocking {
        updater.toInstalling()
        updater.onConfirming(1)
        updater.onReturned()
        assertTrue("${updater.state.value}", updater.state.value is UpdateState.Ready)
        updater.installNow()
        assertTrue(updater.state.value is UpdateState.Installing)
        assertEquals(listOf(1, 2), updater.sessions)
        assertEquals("the good file is used again", 1, updater.downloads.size)
    }

    @Test fun `an old session given up does not end the new one`() = runBlocking {
        updater.toInstalling()
        updater.onConfirming(1); updater.onReturned(); updater.installNow()
        updater.onInstallFinished(1, PackageInstaller.STATUS_FAILURE_ABORTED, null)
        assertTrue(updater.state.value is UpdateState.Installing)
        updater.onInstallFinished(2, PackageInstaller.STATUS_FAILURE_ABORTED, null)
        assertTrue(updater.state.value is UpdateState.Ready)
    }

    @Test fun `coming back before Android was asked to confirm leaves the install alone`() = runBlocking {
        updater.toInstalling()
        updater.onReturned()
        assertTrue(updater.state.value is UpdateState.Installing)
    }

    @Test fun `an install Android turned down fetches a fresh file next time`() = runBlocking {
        updater.toInstalling()
        updater.onInstallFinished(1, PackageInstaller.STATUS_FAILURE_INVALID, "invalid")
        assertEquals(UpdateProblem.INSTALL, (updater.state.value as UpdateState.Failed).problem)
        updater.installNow()
        assertTrue(updater.state.value is UpdateState.Installing)
        assertEquals(2, updater.downloads.size)
    }

    @Test fun `an install that could not start can be tried again`() = runBlocking {
        updater.refuses = true
        updater.check(); updater.installNow()
        assertEquals(UpdateProblem.INSTALL, (updater.state.value as UpdateState.Failed).problem)
        updater.refuses = false
        updater.installNow()
        assertTrue(updater.state.value is UpdateState.Installing)
    }

    @Test fun `a failed download asks GitHub again, so a replaced release is found`() = runBlocking {
        updater.check()
        updater.problem = UpdateProblem.DOWNLOAD
        updater.installNow()
        assertEquals(UpdateProblem.DOWNLOAD, (updater.state.value as UpdateState.Failed).problem)
        updater.problem = null
        updater.github = { feed("9.0.0-dev.2") }
        updater.installNow()
        assertTrue(updater.state.value is UpdateState.Installing)
        assertEquals(listOf("9.0.0-dev.1", "9.0.0-dev.2"), updater.downloads)
    }

    @Test fun `checking after a failed download offers the build, not the old failure`() = runBlocking {
        updater.check()
        updater.problem = UpdateProblem.DIGEST
        updater.installNow()
        updater.check()
        assertTrue("${updater.state.value}", updater.state.value is UpdateState.Available)
    }

    @Test fun `a file the phone cleared is downloaded again after the permission page`() = runBlocking {
        updater.allowed = false
        updater.check(); updater.installNow()
        assertTrue(updater.state.value is UpdateState.NeedsPermission)
        updater.apkFile().delete()
        updater.allowed = true
        updater.resumeAfterPermission()
        updater.settle("installing") { it is UpdateState.Installing }
        assertEquals(2, updater.downloads.size)
    }

    @Test fun `after a restart the file already here is used`() = runBlocking {
        updater.allowed = false
        updater.check(); updater.installNow()
        val again = Fake()
        assertEquals(UpdateState.Idle, again.state.value)
        again.check(); again.installNow()
        assertTrue(again.state.value is UpdateState.Installing)
        assertEquals(emptyList<String>(), again.downloads)
    }

    @Test fun `set aside with Later, the build is still offered by hand`() = runBlocking {
        updater.check()
        updater.setAside((updater.state.value as UpdateState.Available).update.version)
        updater.check(); updater.installNow()
        assertTrue(updater.state.value is UpdateState.Installing)
    }

    @Test fun `up to date, the installed version can be downloaded again and installed over itself`() = runBlocking {
        updater.github = { feed(updater.current.toString()) }
        updater.check()
        assertEquals(UpdateState.UpToDate, updater.state.value)
        updater.redownloadNow()
        assertTrue("${updater.state.value}", updater.state.value is UpdateState.Installing)
        assertEquals(listOf(updater.current.toString()), updater.downloads)
    }

    @Test fun `asked for the installed version, a newer one is offered first, not installed unasked`() = runBlocking {
        updater.redownloadNow()
        assertTrue("${updater.state.value}", updater.state.value is UpdateState.Available)
        assertEquals(emptyList<String>(), updater.downloads)
    }

    @Test fun `a version gone from GitHub is said, and can be asked for again`() = runBlocking {
        updater.github = { "[]" }
        updater.redownloadNow()
        assertEquals(UpdateProblem.GONE, (updater.state.value as UpdateState.Failed).problem)
        updater.github = { feed(updater.current.toString()) }
        updater.retry()
        updater.settle("installing") { it is UpdateState.Installing }
        Unit
    }

    @Test fun `downloaded, it can be fetched afresh`() = runBlocking {
        updater.toInstalling(); updater.onConfirming(1); updater.onReturned()
        updater.redownloadNow()
        assertTrue(updater.state.value is UpdateState.Installing)
        assertEquals(2, updater.downloads.size)
    }

    @Test fun `a check can be cancelled at once, and its late answer changes nothing`() = runBlocking {
        val asked = CompletableDeferred<Unit>(); val answer = CompletableDeferred<Unit>()
        updater.github = { asked.complete(Unit); runBlocking { answer.await() }; feed("9.0.0-dev.1") }
        val check = launch(Dispatchers.Default) { updater.check() }
        asked.await()
        updater.cancel()
        assertEquals(UpdateState.Idle, updater.state.value)
        answer.complete(Unit); check.join()
        assertEquals(UpdateState.Idle, updater.state.value)
    }

    @Test fun `a download can be cancelled, leaves nothing behind, and can start again`() = runBlocking {
        updater.check()
        val begun = CompletableDeferred<Unit>(); val go = CompletableDeferred<Unit>()
        updater.during = { begun.complete(Unit); runBlocking { go.await() } }
        val work = launch(Dispatchers.Default) { updater.installNow() }
        begun.await()
        assertTrue(updater.state.value is UpdateState.Downloading)
        updater.cancel()
        assertTrue(updater.state.value is UpdateState.Available)
        go.complete(Unit); work.join()
        assertTrue("${updater.state.value}", updater.state.value is UpdateState.Available)
        assertTrue(!updater.apkFile().exists())
        updater.during = {}
        updater.installNow()
        assertTrue(updater.state.value is UpdateState.Installing)
    }

    @Test fun `an install Android never answers is offered again`() = runBlocking {
        updater.patience = 50
        updater.toInstalling()
        updater.settle("ready again") { it is UpdateState.Ready }
        Unit
    }

    @Test fun `a check that failed is only checked again, never installed unasked`() = runBlocking {
        updater.github = { throw IOException("offline") }
        updater.check()
        assertEquals(UpdateProblem.NETWORK, (updater.state.value as UpdateState.Failed).problem)
        updater.github = { feed("9.0.0-dev.1") }
        updater.retry()
        updater.settle("offered") { it is UpdateState.Available }
        assertEquals(emptyList<String>(), updater.downloads)
    }
}
