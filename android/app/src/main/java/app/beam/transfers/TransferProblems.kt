package app.beam.transfers

import androidx.annotation.StringRes
import app.beam.R
import app.beam.core.transfers.Direction
import app.beam.core.transfers.Problem
import app.beam.core.transfers.TransferState
import app.beam.core.transfers.TransferStatus

/** Transfers that ended without going through, newest first, to explain on screen. */
fun List<TransferStatus>.failed(): List<TransferStatus> =
    filter { it.state is TransferState.Failed }.sortedByDescending { it.id }

/**
 * What to tell the person about a transfer that failed: why the device couldn't be reached
 * and what to do about it, or, when the reason isn't known, what to try.
 */
@StringRes
fun explanationOf(transfer: TransferStatus): Int {
    val failed = transfer.state as? TransferState.Failed
    return when (failed?.problem) {
        Problem.VPN_BLOCKS -> R.string.transfer_problem_vpn
        Problem.NETWORK_BLOCKS_DEVICES -> R.string.transfer_problem_network
        Problem.NOT_RECEIVING -> R.string.transfer_problem_not_receiving
        Problem.OUT_OF_REACH -> R.string.transfer_problem_out_of_reach
        null -> if (transfer.direction == Direction.SENDING) {
            R.string.transfer_problem_send
        } else {
            R.string.transfer_problem_receive
        }
    }
}

/** Sends that couldn't reach their device are kept and carry on once it is reachable. */
fun continuesLater(transfer: TransferStatus): Boolean =
    (transfer.state as? TransferState.Failed)?.problem != null &&
        transfer.direction == Direction.SENDING
