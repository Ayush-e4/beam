package app.beam.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomePagesTest {
    @Test
    fun thePagesGoFromWhatBeamDoesToPairing() {
        val order = generateSequence(WelcomePage.WHAT) { it.next }.toList()
        assertEquals(listOf(WelcomePage.WHAT, WelcomePage.PRIVATE, WelcomePage.PAIR), order)
        assertEquals(3, WelcomePage.count)
    }

    @Test
    fun theLastPageHasNoNextAndTheFirstNoPrevious() {
        assertNull(WelcomePage.PAIR.next)
        assertNull(WelcomePage.WHAT.previous)
        assertEquals(WelcomePage.PRIVATE, WelcomePage.PAIR.previous)
    }

    @Test
    fun pagesAreNumberedFromOne() {
        assertEquals(1, WelcomePage.WHAT.number)
        assertEquals(3, WelcomePage.PAIR.number)
    }

    @Test
    fun onlyAndroid17AsksForTheLocalNetwork() {
        assertTrue(asksForLocalNetwork(sdk = 37, allowed = false))
        assertFalse(asksForLocalNetwork(sdk = 37, allowed = true))
        assertFalse(asksForLocalNetwork(sdk = 36, allowed = false))
    }
}
