package app.beam.ui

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
class OfferPromptTest {
    @get:Rule
    val compose = createComposeRule()

    private val answers = mutableListOf<String>()

    private fun show(offer: OfferCard, waitingAfter: Int = 0) = compose.setContent {
        BeamTheme {
            OfferPrompt(
                offer,
                waitingAfter,
                onAccept = { answers += "accept $it" },
                onDecline = { answers += "decline $it" }
            )
        }
    }

    @Test
    fun saysWhoSendsWhatAndHowMuch() {
        show(OfferCard(4, "Chrome on MacBook", "photo.jpg", 1_572_864))
        compose.onNodeWithText("Chrome on MacBook wants to send photo.jpg").assertExists()
        compose.onNodeWithText("1.5 MB · saved to Download/Beam if you accept").assertExists()
    }

    @Test
    fun anUnknownSenderIsSaidSo() {
        show(OfferCard(4, null, "3 files", 10))
        compose.onNodeWithText("A device wants to send 3 files").assertExists()
    }

    @Test
    fun answersTheOfferShown() {
        show(OfferCard(4, "Chrome on MacBook", "photo.jpg", 10))
        compose.onNodeWithText("Decline").performClick()
        compose.onNodeWithText("Accept").performClick()
        assertEquals(listOf("decline 4", "accept 4"), answers)
    }

    @Test
    fun countsTheOffersWaitingBehindIt() {
        show(OfferCard(4, "Chrome on MacBook", "photo.jpg", 10), waitingAfter = 2)
        compose.onNodeWithText("2 more waiting after this").assertExists()
    }
}
