package app.beam.clipboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.beam.R
import app.beam.core.ClipKind
import app.beam.core.clipboard.LinkedDevice
import app.beam.core.clipboard.RecentClip
import app.beam.core.clipboard.SendResult
import app.beam.core.clipboard.message
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamButtonKind
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTopBar
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/** [ClipboardScreen] for this phone's clipboard links. */
@Composable
fun ClipboardRoute(onBack: () -> Unit, model: ClipboardViewModel = viewModel()) {
    val linked by model.linked.collectAsStateWithLifecycle()
    val recent by model.recent.collectAsStateWithLifecycle()
    val sending by model.sending.collectAsStateWithLifecycle()
    ClipboardScreen(
        linked = linked,
        recent = recent,
        sending = sending,
        nowMillis = System.currentTimeMillis(),
        onSend = model::send,
        onDisconnect = model::disconnect,
        onBack = onBack
    )
}

/**
 * The clipboard: the devices [linked] with this phone, each of which can be disconnected, the
 * button that sends this phone's clipboard to them, and what they copied [recent]ly.
 */
@Composable
fun ClipboardScreen(
    linked: List<LinkedDevice>,
    recent: List<RecentClip>,
    sending: SendState,
    nowMillis: Long,
    onSend: () -> Unit,
    onDisconnect: (LinkedDevice) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = BeamTheme.colors
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        BeamTopBar(
            title = stringResource(R.string.clipboard_title),
            navIcon = BeamIcons.Back,
            navLabel = stringResource(R.string.action_back),
            onNav = onBack
        )
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            item { Section(R.string.clipboard_linked) }
            if (linked.isEmpty()) {
                item { Note(stringResource(R.string.clipboard_none_linked)) }
            } else {
                items(linked, key = { "linked-${it.id}" }) { device ->
                    LinkedRow(device, onDisconnect)
                    HorizontalDivider(color = colors.hairline)
                }
            }
            item { SendBlock(linked.isNotEmpty(), sending, onSend) }
            item { Section(R.string.clipboard_arrived, Modifier.padding(top = 16.dp)) }
            if (recent.isEmpty()) {
                item { Note(stringResource(R.string.clipboard_arrived_empty)) }
            } else {
                items(recent) { clip ->
                    ArrivalRow(clip, nowMillis)
                    HorizontalDivider(color = colors.hairline)
                }
            }
        }
    }
}

@Composable
private fun SendBlock(anyLinked: Boolean, sending: SendState, onSend: () -> Unit) {
    val busy = sending == SendState.Sending
    Column(Modifier.padding(top = 20.dp)) {
        BeamButton(
            text = stringResource(
                if (busy) R.string.clipboard_sending else R.string.clipboard_send
            ),
            onClick = onSend,
            kind = BeamButtonKind.Laser,
            enabled = anyLinked && !busy,
            modifier = Modifier.fillMaxWidth()
        )
        val result = (sending as? SendState.Done)?.result
        Text(
            text = stringResource(result?.message() ?: R.string.clipboard_send_hint),
            style = MaterialTheme.typography.bodySmall,
            color = if (result != null && isProblem(result)) {
                BeamTheme.colors.danger
            } else {
                BeamTheme.colors.muted
            },
            modifier = Modifier.padding(top = 8.dp).semantics {
                liveRegion = LiveRegionMode.Polite
            }
        )
    }
}

@Composable
private fun Section(title: Int, modifier: Modifier = Modifier) {
    Eyebrow(stringResource(title), modifier.padding(vertical = 8.dp).semantics { heading() })
}

@Composable
internal fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = BeamTheme.colors.text2,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

/** Whether [result] means the clipboard didn't go and the person may need to act. */
internal fun isProblem(result: SendResult): Boolean = when (result) {
    SendResult.SENT, SendResult.ALREADY_THERE -> false
    else -> true
}

@Preview(showBackground = true)
@Composable
private fun ClipboardScreenPreview() {
    val now = 1_800_000_000_000L
    BeamTheme {
        ClipboardScreen(
            linked = listOf(LinkedDevice(1, "Chrome on MacBook", ByteArray(32))),
            recent = listOf(
                RecentClip("Chrome on MacBook", ClipKind.LINK, "https://beam.app", false, now),
                RecentClip("Chrome on MacBook", ClipKind.CODE, null, true, now - 120_000)
            ),
            sending = SendState.Done(SendResult.SENT),
            nowMillis = now,
            onSend = {},
            onDisconnect = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ClipboardScreenEmptyPreview() {
    BeamTheme {
        ClipboardScreen(
            linked = emptyList(),
            recent = emptyList(),
            sending = SendState.Idle,
            nowMillis = 0L,
            onSend = {},
            onDisconnect = {},
            onBack = {}
        )
    }
}
