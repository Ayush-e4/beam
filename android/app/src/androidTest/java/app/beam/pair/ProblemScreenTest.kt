package app.beam.pair

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProblemScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val pressed = mutableListOf<String>()

    private fun show(problem: PairProblem) = compose.setContent {
        BeamTheme {
            ProblemScreen(
                problem = problem,
                onAction = { pressed += "action" },
                onScanAgain = { pressed += "scan" },
                onBack = { pressed += "back" }
            )
        }
    }

    @Test
    fun noWifiOffersSettingsAndScanningAgain() {
        show(PairProblem.NO_WIFI)
        compose.onNodeWithText("Join Wi-Fi to open the beam").assertExists()
        compose.onNodeWithText("Open Wi-Fi settings").performClick()
        compose.onNodeWithText("Scan again").performClick()
        assertEquals(listOf("action", "scan"), pressed)
    }

    @Test
    fun aComputerOutOfReachGetsAdvice() {
        show(PairProblem.UNREACHABLE)
        compose.onNodeWithText("Can't reach the other device").assertExists()
        compose.onNodeWithText("Turn off any VPN on this phone.", substring = true).assertExists()
        compose.onNodeWithText("Scan again").performClick()
        assertEquals(listOf("action"), pressed)
    }

    @Test
    fun withoutPairingInTheBuildThereIsNothingToScan() {
        show(PairProblem.UNAVAILABLE)
        compose.onNodeWithText("Scan again").assertDoesNotExist()
        compose.onNodeWithText("Back").performClick()
        assertEquals(listOf("action"), pressed)
    }
}
