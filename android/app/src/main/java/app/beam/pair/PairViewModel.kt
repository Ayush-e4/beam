package app.beam.pair

import android.app.Application
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.beam.core.app.Beam
import app.beam.core.app.Signaling
import app.beam.core.clipboard.BrowserLinking

/** Pairing with a computer or phone, kept across rotations. [begin] when the pairing screen opens. */
class PairViewModel(application: Application) : AndroidViewModel(application) {
    private val beam = Beam.get(application)

    val flow = PairFlow(
        scope = viewModelScope,
        linker = {
            val parts = beam.parts()
            EngineLinker(
                BrowserLinking(parts.engine, parts.clipLinks, parts.trusted, Signaling.URL),
                parts.phonePairing()
            )
        },
        phoneName = phoneName(application),
        available = Signaling.available
    )

    /** A fresh start, each time the pairing screen opens. */
    fun begin() {
        beam.retry() // if Beam failed to start, this is a good moment to try again
        flow.restart()
    }

    /** Leaving pairing: stop serving the device if it hasn't been trusted. */
    fun end() = flow.close()

    override fun onCleared() = flow.close()
}

/** The name the person gave this phone in Android's settings ("Galaxy S21 FE"). */
fun phoneName(context: Context): String =
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        ?.takeIf { it.isNotBlank() }
        ?: Build.MODEL
