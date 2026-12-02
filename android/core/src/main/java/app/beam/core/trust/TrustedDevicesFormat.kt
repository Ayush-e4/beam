package app.beam.core.trust

import app.beam.core.SessionCipher
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException

/** What the trusted-devices file holds: this phone's discovery generation and the devices. */
internal data class TrustedList(val generation: Int, val devices: List<TrustedDevice>)

/**
 * The trusted-devices file. Format 4 starts with this phone's discovery generation and gives
 * each device the generation it knows; 3 added device kinds, 2 the discovery key. Nothing
 * shipped with 1.
 */
internal object TrustedDevicesFormat {
    private const val CURRENT: Byte = 4
    private const val KINDS: Byte = 3

    /** Written by the app's pairing screens before kinds, which paired browsers only. */
    private const val BROWSERS_ONLY: Byte = 2

    fun encode(list: TrustedList): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeByte(CURRENT.toInt())
            out.writeInt(list.generation)
            out.writeInt(list.devices.size)
            list.devices.forEach { out.writeDevice(it) }
        }
        return bytes.toByteArray()
    }

    @Throws(IOException::class)
    fun decode(bytes: ByteArray): TrustedList {
        try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val format = input.readByte()
                if (format !in BROWSERS_ONLY..CURRENT) {
                    throw IOException("unknown trusted-devices format $format")
                }
                val generation = if (format == CURRENT) input.readInt() else 0
                val devices = List(input.readInt()) { input.readDevice(format) }
                return TrustedList(generation, devices)
            }
        } catch (e: EOFException) {
            throw IOException("trusted-devices file is truncated", e)
        }
    }

    private fun DataOutputStream.writeDevice(device: TrustedDevice) {
        writeUTF(device.deviceId)
        writeShort(device.publicKey.size)
        write(device.publicKey)
        writeUTF(device.name)
        writeUTF(device.cipher.name)
        writeShort(device.discoveryKey.size)
        write(device.discoveryKey)
        writeLong(device.pairedAtMillis)
        writeUTF(device.kind.name)
        writeInt(device.knowsGeneration)
    }

    private fun DataInputStream.readDevice(format: Byte): TrustedDevice {
        val deviceId = readUTF()
        val key = ByteArray(readUnsignedShort()).also { readFully(it) }
        val name = readUTF()
        val cipherName = readUTF()
        val cipher =
            SessionCipher.entries.firstOrNull { it.name == cipherName }
                ?: throw IOException("unknown cipher \"$cipherName\" in trusted-devices file")
        val discoveryKey = ByteArray(readUnsignedShort()).also { readFully(it) }
        val pairedAt = readLong()
        val kind = if (format >= KINDS) readKind() else DeviceKind.BROWSER
        val knows = if (format == CURRENT) readInt() else 0
        return TrustedDevice(deviceId, key, name, cipher, discoveryKey, pairedAt, kind, knows)
    }

    private fun DataInputStream.readKind(): DeviceKind {
        val name = readUTF()
        return DeviceKind.entries.firstOrNull { it.name == name }
            ?: throw IOException("unknown device kind \"$name\" in trusted-devices file")
    }
}
