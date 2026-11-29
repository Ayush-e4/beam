package app.beam.pair

import app.beam.core.BeamException
import app.beam.core.clipboard.BrowserLinking
import app.beam.core.clipboard.BrowserToCheck
import app.beam.core.clipboard.PendingLink
import app.beam.core.network.PhoneAddresses
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pairs through Beam's engine ([BrowserLinking]), explaining each failure as a [PairProblem]. */
class EngineLinker(
    private val linking: BrowserLinking,
    private val hasAddress: () -> Boolean = { PhoneAddresses.find().isNotEmpty() }
) : BrowserLinker {
    override suspend fun start(code: String): PendingBrowser = withContext(Dispatchers.IO) {
        if (!hasAddress()) throw PairFailure(PairProblem.NO_WIFI)
        val pending = try {
            linking.start(code)
        } catch (e: BeamException.Protocol) {
            throw PairFailure(PairProblem.BAD_CODE, e)
        } catch (e: BeamException.Network) {
            throw PairFailure(PairProblem.SERVICE, e)
        }
        EnginePending(pending)
    }
}

private class EnginePending(private val link: PendingLink) : PendingBrowser {
    override suspend fun connect(phoneName: String): BrowserToCheck = try {
        link.connect(phoneName)
    } catch (e: BeamException) {
        throw PairFailure(PairProblem.UNREACHABLE, e)
    }

    override suspend fun trust(name: String) {
        withContext(Dispatchers.IO) {
            try {
                link.trust(name)
            } catch (e: IOException) {
                throw PairFailure(PairProblem.STORAGE, e)
            } catch (e: BeamException) {
                throw PairFailure(PairProblem.UNEXPECTED, e)
            }
        }
    }

    override fun close() = link.close()
}
