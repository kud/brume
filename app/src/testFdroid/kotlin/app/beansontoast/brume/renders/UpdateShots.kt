package app.beansontoast.brume.renders

import androidx.compose.runtime.Composable

/** The fdroid build has no updater: nothing to draw. */
fun updateShots(framed: @Composable (Boolean, @Composable () -> Unit) -> Unit): List<Shot> = emptyList()
