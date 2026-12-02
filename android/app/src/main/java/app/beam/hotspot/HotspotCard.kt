package app.beam.hotspot

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beam.R
import app.beam.core.network.HotspotDetails
import app.beam.core.network.HotspotState
import app.beam.core.network.WifiSecurity
import app.beam.core.transfers.Transfers
import app.beam.pair.show.QrImage
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamButtonKind
import app.beam.ui.components.Eyebrow
import app.beam.ui.permissions.NearbyWifiCard
import app.beam.ui.permissions.PermissionAsk
import app.beam.ui.permissions.rememberNearbyWifiAsk
import app.beam.ui.theme.BeamTheme

/**
 * [HotspotCard] for this phone's hotspot, which outlives the screen while transfers run.
 * Opening it needs the nearby Wi-Fi permission: without it, [NearbyWifiCard] asks first, and
 * the hotspot opens once it is allowed, from Android's request or from settings.
 */
@Composable
fun HotspotSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val hotspot = remember { Transfers.get(context).hotspot }
    val state by hotspot.state.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf(false) }
    val ask = rememberNearbyWifiAsk()
    LaunchedEffect(asking, ask.granted) {
        if (asking && ask.granted) {
            asking = false
            hotspot.open()
        }
    }
    HotspotOrAsk(
        state,
        ask,
        asking,
        onAsking = { asking = it },
        onOpen = hotspot::open,
        onClose = hotspot::close,
        modifier = modifier
    )
}

/**
 * [HotspotCard], or [NearbyWifiCard] while [asking]: opening without [ask]'s permission starts
 * asking ([onAsking] true) instead of calling [onOpen]; "Not now" stops asking.
 */
@Composable
internal fun HotspotOrAsk(
    state: HotspotState,
    ask: PermissionAsk,
    asking: Boolean,
    onAsking: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (asking) {
        NearbyWifiCard(ask, onNotNow = { onAsking(false) }, modifier = modifier)
    } else {
        HotspotCard(
            state,
            onOpen = { if (ask.granted) onOpen() else onAsking(true) },
            onClose = onClose,
            modifier = modifier
        )
    }
}

/**
 * "No shared Wi-Fi? Use this phone's hotspot": opens the phone's hotspot ([onOpen]) and, while
 * it is on, shows the Wi-Fi code the other device's camera scans to join it, with the network's
 * name and password for typing them in instead.
 */
@Composable
fun HotspotCard(
    state: HotspotState,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val look = HotspotLook.of(state)
    val colors = BeamTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().border(1.dp, colors.hairline, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Eyebrow(
            stringResource(look.title),
            color = when {
                look.problem -> colors.danger
                state is HotspotState.On -> colors.laserText
                else -> colors.label
            }
        )
        Text(
            stringResource(look.body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text2,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (state is HotspotState.On) JoinDetails(state.details)
        BeamButton(
            text = stringResource(look.button),
            onClick = if (look.action == HotspotAction.CLOSE) onClose else onOpen,
            kind = BeamButtonKind.Ghost,
            enabled = look.action != HotspotAction.NONE,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun JoinDetails(details: HotspotDetails) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        QrImage(
            text = details.wifiQr,
            description = stringResource(R.string.hotspot_qr, details.ssid),
            modifier = Modifier.widthIn(max = QR_WIDTH).fillMaxWidth()
                .align(Alignment.CenterHorizontally)
        )
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Detail(stringResource(R.string.hotspot_network), details.ssid)
                Detail(
                    stringResource(R.string.hotspot_password),
                    details.passphrase?.takeIf { details.security != WifiSecurity.OPEN }
                        ?: stringResource(R.string.hotspot_no_password)
                )
            }
        }
        Text(
            stringResource(R.string.hotspot_on_note),
            style = MaterialTheme.typography.bodySmall,
            color = BeamTheme.colors.muted
        )
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Column {
        Eyebrow(label)
        Text(value, style = BeamTheme.type.readout, color = BeamTheme.colors.ink)
    }
}

/** Wide enough for a camera to read from arm's length, small enough to leave the card room. */
private val QR_WIDTH = 220.dp

@Preview(showBackground = true)
@Composable
private fun HotspotCardOnPreview() {
    BeamTheme {
        HotspotCard(
            HotspotState.On(
                HotspotDetails("AndroidShare_4821", "k7p2q9xa", WifiSecurity.WPA, null)
            ),
            onOpen = {},
            onClose = {},
            modifier = Modifier.padding(20.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HotspotCardOffPreview() {
    BeamTheme {
        HotspotCard(
            HotspotState.Off(null),
            onOpen = {},
            onClose = {},
            modifier = Modifier.padding(20.dp)
        )
    }
}
