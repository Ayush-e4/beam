package app.beam.transfers

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.history.HistoryEntry
import app.beam.core.history.Outcome
import app.beam.core.transfers.Direction
import app.beam.core.transfers.TransferStatus
import app.beam.ui.components.BeamTextButton
import app.beam.ui.theme.BeamTheme
import app.beam.util.formatBytes

/** A transfer under way: what, which way, how far, and a way to stop it. */
@Composable
internal fun RunningRow(transfer: TransferStatus, onCancel: (Long) -> Unit) {
    val colors = BeamTheme.colors
    val fraction = if (transfer.bytesTotal > 0) {
        (transfer.bytesDone.toFloat() / transfer.bytesTotal).coerceIn(0f, 1f)
    } else {
        null
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(transfer.title, style = MaterialTheme.typography.titleMedium)
                val way = if (transfer.direction == Direction.SENDING) {
                    R.string.transfers_sending
                } else {
                    R.string.transfers_receiving
                }
                val done = fraction?.let { " · ${(it * PERCENT).toInt()}%" }.orEmpty()
                Text(
                    stringResource(way) + done,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.laserText
                )
            }
            BeamTextButton(
                stringResource(R.string.transfers_cancel),
                onClick = { onCancel(transfer.id) },
                danger = true
            )
        }
        if (fraction == null) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                color = colors.laser
            )
        } else {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                color = colors.laser,
                trackColor = colors.sunken
            )
        }
    }
}

/** A past transfer: what, with whom, how it ended, its size and when. */
@Composable
internal fun HistoryRow(entry: HistoryEntry, nowMillis: Long, onOpenDownloads: () -> Unit) {
    val colors = BeamTheme.colors
    val received = entry.direction == Direction.RECEIVING
    val openable = received && entry.outcome == Outcome.DONE
    val who = entry.deviceName ?: stringResource(R.string.transfers_unknown_device)
    val with = stringResource(if (received) R.string.transfers_from else R.string.transfers_to, who)
    val size = formatBytes(entry.totalBytes)
    val time = DateUtils.getRelativeTimeSpanString(
        entry.atMillis,
        nowMillis,
        DateUtils.MINUTE_IN_MILLIS
    )
    val good = entry.outcome == Outcome.DONE
    Column(
        Modifier.fillMaxWidth()
            .clickable(enabled = openable, role = Role.Button, onClick = onOpenDownloads)
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(entry.title, style = MaterialTheme.typography.titleMedium)
        Text(
            "$with · $size · $time",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
        Text(
            stringResource(outcomeOf(entry.outcome, received)),
            style = MaterialTheme.typography.bodySmall,
            color = if (good) colors.laserText else colors.text2
        )
    }
}

@StringRes
internal fun outcomeOf(outcome: Outcome, received: Boolean): Int = when (outcome) {
    Outcome.DONE -> if (received) R.string.outcome_saved else R.string.outcome_delivered
    Outcome.DECLINED -> if (received) R.string.outcome_you_declined else R.string.outcome_declined
    Outcome.FAILED -> R.string.outcome_failed
    Outcome.CANCELLED -> R.string.outcome_cancelled
    Outcome.INTERRUPTED ->
        if (received) R.string.outcome_interrupted else R.string.outcome_interrupted_send
    Outcome.NOT_DELIVERED -> R.string.outcome_not_delivered
}

private const val PERCENT = 100
