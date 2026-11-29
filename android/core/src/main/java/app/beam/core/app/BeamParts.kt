package app.beam.core.app

import android.content.Context
import android.util.Log
import app.beam.core.Engine
import app.beam.core.SessionCipher
import app.beam.core.clipboard.ClipLinks
import app.beam.core.identity.IdentityStore
import app.beam.core.identity.StoredIdentity
import app.beam.core.network.LocalNetworks
import app.beam.core.transfers.PendingSends
import app.beam.core.transfers.Receiving
import app.beam.core.transfers.Sending
import app.beam.core.transfers.Transfers
import app.beam.core.trust.TrustedDevices
import java.io.IOException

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
    val receiving: Receiving
) {
    internal companion object {
        private const val TAG = "BeamParts"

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
            val parts = BeamParts(
                identity,
                engine,
                trusted,
                transfers,
                ClipLinks.get(context),
                networks,
                sending,
                receiving
            )
            networks.start() // last, so a failure above leaves no callback registered
            return parts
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
