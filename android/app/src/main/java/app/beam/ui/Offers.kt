package app.beam.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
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

/**
 * Asks once to show notifications (Android 13+) when a device is first [linked]: offers made
 * while Beam is closed ask there.
 */
@Composable
fun AskToNotifyOnceLinked(linked: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(linked) {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val granted = ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
        if (linked && !asked && !granted) {
            asked = true
            ask.launch(permission)
        }
    }
}

private val PendingOffer.size: Long get() = summary.totalBytes.toLong()

private val NoOffers = MutableStateFlow(emptyList<PendingOffer>())
