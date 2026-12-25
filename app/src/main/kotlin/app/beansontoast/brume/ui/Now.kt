package app.beansontoast.brume.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/**
 * The time on the wall, read again when Brume comes back to the screen and at each new minute while
 * it is there. Android keeps an app alive for days: a date read once at launch would leave the
 * journal on yesterday.
 */
@Composable
internal fun rememberNow(clock: () -> LocalDateTime = LocalDateTime::now): State<LocalDateTime> {
    val owner = LocalLifecycleOwner.current
    return produceState(clock(), owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = clock()
                delay((60 - value.second) * 1_000L)
            }
        }
    }
}
