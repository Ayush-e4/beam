package app.beam.transfers

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.core.history.HistoryEntry
import app.beam.core.history.Outcome
import app.beam.core.transfers.Direction
import app.beam.core.transfers.Problem
import app.beam.core.transfers.TransferState
import app.beam.core.transfers.TransferStatus
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransfersScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = 1_800_000_000_000L
    private val cancelled = mutableListOf<Long>()
    private var cleared = 0
    private var opened = 0

    private fun entry(id: String, direction: Direction, outcome: Outcome, name: String?) =
        HistoryEntry(
            id, direction, "d-$id", name, "$id.jpg", emptyList(), 1, 2_000_000, outcome,
            null, now - 120_000
        )

    private var dismissed = 0

    private fun show(
        running: List<TransferStatus>,
        history: List<HistoryEntry>?,
        failed: List<TransferStatus> = emptyList()
    ) = compose.setContent {
        BeamTheme {
            TransfersScreen(
                running,
                history,
                now,
                onCancel = { cancelled += it },
                onClearHistory = { cleared++ },
                onOpenDownloads = { opened++ },
                onBack = {},
                failed = failed,
                onDismissFailed = { dismissed++ }
            )
        }
    }

    @Test
    fun aRunningTransferShowsHowFarItIsAndCanBeCancelled() {
        show(
            listOf(
                TransferStatus(7, Direction.SENDING, "12 files", 25, 100, TransferState.Running)
            ),
            emptyList()
        )
        compose.onNodeWithText("Sending · 25%").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf(7L), cancelled)
        compose.onNodeWithText("Nothing sent or received yet.", substring = true).assertExists()
    }

    @Test
    fun theHistorySaysHowEachTransferEnded() {
        show(
            emptyList(),
            listOf(
                entry("saved", Direction.RECEIVING, Outcome.DONE, "Pixel 9"),
                entry("waiting", Direction.SENDING, Outcome.INTERRUPTED, null)
            )
        )
        compose.onNodeWithText("Saved to Downloads").assertExists()
        compose.onNodeWithText("From Pixel 9", substring = true).assertExists()
        compose.onNodeWithText("To an unknown device", substring = true).assertExists()
        compose.onNodeWithText("Interrupted · continues when the device is nearby").assertExists()
        compose.onNodeWithText("saved.jpg").performClick()
        assertEquals(1, opened)
        compose.onNodeWithText("Clear history").performClick()
        assertEquals(1, cleared)
    }

    @Test
    fun anUnreadableHistoryCanStillBeCleared() {
        show(emptyList(), null)
        compose.onNodeWithText("Beam couldn't read the history", substring = true).assertExists()
        compose.onNodeWithText("Clear history").assertExists()
    }

    @Test
    fun aFailedSendSaysWhyAndThatItCarriesOn() {
        val failed = TransferStatus(
            9,
            Direction.SENDING,
            "trip.mp4",
            0,
            100,
            TransferState.Failed("no answer", Problem.NOT_RECEIVING)
        )
        show(emptyList(), emptyList(), listOf(failed))
        compose.onNodeWithText("Sending · didn't go through").assertExists()
        compose.onNodeWithText("Beam isn't open on the other device", substring = true)
            .assertExists()
        compose.onNodeWithText("Beam sends the rest", substring = true).assertExists()
        compose.onNodeWithText("Dismiss").performClick()
        assertEquals(1, dismissed)
    }
}
