package app.beam.core.app

import android.content.Context
import android.util.Log
import app.beam.core.BeamException
import app.beam.core.Engine
import app.beam.core.NetworkFailure
import app.beam.core.PeerIntroduction
import app.beam.core.discovery.BeaconAnnouncer
import app.beam.core.discovery.NearbyBrowser
import app.beam.core.discovery.NearbyDevice
import app.beam.core.network.LocalNetworks
import app.beam.core.transfers.Receiving
import app.beam.core.transfers.Sending
import app.beam.core.trust.DeviceKind
import app.beam.core.trust.TrustedDevice
import app.beam.core.trust.TrustedDevices
import java.io.IOException
import java.net.Inet4Address
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/** [PresenceParts] on the real network: the receive loop, mDNS beacons and discovery. */
internal class NetworkPresence(
    context: Context,
    private val engine: Engine,
    private val receiving: Receiving,
    private val sending: Sending,
    private val trusted: TrustedDevices,
    private val networks: LocalNetworks,
    scope: CoroutineScope
) : PresenceParts {
    private val announcer = BeaconAnnouncer(context, engine, scope)
    private val browser = NearbyBrowser(context, ::phones)
    private val keys = KeyRefresh(trusted, ::tell)

    override suspend fun listen() = receiving.run()

    override val port: Flow<Int?> = receiving.port

    override fun announce(port: Int) = announcer.start(port)

    override fun withdraw() = announcer.stop()

    override fun discover(): Flow<List<NearbyDevice>> = browser.nearby()

    override suspend fun resume(nearby: Flow<List<NearbyDevice>>) =
        sending.resumeWhenNearby(nearby, ::phones)

    override suspend fun refresh(nearby: Flow<List<NearbyDevice>>) = keys.follow(nearby)

    /** Tells [nearby] this phone's name and discovery key at each of its addresses in turn. */
    private suspend fun tell(nearby: NearbyDevice): PeerIntroduction {
        val device = nearby.device
        var last: BeamException? = null
        for (address in nearby.addresses.sortedBy { if (it is Inet4Address) 0 else 1 }) {
            val host = address.hostAddress ?: continue
            try {
                val network = networks.networkFor(address)?.toULong()
                val port = nearby.port.toUShort()
                return engine.refreshPeer(host, port, device.publicKey, device.cipher, network)
            } catch (e: BeamException.Network) {
                last = e
            }
        }
        throw last
            ?: BeamException.Network("${device.name} has no address", NetworkFailure.NO_ANSWER)
    }

    /** The trusted phones (browsers are met through signaling, not found nearby). */
    private fun phones(): List<TrustedDevice> = try {
        trusted.all().filter { it.kind == DeviceKind.PHONE }
    } catch (e: IOException) {
        Log.e(TAG, "trusted devices unreadable; looking for no phones", e)
        emptyList()
    }

    private companion object {
        const val TAG = "BeamPresence"
    }
}
