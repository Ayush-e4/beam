package app.beam.clipboard

import app.beam.core.clipboard.ClipboardRead
import app.beam.core.clipboard.SendResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where sending this phone's clipboard is. */
sealed interface SendState {
    /** Not sent from this screen yet. */
    data object Idle : SendState

    data object Sending : SendState

    /** Sent, or not, as [result] says. */
    data class Done(val result: SendResult) : SendState
}

/**
 * The "Send this phone's clipboard" button: [send] reads the clipboard with [read] (Beam's
 * window has focus while the button is on screen, so Android lets it) and sends it to every
 * linked device with [deliver]. One send at a time.
 */
class ClipboardSend(
    private val scope: CoroutineScope,
    private val read: suspend () -> ClipboardRead,
    private val deliver: suspend (ClipboardRead) -> SendResult
) {
    private val current = MutableStateFlow<SendState>(SendState.Idle)

    val state: StateFlow<SendState> = current.asStateFlow()

    fun send() {
        if (current.value == SendState.Sending) return
        current.value = SendState.Sending
        scope.launch { current.value = SendState.Done(deliver(read())) }
    }
}
