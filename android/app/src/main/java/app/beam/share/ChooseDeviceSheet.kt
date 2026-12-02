package app.beam.share

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.DeviceReach
import app.beam.ui.DeviceRow
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.Eyebrow
import app.beam.ui.statusOf
import app.beam.ui.theme.BeamTheme

/**
 * Where shared files go: a sheet over the app that shared them, listing the trusted devices.
 * Reachable ones can be chosen; while [sending], Beam opens the files and nothing can be.
 * Until Beam has [started], the list isn't known; if it couldn't start, the sheet says so.
 */
@Composable
fun ChooseDeviceSheet(
    files: Int,
    rows: List<DeviceRow>,
    sending: Boolean,
    onChoose: (String) -> Unit,
    onOpenBeam: () -> Unit,
    onCancel: () -> Unit,
    started: SheetStartup = SheetStartup.READY
) {
    val colors = BeamTheme.colors
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Spacer(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA))
                .clickable(enabled = !sending, onClick = onCancel)
        )
        Column(
            Modifier.fillMaxWidth()
                .background(colors.paper, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .pointerInput(Unit) { detectTapGestures() } // taps here stay on the sheet
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Eyebrow(stringResource(R.string.choose_eyebrow), color = colors.laserText)
            Text(
                pluralStringResource(R.plurals.choose_headline, files, files),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            when {
                sending -> Waiting(R.string.choose_opening)
                started == SheetStartup.STARTING -> Waiting(R.string.choose_starting)
                started == SheetStartup.FAILED -> OpenBeam(R.string.choose_failed, onOpenBeam)
                rows.isEmpty() -> OpenBeam(R.string.choose_no_devices, onOpenBeam)
                else -> {
                    rows.forEach { DeviceChoice(it, onChoose) }
                    if (rows.none(::reachable)) {
                        Text(
                            stringResource(R.string.choose_none_reachable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.text2
                        )
                    }
                }
            }
            BeamTextButton(
                stringResource(R.string.choose_cancel),
                onClick = onCancel,
                enabled = !sending,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

@Composable
private fun DeviceChoice(row: DeviceRow, onChoose: (String) -> Unit) {
    val colors = BeamTheme.colors
    val here = reachable(row)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .background(if (here) colors.laserTint else colors.sunken, RoundedCornerShape(14.dp))
            .clickable(enabled = here, role = Role.Button) { onChoose(row.id) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            if (row.phone) BeamIcons.Phone else BeamIcons.Laptop,
            contentDescription = null,
            tint = if (here) colors.laserText else colors.muted,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                row.name,
                style = MaterialTheme.typography.titleMedium,
                color = if (here) colors.ink else colors.muted
            )
            Text(
                stringResource(statusOf(row)),
                style = MaterialTheme.typography.bodySmall,
                color = if (here) colors.laserText else colors.muted
            )
        }
    }
}

@Composable
private fun Waiting(text: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    }
}

/** Nothing can be sent from here ([why]): Beam itself is where to go next. */
@Composable
private fun OpenBeam(why: Int, onOpenBeam: () -> Unit) {
    Text(
        stringResource(why),
        style = MaterialTheme.typography.bodyMedium,
        color = BeamTheme.colors.text2
    )
    BeamButton(
        stringResource(R.string.choose_open_beam),
        onClick = onOpenBeam,
        modifier = Modifier.fillMaxWidth()
    )
}

private fun reachable(row: DeviceRow) =
    row.reach == DeviceReach.NEARBY || row.reach == DeviceReach.LINKED

private const val SCRIM_ALPHA = 0.4f

@Preview(showBackground = true)
@Composable
private fun ChooseDeviceSheetPreview() {
    BeamTheme {
        ChooseDeviceSheet(
            files = 3,
            rows = listOf(
                DeviceRow("a", "Pixel 9", phone = true, DeviceReach.NEARBY),
                DeviceRow("b", "Chrome on MacBook", phone = false, DeviceReach.LINKED),
                DeviceRow("c", "Galaxy Tab", phone = true, DeviceReach.AWAY)
            ),
            sending = false,
            onChoose = {},
            onOpenBeam = {},
            onCancel = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ChooseDeviceSheetFailedPreview() {
    BeamTheme {
        ChooseDeviceSheet(
            files = 1,
            rows = emptyList(),
            sending = false,
            onChoose = {},
            onOpenBeam = {},
            onCancel = {},
            started = SheetStartup.FAILED
        )
    }
}
