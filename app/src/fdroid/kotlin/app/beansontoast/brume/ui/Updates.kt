package app.beansontoast.brume.ui

import androidx.compose.runtime.Composable

// The fdroid build has no updater and no network at all (docs/updates.md): F-Droid updates it.
// These stand in for the github build's versions in src/github, and draw nothing.

@Composable
internal fun UpdatesOnOpen() = Unit

@Composable
internal fun updateWaiting(): Boolean = false

@Composable
internal fun UpdateRow(onOpen: () -> Unit) = Unit

@Composable
internal fun UpdatePage(onBack: () -> Unit) = Unit
