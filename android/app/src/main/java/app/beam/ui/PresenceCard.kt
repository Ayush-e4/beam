package app.beam.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.beam.R
import app.beam.core.app.PresenceProblem
import app.beam.ui.components.BeamButton
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/** Android 17 asks people before an app may use the local network. */
private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

/** What the person can do about a problem keeping this phone off the local network. */
enum class PresenceFix { ALLOW, OPEN_SETTINGS, RETRY }

/**
 * Says what keeps this phone off the local network ([problems]), so other phones can't find
 * it or send to it, and offers the fix: allowing the local network, or trying again.
 */
@Composable
fun PresenceCard(
    problems: Set<PresenceProblem>,
    fix: PresenceFix,
    onFix: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (problems.isEmpty()) return
    val denied = PresenceProblem.LOCAL_NETWORK_DENIED in problems
    val (title, body) = when {
        denied -> R.string.presence_denied_title to R.string.presence_denied_body
        PresenceProblem.CANT_LISTEN in problems ->
            R.string.presence_listen_title to R.string.presence_listen_body
        else -> R.string.presence_discover_title to R.string.presence_discover_body
    }
    val colors = BeamTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().background(colors.dangerTint, shape)
            .border(1.dp, colors.hairline, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Eyebrow(stringResource(title), color = colors.danger)
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
        val action = when (fix) {
            PresenceFix.ALLOW -> R.string.presence_allow
            PresenceFix.OPEN_SETTINGS -> R.string.presence_settings
            PresenceFix.RETRY -> R.string.presence_retry
        }
        BeamButton(stringResource(action), onClick = onFix)
    }
}

/**
 * The fix for [problems] and what it does: asks for the local network (or, once refused for
 * good, opens Beam's settings), otherwise calls [retry]. Retries by itself once allowed,
 * including after the person comes back from settings.
 */
@Composable
fun rememberPresenceFix(
    problems: Set<PresenceProblem>,
    retry: () -> Unit
): Pair<PresenceFix, () -> Unit> {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var refusedForGood by rememberSaveable { mutableStateOf(false) }
    val allowed = {
        ContextCompat.checkSelfPermission(context, LOCAL_NETWORK) ==
            PackageManager.PERMISSION_GRANTED
    }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                retry()
            } else {
                refusedForGood =
                    activity?.shouldShowRequestPermissionRationale(LOCAL_NETWORK) == false
            }
        }
    val denied = PresenceProblem.LOCAL_NETWORK_DENIED in problems
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (denied && allowed()) retry()
    }
    return when {
        !denied -> PresenceFix.RETRY to retry
        refusedForGood -> PresenceFix.OPEN_SETTINGS to {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${context.packageName}".toUri()
                )
            )
        }
        else -> PresenceFix.ALLOW to { ask.launch(LOCAL_NETWORK) }
    }
}

@Preview(showBackground = true)
@Composable
private fun PresenceCardPreview() {
    BeamTheme {
        PresenceCard(
            setOf(PresenceProblem.LOCAL_NETWORK_DENIED),
            PresenceFix.ALLOW,
            onFix = {},
            modifier = Modifier.padding(20.dp)
        )
    }
}
