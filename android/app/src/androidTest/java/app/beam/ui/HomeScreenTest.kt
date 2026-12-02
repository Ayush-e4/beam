package app.beam.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.core.VersionInfo
import app.beam.core.app.StartupProblem
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var paired = false

    private fun show(linked: List<String>, searchingFor: String? = null) = compose.setContent {
        BeamTheme {
            HomeScreen(
                status = EngineStatus.Ready("3f9a1c2e7b4d8a6f0e1d2c3b4a596877", replaced = false),
                phone = "Galaxy S21 FE",
                linked = linked,
                searchingFor = searchingFor,
                onPair = { paired = true },
                onRetry = {},
                engine = VersionInfo("0.1.0", 1u, 0u)
            )
        }
    }

    @Test
    fun withNothingLinkedItLeadsToPairing() {
        show(emptyList())
        compose.onNodeWithText("Nothing linked yet.").assertExists()
        compose.onNodeWithText("Pair a device").performClick()
        assertTrue(paired)
    }

    @Test
    fun aLinkedComputerOpensTheBeam() {
        show(listOf("Work MacBook"))
        compose.onNodeWithText("The beam is open.").assertExists()
        compose.onNodeWithContentDescription(
            "The beam is open between this phone and Work MacBook."
        ).assertExists()
    }

    @Test
    fun aTrustedComputerIsLookedForUntilItLinks() {
        show(emptyList(), searchingFor = "Chrome on Mac")
        compose.onNodeWithText("Opening the beam…").assertExists()
        compose.onNodeWithContentDescription("Looking for Chrome on Mac.").assertExists()
        compose.onNodeWithText("Pair another device").assertExists()
    }

    @Test
    fun withPhonesButNoComputerItDoesNotSayNothingIsPaired() {
        compose.setContent {
            BeamTheme {
                HomeScreen(
                    status = EngineStatus.Ready("3f9a1c2e7b4d8a6f0e1d2c3b4a596877", false),
                    phone = "Galaxy S21 FE",
                    linked = emptyList(),
                    searchingFor = null,
                    onPair = {},
                    onRetry = {},
                    devices = listOf(DeviceRow("p", "Pixel 9", phone = true, DeviceReach.NEARBY)),
                    engine = VersionInfo("0.1.0", 1u, 0u)
                )
            }
        }
        compose.onNodeWithText("No computer yet.").assertExists()
        compose.onNodeWithText("Nothing linked yet.").assertDoesNotExist()
    }

    @Test
    fun aFailedStartSaysWhatToDoAndRetries() {
        var retried = false
        compose.setContent {
            BeamTheme {
                HomeScreen(
                    status = EngineStatus.Failed(StartupProblem.ENGINE),
                    phone = "Galaxy S21 FE",
                    linked = emptyList(),
                    searchingFor = null,
                    onPair = {},
                    onRetry = { retried = true },
                    engine = VersionInfo("0.1.0", 1u, 0u)
                )
            }
        }
        compose.onNodeWithText("restart your phone", substring = true).assertExists()
        compose.onNodeWithText("Try again").performClick()
        assertTrue(retried)
    }
}
