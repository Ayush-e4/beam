package app.beam.core.app

import android.util.Log
import app.beam.core.BeamException
import app.beam.core.PeerIntroduction
import app.beam.core.discovery.NearbyDevice
import app.beam.core.trust.TrustedDevices
import java.io.IOException
import kotlinx.coroutines.flow.Flow

/**
 * After a trusted phone was removed, this phone has a new discovery key that the phones it
 * kept don't know, so they can't find it. This phone still finds them: whenever one that is
 * behind shows up nearby, [tell] it the new key (and learn its own), then mark it up to date.
 * A phone that couldn't be told is tried again [RETRY_MS] later, while still nearby.
 */
internal class KeyRefresh(
    private val trusted: TrustedDevices,
    /** Tells the phone this one's name and key; throws [BeamException] if it can't. */
    private val tell: suspend (NearbyDevice) -> PeerIntroduction,
    private val clock: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = { Log.w(TAG, it) }
) {
    private val lastTried = HashMap<String, Long>()

    /** Tells each phone that is behind once it is in [nearby], until cancelled. */
    suspend fun follow(nearby: Flow<List<NearbyDevice>>) {
        nearby.collect { devices -> devices.forEach { refresh(it) } }
    }

    private suspend fun refresh(nearby: NearbyDevice) {
        val id = nearby.device.deviceId
        val (generation, behind) = try {
            trusted.generation() to trusted.behind().any { it.deviceId == id }
        } catch (e: IOException) {
            log("trusted devices unreadable; not refreshing: ${e.message}")
            return
        }
        val now = clock()
        val since = lastTried[id]
        if (!behind || !nearby.compatible || (since != null && now - since < RETRY_MS)) return
        lastTried[id] = now
        try {
            trusted.refreshed(nearby.device, generation, tell(nearby))
            lastTried.remove(id)
        } catch (e: BeamException) {
            log("couldn't tell ${nearby.device.name} this phone's new key: ${e.message}")
        } catch (e: IOException) {
            log("couldn't keep ${nearby.device.name}'s answer: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "BeamKeyRefresh"

        /** How long to wait before telling a phone again after it failed. */
        const val RETRY_MS = 60_000L
    }
}
