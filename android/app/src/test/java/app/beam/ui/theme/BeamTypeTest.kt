package app.beam.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class BeamTypeTest {
    @Test
    fun everyMaterialStyleIsInInstrumentSans() {
        val styles = with(beamTypography) {
            listOf(
                displayLarge, displayMedium, displaySmall,
                headlineLarge, headlineMedium, headlineSmall,
                titleLarge, titleMedium, titleSmall,
                bodyLarge, bodyMedium, bodySmall,
                labelLarge, labelMedium, labelSmall
            )
        }
        styles.forEach { assertEquals(InstrumentSans, it.fontFamily) }
    }

    @Test
    fun readoutsAreInMartianMono() {
        with(beamType) { listOf(label, readout, code) }
            .forEach { assertEquals(MartianMono, it.fontFamily) }
    }
}
