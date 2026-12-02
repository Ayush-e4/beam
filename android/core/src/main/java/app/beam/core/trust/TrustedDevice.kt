package app.beam.core.trust

import app.beam.core.PairedDevice
import app.beam.core.SessionCipher

/** What kind of device was paired: phones are found on the network, browsers in rooms. */
enum class DeviceKind { PHONE, BROWSER }

/**
 * A device this phone paired with. [discoveryKey] is the only secret: it lets this phone
 * recognise the device's discovery beacons on the network. [knowsGeneration] is the discovery
 * generation of this phone's own key that the device has: below the current one, it can't
 * recognise this phone until told the new key.
 */
data class TrustedDevice(
    val deviceId: String,
    val publicKey: ByteArray,
    val name: String,
    val cipher: SessionCipher,
    val discoveryKey: ByteArray,
    val pairedAtMillis: Long,
    val kind: DeviceKind = DeviceKind.PHONE,
    val knowsGeneration: Int = 0
) {
    override fun equals(other: Any?): Boolean = other is TrustedDevice &&
        deviceId == other.deviceId &&
        publicKey.contentEquals(other.publicKey) &&
        name == other.name &&
        cipher == other.cipher &&
        discoveryKey.contentEquals(other.discoveryKey) &&
        pairedAtMillis == other.pairedAtMillis &&
        kind == other.kind &&
        knowsGeneration == other.knowsGeneration

    override fun hashCode(): Int = deviceId.hashCode()

    override fun toString(): String = "TrustedDevice(deviceId=$deviceId, name=$name)"

    companion object {
        /** The record to keep after pairing with [device], a [kind], at [nowMillis]. */
        fun from(device: PairedDevice, nowMillis: Long, kind: DeviceKind = DeviceKind.PHONE) =
            TrustedDevice(
                device.deviceId,
                device.publicKey,
                device.name,
                device.cipher,
                device.discoveryKey,
                nowMillis,
                kind
            )
    }
}
