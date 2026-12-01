package app.beam.pair

import app.beam.core.BeamException
import app.beam.core.PairingCodeKind
import app.beam.core.clipboard.BrowserLinking
import app.beam.core.clipboard.PendingLink
import app.beam.core.network.PhoneAddresses
import app.beam.core.pairing.NoLocalAddress
import app.beam.core.pairing.PhonePairing
import app.beam.core.pairingCodeKind
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pairs through Beam's engine: computers through [BrowserLinking], phones through
 * [PhonePairing]. Explains each failure as a [PairProblem].
 */
class EngineLinker(
    private val linking: BrowserLinking,
    private val phones: PhonePairing,
    private val hasAddress: () -> Boolean = { PhoneAddresses.find().isNotEmpty() }
) : DeviceLinker {
    override suspend fun start(code: String): PendingDevice = withContext(Dispatchers.IO) {
        if (!hasAddress()) throw PairFailure(PairProblem.NO_WIFI)
        val kind = try {
            pairingCodeKind(code)
        } catch (e: BeamException) {
            throw PairFailure(PairProblem.BAD_CODE, e)
        }
        when (kind) {
            PairingCodeKind.BROWSER -> computer(code)
            PairingCodeKind.DEVICE -> ScannedPhone(phones, code)
        }
    }

    override suspend fun show(): ShownDevice = withContext(Dispatchers.IO) {
        try {
            ShownPhone(phones.show())
        } catch (e: NoLocalAddress) {
            throw PairFailure(PairProblem.NO_WIFI, e)
        } catch (e: BeamException) {
            throw PairFailure(PairProblem.UNEXPECTED, e)
        }
    }

    private suspend fun computer(code: String): PendingDevice {
        val pending = try {
            linking.start(code)
        } catch (e: BeamException.Protocol) {
            throw PairFailure(PairProblem.BAD_CODE, e)
        } catch (e: BeamException.Network) {
            throw PairFailure(PairProblem.SERVICE, e)
        }
        return Computer(pending)
    }
}

/** Saves a device as trusted off the main thread, explaining a failure. */
internal suspend fun saving(block: suspend () -> Unit) = withContext(Dispatchers.IO) {
    try {
        block()
    } catch (e: IOException) {
        throw PairFailure(PairProblem.STORAGE, e)
    } catch (e: BeamException) {
        throw PairFailure(PairProblem.UNEXPECTED, e)
    }
}

private class Computer(private val link: PendingLink) : PendingDevice {
    override val isPhone = false

    override suspend fun connect(phoneName: String): DeviceToCheck = try {
        link.connect(phoneName).let { DeviceToCheck(it.name, it.verificationCode) }
    } catch (e: BeamException) {
        throw PairFailure(PairProblem.UNREACHABLE, e)
    }

    override suspend fun trust(name: String) = saving { link.trust(name) }

    override fun close() = link.close()
}
