package app.beam.core.app

import android.util.Log
import app.beam.core.BeamException
import app.beam.core.clipboard.LinkedDevice
import app.beam.core.discovery.NearbyDevice
import app.beam.core.transfers.SourceKind
import app.beam.core.trust.DeviceKind
import app.beam.core.trust.TrustedDevice
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/**
 * A trusted device files can go to, as it is right now: a phone [nearby] with Beam open, a
 * browser [linked] to this phone, or neither, while it is away. Pass it back to [send].
 */
@ConsistentCopyVisibility
data class Destination internal constructor(
    val deviceId: String,
    val name: String,
    val kind: DeviceKind,
    internal val nearby: NearbyDevice?,
    internal val linked: LinkedDevice?
) {
    /** Whether files can go to it now. */
    val reachable: Boolean get() = linked != null || nearby?.compatible == true

    /** A phone nearby whose Beam speaks another version: one of the two needs updating. */
    val outdated: Boolean get() = nearby != null && !nearby.compatible
}

/**
 * The trusted devices as [Destination]s, reachable ones first, otherwise most recently paired
 * first. Browsers count as reachable while [linked]; phones while [nearby].
 */
internal fun destinationsOf(
    trusted: List<TrustedDevice>,
    nearby: List<NearbyDevice>,
    linked: List<LinkedDevice>
): List<Destination> = trusted.map { device ->
    when (device.kind) {
        DeviceKind.PHONE -> Destination(
            device.deviceId,
            device.name,
            device.kind,
            nearby = nearby.firstOrNull { it.device.deviceId == device.deviceId },
            linked = null
        )
        DeviceKind.BROWSER -> Destination(
            device.deviceId,
            device.name,
            device.kind,
            nearby = null,
            linked = linked.firstOrNull { it.publicKey.contentEquals(device.publicKey) }
        )
    }
}.sortedByDescending { it.reachable } // stable: keeps the trusted order within each group

/** Where files can go, updated as devices are paired, come near, link or go away. */
fun BeamParts.destinations(): Flow<List<Destination>> =
    combine(trusted.changes, presence.nearby, clipLinks.linked) { _, nearby, linked ->
        val all = try {
            trusted.all()
        } catch (e: IOException) {
            Log.e(TAG, "trusted devices unreadable; listing none", e)
            emptyList()
        }
        destinationsOf(all, nearby, linked)
    }.flowOn(Dispatchers.IO)

/**
 * Sends [sources] (paths or content URIs, by [kind]) to [to] as it was when listed. Returns
 * false if it can't be reached that way any more: the browser unlinked, or the phone wasn't
 * nearby. A phone that goes away mid-send gets the rest once it is nearby again.
 *
 * @throws IOException if the files can't be read or the send can't be remembered.
 * @throws BeamException if the files can't be sent as they are.
 */
suspend fun BeamParts.send(to: Destination, kind: SourceKind, sources: List<String>): Boolean {
    to.linked?.let { return sendToLinked(it, kind, sources) != null }
    val phone = to.nearby?.takeIf { it.compatible } ?: return false
    sending.send(phone, kind, sources)
    return true
}

private const val TAG = "BeamDestinations"
