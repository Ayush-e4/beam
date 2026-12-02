package app.beam.ui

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.app.PresenceProblem
import app.beam.ui.components.BeamButton
import app.beam.ui.components.Eyebrow
import app.beam.ui.permissions.BeamPermissions
import app.beam.ui.permissions.PermissionCard
import app.beam.ui.permissions.PermissionCopy
import app.beam.ui.permissions.PermissionStatus
import app.beam.ui.permissions.rememberPermissionAsk
import app.beam.ui.theme.BeamTheme

/** What the person can do about a problem keeping this phone off the local network. */
enum class PresenceFix { ALLOW, OPEN_SETTINGS, RETRY }

/**
 * Says what keeps this phone off the local network ([problems]), so other phones can't find
 * it or send to it, and offers the fix: allowing the local network (or "Not now", which hides
 * it until Beam opens again), or trying again.
 */
@Composable
fun PresenceCard(
    problems: Set<PresenceProblem>,
    fix: PresenceFix,
    onFix: () -> Unit,
    modifier: Modifier = Modifier
) {
    var notNow by rememberSaveable { mutableStateOf(false) }
    if (problems.isEmpty()) return
    if (PresenceProblem.LOCAL_NETWORK_DENIED in problems) {
        if (notNow) return
        PermissionCard(
            PermissionCopy(R.string.presence_denied_title, R.string.presence_denied_body),
            if (fix == PresenceFix.OPEN_SETTINGS) {
                PermissionStatus.BLOCKED
            } else {
                PermissionStatus.DENIED
            },
            onAllow = onFix,
            modifier = modifier,
            onNotNow = { notNow = true }
        )
        return
    }
    val (title, body) = if (PresenceProblem.CANT_LISTEN in problems) {
        R.string.presence_listen_title to R.string.presence_listen_body
    } else {
        R.string.presence_discover_title to R.string.presence_discover_body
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
        BeamButton(stringResource(R.string.presence_retry), onClick = onFix)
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
    val ask = rememberPermissionAsk(BeamPermissions.localNetwork())
    val denied = PresenceProblem.LOCAL_NETWORK_DENIED in problems
    val retrying by rememberUpdatedState(retry)
    // Allowed from Android's request or from settings: go on the network again.
    LaunchedEffect(denied, ask.granted) {
        if (denied && ask.granted) retrying()
    }
    return when {
        !denied -> PresenceFix.RETRY to retry
        ask.status == PermissionStatus.BLOCKED -> PresenceFix.OPEN_SETTINGS to ask::act
        else -> PresenceFix.ALLOW to ask::act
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
