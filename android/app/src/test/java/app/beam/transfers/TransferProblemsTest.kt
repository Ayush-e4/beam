package app.beam.transfers

import app.beam.R
import app.beam.core.transfers.Direction
import app.beam.core.transfers.Problem
import app.beam.core.transfers.TransferState
import app.beam.core.transfers.TransferStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferProblemsTest {
    private fun status(id: Long, direction: Direction, state: TransferState) =
        TransferStatus(id, direction, "photo.jpg", 0, 100, state)

    private fun failed(problem: Problem?, direction: Direction = Direction.SENDING) =
        status(1, direction, TransferState.Failed("engine detail", problem))

    @Test
    fun onlyFailuresAreListedNewestFirst() {
        val all = listOf(
            status(1, Direction.SENDING, TransferState.Failed("a")),
            status(2, Direction.SENDING, TransferState.Done),
            status(3, Direction.RECEIVING, TransferState.Running),
            status(4, Direction.RECEIVING, TransferState.Failed("b")),
            status(5, Direction.SENDING, TransferState.Cancelled)
        )
        assertEquals(listOf(4L, 1L), all.failed().map { it.id })
    }

    @Test
    fun eachProblemSaysWhatToDo() {
        assertEquals(R.string.transfer_problem_vpn, explanationOf(failed(Problem.VPN_BLOCKS)))
        assertEquals(
            R.string.transfer_problem_network,
            explanationOf(failed(Problem.NETWORK_BLOCKS_DEVICES))
        )
        assertEquals(
            R.string.transfer_problem_not_receiving,
            explanationOf(failed(Problem.NOT_RECEIVING))
        )
        assertEquals(
            R.string.transfer_problem_out_of_reach,
            explanationOf(failed(Problem.OUT_OF_REACH))
        )
    }

    @Test
    fun anUnknownFailureSaysWhatToTryByDirection() {
        assertEquals(R.string.transfer_problem_send, explanationOf(failed(null)))
        assertEquals(
            R.string.transfer_problem_receive,
            explanationOf(failed(null, Direction.RECEIVING))
        )
    }

    @Test
    fun onlySendsThatCouldNotReachTheDeviceCarryOn() {
        assertTrue(continuesLater(failed(Problem.OUT_OF_REACH)))
        assertFalse(continuesLater(failed(null)))
        assertFalse(continuesLater(failed(Problem.OUT_OF_REACH, Direction.RECEIVING)))
    }
}
