package app.beam.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Android palette must stay the web's: `packages/ui/src/tokens.ts` is the source. */
class BeamColorsTest {
    private val tokens = File(checkNotNull(System.getProperty("beam.designTokens"))).readText()

    @Test
    fun lightMatchesTheWebTokens() {
        assertEquals(webColors("light"), named(LightBeamColors))
    }

    @Test
    fun darkMatchesTheWebTokens() {
        assertEquals(webColors("dark"), named(DarkBeamColors))
    }

    /** The `#rrggbb` values in the theme's block of `colors`, by token name. */
    private fun webColors(theme: String): Map<String, String> {
        val block = Regex("""\b$theme: \{([^}]*)}""").find(tokens)
            ?: error("no $theme colours in tokens.ts")
        return Regex("""(\w+): '#([0-9a-f]{6})'""").findAll(block.groupValues[1])
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    private fun named(colors: BeamColors): Map<String, String> = with(colors) {
        mapOf(
            "ground" to ground,
            "paper" to paper,
            "sunken" to sunken,
            "hairline" to hairline,
            "border" to border,
            "control" to control,
            "borderStrong" to borderStrong,
            "ink" to ink,
            "onInk" to onInk,
            "text2" to text2,
            "muted" to muted,
            "label" to label,
            "laser" to laser,
            "onLaser" to onLaser,
            "laserText" to laserText,
            "laserTint" to laserTint,
            "bead" to bead,
            "danger" to danger,
            "dangerTint" to dangerTint,
            "focus" to focus
        ).mapValues { (_, color) -> hex(color) }
    }

    private fun hex(color: Color): String = "%06x".format(color.toArgb() and RGB)

    private companion object {
        const val RGB = 0xFFFFFF
    }
}
