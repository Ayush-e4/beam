package app.beam.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing

/** Beamline timings in milliseconds (docs/design.md, Motion). */
object BeamDurations {
    /** Press feedback. */
    const val FAST = 120

    /** Panels and sheets entering or leaving. */
    const val NORMAL = 240

    /** State changes of the beam: locking on, going dark. */
    const val SLOW = 400

    /** One pulse travelling the length of the beam. */
    const val PULSE = 1600
}

object BeamEasings {
    /** Things entering or settling. */
    val Out = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Things moving from one place to another. */
    val InOut = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
}

/**
 * Whether the person turned animations off ("Remove animations" in Accessibility, or the
 * animator scale in Developer options). Beam then keeps every state still.
 */
fun animationsOff(context: Context): Boolean = Settings.Global.getFloat(
    context.contentResolver,
    Settings.Global.ANIMATOR_DURATION_SCALE,
    1f
) == 0f
