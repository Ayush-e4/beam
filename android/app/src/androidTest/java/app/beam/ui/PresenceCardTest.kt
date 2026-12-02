package app.beam.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.core.app.PresenceProblem
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PresenceCardTest {
    @get:Rule
    val compose = createComposeRule()

    private var fixed = 0

    private fun show(problems: Set<PresenceProblem>, fix: PresenceFix) = compose.setContent {
        BeamTheme { PresenceCard(problems, fix, onFix = { fixed++ }) }
    }

    @Test
    fun aRefusedLocalNetworkAsksToAllowIt() {
        show(
            setOf(PresenceProblem.LOCAL_NETWORK_DENIED, PresenceProblem.CANT_DISCOVER),
            PresenceFix.ALLOW
        )
        compose.onNodeWithText("LET BEAM USE THIS WI-FI").assertExists()
        compose.onNodeWithText("Allow").performClick()
        assertEquals(1, fixed)
    }

    @Test
    fun onceRefusedForGoodItOpensSettingsAndSaysWhy() {
        show(setOf(PresenceProblem.LOCAL_NETWORK_DENIED), PresenceFix.OPEN_SETTINGS)
        compose.onNodeWithText("Open settings").assertExists()
        compose.onNodeWithText("Android won't ask again", substring = true).assertExists()
    }

    @Test
    fun notNowHidesTheLocalNetworkAsk() {
        show(setOf(PresenceProblem.LOCAL_NETWORK_DENIED), PresenceFix.ALLOW)
        compose.onNodeWithText("Not now").performClick()
        compose.onNodeWithText("Allow").assertDoesNotExist()
    }

    @Test
    fun otherProblemsOfferToTryAgain() {
        show(setOf(PresenceProblem.CANT_LISTEN), PresenceFix.RETRY)
        compose.onNodeWithText("OTHER PHONES CAN'T SEND TO THIS ONE").assertExists()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, fixed)
    }

    @Test
    fun noProblemsShowNothing() {
        show(emptySet(), PresenceFix.RETRY)
        compose.onNodeWithText("Try again").assertDoesNotExist()
    }
}
