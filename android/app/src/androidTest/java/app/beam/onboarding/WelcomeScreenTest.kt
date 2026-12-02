package app.beam.onboarding

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WelcomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var exit: WelcomeExit? = null
    private var nexts = 0
    private var allows = 0

    private fun show(page: WelcomePage, askLocalNetwork: Boolean = false) = compose.setContent {
        BeamTheme {
            WelcomeScreen(
                page = page,
                phone = "Galaxy S21 FE",
                askLocalNetwork = askLocalNetwork,
                onNext = { nexts++ },
                onBack = {},
                onAllow = { allows++ },
                onExit = { exit = it }
            )
        }
    }

    @Test
    fun theFirstPageMovesOnOrSkips() {
        show(WelcomePage.WHAT)
        compose.onNodeWithText("One beam between your devices.").assertExists()
        compose.onNodeWithText("Next").performClick()
        assertEquals(1, nexts)
        compose.onNodeWithText("Skip").performClick()
        assertEquals(WelcomeExit.HOME, exit)
    }

    @Test
    fun onAndroid17ThePrivatePageAsksForTheLocalNetwork() {
        show(WelcomePage.PRIVATE, askLocalNetwork = true)
        compose.onNodeWithText("Allow on this Wi-Fi").performClick()
        assertEquals(1, allows)
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1, nexts)
    }

    @Test
    fun theLastPageLeadsToPairingOrHome() {
        show(WelcomePage.PAIR)
        compose.onNodeWithText("Skip").assertDoesNotExist()
        compose.onNodeWithText("Pair a device").performClick()
        assertEquals(WelcomeExit.PAIR, exit)
        compose.onNodeWithText("Later").performClick()
        assertEquals(WelcomeExit.HOME, exit)
    }

    @Test
    fun onceSeenTheWelcomeStaysSeen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("welcome-test", 0)
        prefs.edit(commit = true) { clear() }
        assertFalse(FirstRun(prefs).seen)
        FirstRun(prefs).markSeen()
        assertTrue(FirstRun(prefs).seen)
    }
}
