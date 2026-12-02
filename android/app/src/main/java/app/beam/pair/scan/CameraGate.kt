package app.beam.pair.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.BeamIcons
import app.beam.ui.permissions.BeamPermissions
import app.beam.ui.permissions.PermissionStatus
import app.beam.ui.permissions.rememberPermissionAsk
import app.beam.ui.theme.BeamTheme

/**
 * Shows [content] once Beam may use the camera. Asks when the scan screen opens (the person
 * just chose to scan), and otherwise explains why it's needed, with a way to allow it: the
 * request again, or Beam's settings once Android won't ask any more, which it then explains.
 */
@Composable
fun CameraGate(content: @Composable () -> Unit) {
    val ask = rememberPermissionAsk(BeamPermissions.camera)
    val blocked = ask.status == PermissionStatus.BLOCKED
    var askedHere by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!ask.granted && !blocked && !askedHere) {
            askedHere = true
            ask.request()
        }
    }
    when {
        ask.granted -> content()
        askedHere || blocked -> CameraNeeded(blocked, onAllow = ask::act)
    }
}

@Composable
private fun CameraNeeded(blocked: Boolean, onAllow: () -> Unit) {
    val quiet = Color.White.copy(alpha = 0.75f)
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(BeamIcons.CameraOff, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Text(
            stringResource(R.string.scan_camera_title),
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.scan_camera_body),
            style = MaterialTheme.typography.bodySmall,
            color = quiet,
            textAlign = TextAlign.Center
        )
        if (blocked) {
            Text(
                stringResource(R.string.permission_blocked),
                style = MaterialTheme.typography.bodySmall,
                color = quiet,
                textAlign = TextAlign.Center
            )
        }
        Button(
            onClick = onAllow,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = BeamTheme.colors.onLaser
            ),
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Text(
                stringResource(
                    if (blocked) R.string.permission_settings else R.string.scan_camera_allow
                ),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
