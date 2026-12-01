package app.beam.core.app

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Whether one of Beam's screens is showing. A screen [hold]s it while started, so what needs
 * the person (an offer of files) asks on that screen rather than in a notification.
 */
class OnScreen {
    private val holders = MutableStateFlow(0)

    /** True while any screen holds it. */
    val showing: Flow<Boolean> = holders.map { it > 0 }.distinctUntilChanged()

    /** Marks a screen as showing until the returned handle is closed (closing twice is fine). */
    fun hold(): AutoCloseable {
        holders.update { it + 1 }
        val closed = AtomicBoolean(false)
        return AutoCloseable { if (closed.compareAndSet(false, true)) holders.update { it - 1 } }
    }

    companion object {
        /** This process's screens. */
        val app = OnScreen()
    }
}
