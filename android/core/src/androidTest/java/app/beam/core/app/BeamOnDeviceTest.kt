package app.beam.core.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.beam.core.identity.IdentityOrigin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Beam's real parts on the phone: Keystore, the app's files and the engine. */
@RunWith(AndroidJUnit4::class)
class BeamOnDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun beamStartsOnceForTheWholeProcess() = runBlocking {
        val beam = Beam.get(context)
        val parts = withTimeout(START_WAIT_MS) { beam.parts() }

        assertSame(beam, Beam.get(context))
        assertSame(parts, beam.parts())
        assertTrue(beam.state.value is StartupState.Ready)
        assertNotEquals(IdentityOrigin.REPLACED, parts.identity.origin)
        // The engine listens with the parts' identity, so it's ready to receive.
        parts.engine.listen(0u, BeamParts.CIPHER, parts.trusted).use { listener ->
            assertTrue(listener.port().toInt() > 0)
        }
    }

    @Test
    fun theSameIdentityComesBackAfterARestart() {
        // A second build stands in for the next launch: it reads what the first one saved.
        val first = BeamParts.build(context)
        val second = BeamParts.build(context)
        try {
            assertEquals(IdentityOrigin.LOADED, second.identity.origin)
            assertArrayEquals(
                first.identity.identity.publicKey(),
                second.identity.identity.publicKey()
            )
        } finally {
            first.networks.stop()
            second.networks.stop()
            first.engine.close()
            second.engine.close()
        }
    }

    private companion object {
        const val START_WAIT_MS = 10_000L
    }
}
