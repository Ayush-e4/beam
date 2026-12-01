package app.beam.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.beam.core.app.Destination
import app.beam.core.clipboard.FileSharing

/**
 * Sending files from the app: returns what to call with a device's ID, which lets the person
 * pick files, then sends them to that device as it was listed when chosen (while the picker
 * shows, Beam is off screen, so nearby phones briefly drop off the list).
 */
@Composable
fun rememberSendFiles(destinations: List<Destination>): (String) -> Unit {
    val context = LocalContext.current
    val current by rememberUpdatedState(destinations)
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    var chosen by remember { mutableStateOf<Destination?>(null) }
    val pick = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        val to = chosen ?: current.firstOrNull { it.deviceId == chosenId }
        chosen = null
        chosenId = null
        if (to != null && uris.isNotEmpty()) FileSharing.sendAndTell(context, uris, to) {}
    }
    return { id ->
        current.firstOrNull { it.deviceId == id }?.let { to ->
            chosen = to
            chosenId = id
            pick.launch(arrayOf("*/*"))
        }
    }
}
