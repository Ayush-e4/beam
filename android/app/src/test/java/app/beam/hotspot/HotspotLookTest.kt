package app.beam.hotspot

import app.beam.R
import app.beam.core.network.HotspotDetails
import app.beam.core.network.HotspotOff
import app.beam.core.network.HotspotProblem
import app.beam.core.network.HotspotState
import app.beam.core.network.WifiSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotLookTest {
    @Test
    fun offOffersToOpenIt() {
        val look = HotspotLook.of(HotspotState.Off(null))
        assertEquals(R.string.hotspot_title, look.title)
        assertEquals(R.string.hotspot_open, look.button)
        assertEquals(HotspotAction.OPEN, look.action)
        assertFalse(look.problem)
    }

    @Test
    fun closingSaysWhyItClosed() {
        assertEquals(
            R.string.hotspot_closed_idle,
            HotspotLook.of(HotspotState.Off(HotspotOff.IDLE)).body
        )
        assertEquals(
            R.string.hotspot_closed_by_android,
            HotspotLook.of(HotspotState.Off(HotspotOff.STOPPED_BY_ANDROID)).body
        )
        assertEquals(
            R.string.hotspot_body,
            HotspotLook.of(HotspotState.Off(HotspotOff.CLOSED)).body
        )
    }

    @Test
    fun openingCantBeTappedAgain() {
        assertEquals(HotspotAction.NONE, HotspotLook.of(HotspotState.Opening).action)
    }

    @Test
    fun onOffersToTurnItOff() {
        val details = HotspotDetails("Beam", "secret12", WifiSecurity.WPA, null)
        val look = HotspotLook.of(HotspotState.On(details))
        assertEquals(R.string.hotspot_on_title, look.title)
        assertEquals(HotspotAction.CLOSE, look.action)
    }

    @Test
    fun everyFailureSaysWhatWentWrongAndOffersToTryAgain() {
        val bodies = HotspotProblem.entries.map { problem ->
            val look = HotspotLook.of(HotspotState.Failed(problem))
            assertTrue(look.problem)
            assertEquals(HotspotAction.OPEN, look.action)
            assertEquals(R.string.action_try_again, look.button)
            look.body
        }
        assertEquals(HotspotProblem.entries.size, bodies.toSet().size)
    }
}
