package app.beam.pair

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.pair.verify.VerifyScreen
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VerifyScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var trusted: String? = null
    private var mismatched = false

    private fun show(trusting: Boolean = false, phone: Boolean = false) = compose.setContent {
        BeamTheme {
            VerifyScreen(
                computer = "Chrome on macOS",
                code = "073 828",
                phone = phone,
                trusting = trusting,
                onTrust = { trusted = it },
                onMismatch = { mismatched = true },
                onCancel = {}
            )
        }
    }

    @Test
    fun showsTheCodeInGroupsAndReadsItDigitByDigit() {
        show()
        compose.onNodeWithContentDescription("Verification code: 0 7 3, 8 2 8").assertExists()
        compose.onNodeWithText("Chrome on macOS shows this code too.", substring = true)
            .assertExists()
    }

    @Test
    fun opensTheBeamUnderTheNameGiven() {
        show()
        compose.onNodeWithContentDescription("Name this computer")
            .performTextReplacement("Work MacBook")
        compose.onNodeWithText("Open the beam").performClick()
        assertEquals("Work MacBook", trusted)
    }

    @Test
    fun codesThatDontMatchSaySo() {
        show()
        compose.onNodeWithText("The codes don't match").performClick()
        assertTrue(mismatched)
    }

    @Test
    fun waitsWhileTheYesIsSaved() {
        show(trusting = true)
        compose.onNodeWithText("Opening the beam…").assertIsNotEnabled()
        compose.onNodeWithText("The codes don't match").assertIsNotEnabled()
    }

    @Test
    fun aPhoneIsNamedAndPairedAsAPhone() {
        show(phone = true)
        compose.onNodeWithContentDescription("Name this phone").performTextReplacement("Pixel")
        compose.onNodeWithText("Pair this phone").performClick()
        assertEquals("Pixel", trusted)
    }
}
