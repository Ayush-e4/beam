package app.beam.pair.show

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.beam.core.BeamException
import app.beam.core.QrModules
import app.beam.core.qrCode

/**
 * [text] as a QR code: black on white whatever the theme, with the light margin around it that
 * cameras need. The engine encodes it ([qrCode]); this only draws the modules.
 */
@Composable
fun QrImage(text: String, description: String, modifier: Modifier = Modifier) {
    val qr = remember(text) { encoded(text) }
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = description }) {
        drawRect(Color.White)
        if (qr == null) return@Canvas
        val side = qr.size.toInt()
        val cell = size.minDimension / (side + 2 * QUIET_MODULES)
        val dot = Size(cell + 0.5f, cell + 0.5f) // overlap a little: no hairline seams
        for (y in 0 until side) {
            for (x in 0 until side) {
                if (qr.modules[y * side + x].toInt() == 0) continue
                val left = (x + QUIET_MODULES) * cell
                val top = (y + QUIET_MODULES) * cell
                drawRect(Color.Black, Offset(left, top), dot)
            }
        }
    }
}

private fun encoded(text: String): QrModules? = try {
    qrCode(text)
} catch (e: BeamException) {
    Log.e("BeamQr", "the code doesn't fit in a QR code", e)
    null
}

/** The light margin, in modules, that QR readers need around the code. */
private const val QUIET_MODULES = 4
