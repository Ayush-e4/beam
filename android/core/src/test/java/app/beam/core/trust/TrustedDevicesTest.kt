package app.beam.core.trust

import app.beam.core.PeerIntroduction
import app.beam.core.SessionCipher
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TrustedDevicesTest {
    @get:Rule val folder = TemporaryFolder()

    private val file get() = File(folder.root, "trust/trusted-devices.bin")

    private fun device(n: Int, name: String = "Phone $n", at: Long = n.toLong()) = TrustedDevice(
        "id-$n",
        ByteArray(32) { n.toByte() },
        name,
        SessionCipher.AES_GCM,
        discoveryKey = ByteArray(32) { (n + 100).toByte() },
        pairedAtMillis = at
    )

    @Test
    fun `devices survive a restart, newest first`() {
        TrustedDevices(file).apply {
            add(device(1))
            add(device(2))
        }
        assertEquals(listOf(device(2), device(1)), TrustedDevices(file).all())
    }

    @Test
    fun `every cipher survives a restart`() {
        val devices = SessionCipher.entries.mapIndexed { n, cipher ->
            device(n).copy(cipher = cipher)
        }
        TrustedDevices(file).apply { devices.forEach(::add) }
        assertEquals(devices.reversed(), TrustedDevices(file).all())
    }

    @Test
    fun `browsers are kept apart from phones`() {
        val browser = device(3, name = "Chrome on Mac").copy(kind = DeviceKind.BROWSER)
        TrustedDevices(file).apply {
            add(device(1))
            add(browser)
        }
        val reloaded = TrustedDevices(file)
        assertEquals(listOf(browser), reloaded.browsers())
        assertEquals(DeviceKind.PHONE, reloaded.find(ByteArray(32) { 1 })?.kind)
    }

    @Test
    fun `re-pairing replaces the old record`() {
        val store = TrustedDevices(file)
        store.add(device(1))
        store.add(device(1, name = "Renamed", at = 10))
        assertEquals(listOf(device(1, name = "Renamed", at = 10)), TrustedDevices(file).all())
    }

    @Test
    fun `devices are found by public key`() {
        val store = TrustedDevices(file)
        store.add(device(1))
        store.add(device(2))
        assertEquals("Phone 2", store.find(ByteArray(32) { 2 })?.name)
        assertNull(store.find(ByteArray(32) { 9 }))
    }

    @Test
    fun `removing stops trusting a device`() {
        val store = TrustedDevices(file)
        store.add(device(1))
        assertTrue(store.remove("id-1"))
        assertFalse(store.remove("id-1"))
        assertEquals(emptyList<TrustedDevice>(), TrustedDevices(file).all())
        assertFalse(File(file.path + ".tmp").exists())
    }

    @Test
    fun `removing a phone moves to a new discovery generation that kept phones are behind`() {
        val store = TrustedDevices(file)
        store.add(device(1))
        store.add(device(2))
        store.add(device(3).copy(kind = DeviceKind.BROWSER))
        assertEquals(0, store.generation())

        store.remove("id-3") // a browser can't look for beacons: no new key needed
        assertEquals(0, store.generation())
        store.remove("id-1")

        val reloaded = TrustedDevices(file)
        assertEquals(1, reloaded.generation())
        assertEquals(listOf("id-2"), reloaded.behind().map { it.deviceId })
    }

    @Test
    fun `a phone told the new key is up to date, with the name and key it answered`() {
        val store = TrustedDevices(file)
        store.add(device(1))
        store.add(device(2))
        store.remove("id-1")
        val kept = store.all().single()
        val answer = PeerIntroduction("Pixel 9 Pro", ByteArray(32) { 55 })

        store.refreshed(kept, generation = 1, answer)

        val now = TrustedDevices(file).all().single()
        assertEquals(emptyList<TrustedDevice>(), TrustedDevices(file).behind())
        assertEquals("Pixel 9 Pro", now.name)
        assertTrue(now.discoveryKey.contentEquals(answer.discoveryKey))
        store.remove("id-2")
        store.refreshed(kept, generation = 2, answer) // removed meanwhile: nothing comes back
        assertEquals(emptyList<TrustedDevice>(), TrustedDevices(file).all())
    }

    @Test
    fun `phones paired after a removal already know the new key`() {
        val store = TrustedDevices(file)
        store.add(device(1))
        store.remove("id-1")
        store.add(device(2))
        assertEquals(1, store.all().single().knowsGeneration)
        assertEquals(emptyList<TrustedDevice>(), store.behind())
    }

    @Test
    fun `a trusted device that says its new name and key is updated, others are not`() {
        val store = TrustedDevices(file)
        store.add(device(1))
        val key = ByteArray(32) { 77 }
        assertTrue(store.refreshDevice(ByteArray(32) { 1 }, "Renamed", key))
        assertFalse(store.refreshDevice(ByteArray(32) { 9 }, "Stranger", key))
        val kept = TrustedDevices(file).all().single()
        assertEquals("Renamed", kept.name)
        assertTrue(kept.discoveryKey.contentEquals(key))
    }

    @Test
    fun `a file from before generations keeps its devices at generation 0`() {
        // Format 3: no generation, and devices without the generation they know.
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeByte(3)
            out.writeInt(1)
            out.writeUTF("phone-1")
            out.writeShort(32)
            out.write(ByteArray(32) { 7 })
            out.writeUTF("Pixel")
            out.writeUTF(SessionCipher.AES_GCM.name)
            out.writeShort(32)
            out.write(ByteArray(32) { 9 })
            out.writeLong(42)
            out.writeUTF(DeviceKind.PHONE.name)
        }
        file.parentFile?.mkdirs()
        file.writeBytes(bytes.toByteArray())

        val store = TrustedDevices(file)
        assertEquals(0, store.generation())
        assertEquals("Pixel" to 0, store.all().single().let { it.name to it.knowsGeneration })
    }

    @Test
    fun `a file from before device kinds is read as browsers`() {
        // Format 2: the same record without its kind, written by the pairing screens.
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeByte(2)
            out.writeInt(1)
            out.writeUTF("browser-1")
            out.writeShort(32)
            out.write(ByteArray(32) { 7 })
            out.writeUTF("Chrome on Mac")
            out.writeUTF(SessionCipher.CHA_CHA_POLY.name)
            out.writeShort(32)
            out.write(ByteArray(32) { 9 })
            out.writeLong(42)
        }
        file.parentFile?.mkdirs()
        file.writeBytes(bytes.toByteArray())

        val kept = TrustedDevices(file).browsers().single()
        assertEquals("Chrome on Mac" to DeviceKind.BROWSER, kept.name to kept.kind)
        assertEquals(SessionCipher.CHA_CHA_POLY, kept.cipher)
    }

    @Test
    fun `an older file format is an error`() {
        TrustedDevices(file).add(device(1))
        file.writeBytes(file.readBytes().also { it[0] = 1 })
        assertThrows(IOException::class.java) { TrustedDevices(file).all() }
    }

    @Test
    fun `the engine asks by public key and an unreadable list trusts nobody`() {
        val store = TrustedDevices(file)
        store.add(device(1))
        assertTrue(store.isTrusted(ByteArray(32) { 1 }))
        assertFalse(store.isTrusted(ByteArray(32) { 2 }))
        file.writeBytes(byteArrayOf(7))
        val reported = mutableListOf<IOException>()
        assertFalse(TrustedDevices(file) { reported += it }.isTrusted(ByteArray(32) { 1 }))
        assertEquals("the failure is reported, not hidden", 1, reported.size)
    }

    @Test
    fun `no file means no trusted devices`() {
        assertEquals(emptyList<TrustedDevice>(), TrustedDevices(file).all())
    }

    @Test
    fun `a damaged file is an error, not an empty list`() {
        TrustedDevices(file).add(device(1))
        file.writeBytes(file.readBytes().copyOf(10))
        assertThrows(IOException::class.java) { TrustedDevices(file).all() }
        file.writeBytes(byteArrayOf(7))
        assertThrows(IOException::class.java) { TrustedDevices(file).all() }
    }
}
