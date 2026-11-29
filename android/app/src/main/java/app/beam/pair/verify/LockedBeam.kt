package app.beam.pair.verify

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beam.ui.components.BeamIcons
import app.beam.ui.theme.BeamDurations
import app.beam.ui.theme.BeamTheme

/** This phone and the computer joined by a lit beam, locked at the middle. */
@Composable
fun LockedBeam(label: String, modifier: Modifier = Modifier) {
    val colors = BeamTheme.colors
    val moving = !BeamTheme.still
    val transition = rememberInfiniteTransition(label = "locked")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MS, easing = LinearEasing)),
        label = "pulse"
    )
    val ping by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PING_MS), RepeatMode.Restart),
        label = "ping"
    )
    Box(
        modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 46.dp)) {
            val y = size.height / 2
            drawRect(
                colors.laser.copy(alpha = 0.14f),
                Offset(0f, y - 7.dp.toPx()),
                Size(size.width, 14.dp.toPx())
            )
            drawRect(colors.laser, Offset(0f, y - 1.dp.toPx()), Size(size.width, 2.dp.toPx()))
            if (moving) {
                val bead = 56.dp.toPx()
                val x = -bead + (size.width + bead) * pulse
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, colors.laser, colors.bead),
                        startX = x,
                        endX = x + bead
                    ),
                    topLeft = Offset(x, y - 2.5.dp.toPx()),
                    size = Size(bead, 5.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
        }
        Node(BeamIcons.Phone, Modifier.align(Alignment.CenterStart))
        Node(BeamIcons.Laptop, Modifier.align(Alignment.CenterEnd))
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            if (moving) {
                Box(
                    Modifier.size(40.dp).scale(1f + ping * 0.9f).alpha(0.6f * (1f - ping))
                        .border(1.5.dp, colors.laser, RoundedCornerShape(12.dp))
                )
            }
            Box(
                Modifier.size(40.dp).background(colors.laser, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(BeamIcons.Check, null, tint = colors.onLaser, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun Node(icon: ImageVector, modifier: Modifier) {
    Box(
        modifier
            .size(44.dp)
            .background(BeamTheme.colors.paper, CircleShape)
            .border(1.dp, BeamTheme.colors.hairline, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = BeamTheme.colors.ink, modifier = Modifier.size(18.dp))
    }
}

private const val PULSE_MS = BeamDurations.PULSE + 1000
private const val PING_MS = 2200
