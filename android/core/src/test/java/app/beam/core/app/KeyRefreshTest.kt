package app.beam.core.app

import app.beam.core.BeamException
import app.beam.core.NetworkFailure
import app.beam.core.PeerIntroduction
import app.beam.core.SessionCipher
import app.beam.core.discovery.NearbyDevice
import app.beam.core.trust.DeviceKind
import app.beam.core.trust.TrustedDevice
import app.beam.core.trust.TrustedDevices
import java.io.File
import java.net.InetAddress
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** After a removal, phones kept are told this phone's new key once they show up nearby. */
class KeyRefreshTest {
    @get:Rule val folder = TemporaryFolder()

    private val trusted by lazy { TrustedDevices(File(folder.root, "trusted.bin")) { throw it } }
    private val told = mutableListOf<String>()
    private var now = 0L
    private var fails = false

    private fun device(n: Int) = TrustedDevice(
        "id-$n",
        ByteArray(32) { n.toByte() },
        "Phone $n",
        SessionCipher.AES_GCM,
        ByteArray(32),
        pairedAtMillis = n.toLong(),
        kind = DeviceKind.PHONE
    )

    private fun nearby(device: TrustedDevice, compatible: Boolean = true) =
        NearbyDevice(device, listOf(InetAddress.getByName("192.0.2.1")), 4000, compatible)

    private val refresh by lazy {
        KeyRefresh(
            trusted,
            tell = { nearby ->
                told += nearby.device.deviceId
                if (fails) throw BeamException.Network("no answer", NetworkFailure.NO_ANSWER)
                PeerIntroduction("${nearby.device.name} renamed", ByteArray(32) { 5 })
            },
            clock = { now },
            log = {}
        )
    }

    /** Phones 1 and 2 trusted, then phone 3 removed: both are behind. */
    private fun afterARemoval(): List<TrustedDevice> {
        listOf(device(1), device(2), device(3)).forEach(trusted::add)
        trusted.remove("id-3")
        return trusted.all()
    }

    @Test
    fun `phones behind are told once and marked up to date`() = runTest {
        val (two, one) = afterARemoval()

        refresh.follow(flowOf(listOf(nearby(one)), listOf(nearby(one), nearby(two))))

        assertEquals(listOf("id-1", "id-2"), told)
        assertEquals(emptyList<TrustedDevice>(), trusted.behind())
        assertEquals("Phone 1 renamed", trusted.all().last().name)
    }

    @Test
    fun `phones that know the key, or speak another version, are left alone`() = runTest {
        trusted.add(device(1))
        refresh.follow(flowOf(listOf(nearby(trusted.all().single()))))
        val (two, one) = afterARemoval()
        refresh.follow(flowOf(listOf(nearby(one, compatible = false))))
        assertEquals(emptyList<String>(), told)
        assertEquals(setOf("id-1", "id-2"), trusted.behind().map { it.deviceId }.toSet())
        assertEquals("Phone 2", two.name)
    }

    @Test
    fun `a phone that couldn't be told is tried again a minute later`() = runTest {
        val (_, one) = afterARemoval()
        fails = true
        refresh.follow(flowOf(listOf(nearby(one)), listOf(nearby(one))))
        assertEquals("not again straight away", listOf("id-1"), told)

        now += KeyRefresh.RETRY_MS
        fails = false
        refresh.follow(flowOf(listOf(nearby(one))))
        assertEquals(listOf("id-1", "id-1"), told)
        assertEquals(listOf("id-2"), trusted.behind().map { it.deviceId })
    }
}
