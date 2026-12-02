package app.beam.core.app

import android.util.Log
import app.beam.core.BeamException
import app.beam.core.discovery.DiscoveryException
import app.beam.core.discovery.NearbyDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope

/** What keeps this phone off the local network, while it should be on it. */
enum class PresenceProblem {
    /** Android 17+: the person hasn't allowed Beam on the local network. */
    LOCAL_NETWORK_DENIED,

    /** Other phones can't send to this one: it couldn't listen. */
    CANT_LISTEN,

    /** This phone can't announce itself or find others. */
    CANT_DISCOVER
}

/** What [LocalPresence] runs, apart so it can be tested without a network. */
interface PresenceParts {
    /** Listens for other phones' offers until cancelled. Throws [BeamException]. */
    suspend fun listen()

    /** The port while listening, otherwise null. */
    val port: Flow<Int?>

    /** Announces that this phone listens on [port]. Throws [DiscoveryException]. */
    fun announce(port: Int)

    fun withdraw()

    /** Trusted phones nearby while collected. Fails with [DiscoveryException]. */
    fun discover(): Flow<List<NearbyDevice>>

    /** Resumes remembered sends whenever their device is in [nearby], until cancelled. */
    suspend fun resume(nearby: Flow<List<NearbyDevice>>)

    /** Tells phones in [nearby] this phone's new discovery key, until cancelled. */
    suspend fun refresh(nearby: Flow<List<NearbyDevice>>)
}

/**
 * This phone on the local network while a Beam screen shows: it listens for trusted phones'
 * offers, announces itself to them, finds them ([nearby]), resumes remembered sends once
 * their device shows up and tells them a new discovery key. Off screen it stops, so other phones can't reach it; offers already
 * waiting keep waiting (their notification asks). Each part fails alone, into [problems].
 */
class LocalPresence(
    private val parts: PresenceParts,
    private val log: (String) -> Unit = { Log.w(TAG, it) }
) {
    private val found = MutableStateFlow<List<NearbyDevice>>(emptyList())
    private val failing = MutableStateFlow<Set<PresenceProblem>>(emptySet())
    private val attempts = MutableStateFlow(0)

    /** Trusted phones nearby, while on the network; empty otherwise. */
    val nearby: StateFlow<List<NearbyDevice>> = found.asStateFlow()

    /** What keeps this phone off the network right now. */
    val problems: StateFlow<Set<PresenceProblem>> = failing.asStateFlow()

    /** Goes on the network whenever [onScreen] says a screen shows, until cancelled. */
    suspend fun follow(onScreen: Flow<Boolean>) {
        combine(onScreen, attempts) { showing, _ -> showing }.collectLatest { showing ->
            found.value = emptyList()
            failing.value = emptySet()
            if (showing) present()
        }
    }

    /**
     * Starts over while on the network, such as once the person has allowed the local
     * network: every part runs again and [problems] clear.
     */
    fun retry() = attempts.update { it + 1 }

    private suspend fun present() = supervisorScope {
        launch { part(PresenceProblem.CANT_LISTEN) { parts.listen() } }
        launch {
            try {
                parts.port.collect { port ->
                    if (port == null) {
                        parts.withdraw()
                    } else {
                        part(PresenceProblem.CANT_DISCOVER) { parts.announce(port) }
                    }
                }
            } finally {
                parts.withdraw()
            }
        }
        launch {
            part(PresenceProblem.CANT_DISCOVER) { parts.discover().collect { found.value = it } }
        }
        launch { parts.resume(found) }
        launch { parts.refresh(found) }
    }

    /** Runs one part; its failure is noted as [problem] and leaves the others running. */
    private suspend fun part(problem: PresenceProblem, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: DiscoveryException) {
            log("off the local network: ${e.message}")
            fail(if (e.permissionDenied) PresenceProblem.LOCAL_NETWORK_DENIED else problem)
        } catch (e: BeamException) {
            log("off the local network: ${e.message}")
            fail(problem)
        }
    }

    private fun fail(problem: PresenceProblem) = failing.update { it + problem }

    private companion object {
        const val TAG = "BeamPresence"
    }
}

/** Starts following [OnScreen.app] in [scope]. */
internal fun LocalPresence.followScreens(scope: CoroutineScope) =
    scope.launch { follow(OnScreen.app.showing) }
