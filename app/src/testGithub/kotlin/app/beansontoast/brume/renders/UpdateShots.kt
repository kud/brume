package app.beansontoast.brume.renders

import androidx.compose.runtime.Composable
import app.beansontoast.brume.update.AppVersion
import app.beansontoast.brume.update.Update
import app.beansontoast.brume.update.ReleaseAsset
import app.beansontoast.brume.ui.UpdateContent
import app.beansontoast.brume.ui.UpdateActions
import app.beansontoast.brume.update.UpdateProblem
import app.beansontoast.brume.update.UpdateState
import kotlinx.coroutines.flow.map

/** The update page in each of its states, on an invented release. */
fun updateShots(framed: @Composable (Boolean, @Composable () -> Unit) -> Unit): List<Shot> {
    val update = Update(AppVersion(0, 9, 3, null), "v0.9.3", ReleaseAsset("brume-0.9.3.apk", "https://example.invalid/a.apk", null, 1L), ByteArray(32))
    val at = 1_768_900_000_000
    return listOf(
        Triple("never", UpdateState.Idle, null), Triple("checking", UpdateState.Checking, at), Triple("fine", UpdateState.UpToDate, at),
        Triple("available", UpdateState.Available(update), at), Triple("downloading", UpdateState.Downloading(update, 43), at),
        Triple("permission", UpdateState.NeedsPermission(update), at), Triple("ready", UpdateState.Ready(update), at), Triple("installing", UpdateState.Installing(update), at),
    ).map { (name, state, last) -> Shot("update-$name", false) { framed(false) { UpdateContent("0.9.2", state, null, last, UpdateActions(), {}, waited = true) } } } +
        UpdateProblem.entries.map { p -> Shot("update-failed-${p.name.lowercase()}", true) { framed(true) { UpdateContent("0.9.2", UpdateState.Failed(p, update), null, at, UpdateActions(), {}) } } } +
        // As it is after a restart: the build found is known, nothing is held yet.
        Shot("update-known", false) { framed(false) { UpdateContent("0.9.2", UpdateState.Idle, update.version, at, UpdateActions(), {}) } }
}
