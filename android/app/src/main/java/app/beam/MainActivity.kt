package app.beam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beam.core.app.Beam
import app.beam.ui.HomeScreen
import app.beam.ui.theme.BeamTheme
import app.beam.ui.toEngineStatus

/** Single activity hosting the Compose UI. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val beam = Beam.get(this)
        setContent {
            val state by beam.state.collectAsStateWithLifecycle()
            BeamTheme {
                HomeScreen(status = state.toEngineStatus(), onRetry = beam::retry)
            }
        }
    }
}
