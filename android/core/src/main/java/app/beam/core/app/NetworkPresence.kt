package app.beam.core.app

import android.content.Context
import android.util.Log
import app.beam.core.Engine
import app.beam.core.discovery.BeaconAnnouncer
import app.beam.core.discovery.NearbyBrowser
import app.beam.core.discovery.NearbyDevice
import app.beam.core.transfers.Receiving
import app.beam.core.transfers.Sending
import app.beam.core.trust.DeviceKind
import app.beam.core.trust.TrustedDevice
import app.beam.core.trust.TrustedDevices
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/** [PresenceParts] on the real network: the receive loop, mDNS beacons and discovery. */
internal class NetworkPresence(
    context: Context,
    engine: Engine,
    private val receiving: Receiving,
    private val sending: Sending,
    private val trusted: TrustedDevices,
    scope: CoroutineScope
) : PresenceParts {
    private val announcer = BeaconAnnouncer(context, engine, scope)
    private val browser = NearbyBrowser(context, ::phones)

    override suspend fun listen() = receiving.run()

    override val port: Flow<Int?> = receiving.port

    override fun announce(port: Int) = announcer.start(port)

    override fun withdraw() = announcer.stop()

    override fun discover(): Flow<List<NearbyDevice>> = browser.nearby()

    override suspend fun resume(nearby: Flow<List<NearbyDevice>>) =
        sending.resumeWhenNearby(nearby, ::phones)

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
