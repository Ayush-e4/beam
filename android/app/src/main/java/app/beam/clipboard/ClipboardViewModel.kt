package app.beam.clipboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.beam.core.clipboard.ClipLinks
import app.beam.core.clipboard.LinkedDevice
import app.beam.core.clipboard.PhoneClipboard
import app.beam.core.clipboard.RecentClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** The clipboard screen's links, arrivals and send button, kept across rotations. */
class ClipboardViewModel(application: Application) : AndroidViewModel(application) {
    private val links = ClipLinks.get(application)
    private val clipboard = PhoneClipboard(application)

    /** The devices linked right now. */
    val linked: StateFlow<List<LinkedDevice>> = links.linked

    /** What they copied while Beam runs, newest first. */
    val recent: StateFlow<List<RecentClip>> = links.recent

    private val sender = ClipboardSend(
        viewModelScope,
        read = { withContext(Dispatchers.IO) { clipboard.read() } },
        deliver = links::send
    )

    val sending: StateFlow<SendState> = sender.state

    /** Sends what is on this phone's clipboard to every linked device. */
    fun send() = sender.send()

    /** Ends the link with [device]; what it copies no longer lands here. */
    fun disconnect(device: LinkedDevice) = links.disconnect(device)
}
