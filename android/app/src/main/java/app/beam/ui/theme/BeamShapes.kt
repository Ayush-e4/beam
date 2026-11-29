package app.beam.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Corner radii: small controls, buttons and fields, cards, large panels. */
object BeamRadii {
    val Sm = 10.dp
    val Md = 12.dp
    val Lg = 18.dp
    val Xl = 28.dp
}

val beamShapes = Shapes(
    extraSmall = RoundedCornerShape(BeamRadii.Sm),
    small = RoundedCornerShape(BeamRadii.Md),
    medium = RoundedCornerShape(BeamRadii.Lg),
    large = RoundedCornerShape(BeamRadii.Xl),
    extraLarge = RoundedCornerShape(BeamRadii.Xl)
)
