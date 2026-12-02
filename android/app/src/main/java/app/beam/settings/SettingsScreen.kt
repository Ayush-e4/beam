package app.beam.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.core.VersionInfo
import app.beam.ui.components.BeamIcons
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.BeamTopBar
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/** What the settings screen shows about this phone and this build of Beam. */
data class SettingsInfo(
    /** The name this phone goes by now. */
    val name: String,
    /** Android's own name for it. */
    val systemName: String,
    /** Whether [name] was chosen in Beam, rather than Android's. */
    val chosen: Boolean,
    /** Where received files are saved, such as "Download/Beam". */
    val inbox: String,
    /** This app's version. */
    val appVersion: String,
    val engine: VersionInfo
)

/**
 * Settings: this phone's name, which [onRename] changes (null goes back to Android's), where
 * received files are saved, and the app's and engine's versions.
 */
@Composable
fun SettingsScreen(
    info: SettingsInfo,
    onRename: (String?) -> Unit,
    onOpenDownloads: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(BeamTheme.colors.paper).imePadding()) {
        BeamTopBar(
            title = stringResource(R.string.settings_title),
            navIcon = BeamIcons.Back,
            navLabel = stringResource(R.string.action_back),
            onNav = onBack
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Section(R.string.settings_this_phone)
            NameSetting(info.name, info.systemName, info.chosen, onRename)
            Section(R.string.settings_received, Modifier.padding(top = 20.dp))
            Value(stringResource(R.string.settings_saved_to), info.inbox)
            BeamTextButton(stringResource(R.string.settings_open_downloads), onOpenDownloads)
            Section(R.string.settings_about, Modifier.padding(top = 20.dp))
            Value(stringResource(R.string.settings_app_version), info.appVersion)
            Value(
                stringResource(R.string.settings_engine_version),
                stringResource(
                    R.string.settings_engine_value,
                    info.engine.engine,
                    info.engine.protocolMajor.toInt(),
                    info.engine.protocolMinor.toInt()
                )
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Section(title: Int, modifier: Modifier = Modifier) {
    Eyebrow(stringResource(title), modifier.padding(top = 8.dp).semantics { heading() })
}

@Composable
private fun Value(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = BeamTheme.colors.text2)
        Text(value, style = BeamTheme.type.readout, color = BeamTheme.colors.ink)
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    BeamTheme {
        SettingsScreen(
            SettingsInfo(
                name = "Ayush's phone",
                systemName = "Galaxy S21 FE",
                chosen = true,
                inbox = "Download/Beam",
                appVersion = "0.1.0",
                engine = VersionInfo("0.1.0", 1u, 0u)
            ),
            onRename = {},
            onOpenDownloads = {},
            onBack = {}
        )
    }
}
