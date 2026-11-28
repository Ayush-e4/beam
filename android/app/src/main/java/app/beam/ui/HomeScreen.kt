package app.beam.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.VersionInfo
import app.beam.core.app.StartupProblem
import app.beam.core.versionInfo
import app.beam.ui.theme.BeamTheme

/** Placeholder home screen until pairing and transfers land in M2. */
@Composable
fun HomeScreen(
    status: EngineStatus,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    engine: VersionInfo = remember { versionInfo() }
) {
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.displayMedium
            )
            Text(
                text = stringResource(R.string.home_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
            StatusLine(status, onRetry)
            Spacer(Modifier.height(8.dp))
            Text(
                text =
                stringResource(
                    R.string.home_engine_version,
                    engine.engine,
                    engine.protocolMajor.toInt(),
                    engine.protocolMinor.toInt()
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusLine(status: EngineStatus, onRetry: () -> Unit) {
    when (status) {
        EngineStatus.Starting -> Note(stringResource(R.string.home_starting))
        is EngineStatus.Ready -> {
            Note(stringResource(R.string.home_ready, status.deviceId.take(SHOWN_ID_CHARS)))
            if (status.replaced) Note(stringResource(R.string.home_identity_replaced))
        }
        is EngineStatus.Failed -> {
            Note(stringResource(messageFor(status.problem)), MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onRetry) { Text(stringResource(R.string.home_retry)) }
        }
    }
}

@Composable
private fun Note(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        color = color
    )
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
private fun HomeScreenReadyPreview() {
    BeamTheme {
        HomeScreen(
            status = EngineStatus.Ready("3f9a1c2e7b4d8a6f0e1d2c3b4a596877", replaced = false),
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
            onRetry = {},
            engine = VersionInfo("0.1.0", 1u, 0u)
        )
    }
}
