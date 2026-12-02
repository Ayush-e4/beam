package app.beam.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.beam.core.app.BeamParts
import app.beam.core.app.OnScreen
import app.beam.core.transfers.PendingOffer
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** While this activity is on screen, offers ask here instead of in a notification. */
fun ComponentActivity.askOnScreenWhileStarted() {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            val held = OnScreen.app.hold()
            try {
                awaitCancellation()
            } finally {
                held.close()
            }
        }
    }
}

/** The offers waiting for an answer, oldest first, as the prompt shows them. */
@Composable
fun waitingOffers(parts: BeamParts?): List<OfferCard> {
    val context = LocalContext.current
    val waiting by (parts?.receiving?.offers ?: NoOffers).collectAsStateWithLifecycle()
    return remember(waiting) {
        waiting.map { OfferCard(it.id, it.sender, it.title(context), it.size) }
    }
}

private val PendingOffer.size: Long get() = summary.totalBytes.toLong()

private val NoOffers = MutableStateFlow(emptyList<PendingOffer>())
