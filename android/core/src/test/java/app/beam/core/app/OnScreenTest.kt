package app.beam.core.app

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Beam shows while any screen holds it. */
class OnScreenTest {
    @Test
    fun showsWhileAnyScreenHoldsIt() = runBlocking {
        val screens = OnScreen()
        assertFalse(screens.showing.first())
        val home = screens.hold()
        val share = screens.hold()
        home.close()
        assertTrue(screens.showing.first())
        share.close()
        assertFalse(screens.showing.first())
    }

    @Test
    fun closingTwiceReleasesOnce() = runBlocking {
        val screens = OnScreen()
        val home = screens.hold()
        val other = screens.hold()
        home.close()
        home.close()
        assertTrue(screens.showing.first())
        other.close()
        assertFalse(screens.showing.first())
    }
}
