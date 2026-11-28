package app.beam.core.app

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow

/**
 * Beam in this process: one engine, identity and set of lists, shared by every screen,
 * service and tile. [get] it from anywhere; its parts are built off the main thread the first
 * time it is asked for. Building can fail (Keystore refused, storage full): [state] says why,
 * and [retry] tries again.
 */
class Beam private constructor(private val startup: Startup<BeamParts>) {
    /** Starting, ready with the parts, or failed with the reason. */
    val state: StateFlow<StartupState<BeamParts>> = startup.state

    /** Waits for the parts. Throws what building them threw if it failed. */
    suspend fun parts(): BeamParts = startup.await()

    /** Builds the parts again after a failure. */
    fun retry() = startup.retry()

    companion object {
        private const val TAG = "Beam"

        @Volatile
        private var instance: Beam? = null

        /** This process's Beam, starting it if it hasn't started yet. */
        fun get(context: Context): Beam = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(context: Context): Beam {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val startup = Startup(
                scope,
                onFailed = { e -> Log.e(TAG, "Beam couldn't start: ${StartupProblem.of(e)}", e) },
                build = { BeamParts.build(context) }
            )
            startup.start()
            return Beam(startup)
        }
    }
}
