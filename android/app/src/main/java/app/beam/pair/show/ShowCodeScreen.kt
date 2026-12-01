package app.beam.pair.show

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTopBar
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/**
 * Pairing a phone from this side: show this phone's [code] (null while it is being made) for
 * the other phone to scan. [onBack] goes back to scanning.
 */
@Composable
fun ShowCodeScreen(code: String?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = BeamTheme.colors
    Column(modifier.fillMaxSize().background(colors.paper)) {
        BeamTopBar(
            title = stringResource(R.string.pair_title),
            navIcon = BeamIcons.Back,
            navLabel = stringResource(R.string.action_back),
            onNav = onBack,
            step = stringResource(R.string.pair_step, 1, 2)
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Eyebrow(stringResource(R.string.show_eyebrow), color = colors.laserText)
            Text(
                stringResource(R.string.show_headline),
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                stringResource(R.string.show_body),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.text2
            )
            Box(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (code == null) {
                    Text(
                        stringResource(R.string.show_making),
                        style = BeamTheme.type.readout,
                        color = colors.muted
                    )
                } else {
                    QrImage(
                        code,
                        description = stringResource(R.string.show_qr),
                        modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                    )
                }
            }
            Text(
                stringResource(R.string.show_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
    }
}
