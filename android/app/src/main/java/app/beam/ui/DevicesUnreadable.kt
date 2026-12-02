package app.beam.ui

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beam.R
import app.beam.core.app.BeamParts
import app.beam.core.trust.TrustedDevices
import app.beam.ui.components.BeamButton
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * Whether the list of trusted devices can't be read right now (the device list then shows
 * none, which isn't the same as having none), and what tries reading it again.
 */
@Composable
fun rememberDevicesUnreadable(parts: BeamParts?): Pair<Boolean, () -> Unit> {
    var tries by remember { mutableIntStateOf(0) }
    val changes by (parts?.trusted?.changes ?: NoChanges).collectAsStateWithLifecycle()
    val unreadable by produceState(false, parts, changes, tries) {
        value = parts != null && withContext(Dispatchers.IO) { !readable(parts.trusted) }
    }
    return unreadable to { tries++ }
}

private fun readable(trusted: TrustedDevices): Boolean = try {
    trusted.all()
    true
} catch (e: IOException) {
    Log.e("BeamDevices", "trusted devices unreadable", e)
    false
}

private val NoChanges = MutableStateFlow(0L)

/** Says the paired devices couldn't be read, while [unreadable], with a way to try again. */
@Composable
fun DevicesUnreadableCard(unreadable: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (!unreadable) return
    val colors = BeamTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().background(colors.dangerTint, shape)
            .border(1.dp, colors.hairline, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Eyebrow(stringResource(R.string.devices_unreadable_title), color = colors.danger)
        Text(
            stringResource(R.string.devices_unreadable_body),
            style = MaterialTheme.typography.bodyMedium
        )
        BeamButton(stringResource(R.string.action_try_again), onClick = onRetry)
    }
}

@Preview(showBackground = true)
@Composable
private fun DevicesUnreadableCardPreview() {
    BeamTheme { DevicesUnreadableCard(true, onRetry = {}, modifier = Modifier.padding(20.dp)) }
}
