package app.beam.pair

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BeamCodeTest {
    @Test
    fun findsABeamCode() {
        assertEquals("BEAM1:MFRGG", beamCodeIn("BEAM1:MFRGG"))
        assertEquals("BEAM1:MFRGG", beamCodeIn("  BEAM1:MFRGG\n"))
    }

    @Test
    fun ignoresAnythingElse() {
        assertNull(beamCodeIn(null))
        assertNull(beamCodeIn("https://example.com"))
        assertNull(beamCodeIn("BEAM1:"))
        assertNull(beamCodeIn("WIFI:S:Home;T:WPA;P:secret;;"))
    }
}
