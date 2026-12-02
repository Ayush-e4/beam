package app.beam.core.app

import app.beam.core.BeamException
import app.beam.core.NetworkFailure
import app.beam.core.SessionCipher
import app.beam.core.discovery.DiscoveryException
import app.beam.core.discovery.NearbyDevice
import app.beam.core.trust.TrustedDevice
import java.net.InetAddress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** This phone is on the local network while a Beam screen shows, and only then. */
@OptIn(ExperimentalCoroutinesApi::class)
class LocalPresenceTest {
    private val phone = NearbyDevice(
        TrustedDevice("d1", ByteArray(32), "Pixel", SessionCipher.AES_GCM, ByteArray(32), 0),
        listOf(InetAddress.getLoopbackAddress()),
        port = 4000,
        compatible = true
    )

    private class Parts : PresenceParts {
        val events = mutableListOf<String>()
        val listening = MutableStateFlow<Int?>(null)
        val nearby = MutableStateFlow<List<NearbyDevice>>(emptyList())
        var listenFails: Exception? = null
        var discoverFails: Exception? = null
        var resumedWith: Flow<List<NearbyDevice>>? = null
        var refreshedWith: Flow<List<NearbyDevice>>? = null

        override suspend fun listen() {
            listenFails?.let { throw it }
            events += "listen"
            listening.value = PORT
            try {
                awaitCancellation()
            } finally {
                listening.value = null
                events += "stop listening"
            }
        }

        override val port: Flow<Int?> = listening

        override fun announce(port: Int) {
            events += "announce $port"
        }

        override fun withdraw() {
            events += "withdraw"
        }

        override fun discover(): Flow<List<NearbyDevice>> = flow {
            discoverFails?.let { throw it }
            nearby.collect { emit(it) }
        }

        override suspend fun resume(nearby: Flow<List<NearbyDevice>>) {
            resumedWith = nearby
            awaitCancellation()
        }

        override suspend fun refresh(nearby: Flow<List<NearbyDevice>>) {
            refreshedWith = nearby
            awaitCancellation()
        }
    }

    @Test
    fun onScreenItListensAnnouncesAndFindsPhones() = runTest(UnconfinedTestDispatcher()) {
        val parts = Parts()
        val presence = LocalPresence(parts) {}
        val onScreen = MutableStateFlow(true)
        val job = launch { presence.follow(onScreen) }
        parts.nearby.value = listOf(phone)
        assertEquals(listOf("listen", "announce $PORT"), parts.events)
        assertEquals(listOf(phone), presence.nearby.value)
        assertEquals(listOf(phone), parts.resumedWith?.first()) // resumes for phones found
        assertEquals(listOf(phone), parts.refreshedWith?.first()) // and tells them a new key
        job.cancel()
    }

    @Test
    fun offScreenItLeavesTheNetwork() = runTest(UnconfinedTestDispatcher()) {
        val parts = Parts()
        val presence = LocalPresence(parts) {}
        val onScreen = MutableStateFlow(true)
        val job = launch { presence.follow(onScreen) }
        parts.nearby.value = listOf(phone)
        parts.events.clear()
        onScreen.value = false
        assertEquals(true, "stop listening" in parts.events)
        assertEquals(true, "withdraw" in parts.events)
        assertEquals(emptyList<NearbyDevice>(), presence.nearby.value)
        job.cancel()
    }

    @Test
    fun aPartThatFailsLeavesTheOthersRunning() = runTest(UnconfinedTestDispatcher()) {
        val parts = Parts().apply {
            listenFails =
                BeamException.Network("port taken", NetworkFailure.OTHER)
        }
        val presence = LocalPresence(parts) {}
        val job = launch { presence.follow(MutableStateFlow(true)) }
        parts.nearby.value = listOf(phone)
        assertEquals(setOf(PresenceProblem.CANT_LISTEN), presence.problems.value)
        assertEquals(listOf(phone), presence.nearby.value)
        job.cancel()
    }

    @Test
    fun aRefusedLocalNetworkIsSaidSo() = runTest(UnconfinedTestDispatcher()) {
        val parts = Parts().apply {
            discoverFails = DiscoveryException("not allowed", permissionDenied = true)
        }
        val presence = LocalPresence(parts) {}
        val job = launch { presence.follow(MutableStateFlow(true)) }
        assertEquals(setOf(PresenceProblem.LOCAL_NETWORK_DENIED), presence.problems.value)
        job.cancel()
    }

    @Test
    fun problemsClearWhenItTriesAgain() = runTest(UnconfinedTestDispatcher()) {
        val parts = Parts().apply { discoverFails = DiscoveryException("NSD error 3") }
        val presence = LocalPresence(parts) {}
        val onScreen = MutableStateFlow(true)
        val job = launch { presence.follow(onScreen) }
        assertEquals(setOf(PresenceProblem.CANT_DISCOVER), presence.problems.value)
        onScreen.value = false
        parts.discoverFails = null
        onScreen.value = true
        assertEquals(emptySet<PresenceProblem>(), presence.problems.value)
        job.cancel()
    }

    @Test
    fun tryingAgainRunsEveryPartAgain() = runTest(UnconfinedTestDispatcher()) {
        val parts = Parts().apply {
            discoverFails = DiscoveryException("not allowed", permissionDenied = true)
        }
        val presence = LocalPresence(parts) {}
        val job = launch { presence.follow(MutableStateFlow(true)) }
        assertEquals(setOf(PresenceProblem.LOCAL_NETWORK_DENIED), presence.problems.value)
        parts.discoverFails = null // the person allowed it
        parts.events.clear()
        presence.retry()
        assertEquals(emptySet<PresenceProblem>(), presence.problems.value)
        assertEquals(true, "listen" in parts.events)
        parts.nearby.value = listOf(phone)
        assertEquals(listOf(phone), presence.nearby.value)
        job.cancel()
    }

    private companion object {
        const val PORT = 4242
    }
}
