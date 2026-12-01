package app.beam.core.pairing

import app.beam.core.BeamException
import app.beam.core.Engine
import app.beam.core.PairedDevice
import app.beam.core.PairingHost
import app.beam.core.SessionCipher
import app.beam.core.network.PhoneAddresses
import app.beam.core.trust.DeviceKind
import app.beam.core.trust.TrustedDevice
import app.beam.core.trust.TrustedDevices
import java.io.IOException

/**
 * Pairing with another phone on the local network: this one [show]s a code for the other to
 * scan, or [scan]s the other's. Either way both get the same verification code, and nothing
 * is trusted until the person says the codes match ([PhoneToCheck.trust]).
 */
class PhonePairing(
    private val engine: Engine,
    private val trusted: TrustedDevices,
    private val cipher: SessionCipher,
    /** This phone's local addresses, best first, for the code to tell the scanner. */
    private val addresses: () -> List<String> = { PhoneAddresses.find() },
    private val clock: () -> Long = System::currentTimeMillis
) {
    /**
     * Starts showing a code. Close it to withdraw the code.
     *
     * @throws NoLocalAddress if this phone has no address another phone could reach.
     * @throws BeamException.Network if it can't accept connections.
     */
    suspend fun show(): ShownCode {
        val reachable = addresses().take(MAX_ADDRESSES)
        if (reachable.isEmpty()) throw NoLocalAddress()
        val host = engine.hostPairing(cipher)
        return try {
            ShownCode(host, host.code(reachable), ::toCheck)
        } catch (e: BeamException) {
            host.close()
            throw e
        }
    }

    /**
     * Pairs with the phone showing [code], introducing this one as [phoneName].
     *
     * @throws BeamException.Protocol if [code] isn't a Beam pairing code.
     * @throws BeamException.Network if that phone can't be reached.
     * @throws BeamException.Crypto if the phone that answered isn't the one in the code.
     */
    suspend fun scan(code: String, phoneName: String): PhoneToCheck =
        toCheck(engine.pairWith(code, phoneName, null))

    private fun toCheck(paired: PairedDevice) = PhoneToCheck(paired, trusted, clock)

    private companion object {
        /** The most addresses a pairing code carries. */
        const val MAX_ADDRESSES = 4
    }
}

/** A code this phone shows; [code] is the text for the QR code. */
class ShownCode internal constructor(
    private val host: PairingHost,
    val code: String,
    private val toCheck: (PairedDevice) -> PhoneToCheck
) : AutoCloseable {
    /** Waits for a phone to scan [code] and pair, introducing this one as [phoneName]. */
    suspend fun waitForPhone(phoneName: String): PhoneToCheck =
        toCheck(host.waitForDevice(phoneName))

    override fun close() = host.close()
}

/** A phone that paired: the person compares [verificationCode] with the one on its screen. */
class PhoneToCheck internal constructor(
    private val paired: PairedDevice,
    private val trusted: TrustedDevices,
    private val clock: () -> Long
) {
    /** The name the other phone gave. */
    val name: String get() = paired.name

    val verificationCode: String get() = paired.verificationCode

    /**
     * The codes match: trust it under [name] (its own name when blank), and return the record.
     *
     * @throws IOException if the trusted devices can't be saved.
     */
    fun trust(name: String = ""): TrustedDevice {
        val device = TrustedDevice.from(paired, clock(), DeviceKind.PHONE)
            .copy(name = name.trim().ifEmpty { paired.name })
        trusted.add(device)
        return device
    }
}

/** This phone has no Wi-Fi (or other local network) address another phone could reach. */
class NoLocalAddress : Exception("no local network address to show in a pairing code")
