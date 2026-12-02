package app.beam.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.beam.R
import app.beam.ui.components.BeamButton
import app.beam.ui.components.BeamButtonKind
import app.beam.ui.components.BeamState
import app.beam.ui.components.BeamStrip
import app.beam.ui.components.BeamTextButton
import app.beam.ui.components.Eyebrow
import app.beam.ui.theme.BeamTheme

/**
 * One welcome screen: [page] of the first-run flow on this [phone]. [onNext] moves on,
 * [onBack] goes to the page before, [onExit] leaves the flow (to pairing or home). On the
 * private page, [askLocalNetwork] shows Android 17's local network request ([onAllow]).
 */
@Composable
fun WelcomeScreen(
    page: WelcomePage,
    phone: String,
    askLocalNetwork: Boolean,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onAllow: () -> Unit,
    onExit: (WelcomeExit) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = page.previous != null, onBack = onBack)
    val colors = BeamTheme.colors
    Column(modifier.fillMaxSize().background(colors.paper).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.welcome_step, page.number, WelcomePage.count),
                style = BeamTheme.type.label,
                color = colors.label,
                modifier = Modifier.weight(1f).padding(vertical = 16.dp)
            )
            if (page.next != null) {
                BeamTextButton(
                    stringResource(R.string.welcome_skip),
                    onClick = { onExit(WelcomeExit.HOME) }
                )
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Pitch(page, phone, askLocalNetwork)
        }
        Actions(page, askLocalNetwork, onNext, onAllow, onExit)
    }
}

/** The top of the page: where it is in the flow, the beam, and what the page says. */
@Composable
private fun Pitch(page: WelcomePage, phone: String, askLocalNetwork: Boolean) {
    val colors = BeamTheme.colors
    Column {
        BeamStrip(
            state = page.beam,
            phone = phone,
            phoneNote = stringResource(R.string.home_this_phone),
            computer = stringResource(R.string.welcome_other_device),
            computerNote = stringResource(
                if (page.beam == BeamState.LINKED) {
                    R.string.welcome_linked_note
                } else {
                    R.string.home_searching_note
                }
            ),
            description = stringResource(R.string.welcome_beam),
            modifier = Modifier.padding(top = 8.dp)
        )
        Column(Modifier.padding(top = 36.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow(stringResource(page.eyebrow), color = colors.laserText)
            Text(
                stringResource(page.headline),
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                stringResource(page.body),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.text2
            )
            if (page == WelcomePage.PRIVATE && askLocalNetwork) {
                Text(
                    stringResource(R.string.welcome_local_network),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text2,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun Actions(
    page: WelcomePage,
    askLocalNetwork: Boolean,
    onNext: () -> Unit,
    onAllow: () -> Unit,
    onExit: (WelcomeExit) -> Unit
) {
    val wide = Modifier.fillMaxWidth()
    Column(
        Modifier.padding(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when {
            page == WelcomePage.PAIR -> {
                BeamButton(
                    stringResource(R.string.home_pair),
                    onClick = { onExit(WelcomeExit.PAIR) },
                    kind = BeamButtonKind.Laser,
                    arrow = true,
                    modifier = wide
                )
                BeamTextButton(
                    stringResource(R.string.welcome_later),
                    onClick = { onExit(WelcomeExit.HOME) },
                    modifier = wide
                )
            }
            page == WelcomePage.PRIVATE && askLocalNetwork -> {
                BeamButton(
                    stringResource(R.string.welcome_allow_local_network),
                    onClick = onAllow,
                    modifier = wide
                )
                BeamTextButton(stringResource(R.string.welcome_not_now), onNext, wide)
            }
            else -> BeamButton(
                stringResource(R.string.welcome_next),
                onClick = onNext,
                arrow = true,
                modifier = wide
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 720)
@Composable
private fun WelcomeWhatPreview() {
    BeamTheme {
        WelcomeScreen(WelcomePage.WHAT, "Galaxy S21 FE", false, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, heightDp = 720)
@Composable
private fun WelcomeLocalNetworkPreview() {
    BeamTheme {
        WelcomeScreen(WelcomePage.PRIVATE, "Galaxy S21 FE", true, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, heightDp = 720)
@Composable
private fun WelcomePairPreview() {
    BeamTheme {
        WelcomeScreen(WelcomePage.PAIR, "Galaxy S21 FE", false, {}, {}, {}, {})
    }
}
