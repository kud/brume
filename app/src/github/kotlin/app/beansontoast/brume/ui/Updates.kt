package app.beansontoast.brume.ui

import app.beansontoast.brume.update.AppVersion
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beansontoast.brume.R
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.SecondaryAction
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.update.UpdateCue
import app.beansontoast.brume.update.UpdateProblem
import app.beansontoast.brume.update.UpdateState
import app.beansontoast.brume.update.Updater
import app.beansontoast.design.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * The github build's updater in the settings (docs/updates.md): a row that says where things stand,
 * and a page that always offers a next step. The work belongs to the [Updater], so leaving the page
 * never stops a download.
 */

/**
 * The automatic check, 3 s after Brume comes up: at most every 15 minutes on a dev build, daily on a
 * final one. It downloads nothing and opens nothing: a build found marks the settings.
 */
@Composable
internal fun UpdatesOnOpen() {
    val context = LocalContext.current
    val updater = remember { Updater.forContext(context) }
    val scope = rememberCoroutineScope()
    LifecycleStartEffect(updater) {
        val job = scope.launch { delay(ANNOUNCE_DELAY_MS); updater.checkIfDue() }
        onStopOrDispose { job.cancel() }
    }
}

private const val ANNOUNCE_DELAY_MS = 3_000L

/** A newer build waits, and « Later » hasn't been said to it. */
@Composable
internal fun updateWaiting(): Boolean {
    val context = LocalContext.current
    val cue by remember { Updater.forContext(context) }.cue.collectAsStateWithLifecycle()
    return cue == UpdateCue.NOTICE
}

/** The row of the settings: up to date and since when, or what waits. */
@Composable
internal fun UpdateRow(onOpen: () -> Unit) {
    val context = LocalContext.current
    val updater = remember { Updater.forContext(context) }
    val state by updater.state.collectAsStateWithLifecycle()
    val found by updater.found.collectAsStateWithLifecycle()
    val last by updater.lastCheck.collectAsStateWithLifecycle()
    EntryRow(stringResource(R.string.update_row), updateRowWords(state, found.takeIf { it != null && it > updater.current }, last), onOpen)
}

@Composable
internal fun updateRowWords(state: UpdateState, found: AppVersion?, last: Long?): String = when {
    state == UpdateState.Idle || state == UpdateState.UpToDate || state == UpdateState.Checking -> when {
        found != null -> stringResource(R.string.update_ready, found.toString())
        last != null -> stringResource(R.string.update_row_fine, moment(last))
        else -> stringResource(R.string.update_never)
    }
    else -> statusText(state)
}

class UpdateActions(
    val check: () -> Unit = {}, val cancel: () -> Unit = {}, val install: () -> Unit = {}, val again: () -> Unit = {},
    val allow: () -> Unit = {}, val retry: () -> Unit = {}, val later: () -> Unit = {}, val releases: () -> Unit = {},
)

@Composable
internal fun UpdatePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val updater = remember { Updater.forContext(context) }
    val scope = rememberCoroutineScope()
    val state by updater.state.collectAsStateWithLifecycle()
    val found by updater.found.collectAsStateWithLifecycle()
    val last by updater.lastCheck.collectAsStateWithLifecycle()
    // Back from Android's own confirmation, answered or not, or from its page about unknown apps.
    LifecycleResumeEffect(updater) { updater.onReturned(); updater.resumeAfterPermission(); onPauseOrDispose { } }
    fun go(intent: Intent) { try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {} }
    UpdateContent(updater.current.toString(), state, found.takeIf { it != null && it > updater.current }, last, UpdateActions(
        check = { scope.launch { updater.check() } }, cancel = updater::cancel, install = updater::startInstall, again = updater::redownload,
        allow = { go(updater.permissionIntent()) }, retry = updater::retry, later = { updater.later(); onBack() },
        releases = { go(Intent(Intent.ACTION_VIEW, Uri.parse(updater.releasesPage))) },
    ), onBack)
}

/** The page without its updater, so a test or a render can show every state. [waited]: the check has lasted long enough to be said. */
@Composable
internal fun UpdateContent(installed: String, state: UpdateState, found: AppVersion?, last: Long?, act: UpdateActions, onBack: () -> Unit, waited: Boolean = false) {
    val muted = LocalTokens.current.muted
    // A quick answer shows no waiting at all.
    var slow by remember { mutableStateOf(waited) }
    LaunchedEffect(state) { if (state == UpdateState.Checking) { delay(400); slow = true } else slow = waited }
    val known = found != null && (state == UpdateState.Idle || state == UpdateState.UpToDate)
    val text = when {
        known -> stringResource(R.string.update_ready, found.toString())
        state == UpdateState.Idle && last == null || state == UpdateState.Checking && !slow -> stringResource(if (last == null) R.string.update_never else R.string.update_up_to_date)
        state == UpdateState.Idle -> stringResource(R.string.update_up_to_date)
        else -> statusText(state)
    }
    val spoken = if (state is UpdateState.Downloading && state.percent != null) stringResource(R.string.update_downloading_spoken, state.update.version.toString(), state.percent / 10 * 10) else text
    Page(stringResource(R.string.update_row), onBack) {
        Text(stringResource(R.string.update_installed, installed), style = Type.label.tabular(), color = muted)
        // TalkBack says each step as it comes, the download in tens.
        Text(text, Modifier.clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = spoken }, style = Type.sheet.tabular())
        if (state is UpdateState.Downloading) Progress(state.percent)
        val note = when (state) {
            is UpdateState.NeedsPermission -> stringResource(R.string.update_note_permission)
            is UpdateState.Available, is UpdateState.Ready, is UpdateState.Installing -> stringResource(R.string.update_note_confirm)
            is UpdateState.Downloading -> stringResource(R.string.update_note_leave)
            is UpdateState.Failed -> stringResource(R.string.update_note_still, installed)
            else -> if (known) stringResource(R.string.update_note_confirm) else last?.let { stringResource(R.string.update_checked, moment(it)) }
        }
        if (note != null) Text(note, style = Type.label.tabular(), color = muted)
        EntryRow(stringResource(R.string.update_releases), stringResource(R.string.update_releases_line), act.releases)
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.update_privacy), style = Type.small, color = muted)
        when (state) {
            is UpdateState.Available, is UpdateState.NeedsPermission, is UpdateState.Failed -> SecondaryAction(stringResource(R.string.update_later), act.later)
            is UpdateState.Ready -> SecondaryAction(stringResource(R.string.update_again), act.again)
            UpdateState.Idle, UpdateState.UpToDate -> if (!known && last != null) SecondaryAction(stringResource(R.string.update_again), act.again)
            else -> Unit
        }
    }
    when (state) {
        UpdateState.Idle, UpdateState.UpToDate -> if (known) PrimaryAction(stringResource(R.string.update_download), act.install) else PrimaryAction(stringResource(R.string.update_check), act.check)
        UpdateState.Checking -> if (slow) PrimaryAction(stringResource(R.string.update_cancel), act.cancel) else PrimaryAction(stringResource(R.string.update_check), {})
        is UpdateState.Downloading -> PrimaryAction(stringResource(R.string.update_cancel), act.cancel)
        is UpdateState.Available -> PrimaryAction(stringResource(R.string.update_download), act.install)
        is UpdateState.NeedsPermission -> PrimaryAction(stringResource(R.string.update_allow), act.allow)
        is UpdateState.Ready -> PrimaryAction(stringResource(R.string.update_install), act.install)
        is UpdateState.Failed -> PrimaryAction(stringResource(R.string.update_try_again), act.retry)
        is UpdateState.Installing -> Unit
    }
}

/** How much is here. With no size known it stays empty: the words above say it is under way. */
@Composable
private fun Progress(percent: Int?) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).border(2.dp, t.line, RoundedCornerShape(8.dp))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth((percent ?: 0) / 100f).background(t.blue))
    }
}

/** « 22:40 » today, « 3 March at 22:40 » before. */
@Composable
private fun moment(at: Long): String {
    val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    val hour = clock(time.hour * 60 + time.minute)
    return if (time.toLocalDate() == LocalDate.now()) hour else stringResource(R.string.day_and_hour, time.toLocalDate().said("d MMMM"), hour)
}

/** The sentence for [state]. A failure says only what happened: the page adds that the installed version still works. */
@Composable
internal fun statusText(state: UpdateState): String = when (state) {
    UpdateState.Idle, UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
    UpdateState.Checking -> stringResource(R.string.update_checking)
    is UpdateState.Available -> stringResource(R.string.update_ready, state.update.version.toString())
    is UpdateState.Downloading -> state.percent?.let { stringResource(R.string.update_downloading_percent, state.update.version.toString(), it) }
        ?: stringResource(R.string.update_downloading, state.update.version.toString())
    is UpdateState.NeedsPermission -> stringResource(R.string.update_needs_permission)
    is UpdateState.Ready -> stringResource(R.string.update_downloaded, state.update.version.toString())
    is UpdateState.Installing -> stringResource(R.string.update_installing, state.update.version.toString())
    is UpdateState.Failed -> stringResource(failureText(state.problem))
}

internal fun failureText(problem: UpdateProblem): Int = when (problem) {
    UpdateProblem.NETWORK -> R.string.update_fail_network
    UpdateProblem.RATE_LIMITED -> R.string.update_fail_rate_limited
    UpdateProblem.GITHUB_ERROR -> R.string.update_fail_github
    UpdateProblem.FEED -> R.string.update_fail_feed
    UpdateProblem.DOWNLOAD -> R.string.update_fail_download
    UpdateProblem.DIGEST -> R.string.update_fail_digest
    UpdateProblem.PACKAGE -> R.string.update_fail_package
    UpdateProblem.INSTALL -> R.string.update_fail_install
    UpdateProblem.GONE -> R.string.update_fail_gone
}
