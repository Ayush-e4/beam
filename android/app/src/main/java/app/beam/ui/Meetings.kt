package app.beam.ui

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.beam.core.app.Beam
import app.beam.core.app.BeamParts
import app.beam.core.clipboard.BrowserMeetings
import app.beam.core.trust.TrustedDevices
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * While this activity is on screen, the phone waits for its trusted browsers, so a computer
 * that opens Beam links again without a code (the decision in #117: only while Beam is open,
 * or for a while after the tile is tapped).
 */
fun ComponentActivity.meetTrustedBrowsersWhileStarted(beam: Beam) {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            val meetings = meetingsOf(beam) ?: return@repeatOnLifecycle
            val held = meetings.hold()
            try {
                awaitCancellation()
            } finally {
                held.close()
            }
        }
    }
}

/** A browser was just trusted: wait for it too from now on. */
fun ComponentActivity.meetNewlyTrustedBrowser(beam: Beam) {
    lifecycleScope.launch { meetingsOf(beam)?.restart() }
}

/**
 * The trusted computer the phone is looking for, while it waits for its browsers and none is
 * linked: the one paired last. Read again when [refresh] changes, as after pairing.
 */
@Composable
fun searchingFor(parts: BeamParts?, linkedCount: Int, refresh: Any): String? {
    val waiting by (parts?.meetings?.waiting ?: NotWaiting).collectAsStateWithLifecycle()
    val newest by produceState<String?>(null, parts, refresh) {
        value = parts?.let { newestBrowser(it.trusted) }
    }
    return newest.takeIf { waiting && linkedCount == 0 }
}

private suspend fun meetingsOf(beam: Beam): BrowserMeetings? = try {
    beam.parts().meetings
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    // Home shows why Beam didn't start; there is nothing to wait with until it does.
    Log.w(TAG, "Beam didn't start, so it isn't waiting for browsers", e)
    null
}

private suspend fun newestBrowser(trusted: TrustedDevices): String? = withContext(Dispatchers.IO) {
    try {
        trusted.browsers().firstOrNull()?.name
    } catch (e: IOException) {
        Log.w(TAG, "trusted devices unreadable", e)
        null
    }
}

private val NotWaiting = MutableStateFlow(false)
private const val TAG = "BeamMeetings"
