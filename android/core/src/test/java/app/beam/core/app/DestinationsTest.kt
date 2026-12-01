package app.beam.core.app

import app.beam.core.SessionCipher
import app.beam.core.clipboard.LinkedDevice
import app.beam.core.discovery.NearbyDevice
import app.beam.core.trust.DeviceKind
import app.beam.core.trust.TrustedDevice
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinationsTest {
    private fun device(id: String, kind: DeviceKind, pairedAt: Long) = TrustedDevice(
        deviceId = id,
        publicKey = id.toByteArray(),
        name = "Device $id",
        cipher = SessionCipher.AES_GCM,
        discoveryKey = ByteArray(32),
        pairedAtMillis = pairedAt,
        kind = kind
    )

    private val pixel = device("pixel", DeviceKind.PHONE, pairedAt = 4)
    private val mac = device("mac", DeviceKind.BROWSER, pairedAt = 3)
    private val tab = device("tab", DeviceKind.PHONE, pairedAt = 2)
    private val pc = device("pc", DeviceKind.BROWSER, pairedAt = 1)
    private val trusted = listOf(pixel, mac, tab, pc)

    private fun nearby(device: TrustedDevice, compatible: Boolean = true) = NearbyDevice(
        device,
        listOf(InetAddress.getByName("192.168.1.20")),
        port = 41_000,
        compatible = compatible
    )

    private fun linked(device: TrustedDevice) = LinkedDevice(7, device.name, device.publicKey)

    @Test
    fun nothingNearbyOrLinkedListsEveryDeviceAsAway() {
        val all = destinationsOf(trusted, emptyList(), emptyList())
        assertEquals(listOf("pixel", "mac", "tab", "pc"), all.map { it.deviceId })
        assertTrue(all.none { it.reachable })
    }

    @Test
    fun nearbyPhonesAndLinkedBrowsersComeFirst() {
        val all = destinationsOf(trusted, listOf(nearby(tab)), listOf(linked(pc)))
        assertEquals(listOf("tab", "pc", "pixel", "mac"), all.map { it.deviceId })
        assertEquals(listOf(true, true, false, false), all.map { it.reachable })
        assertEquals(DeviceKind.PHONE, all[0].kind)
        assertEquals("Device pc", all[1].name)
    }

    @Test
    fun aBrowserIsMatchedByItsKeyAndAPhoneByItsId() {
        val stranger = device("stranger", DeviceKind.PHONE, pairedAt = 0)
        val all = destinationsOf(
            trusted,
            nearby = listOf(nearby(stranger)),
            linked = listOf(LinkedDevice(8, "Device mac", "someone else".toByteArray()))
        )
        assertTrue("neither belongs to a trusted device", all.none { it.reachable })
    }

    @Test
    fun aPhoneOnAnotherVersionIsOutdatedNotReachable() {
        val pixelThere = destinationsOf(
            trusted,
            listOf(nearby(pixel, compatible = false)),
            emptyList()
        )
            .first { it.deviceId == "pixel" }
        assertFalse(pixelThere.reachable)
        assertTrue(pixelThere.outdated)
    }
}
