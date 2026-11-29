package app.beam.pair.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/** A sheet that explains pairing in three steps, and why it is safe. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HowPairingWorks(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = BeamTheme.colors.paper) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Eyebrow(stringResource(R.string.how_eyebrow), color = BeamTheme.colors.laserText)
            Text(
                stringResource(R.string.how_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
            listOf(R.string.how_step_1, R.string.how_step_2, R.string.how_step_3)
                .forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            "0${index + 1}",
                            style = BeamTheme.type.readout,
                            color = BeamTheme.colors.laserText
                        )
                        Text(stringResource(step), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            Text(
                stringResource(R.string.how_private),
                style = MaterialTheme.typography.bodySmall,
                color = BeamTheme.colors.muted
            )
        }
    }
}
