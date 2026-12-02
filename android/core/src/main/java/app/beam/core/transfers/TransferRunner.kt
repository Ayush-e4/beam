package app.beam.core.transfers

import app.beam.core.BeamException
import app.beam.core.ProgressListener
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Runs transfers in [scope], which should live as long as the app process (not a screen), and
 * keeps [registry] up to date. [onStarted] runs whenever a transfer starts: the hook that keeps
 * the process alive while transfers run.
 */
class TransferRunner(
    private val scope: CoroutineScope,
    private val registry: TransferRegistry,
    private val onStarted: () -> Unit
) {
    /**
     * Starts a transfer and returns its ID. [work] does it, reporting to the [RunningTransfer]
     * it is given, and returns how it ended ([TransferState.Done] or [TransferState.Declined]).
     * Engine and storage errors end it as [TransferState.Failed]; cancelling ends it as
     * [TransferState.Cancelled]. [onEnded] hears how it ended, and the error or cancellation
     * behind it if any, just before [registry] shows it ended.
     */
    fun start(
        direction: Direction,
        title: String,
        bytesTotal: Long,
        onEnded: (TransferState.Ended, Throwable?) -> Unit = { _, _ -> },
        work: suspend (RunningTransfer) -> TransferState.Ended
    ): Long {
        var id = 0L
        val progress = RunningTransfer { done, total ->
            registry.progress(id, done.toLong(), total.toLong())
        }
        val job = scope.launch(start = CoroutineStart.LAZY) {
            var cause: Throwable? = null
            val ended = try {
                work(progress)
            } catch (e: CancellationException) {
                onEnded(TransferState.Cancelled, e)
                registry.end(id, TransferState.Cancelled)
                throw e
            } catch (e: BeamException.Cancelled) {
                cause = e // the other device cancelled it
                TransferState.Cancelled
            } catch (e: DeviceUnreachable) {
                cause = e
                TransferState.Failed(e.message.orEmpty(), e.problem)
            } catch (e: BeamException) {
                cause = e
                TransferState.Failed(e.reason())
            } catch (e: IOException) {
                cause = e
                TransferState.Failed(e.message ?: "could not read or save the files")
            }
            onEnded(ended, cause)
            registry.end(id, ended)
        }
        id = registry.add(direction, title, bytesTotal, job, progress::cancellingByPerson)
        onStarted()
        job.start()
        return id
    }
}

/** The engine's explanation, without UniFFI's "detail=" wrapping. */
internal fun BeamException.reason(): String = when (this) {
    is BeamException.Network -> detail
    is BeamException.Storage -> detail
    is BeamException.Permission -> detail
    is BeamException.Protocol -> detail
    is BeamException.Crypto -> detail
    is BeamException.Cancelled -> detail
    is BeamException.Internal -> detail
}

/**
 * A running transfer: where its work reports progress, and how the engine hears that the
 * person is the one cancelling it.
 */
class RunningTransfer internal constructor(
    private val report: (bytesDone: ULong, bytesTotal: ULong) -> Unit
) : ProgressListener {
    @Volatile
    private var tell: (() -> Unit)? = null

    override fun onProgress(bytesDone: ULong, bytesTotal: ULong) = report(bytesDone, bytesTotal)

    /**
     * Runs [block]; if the person cancels meanwhile, [tell] runs first (the engine's
     * `cancelByPerson`), so the other device hears it was cancelled. Any other cancel, such as
     * Android stopping the app, just drops the link and the transfer resumes later.
     */
    suspend fun <T> tellingWhenCancelled(tell: () -> Unit, block: suspend () -> T): T {
        this.tell = tell
        try {
            return block()
        } finally {
            this.tell = null
        }
    }

    internal fun cancellingByPerson() {
        try {
            tell?.invoke()
        } catch (e: IllegalStateException) {
            // The engine's object was just closed: the transfer ended, so there is no one to tell.
        }
    }
}
