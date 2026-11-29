package app.beam.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.VersionInfo
import app.beam.core.app.StartupProblem
import app.beam.core.versionInfo
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamButtonKind
import app.beam.ui.components.BeamStrip
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/**
 * Home: the beam between this phone and the computer it is linked with, and the way to pair
 * one. [linked] names the computers linked right now.
 */
@Composable
fun HomeScreen(
    status: EngineStatus,
    phone: String,
    linked: List<String>,
    onPair: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    engine: VersionInfo = remember { versionInfo() }
) {
    val computer = linked.firstOrNull()
    Column(
        modifier.fillMaxSize().background(
            BeamTheme.colors.paper
        ).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Wordmark(Modifier.padding(vertical = 16.dp))
        BeamStrip(
            lit = computer != null,
            phone = phone,
            phoneNote = stringResource(R.string.home_this_phone),
            computer = computer ?: stringResource(R.string.home_no_computer),
            computerNote = stringResource(
                if (computer != null) R.string.home_linked_note else R.string.home_not_paired_note
            ),
            description = if (computer != null) {
                stringResource(R.string.home_beam_linked, computer)
            } else {
                stringResource(R.string.home_beam_off)
            },
            modifier = Modifier.padding(top = 8.dp)
        )
        Column(Modifier.padding(top = 36.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow(
                stringResource(
                    if (computer !=
                        null
                    ) {
                        R.string.home_eyebrow_linked
                    } else {
                        R.string.home_eyebrow_off
                    }
                ),
                color = if (computer != null) BeamTheme.colors.laserText else BeamTheme.colors.label
            )
            Text(
                stringResource(
                    if (computer !=
                        null
                    ) {
                        R.string.home_headline_linked
                    } else {
                        R.string.home_headline_off
                    }
                ),
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                if (computer != null) {
                    stringResource(R.string.home_body_linked, computer)
                } else {
                    stringResource(R.string.home_body_off)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = BeamTheme.colors.text2
            )
        }
        BeamButton(
            text = stringResource(
                if (computer !=
                    null
                ) {
                    R.string.home_pair_another
                } else {
                    R.string.home_pair
                }
            ),
            onClick = onPair,
            kind = if (computer != null) BeamButtonKind.Ghost else BeamButtonKind.Laser,
            arrow = computer == null,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        )
        if (status is EngineStatus.Failed) StartupCard(status.problem, onRetry)
        Footer(status, engine, Modifier.padding(top = 40.dp, bottom = 16.dp))
    }
}

@Composable
private fun Wordmark(modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val laser = BeamTheme.colors.laser
        Canvas(Modifier.size(width = 18.dp, height = 10.dp)) {
            drawCircle(laser, radius = 4.dp.toPx(), center = center.copy(x = 4.dp.toPx()))
            drawRect(
                laser,
                topLeft = center.copy(x = 8.dp.toPx(), y = center.y - 1.dp.toPx()),
                size = Size(10.dp.toPx(), 2.dp.toPx())
            )
        }
        Text(stringResource(R.string.app_wordmark), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun StartupCard(problem: StartupProblem, onRetry: () -> Unit) {
    val colors = BeamTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.padding(top = 20.dp).fillMaxWidth().background(colors.dangerTint, shape)
            .border(1.dp, colors.hairline, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Eyebrow(stringResource(R.string.home_startup_label), color = colors.danger)
        Text(stringResource(messageFor(problem)), style = MaterialTheme.typography.bodyMedium)
        BeamButton(stringResource(R.string.home_retry), onClick = onRetry)
    }
}

@Composable
private fun Footer(status: EngineStatus, engine: VersionInfo, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val line = when (status) {
            EngineStatus.Starting -> stringResource(R.string.home_starting)
            is EngineStatus.Ready -> stringResource(
                R.string.home_ready,
                status.deviceId.take(SHOWN_ID_CHARS)
            )
            is EngineStatus.Failed -> null
        }
        line?.let { Text(it, style = BeamTheme.type.readout, color = BeamTheme.colors.muted) }
        if (status is EngineStatus.Ready && status.replaced) {
            Text(
                stringResource(R.string.home_identity_replaced),
                style = MaterialTheme.typography.bodySmall,
                color = BeamTheme.colors.muted
            )
        }
        Text(
            stringResource(
                R.string.home_engine_version,
                engine.engine,
                engine.protocolMajor.toInt(),
                engine.protocolMinor.toInt()
            ),
            style = BeamTheme.type.readout,
            color = BeamTheme.colors.muted
        )
    }
}

@StringRes
private fun messageFor(problem: StartupProblem): Int = when (problem) {
    StartupProblem.KEYSTORE -> R.string.home_problem_keystore
    StartupProblem.STORAGE -> R.string.home_problem_storage
    StartupProblem.ENGINE -> R.string.home_problem_engine
    StartupProblem.UNEXPECTED -> R.string.home_problem_unexpected
}

/** Enough of the 32-character device ID to tell phones apart at a glance. */
private const val SHOWN_ID_CHARS = 8

@Preview(showBackground = true)
@Composable
private fun HomeScreenLinkedPreview() {
    BeamTheme {
        HomeScreen(
            status = EngineStatus.Ready("3f9a1c2e7b4d8a6f0e1d2c3b4a596877", replaced = false),
            phone = "Galaxy S21 FE",
            linked = listOf("Chrome on MacBook"),
            onPair = {},
            onRetry = {},
            engine = VersionInfo("0.1.0", 1u, 0u)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenFailedPreview() {
    BeamTheme {
        HomeScreen(
            status = EngineStatus.Failed(StartupProblem.STORAGE),
            phone = "Galaxy S21 FE",
            linked = emptyList(),
            onPair = {},
            onRetry = {},
            engine = VersionInfo("0.1.0", 1u, 0u)
        )
    }
}
