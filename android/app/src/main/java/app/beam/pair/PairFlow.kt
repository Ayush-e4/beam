package app.beam.pair

import android.util.Log
import app.beam.core.clipboard.BrowserToCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Starts pairing with the computer showing a code. Fails with [PairFailure]. */
fun interface BrowserLinker {
    suspend fun start(code: String): PendingBrowser
}

/** A computer that was told where to connect. Fails with [PairFailure]. */
interface PendingBrowser : AutoCloseable {
    /** Waits for it to connect and pair, introducing this phone as [phoneName]. */
    suspend fun connect(phoneName: String): BrowserToCheck

    /** The codes match: trust it as [name] and link its clipboard. */
    suspend fun trust(name: String)
}

/**
 * Pairing with a computer, one step at a time: scan its code, wait for it to connect, let the
 * person compare the verification code, then trust it. Nothing is trusted before they say the
 * codes match. Runs in [scope]; [close] stops whatever is under way.
 */
class PairFlow(
    private val scope: CoroutineScope,
    /** Waits for Beam to start; throws if it couldn't. */
    private val linker: suspend () -> BrowserLinker,
    private val phoneName: String,
    /** False when this build has no pairing service. */
    private val available: Boolean,
    private val connectTimeoutMs: Long = CONNECT_TIMEOUT_MS,
    private val warn: (String, Throwable) -> Unit = { message, e -> Log.w(TAG, message, e) }
) {
    private val current = MutableStateFlow(firstStep())
    private var job: Job? = null
    private var pending: PendingBrowser? = null

    val step: StateFlow<PairStep> = current.asStateFlow()

    /** A code was read. Ignored unless scanning, so one code starts one attempt. */
    fun scanned(code: String) {
        if (current.value != PairStep.Scanning) return
        current.value = PairStep.Connecting
        job = scope.launch { attempt { connect(code) } }
    }

    /** The codes match: trust the computer as [name], or by its own name if [name] is blank. */
    fun trust(name: String) {
        val checking = current.value as? PairStep.Checking ?: return
        val computer = pending ?: return
        if (checking.trusting) return
        val chosen = name.trim().ifEmpty { checking.computer }
        current.value = checking.copy(trusting = true)
        job = scope.launch {
            attempt {
                computer.trust(chosen)
                pending = null // linked: closing it now would do nothing
                current.value = PairStep.Paired(chosen)
            }
        }
    }

    /** The codes don't match: drop the computer without trusting it. */
    fun reject() {
        if (current.value !is PairStep.Checking) return
        stop()
        current.value = PairStep.Failed(PairProblem.MISMATCH)
    }

    /** Starts over, ready for a code; whatever was under way stops. */
    fun restart() {
        stop()
        current.value = firstStep()
    }

    /** Stops whatever is under way, leaving the step as it is. */
    fun close() = stop()

    private suspend fun connect(code: String) {
        val started = try {
            linker()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PairFailure(PairProblem.NOT_STARTED, e)
        }.start(code)
        pending = started
        val computer = try {
            withTimeout(connectTimeoutMs) { started.connect(phoneName) }
        } catch (e: TimeoutCancellationException) {
            throw PairFailure(PairProblem.UNREACHABLE, e)
        } catch (e: CancellationException) {
            started.close() // stopped while waiting: stop serving
            throw e
        }
        current.value = PairStep.Checking(computer.name, computer.verificationCode)
    }

    /** Runs [block], turning what it throws into the step that explains it. */
    private suspend fun attempt(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: PairFailure) {
            fail(e.problem, e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(PairProblem.UNEXPECTED, e)
        }
    }

    private fun fail(problem: PairProblem, cause: Throwable) {
        warn("pairing stopped: $problem", cause)
        pending?.close()
        pending = null
        current.value = PairStep.Failed(problem)
    }

    private fun stop() {
        job?.cancel()
        job = null
        pending?.close()
        pending = null
    }

    private fun firstStep(): PairStep =
        if (available) PairStep.Scanning else PairStep.Failed(PairProblem.UNAVAILABLE)

    private companion object {
        const val TAG = "PairFlow"

        /** The browser tries each address for 5 s, twice; this leaves it room for both. */
        const val CONNECT_TIMEOUT_MS = 30_000L
    }
}
