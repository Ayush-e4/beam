package app.beam.core.pairing

import app.beam.core.DeviceIdentity
import app.beam.core.Engine
import app.beam.core.PairingCodeKind
import app.beam.core.SessionCipher
import app.beam.core.pairingCodeKind
import app.beam.core.trust.DeviceKind
import app.beam.core.trust.TrustedDevices
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Two phones pair: one shows a code, the other scans it, and each trusts only on a yes. */
class PhonePairingTest {
    private val dir = createTempDirectory("phone-pairing").toFile()
    private val showerKeys = DeviceIdentity.generate()
    private val scannerKeys = DeviceIdentity.generate()

    @After
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun pairing(engine: Engine, list: TrustedDevices, addresses: List<String>) =
        PhonePairing(engine, list, SessionCipher.AES_GCM, { addresses }, { 1_000 })

    @Test
    fun bothSeeTheSameCodeAndTrustOnlyOnAYes() = runBlocking {
        val showerList = TrustedDevices(File(dir, "shower.bin"))
        val scannerList = TrustedDevices(File(dir, "scanner.bin"))
        Engine(showerKeys).use { shower ->
            Engine(scannerKeys).use { scanner ->
                val shown = pairing(shower, showerList, listOf("127.0.0.1")).show()
                assertEquals(PairingCodeKind.DEVICE, pairingCodeKind(shown.code))
                val waiting = async { shown.waitForPhone("Galaxy") }
                val scanned = pairing(scanner, scannerList, emptyList()).scan(shown.code, "Pixel")
                val showerSees = waiting.await()
                shown.close()

                assertEquals("Galaxy", scanned.name)
                assertEquals("Pixel", showerSees.name)
                assertEquals(showerSees.verificationCode, scanned.verificationCode)
                assertNull("nothing trusted before a yes", showerList.find(scannerKeys.publicKey()))

                val kept = showerSees.trust("  Ayush's Pixel ")
                assertEquals("Ayush's Pixel", kept.name)
                assertEquals(DeviceKind.PHONE, kept.kind)
                assertEquals(kept, showerList.find(scannerKeys.publicKey()))
                assertEquals("Galaxy", scanned.trust().name) // blank keeps its own name
            }
        }
    }

    @Test
    fun aPhoneWithNoAddressCantShowACode() {
        Engine(showerKeys).use { engine ->
            val list = TrustedDevices(File(dir, "list.bin"))
            assertThrows(NoLocalAddress::class.java) {
                runBlocking { pairing(engine, list, emptyList()).show() }
            }
        }
    }
}
