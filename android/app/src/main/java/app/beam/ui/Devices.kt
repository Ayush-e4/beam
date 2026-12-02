package app.beam.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.app.Destination
import app.beam.core.trust.DeviceKind
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamButtonKind
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/** Where a device is, as the list says it. */
enum class DeviceReach { NEARBY, LINKED, AWAY, OUTDATED }

/** One trusted device in the list. */
data class DeviceRow(val id: String, val name: String, val phone: Boolean, val reach: DeviceReach)

fun Destination.row(): DeviceRow {
    val phone = kind == DeviceKind.PHONE
    val reach = when {
        outdated -> DeviceReach.OUTDATED
        !reachable -> DeviceReach.AWAY
        phone -> DeviceReach.NEARBY
        else -> DeviceReach.LINKED
    }
    return DeviceRow(deviceId, name, phone, reach)
}

/**
 * The trusted devices, each with where it is, a button to send files when they can go to it
 * now, and a menu to remove it ([onRemove], once the person confirmed). Shows nothing while
 * there are none.
 */
@Composable
fun DevicesSection(
    rows: List<DeviceRow>,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (DeviceRow) -> Unit = {}
) {
    if (rows.isEmpty()) return
    val colors = BeamTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Eyebrow(stringResource(R.string.devices_title), Modifier.semantics { heading() })
        Column(Modifier.fillMaxWidth().border(1.dp, colors.hairline, shape)) {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(color = colors.hairline)
                DeviceLine(row, onSend, onRemove)
            }
        }
    }
}

@Composable
private fun DeviceLine(row: DeviceRow, onSend: (String) -> Unit, onRemove: (DeviceRow) -> Unit) {
    val colors = BeamTheme.colors
    val here = row.reach == DeviceReach.NEARBY || row.reach == DeviceReach.LINKED
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            if (row.phone) BeamIcons.Phone else BeamIcons.Laptop,
            contentDescription = null,
            tint = if (here) colors.laserText else colors.muted,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(statusOf(row)),
                style = MaterialTheme.typography.bodySmall,
                color = if (here) colors.laserText else colors.muted
            )
        }
        if (here) {
            val described = stringResource(R.string.devices_send_to, row.name)
            BeamButton(
                text = stringResource(R.string.devices_send),
                onClick = { onSend(row.id) },
                kind = BeamButtonKind.Ghost,
                modifier = Modifier.semantics { contentDescription = described }
            )
        }
        DeviceMenu(row, onRemove)
    }
}

internal fun statusOf(row: DeviceRow): Int = when (row.reach) {
    DeviceReach.NEARBY -> R.string.devices_phone_nearby
    DeviceReach.LINKED -> R.string.devices_browser_linked
    DeviceReach.OUTDATED -> R.string.devices_phone_outdated
    DeviceReach.AWAY ->
        if (row.phone) R.string.devices_phone_away else R.string.devices_browser_away
}

@Preview(showBackground = true)
@Composable
private fun DevicesSectionPreview() {
    BeamTheme {
        DevicesSection(
            listOf(
                DeviceRow("a", "Pixel 9", phone = true, DeviceReach.NEARBY),
                DeviceRow("b", "Chrome on MacBook", phone = false, DeviceReach.LINKED),
                DeviceRow("c", "Galaxy Tab", phone = true, DeviceReach.AWAY),
                DeviceRow("d", "Edge on Surface", phone = false, DeviceReach.AWAY)
            ),
            onSend = {},
            modifier = Modifier.padding(20.dp)
        )
    }
}
