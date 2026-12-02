package app.beam.transfers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.transfers.Direction
import app.beam.core.transfers.TransferStatus
import app.beam.ui.theme.BeamTheme

/** A transfer that didn't go through: what, which way, why, and what to do about it. */
@Composable
internal fun FailedRow(transfer: TransferStatus) {
    val colors = BeamTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(transfer.title, style = MaterialTheme.typography.titleMedium)
        val way = if (transfer.direction == Direction.SENDING) {
            R.string.transfers_send_failed
        } else {
            R.string.transfers_receive_failed
        }
        Text(stringResource(way), style = MaterialTheme.typography.bodySmall, color = colors.danger)
        Text(
            stringResource(explanationOf(transfer)),
            style = MaterialTheme.typography.bodySmall,
            color = colors.text2
        )
        if (continuesLater(transfer)) {
            Text(
                stringResource(R.string.transfers_continues),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
        }
    }
}
