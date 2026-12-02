package app.beam.ui.permissions

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/** What a card says about one thing Beam asks for: [title], and the [reason] it needs it. */
data class PermissionCopy(@StringRes val title: Int, @StringRes val reason: Int)

/**
 * Asks for something Beam needs, in context: what it is for, a button that asks Android (or
 * opens Beam's settings once Android won't ask again, which the card then explains), and
 * "Not now" when [onNotNow] is given. Shows nothing once it is [PermissionStatus.GRANTED].
 */
@Composable
fun PermissionCard(
    copy: PermissionCopy,
    status: PermissionStatus,
    onAllow: () -> Unit,
    modifier: Modifier = Modifier,
    onNotNow: (() -> Unit)? = null
) {
    if (status == PermissionStatus.GRANTED) return
    val colors = BeamTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val blocked = status == PermissionStatus.BLOCKED
    Column(
        modifier.fillMaxWidth().background(colors.paper, shape)
            .border(1.dp, colors.hairline, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Eyebrow(stringResource(copy.title), color = colors.laserText)
        Text(stringResource(copy.reason), style = MaterialTheme.typography.bodyMedium)
        if (blocked) {
            Text(
                stringResource(R.string.permission_blocked),
                style = MaterialTheme.typography.bodySmall,
                color = colors.text2
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BeamButton(
                stringResource(
                    if (blocked) R.string.permission_settings else R.string.permission_allow
                ),
                onClick = onAllow
            )
            onNotNow?.let { BeamTextButton(stringResource(R.string.permission_not_now), it) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionCardPreview() {
    BeamTheme {
        PermissionCard(
            PermissionCopy(R.string.notify_title, R.string.notify_reason),
            PermissionStatus.NOT_ASKED,
            onAllow = {},
            modifier = Modifier.padding(20.dp),
            onNotNow = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionCardBlockedPreview() {
    BeamTheme {
        PermissionCard(
            PermissionCopy(R.string.nearby_wifi_title, R.string.nearby_wifi_reason),
            PermissionStatus.BLOCKED,
            onAllow = {},
            modifier = Modifier.padding(20.dp),
            onNotNow = {}
        )
    }
}
