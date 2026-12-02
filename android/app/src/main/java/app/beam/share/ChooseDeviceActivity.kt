package app.beam.share

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beam.MainActivity
import app.beam.core.app.Beam
import app.beam.core.app.StartupState
import app.beam.core.app.destinations
import app.beam.core.clipboard.ChooseDevice
import app.beam.core.clipboard.FileSharing
import app.beam.ui.askOnScreenWhileStarted
import app.beam.ui.row
import app.beam.ui.theme.BeamTheme
import kotlinx.coroutines.flow.flowOf

/**
 * Asks which device files shared with Beam go to ([ChooseDevice] opens it). While it shows,
 * Beam is on screen, so it finds nearby phones; it stays until Beam has opened the files, as
 * only while it does may Beam read them.
 */
class ChooseDeviceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val files = ChooseDevice.files(intent)
        if (files.isEmpty()) {
            finish()
            return
        }
        askOnScreenWhileStarted()
        val beam = Beam.get(this)
        setContent {
            val state by beam.state.collectAsStateWithLifecycle()
            val parts = (state as? StartupState.Ready)?.value
            val listed by remember(parts) { parts?.destinations() ?: flowOf(null) }
                .collectAsStateWithLifecycle(null)
            val destinations = listed.orEmpty()
            var sending by rememberSaveable { mutableStateOf(false) }
            BeamTheme {
                ChooseDeviceSheet(
                    files = files.size,
                    rows = destinations.map { it.row() },
                    sending = sending,
                    onChoose = { id ->
                        destinations.firstOrNull { it.deviceId == id }?.let { to ->
                            sending = true
                            FileSharing.sendAndTell(this, files, to) { finish() }
                        }
                    },
                    onOpenBeam = {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    },
                    onCancel = ::finish,
                    started = state.sheetStartup(listed = listed != null)
                )
            }
        }
    }
}
