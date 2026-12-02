package app.beam.core.app

import android.content.Context
import android.util.Log
import app.beam.core.BeamException
import app.beam.core.Engine
import app.beam.core.SessionCipher
import app.beam.core.clipboard.BrowserMeetings
import app.beam.core.clipboard.ClipLinks
import app.beam.core.clipboard.LinkedDevice
import app.beam.core.identity.IdentityStore
import app.beam.core.identity.StoredIdentity
import app.beam.core.network.LocalNetworks
import app.beam.core.pairing.PhonePairing
import app.beam.core.transfers.OfferNotifications
import app.beam.core.transfers.OfferPrompts
import app.beam.core.transfers.PendingSends
import app.beam.core.transfers.Receiving
import app.beam.core.transfers.Sending
import app.beam.core.transfers.SourceKind
import app.beam.core.transfers.Transfers
import app.beam.core.transfers.note
import app.beam.core.trust.TrustedDevice
import app.beam.core.trust.TrustedDevices
import java.io.IOException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Everything Beam runs on, built once per process by [Beam]. */
class BeamParts internal constructor(
    /** This phone's identity, and whether it was just created or had to be replaced. */
    val identity: StoredIdentity,
    val engine: Engine,
    val trusted: TrustedDevices,
    val transfers: Transfers,
    val clipLinks: ClipLinks,
    /** Finds the local network for each address, so connections bypass a VPN. */
    val networks: LocalNetworks,
    val sending: Sending,
    val receiving: Receiving,
    /**
     * Waits for this phone's trusted browsers, while held: hold it while Beam is open. Null
     * in builds without a signaling service ([Signaling]).
     */
    val meetings: BrowserMeetings?,
    /** This phone on the local network while Beam is on screen, and the phones it finds. */
    val presence: LocalPresence
) {
    /**
     * Sends [sources] (paths or content URIs, by [kind]) to the linked browser [device] and
     * returns the transfer's ID, or null if it is no longer linked or no longer trusted.
     *
     * @throws IOException if the files or the trusted devices can't be read.
     * @throws BeamException if the files can't be sent as they are.
     */
    suspend fun sendToLinked(device: LinkedDevice, kind: SourceKind, sources: List<String>): Long? {
        val link = clipLinks.linkWith(device) ?: return null
        val browser = trusted.find(device.publicKey) ?: return null
        return sending.sendToLinked(browser, link, kind, sources)
    }

    /** Pairing with another phone: show a code, or scan one. */
    fun phonePairing(): PhonePairing = PhonePairing(engine, trusted, CIPHER)

    /**
     * Stops trusting [device] and ends its live link, if it is a linked browser. A removed
     * phone moves this one to a new discovery key: announced at once, so the removed phone
     * can't recognise it nearby, and told to the phones kept as they show up. Sends waiting
     * for the device are dropped when next tried. Reads and writes files: not on the main
     * thread.
     *
     * @throws IOException if the trusted devices can't be read or written.
     */
    fun forget(device: TrustedDevice) {
        val before = trusted.generation()
        if (!trusted.remove(device.deviceId)) return
        clipLinks.linked.value
            .filter { it.publicKey.contentEquals(device.publicKey) }
            .forEach(clipLinks::disconnect)
        val generation = trusted.generation()
        if (generation != before) {
            engine.setDiscoveryGeneration(generation.toUInt())
            presence.retry() // announces a beacon made with the new key
        }
    }

    internal companion object {
        private const val TAG = "BeamParts"

        /** Networks change in bursts (Wi-Fi joins, then gets its addresses): let them settle. */
        private const val NETWORK_SETTLE_MS = 2_000L

        /**
         * The cipher this phone listens with. Every phone Beam supports so far has the ARMv8
         * crypto extensions that make AES-GCM fast; ChaCha20-Poly1305 is for those without.
         */
        val CIPHER = SessionCipher.AES_GCM

        /** Builds the parts. Slow (Keystore, files, engine threads): never on the main thread. */
        fun build(context: Context): BeamParts {
            val identity = IdentityStore.forApp(context).loadOrCreate()
            val engine = Engine(identity.identity)
            try {
                return assemble(context, identity, engine)
            } catch (e: Exception) {
                engine.close()
                throw e
            }
        }

        private fun assemble(
            context: Context,
            identity: StoredIdentity,
            engine: Engine
        ): BeamParts {
            val trusted = TrustedDevices.forApp(context)
            val transfers = Transfers.get(context)
            val networks = LocalNetworks(context)
            val sending = Sending(
                context,
                engine,
                transfers.runner,
                PendingSends.forApp(context),
                transfers.history,
                networks
            )
            val receiving = Receiving(
                context,
                engine,
                trusted,
                transfers.runner,
                CIPHER,
                transfers.history,
                deviceName = { key -> nameOf(trusted, key) }
            )
            val links = ClipLinks.get(context)
            // A linked browser offers files over its link; they wait like any other offer.
            links.alongEachLink { _, link -> receiving.takeOffers(link) }
            // Meetings run as long as the app; a bug in one is logged rather than crashing Beam.
            val failed = CoroutineExceptionHandler { _, e ->
                Log.e(TAG, "a background task of Beam failed", e)
            }
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + failed)
            val meetings = if (Signaling.available) {
                BrowserMeetings(engine, trusted, links, Signaling.URL, scope)
            } else {
                null
            }
            introduce(context, engine, trusted)
            // A name chosen in Settings applies at once.
            scope.launch { PhoneNames.get(context).name.collect(engine::setDeviceName) }
            val presence = LocalPresence(
                NetworkPresence(context, engine, receiving, sending, trusted, networks, scope)
            )
            val parts = BeamParts(
                identity,
                engine,
                trusted,
                transfers,
                links,
                networks,
                sending,
                receiving,
                meetings,
                presence
            )
            // Other phones reach this one only while Beam is on screen.
            presence.followScreens(scope)
            // Offers ask in notifications while no Beam screen shows.
            scope.launch {
                OfferPrompts(OfferNotifications(context)).run(
                    receiving.offers.map { waiting -> waiting.map { it.note(context) } },
                    OnScreen.app.showing
                )
            }
            if (meetings != null) {
                // Waits offer the phone's addresses: when they change, offer the new ones.
                scope.launch {
                    networks.changes.collectLatest {
                        delay(NETWORK_SETTLE_MS)
                        meetings.networkChanged()
                    }
                }
            }
            networks.start() // last, so a failure above leaves no callback registered
            return parts
        }

        /**
         * Gives the engine what this phone tells trusted devices: its name and discovery
         * generation. If the list can't be read, generation 0: pairing and sending still work.
         */
        private fun introduce(context: Context, engine: Engine, trusted: TrustedDevices) {
            engine.setDeviceName(phoneName(context))
            try {
                engine.setDiscoveryGeneration(trusted.generation().toUInt())
            } catch (e: IOException) {
                Log.e(TAG, "trusted devices unreadable; announcing the first discovery key", e)
            }
        }

        /** The trusted device's name, or null (shown as unknown) if the list can't be read. */
        private fun nameOf(trusted: TrustedDevices, publicKey: ByteArray): String? = try {
            trusted.find(publicKey)?.name
        } catch (e: IOException) {
            Log.e(TAG, "trusted devices unreadable; naming the sender as unknown", e)
            null
        }
    }
}
