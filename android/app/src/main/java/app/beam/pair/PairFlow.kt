package app.beam.pair

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Pairs with a computer or another phone. Fails with [PairFailure]. */
interface DeviceLinker {
    /** Starts pairing with the device showing [code]: a computer's browser or a phone. */
    suspend fun start(code: String): PendingDevice

    /** Shows this phone's own code, for another phone to scan. */
    suspend fun show(): ShownDevice
}

/** A device being paired. Fails with [PairFailure]. */
interface PendingDevice : AutoCloseable {
    /** True for another phone (only trusted), false for a computer (trusted and linked). */
    val isPhone: Boolean

    /** Waits for it to connect and pair, introducing this phone as [phoneName]. */
    suspend fun connect(phoneName: String): DeviceToCheck

    /** The codes match: trust it as [name] (and link a computer's clipboard). */
    suspend fun trust(name: String)
}

/** This phone's code on screen ([code], for a QR code), waiting for a phone to scan it. */
interface ShownDevice : PendingDevice {
    val code: String
}

/** A device that paired: [name] it gave, and the [verificationCode] both screens show. */
data class DeviceToCheck(val name: String, val verificationCode: String)

/**
 * Pairing, one step at a time: scan a computer's or phone's code (or [showCode] for another
 * phone to scan this one's), wait for it to connect, let the person compare the verification
 * code, then trust it. Nothing is trusted before they say the codes match. Runs in [scope];
 * [close] stops whatever is under way.
 */
class PairFlow(
    private val scope: CoroutineScope,
    /** Waits for Beam to start; throws if it couldn't. */
    private val linker: suspend () -> DeviceLinker,
    /** The name this phone introduces itself by, read at each attempt (it can be renamed). */
    private val phoneName: () -> String,
    /** False when this build has no pairing service. */
    private val available: Boolean,
    private val connectTimeoutMs: Long = CONNECT_TIMEOUT_MS,
    private val warn: (String, Throwable) -> Unit = { message, e -> Log.w(TAG, message, e) }
) {
    private val current = MutableStateFlow(firstStep())
    private var job: Job? = null
    private var pending: PendingDevice? = null

    val step: StateFlow<PairStep> = current.asStateFlow()

    /** A code was read. Ignored unless scanning, so one code starts one attempt. */
    fun scanned(code: String) {
        if (current.value != PairStep.Scanning) return
        current.value = PairStep.Connecting
        job = scope.launch { attempt { connect(code) } }
    }

    /** Shows this phone's code for another phone to scan. Ignored unless scanning. */
    fun showCode() {
        if (current.value != PairStep.Scanning) return
        current.value = PairStep.Showing(null)
        job = scope.launch { attempt { host() } }
    }

    /** The codes match: trust the device as [name], or by its own name if [name] is blank. */
    fun trust(name: String) {
        val checking = current.value as? PairStep.Checking ?: return
        val device = pending ?: return
        if (checking.trusting) return
        val chosen = name.trim().ifEmpty { checking.device }
        current.value = checking.copy(trusting = true)
        job = scope.launch {
            attempt {
                device.trust(chosen)
                pending = null // linked: closing it now would do nothing
                current.value = PairStep.Paired(chosen)
            }
        }
    }

    /** The codes don't match: drop the device without trusting it. */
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
        val started = linked().start(code)
        pending = started
        val device = try {
            withTimeout(connectTimeoutMs) { started.connect(phoneName()) }
        } catch (e: TimeoutCancellationException) {
            throw PairFailure(PairProblem.UNREACHABLE, e)
        } catch (e: CancellationException) {
            started.close() // stopped while waiting: stop serving
            throw e
        }
        current.value = PairStep.Checking(device.name, device.verificationCode, started.isPhone)
    }

    /** Shows this phone's code and waits, without a time limit, for a phone to scan it. */
    private suspend fun host() {
        val shown = linked().show()
        pending = shown
        current.value = PairStep.Showing(shown.code)
        val device = try {
            shown.connect(phoneName())
        } catch (e: CancellationException) {
            shown.close() // stopped while showing: withdraw the code
            throw e
        }
        current.value = PairStep.Checking(device.name, device.verificationCode, phone = true)
    }

    private suspend fun linked(): DeviceLinker = try {
        linker()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw PairFailure(PairProblem.NOT_STARTED, e)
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
