package app.beam.transfers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.history.HistoryEntry
import app.beam.core.history.Outcome
import app.beam.core.transfers.Direction
import app.beam.core.transfers.Problem
import app.beam.core.transfers.TransferState
import app.beam.core.transfers.TransferStatus
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.BeamTopBar
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/**
 * Transfers: the ones [running] now, each of which can be stopped, the ones that [failed]
 * since Beam opened, each with why and what to do (until dismissed), then the [history] of
 * what was sent and received, newest first. A null [history] couldn't be read; clearing it
 * still works. Received files that were saved open the Downloads app.
 */
@Composable
fun TransfersScreen(
    running: List<TransferStatus>,
    history: List<HistoryEntry>?,
    nowMillis: Long,
    onCancel: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onBack: () -> Unit,
    failed: List<TransferStatus> = emptyList(),
    onDismissFailed: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val colors = BeamTheme.colors
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        BeamTopBar(
            title = stringResource(R.string.transfers_title),
            navIcon = BeamIcons.Back,
            navLabel = stringResource(R.string.action_back),
            onNav = onBack
        )
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            if (running.isNotEmpty()) {
                item { Section(R.string.transfers_now) }
                items(running, key = { "now-${it.id}" }) { RunningRow(it, onCancel) }
            }
            if (failed.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Section(R.string.transfers_failed, Modifier.weight(1f))
                        BeamTextButton(stringResource(R.string.transfers_dismiss), onDismissFailed)
                    }
                }
                items(failed, key = { "failed-${it.id}" }) { FailedRow(it) }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Section(R.string.transfers_history, Modifier.weight(1f))
                    if (history != emptyList<HistoryEntry>()) {
                        BeamTextButton(stringResource(R.string.transfers_clear), onClearHistory)
                    }
                }
            }
            when {
                history == null -> item { Note(R.string.transfers_unreadable) }
                history.isEmpty() -> item { Note(R.string.transfers_empty) }
                else -> items(history, key = { "${it.direction}-${it.transferId}" }) { entry ->
                    HistoryRow(entry, nowMillis, onOpenDownloads)
                    HorizontalDivider(color = colors.hairline)
                }
            }
        }
    }
}

@Composable
private fun Section(title: Int, modifier: Modifier = Modifier) {
    Eyebrow(stringResource(title), modifier.padding(vertical = 8.dp).semantics { heading() })
}

@Composable
private fun Note(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = BeamTheme.colors.text2,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Preview(showBackground = true)
@Composable
private fun TransfersScreenPreview() {
    val now = 1_800_000_000_000L
    BeamTheme {
        TransfersScreen(
            running = listOf(
                TransferStatus(1, Direction.SENDING, "12 files", 40, 100, TransferState.Running)
            ),
            history = listOf(
                HistoryEntry(
                    "t1", Direction.RECEIVING, "d", "Pixel 9", "photo.jpg", emptyList(), 1,
                    2_400_000, Outcome.DONE, null, now - 300_000
                )
            ),
            nowMillis = now,
            onCancel = {},
            onClearHistory = {},
            onOpenDownloads = {},
            onBack = {},
            failed = listOf(
                TransferStatus(
                    2,
                    Direction.SENDING,
                    "trip.mp4",
                    0,
                    900_000_000,
                    TransferState.Failed("no answer", Problem.NETWORK_BLOCKS_DEVICES)
                )
            )
        )
    }
}
