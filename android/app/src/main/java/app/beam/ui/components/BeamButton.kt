package app.beam.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.beam.ui.theme.BeamTheme

/** How much a button stands out: the laser is for the one action that crosses the beam. */
enum class BeamButtonKind { Laser, Primary, Ghost }

private val ButtonShape = RoundedCornerShape(14.dp)
private val Padding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)

/** A Beamline button: at least 52 dp tall, sentence-case label, optional arrow. */
@Composable
fun BeamButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: BeamButtonKind = BeamButtonKind.Primary,
    enabled: Boolean = true,
    arrow: Boolean = false
) {
    val colors = BeamTheme.colors
    val sized = modifier.heightIn(min = 52.dp)
    val label: @Composable () -> Unit = {
        Text(text, style = MaterialTheme.typography.labelLarge)
        if (arrow) {
            Spacer(Modifier.width(10.dp))
            Icon(BeamIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
    when (kind) {
        BeamButtonKind.Ghost -> OutlinedButton(
            onClick = onClick,
            modifier = sized,
            enabled = enabled,
            shape = ButtonShape,
            border = BorderStroke(1.dp, colors.border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.ink),
            contentPadding = Padding
        ) { label() }
        else -> Button(
            onClick = onClick,
            modifier = sized,
            enabled = enabled,
            shape = ButtonShape,
            colors = if (kind == BeamButtonKind.Laser) {
                ButtonDefaults.buttonColors(
                    containerColor = colors.laser,
                    contentColor = colors.onLaser,
                    disabledContainerColor = colors.laser.copy(alpha = DISABLED_ALPHA),
                    disabledContentColor = colors.onLaser.copy(alpha = DISABLED_ALPHA)
                )
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = colors.ink,
                    contentColor = colors.onInk
                )
            },
            contentPadding = Padding
        ) { label() }
    }
}

/** A quiet text action under a main one, such as "The codes don't match". */
@Composable
fun BeamTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    enabled: Boolean = true
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (danger) BeamTheme.colors.danger else BeamTheme.colors.ink
        )
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

private const val DISABLED_ALPHA = 0.5f
