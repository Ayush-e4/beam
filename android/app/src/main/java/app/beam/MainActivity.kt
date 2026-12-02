package app.beam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.beam.clipboard.ClipboardEntry
import app.beam.clipboard.ClipboardRoute
import app.beam.core.app.Beam
import app.beam.core.app.PhoneNames
import app.beam.core.app.StartupState
import app.beam.core.app.destinations
import app.beam.core.clipboard.ClipLinks
import app.beam.core.transfers.Transfers
import app.beam.hotspot.HotspotSection
import app.beam.onboarding.FirstRun
import app.beam.onboarding.WelcomeExit
import app.beam.onboarding.WelcomeRoute
import app.beam.pair.PairScreen
import app.beam.pair.PairViewModel
import app.beam.settings.SettingsRoute
import app.beam.transfers.TransfersRoute
import app.beam.ui.DevicesUnreadableCard
import app.beam.ui.HomeScreen
import app.beam.ui.OfferPrompt
import app.beam.ui.PresenceCard
import app.beam.ui.askOnScreenWhileStarted
import app.beam.ui.meetNewlyTrustedBrowser
import app.beam.ui.meetTrustedBrowsersWhileStarted
import app.beam.ui.permissions.NotifyCard
import app.beam.ui.rememberDevicesUnreadable
import app.beam.ui.rememberPresenceFix
import app.beam.ui.rememberRemoveDevice
import app.beam.ui.rememberSendFiles
import app.beam.ui.row
import app.beam.ui.searchingFor
import app.beam.ui.theme.BeamTheme
import app.beam.ui.toEngineStatus
import app.beam.ui.waitingOffers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Single activity hosting the Compose UI: the welcome screens on first run, then home, with
 * pairing and transfers over it.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val beam = Beam.get(this)
        val links = ClipLinks.get(this)
        val phoneNames = PhoneNames.get(this)
        val firstRun = FirstRun.get(this)
        meetTrustedBrowsersWhileStarted(beam)
        askOnScreenWhileStarted()
        setContent {
            val state by beam.state.collectAsStateWithLifecycle()
            val linked by links.linked.collectAsStateWithLifecycle()
            val pairing: PairViewModel = viewModel()
            var pairingOpen by rememberSaveable { mutableStateOf(false) }
            var transfersOpen by rememberSaveable { mutableStateOf(false) }
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            val phone by phoneNames.name.collectAsStateWithLifecycle()
            var clipboardOpen by rememberSaveable { mutableStateOf(false) }
            var welcomed by rememberSaveable { mutableStateOf(firstRun.seen) }
            val transfers by remember { Transfers.get(this).registry.transfers }
                .collectAsStateWithLifecycle()
            val names = remember(linked) { linked.map { it.name } }
            val parts = (state as? StartupState.Ready)?.value
            val searching = searchingFor(parts, linked.size, refresh = pairingOpen)
            val offers = waitingOffers(parts)
            val destinations by remember(parts) { parts?.destinations() ?: flowOf(emptyList()) }
                .collectAsStateWithLifecycle(emptyList())
            val sendFiles = rememberSendFiles(destinations)
            val removeDevice = rememberRemoveDevice(parts)
            val problems by remember(parts) { parts?.presence?.problems ?: flowOf(emptySet()) }
                .collectAsStateWithLifecycle(emptySet())
            val (fix, onFix) = rememberPresenceFix(problems) { parts?.presence?.retry() }
            val (unreadable, onReadAgain) = rememberDevicesUnreadable(parts)
            val answering = rememberCoroutineScope()
            BeamTheme {
                Box(
                    Modifier.fillMaxSize().background(BeamTheme.colors.paper).safeDrawingPadding()
                ) {
                    if (!welcomed) {
                        WelcomeRoute(phone, onDone = { exit ->
                            firstRun.markSeen()
                            welcomed = true
                            if (exit == WelcomeExit.PAIR) {
                                pairing.begin()
                                pairingOpen = true
                            }
                        })
                    } else if (transfersOpen) {
                        TransfersRoute(onBack = { transfersOpen = false })
                    } else if (settingsOpen) {
                        SettingsRoute(onBack = { settingsOpen = false })
                    } else if (clipboardOpen) {
                        ClipboardRoute(onBack = { clipboardOpen = false })
                    } else if (pairingOpen) {
                        PairScreen(
                            flow = pairing.flow,
                            onRetryStart = beam::retry,
                            onDone = { paired ->
                                pairing.end()
                                pairingOpen = false
                                if (paired != null) meetNewlyTrustedBrowser(beam)
                            }
                        )
                    } else {
                        HomeScreen(
                            status = state.toEngineStatus(),
                            phone = phone,
                            linked = names,
                            searchingFor = searching,
                            onPair = {
                                pairing.begin()
                                pairingOpen = true
                            },
                            onRetry = beam::retry,
                            devices = destinations.map { it.row() },
                            onSend = sendFiles,
                            onRemove = removeDevice,
                            presence = {
                                PresenceCard(problems, fix, onFix, Modifier.padding(top = 24.dp))
                                DevicesUnreadableCard(
                                    unreadable,
                                    onReadAgain,
                                    Modifier.padding(top = 24.dp)
                                )
                                NotifyCard(destinations.isNotEmpty(), Modifier.padding(top = 24.dp))
                            },
                            clipboard = {
                                ClipboardEntry(
                                    names,
                                    onOpen = { clipboardOpen = true },
                                    modifier = Modifier.padding(top = 24.dp)
                                )
                            },
                            hotspot = { HotspotSection(Modifier.padding(top = 24.dp)) },
                            running = transfers.count { it.isRunning },
                            onTransfers = { transfersOpen = true },
                            onSettings = { settingsOpen = true }
                        )
                    }
                    offers.firstOrNull()?.let { offer ->
                        OfferPrompt(
                            offer,
                            waitingAfter = offers.size - 1,
                            onAccept = { id -> parts?.receiving?.accept(id) },
                            onDecline = { id ->
                                answering.launch { parts?.receiving?.decline(id) }
                            },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}
